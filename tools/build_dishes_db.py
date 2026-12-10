"""Builds the app's bundled offline data:

    app/src/main/assets/dishes.db       dish database (Room prepackaged database)
    app/src/main/assets/provinces.json  simplified province borders (GPS -> province, map)
    app/src/main/assets/t2s.txt         traditional -> simplified character table

Usage (from the repository root):
    python -m venv tools/.venv && tools/.venv/Scripts/python -m pip install pypinyin
    tools/.venv/Scripts/python tools/build_dishes_db.py --xlsx PATH/TO/3102.xlsx

Downloads expected in tools/downloads (not committed, see README in tools/):
    ne_10m_admin_1.geojson  Natural Earth admin-1 states/provinces (public domain)
    TSCharacters.txt        OpenCC traditional->simplified characters (Apache-2.0)

The table layout is read from Room's exported schema (app/schemas/...DishDatabase/1.json),
so the file always matches what the app expects. After changing DishEntities.kt:
build the app once (to re-export the schema), then run this script again.
"""

from __future__ import annotations

import argparse
import json
import math
import re
import sqlite3
import sys
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

from pypinyin import lazy_pinyin

import dish_text

ROOT = Path(__file__).resolve().parent.parent
TOOLS = ROOT / "tools"
DATA = TOOLS / "data"
DOWNLOADS = TOOLS / "downloads"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
SCHEMA = ROOT / "app" / "schemas" / "com.example.travelsmartmenu.data.dishes.DishDatabase" / "1.json"

FLAVOURS = {"SPICY", "NUMBING", "SOUR", "SWEET", "SALTY", "UMAMI", "BITTER", "SMOKY", "RICH", "PUNGENT", "FERMENTED"}
ALLERGENS = {"GLUTEN", "CRUSTACEANS", "EGGS", "FISH", "PEANUTS", "SOY", "MILK", "TREE_NUTS", "CELERY",
             "MUSTARD", "SESAME", "SULPHITES", "LUPIN", "MOLLUSCS"}
DIET = {"PORK", "BEEF", "LAMB", "POULTRY", "FISH", "SEAFOOD", "OFFAL", "OTHER_MEAT", "ALCOHOL"}
CATEGORIES = {"COLD", "MEAT", "POULTRY", "SEAFOOD", "VEGETABLE", "TOFU", "SOUP", "NOODLES", "RICE", "DUMPLINGS",
              "BREAD", "SNACK", "DESSERT", "HOTPOT", "BBQ", "DRINK", "WESTERN"}
PART_KINDS = {"METHOD", "FLAVOUR", "INGREDIENT", "CUT", "FORM", "STYLE", "REGION", "HEADER"}

SOURCE_SHEET = "Official Beijing menu translation list (3,102 dishes)"
SOURCE_CURATED = "TravelSmartMenu editors (needs review)"

errors: list[str] = []


def fail(msg: str) -> None:
    errors.append(msg)


# ---------------------------------------------------------------- normalisation (keep in sync with ChineseText.kt)

def load_t2s() -> dict[str, str]:
    table: dict[str, str] = {}
    for line in (DOWNLOADS / "TSCharacters.txt").read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        trad, simp = line.split("\t", 1)
        simp = simp.split(" ")[0]
        # Single characters in the Basic Multilingual Plane only: the app reads the table as UTF-16 chars.
        if len(trad) == 1 and len(simp) == 1 and trad != simp and ord(trad) < 0x10000 and ord(simp) < 0x10000:
            table[trad] = simp
    return table


BRACKETS = re.compile(r"[（(【\[〔][^）)】\]〕]*[）)】\]〕]")


def normalise(text: str, t2s: dict[str, str]) -> str:
    """Simplified characters, no bracketed notes, only CJK letters and lowercase ASCII letters/digits."""
    text = BRACKETS.sub("", text)
    out = []
    for ch in text:
        ch = t2s.get(ch, ch)
        if "㐀" <= ch <= "鿿":
            out.append(ch)
        elif ch.isascii() and ch.isalnum():
            out.append(ch.lower())
    return "".join(out)


def pinyin(text: str) -> str:
    han = "".join(ch for ch in text if "㐀" <= ch <= "鿿")
    return " ".join(lazy_pinyin(han)).lower()


# ---------------------------------------------------------------- inputs

def read_xlsx_rows(path: Path) -> list[tuple[int, str, str]]:
    ns = {"m": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}
    with zipfile.ZipFile(path) as z:
        shared = ["".join(t.text or "" for t in si.iter(f"{{{ns['m']}}}t"))
                  for si in ET.fromstring(z.read("xl/sharedStrings.xml"))]
        sheet = ET.fromstring(z.read("xl/worksheets/sheet1.xml"))
    rows = []
    for row in sheet.find("m:sheetData", ns):
        values = []
        for cell in row:
            v = cell.find("m:v", ns)
            if v is None:
                values.append("")
            else:
                values.append(shared[int(v.text)] if cell.get("t") == "s" else v.text)
        if len(values) >= 3 and values[0].isdigit():
            rows.append((int(values[0]), values[1].strip(), values[2].strip()))
    return rows


# The source list is grouped in sections (each sorted by pinyin). (first row, category, is Chinese)
SECTIONS = [
    (1, "COLD", True), (200, "MEAT", True), (498, "POULTRY", True), (740, "MEAT", True),
    (756, "VEGETABLE", True), (789, "SEAFOOD", True), (1376, "VEGETABLE", True), (1525, "TOFU", True),
    (1571, "SOUP", True), (1680, "RICE", True), (1693, "HOTPOT", True), (1744, "SNACK", True),
    (2159, "WESTERN", False), (2487, "DRINK", True),  # Chinese baijiu, rice wine, beer
    (2549, "DRINK", False),  # wines and spirits
    (2879, "DRINK", True),   # teas
    (2935, "DRINK", False),  # coffee, water, juices, cocktails
]

KEYWORD_CATEGORIES = [
    (("火锅", "锅仔", "煲", "砂锅"), "HOTPOT"),
    (("饺", "馄饨", "云吞", "抄手", "包子", "小笼", "烧卖", "烧麦", "汤包"), "DUMPLINGS"),
    (("面", "米线", "米粉", "河粉", "粉丝", "肠粉", "凉皮"), "NOODLES"),
    (("粥", "炒饭", "盖饭", "饭", "粽"), "RICE"),
    (("汤", "羹"), "SOUP"),
    (("饼", "馍", "馒头", "花卷", "油条", "锅盔"), "BREAD"),
    (("糕", "酥", "汤圆", "元宵", "冰", "拔丝", "甜"), "DESSERT"),
    (("串", "烤"), "BBQ"),
]


def section_for(row_no: int) -> tuple[str, bool]:
    category, chinese = SECTIONS[0][1], SECTIONS[0][2]
    for start, cat, is_cn in SECTIONS:
        if row_no >= start:
            category, chinese = cat, is_cn
    return category, chinese


def refine_category(name: str, section: str) -> str:
    if section in ("WESTERN", "DRINK"):
        return section
    # Staples, soups and casseroles: decide by the dish form in the name.
    if section in ("SNACK", "SOUP", "RICE", "HOTPOT", "COLD"):
        for keys, cat in KEYWORD_CATEGORIES:
            if any(k in name for k in keys):
                if section == "COLD" and cat not in ("NOODLES", "DUMPLINGS"):
                    continue
                return cat
    return section


def parse_codes(text: str, allowed: set[str], where: str) -> list[str]:
    codes = [c.strip() for c in text.split(",") if c.strip()]
    for c in codes:
        if c not in allowed:
            fail(f"{where}: unknown code {c!r}")
    return codes


def parse_flavour_text(text: str, where: str) -> dict[str, int]:
    out: dict[str, int] = {}
    for item in filter(None, (s.strip() for s in text.split(","))):
        key, _, value = item.partition("=")
        if key not in FLAVOURS or not value.isdigit() or not 0 <= int(value) <= 5:
            fail(f"{where}: bad flavour {item!r}")
            continue
        out[key] = int(value)
    return out


def encode_flavours(flavours: dict[str, int]) -> str:
    return ",".join(f"{k}={v}" for k, v in flavours.items() if v > 0)


def check_flavours(flavours: dict, where: str) -> dict[str, int]:
    for k, v in flavours.items():
        if k not in FLAVOURS or not isinstance(v, int) or not 0 <= v <= 5:
            fail(f"{where}: bad flavour {k}={v}")
    return flavours


def load_regions() -> list[tuple[str, str, str, str]]:
    regions = []
    for line in (DATA / "regions.tsv").read_text(encoding="utf-8").splitlines():
        if line and not line.startswith("#"):
            code, en, zh, cuisine = line.split("\t")
            regions.append((code, en, zh, cuisine))
    return regions


def load_name_parts(region_codes: set[str]) -> list[tuple]:
    parts, seen = [], set()
    for n, line in enumerate((DATA / "name_parts.txt").read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        cols = line.split("|")
        where = f"name_parts.txt:{n}"
        if len(cols) != 8:
            fail(f"{where}: expected 8 columns, got {len(cols)}: {line}")
            continue
        term, kind, meaning, flavours, allergens, diet, region, category = (c.strip() for c in cols)
        if term in seen:
            fail(f"{where}: duplicate term {term}")
            continue
        seen.add(term)
        if kind not in PART_KINDS:
            fail(f"{where}: unknown kind {kind}")
        if region and region not in region_codes:
            fail(f"{where}: unknown region {region}")
        if category and category not in CATEGORIES:
            fail(f"{where}: unknown category {category}")
        parse_codes(allergens, ALLERGENS, where)
        parse_codes(diet, DIET, where)
        fl = parse_flavour_text(flavours, where)
        parts.append((term, kind, meaning, encode_flavours(fl) or None, allergens or None, diet or None,
                      region or None, category or None))
    return parts


# ---------------------------------------------------------------- provinces

def simplify(points: list[tuple[float, float]], tolerance: float) -> list[tuple[float, float]]:
    """Douglas-Peucker on a closed ring (iterative)."""
    if len(points) < 4:
        return points
    keep = [False] * len(points)
    keep[0] = keep[-1] = True
    stack = [(0, len(points) - 1)]
    while stack:
        a, b = stack.pop()
        ax, ay = points[a]
        bx, by = points[b]
        dx, dy = bx - ax, by - ay
        norm = math.hypot(dx, dy) or 1e-12
        best, best_i = 0.0, -1
        for i in range(a + 1, b):
            px, py = points[i]
            d = abs(dy * px - dx * py + bx * ay - by * ax) / norm if (dx or dy) else math.hypot(px - ax, py - ay)
            if d > best:
                best, best_i = d, i
        if best > tolerance and best_i > 0:
            keep[best_i] = True
            stack.append((a, best_i))
            stack.append((best_i, b))
    return [p for p, k in zip(points, keep) if k]


def ring_area(ring: list[tuple[float, float]]) -> float:
    return 0.5 * sum(x1 * y2 - x2 * y1 for (x1, y1), (x2, y2) in zip(ring, ring[1:] + ring[:1]))


def ring_centroid(ring: list[tuple[float, float]]) -> tuple[float, float]:
    a = ring_area(ring) or 1e-12
    cx = sum((x1 + x2) * (x1 * y2 - x2 * y1) for (x1, y1), (x2, y2) in zip(ring, ring[1:] + ring[:1])) / (6 * a)
    cy = sum((y1 + y2) * (x1 * y2 - x2 * y1) for (x1, y1), (x2, y2) in zip(ring, ring[1:] + ring[:1])) / (6 * a)
    return cx, cy


def build_provinces(region_codes: set[str]) -> dict:
    geo = json.loads((DOWNLOADS / "ne_10m_admin_1.geojson").read_text(encoding="utf-8"))
    rings_by_code: dict[str, list[list[tuple[float, float]]]] = {c: [] for c in region_codes}
    for feature in geo["features"]:
        p = feature["properties"]
        country = p.get("iso_a2")
        if country in ("HK", "MO", "TW"):
            code = country
        elif country == "CN":
            iso = p.get("iso_3166_2") or ""
            code = iso[3:] if iso.startswith("CN-") and len(iso) == 5 else "HI"  # Paracel Islands -> Hainan
        else:
            continue
        if code not in rings_by_code:
            fail(f"provinces: unmapped region {p.get('iso_3166_2')} {p.get('name')}")
            continue
        geom = feature["geometry"]
        polygons = geom["coordinates"] if geom["type"] == "MultiPolygon" else [geom["coordinates"]]
        for polygon in polygons:
            for ring in polygon:  # outer ring and holes; the app uses the even-odd rule
                rings_by_code[code].append([(x, y) for x, y in ring])

    provinces = []
    for code in sorted(rings_by_code):
        simplified = []
        biggest = max(rings_by_code[code], key=lambda r: abs(ring_area(r)), default=None)
        for ring in rings_by_code[code]:
            # Drop tiny islets (< ~2 km2), but always keep each region's largest piece (Macau is tiny).
            if ring is not biggest and abs(ring_area(ring)) < 0.0002:
                continue
            s = simplify(ring, 0.02 if code not in ("HK", "MO") else 0.003)
            if len(s) >= 4:
                simplified.append(s)
        if not simplified:
            fail(f"provinces: no geometry for {code}")
            continue
        largest = max(simplified, key=lambda r: abs(ring_area(r)))
        cx, cy = ring_centroid(largest)
        provinces.append({
            "code": code,
            "label": [round(cx, 2), round(cy, 2)],
            "rings": [[round(v, 3) for pt in r for v in pt] for r in simplified],
        })
    return {"source": "Natural Earth 1:10m admin-1 (public domain), simplified", "provinces": provinces}


# ---------------------------------------------------------------- database

def create_schema(db: sqlite3.Connection) -> None:
    schema = json.loads(SCHEMA.read_text(encoding="utf-8"))["database"]
    for entity in schema["entities"]:
        table = entity["tableName"]
        db.execute(entity["createSql"].replace("${TABLE_NAME}", table))
        for index in entity.get("indices", []):
            db.execute(index["createSql"].replace("${TABLE_NAME}", table))
    for query in schema["setupQueries"]:
        db.execute(query)
    db.execute(f"PRAGMA user_version = {schema['version']}")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--xlsx", required=True, type=Path, help="the 3102-dish spreadsheet")
    args = parser.parse_args()

    t2s = load_t2s()
    regions = load_regions()
    region_codes = {r[0] for r in regions}
    parts = load_name_parts(region_codes)
    curated = json.loads((DATA / "curated_dishes.json").read_text(encoding="utf-8"))["dishes"]
    try:
        extra, extensions = dish_text.load_all(DATA / "dishes")
    except dish_text.DishFileError as e:
        fail(str(e))
        extra, extensions = [], []
    curated += extra
    by_zh = {d["zh"]: d for d in curated}
    for ext in extensions:
        target = by_zh.get(ext["extend"])
        if target is None:
            fail(f"{ext['where']}: no dish {ext['extend']} to add variations to")
        else:
            target["variations"] = target.get("variations", []) + ext["variations"]
    for d in curated:
        for problem in dish_text.check_allergens(d):
            fail(problem)
    sheet = read_xlsx_rows(args.xlsx)

    dishes: list[tuple] = []
    aliases: list[tuple[int, str]] = []
    variations: list[tuple] = []
    alias_owner: dict[str, int] = {}

    def add_alias(dish_id: int, name: str, where: str) -> None:
        key = normalise(name, t2s)
        if len(key) < 2:
            return
        owner = alias_owner.get(key)
        if owner is None:
            alias_owner[key] = dish_id
            aliases.append((dish_id, key))
        elif owner != dish_id:
            fail(f"{where}: name {name} already belongs to dish {owner}")

    # Curated dishes get ids 1..999, spreadsheet rows 1000 + row number.
    for i, d in enumerate(curated, 1):
        where = f"curated {d['zh']}"
        if d["category"] not in CATEGORIES:
            fail(f"{where}: bad category")
        if d.get("origin") and d["origin"] not in region_codes:
            fail(f"{where}: bad origin")
        allergens = parse_codes(",".join(d["allergens"]), ALLERGENS, where)
        diet = parse_codes(",".join(d["diet"]), DIET, where)
        flavours = check_flavours(d["flavours"], where)
        dishes.append((i, d["zh"], d["en"], pinyin(d["zh"]), d["category"], True, True, d["overview"],
                       d.get("history"), ", ".join(d["ingredients"]), encode_flavours(flavours),
                       ",".join(allergens), ",".join(diet), d.get("origin"), SOURCE_CURATED))
        add_alias(i, d["zh"], where)
        for a in d.get("aliases", []):
            add_alias(i, a, where)
        for v in d.get("variations", []):
            if v["region"] not in region_codes:
                fail(f"{where}: variation region {v['region']}")
            v_all = v.get("allergens")
            v_diet = v.get("diet")
            variations.append((len(variations) + 1, i, v["region"], v.get("local"), v["title"], v["description"],
                               encode_flavours(check_flavours(v["flavours"], where)),
                               None if v_all is None else ",".join(parse_codes(",".join(v_all), ALLERGENS, where)),
                               None if v_diet is None else ",".join(parse_codes(",".join(v_diet), DIET, where))))
            if v.get("local"):
                add_alias(i, v["local"], where)

    linked = 0
    for row_no, zh, en in sheet:
        key = normalise(zh, t2s)
        if len(key) < 2:
            continue
        if key in alias_owner:
            linked += 1  # spreadsheet name of a curated dish: already covered
            continue
        section, chinese = section_for(row_no)
        dish_id = 1000 + row_no
        dishes.append((dish_id, zh, en, pinyin(zh), refine_category(zh, section), chinese, False, None, None,
                       None, None, None, None, None, SOURCE_SHEET))
        add_alias(dish_id, zh, f"sheet row {row_no}")

    if errors:
        print("\n".join(errors), file=sys.stderr)
        print(f"{len(errors)} error(s); nothing written.", file=sys.stderr)
        return 1

    ASSETS.mkdir(parents=True, exist_ok=True)
    out = ASSETS / "dishes.db"
    out.unlink(missing_ok=True)
    db = sqlite3.connect(out)
    create_schema(db)
    db.executemany("INSERT INTO region VALUES (?,?,?,?)", regions)
    db.executemany("INSERT INTO dish VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", dishes)
    db.executemany("INSERT INTO dish_alias VALUES (?,?,?)", [(n, d, a) for n, (d, a) in enumerate(aliases, 1)])
    db.executemany("INSERT INTO variation VALUES (?,?,?,?,?,?,?,?,?)", variations)
    db.executemany("INSERT INTO name_part VALUES (?,?,?,?,?,?,?,?)", parts)
    db.commit()
    db.execute("VACUUM")
    db.close()

    provinces = build_provinces(region_codes)
    if errors:
        print("\n".join(errors), file=sys.stderr)
        return 1
    (ASSETS / "provinces.json").write_text(json.dumps(provinces, separators=(",", ":")), encoding="utf-8")
    (ASSETS / "t2s.txt").write_text("".join(t + s for t, s in sorted(t2s.items())), encoding="utf-8")

    print(f"dishes: {len(dishes)} ({len(curated)} curated, {linked} sheet names linked to curated dishes)")
    print(f"aliases: {len(aliases)}, variations: {len(variations)}, name parts: {len(parts)}, regions: {len(regions)}")
    print(f"provinces: {len(provinces['provinces'])}, t2s pairs: {len(t2s)}")
    for name in ("dishes.db", "provinces.json", "t2s.txt"):
        print(f"  {name}: {(ASSETS / name).stat().st_size / 1024:.0f} KB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
