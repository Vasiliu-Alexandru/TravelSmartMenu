"""Reads the compact dish files in tools/data/dishes/*.txt (English and Romanian side by side).

Format, one block per dish (blank lines and lines starting with '#' are ignored):

    ## 辣子鸡 | Chongqing Chilli Chicken | Pui cu ardei iuți din Chongqing | POULTRY | CQ
    alias: 歌乐山辣子鸡, 辣子鸡丁
    f: SPICY=4 NUMBING=3 SALTY=3 RICH=3
    a: SOY GLUTEN                      (allergens it usually contains, or "-")
    d: POULTRY                         (diet tags, or "-")
    en: One or two sentences: what it is and how it tastes.
    ro: Aceleași propoziții în română.
    i: chicken, dried chilies | pui, ardei iuți uscați
    h: History in English | Istoria în română          (optional)
    v: SC | 本地名 or - | Title | Titlu | What is different | Ce e diferit | SPICY=3 NUMBING=3 [| ALLERGENS | DIET]

The origin (last field of the ## line) is a region code or "-".
A block whose name starts with "+" (## +麻婆豆腐) only adds "v:" lines to a dish defined elsewhere.

Every dish must also pass check_allergens(): an ingredient that obviously carries an allergen
(peanuts, shrimp, soy sauce, wheat noodles, egg, sesame...) must be listed under "a:".
"""
from __future__ import annotations

import re
from pathlib import Path

# Ingredient words (English) -> allergen they imply. Checked on every dish; a miss is an error.
ALLERGEN_HINTS = [
    (r"\bpeanut", "PEANUTS"),
    (r"\b(shrimp|prawn|crab|lobster|crayfish)", "CRUSTACEANS"),
    (r"\b(squid|cuttlefish|octopus|clam|oyster|scallop|abalone|snail|mussel|sea cucumber|whelk|conch)", "MOLLUSCS"),
    (r"\b(fish(?!-fragrant)|carp|cod|eel|mackerel|anchov|bass|croaker|tilapia|catfish|salmon)", "FISH"),
    (r"\b(soy sauce|soybean|soy milk|tofu|bean curd|doubanjiang|chili bean paste|sweet bean sauce|"
     r"fermented black bean|hoisin|edamame|yuba|douchi|miso)", "SOY"),
    (r"\b(wheat|flour|noodle|dumpling wrapper|wonton wrapper|bun|bread|pancake|flatbread|gluten|"
     r"batter|youtiao|fried dough|pastry|wrapper|soy sauce|beer)", "GLUTEN"),
    (r"\begg", "EGGS"),
    (r"\b(milk|cream|cheese|butter|condensed|yogurt|yoghurt)", "MILK"),
    (r"\bsesame", "SESAME"),
    (r"\b(walnut|cashew|almond|pine nut|pistachio|hazelnut|chestnut flour|pecan)", "TREE_NUTS"),
    (r"\bcelery", "CELERY"),
]
# Words that look like a hint but are not (rice noodles have no wheat, "egg noodles" do...).
NOT_GLUTEN = re.compile(r"\b(rice-flour wrapper|rice noodle|rice vermicelli|glass noodle|sweet-potato starch noodle|mung-bean|"
                        r"rice flour|glutinous rice flour|rice batter|rice sheet|rice-flour|rice cake|potato starch|"
                        r"tapioca|corn flour|buckwheat|starch noodle|konjac|mung bean|rice-flour wrapper|rice paper|soybean flour|bean flour|sweet potato flour)", re.I)
NOT_MILK = re.compile(r"\b(coconut milk|soy milk|coconut cream|peanut butter|sesame butter)", re.I)
NOT_EGG = re.compile(r"\b(eggplant)", re.I)

DIET_HINTS = [
    (r"\b(pork|bacon|ham|lard|char siu|chinese sausage|luncheon meat)", "PORK"),
    (r"\b(beef|brisket|oxtail|ox tongue|veal)", "BEEF"),
    (r"\b(lamb|mutton|goat)", "LAMB"),
    (r"\b(chicken|duck|goose|pigeon|squab|quail)(?! egg)", "POULTRY"),
    (r"\b(tripe|intestine|kidney(?! bean)|liver|blood|gizzard|offal|tongue|brain|aorta)", "OFFAL"),
    (r"\b(rice wine|shaoxing|baijiu|beer|liquor|huadiao)", "ALCOHOL"),
]


class DishFileError(Exception):
    pass


def _split(line: str, n: int | None, where: str) -> list[str]:
    parts = [p.strip() for p in line.split("|")]
    if n is not None and len(parts) != n:
        raise DishFileError(f"{where}: expected {n} fields separated by '|', got {len(parts)}: {line}")
    return parts


def _codes(text: str) -> list[str]:
    text = text.strip()
    return [] if text in ("", "-") else text.replace(",", " ").split()


def _flavours(text: str, where: str) -> dict[str, int]:
    out: dict[str, int] = {}
    for item in text.replace(",", " ").split():
        if "=" not in item:
            raise DishFileError(f"{where}: bad flavour '{item}'")
        k, v = item.split("=", 1)
        out[k] = int(v)
    return out


def parse_file(path: Path) -> list[dict]:
    dishes: list[dict] = []
    cur: dict | None = None
    for no, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        line = raw.strip()
        where = f"{path.name}:{no}"
        if not line or line.startswith("#") and not line.startswith("##"):
            continue
        if line.startswith("##"):
            head = line[2:].strip()
            if head.startswith("+"):
                cur = {"extend": head[1:].strip(), "variations": [], "where": where}
            else:
                zh, en, ro, cat, origin = _split(head, 5, where)
                cur = {"zh": zh, "en": en, "category": cat, "origin": None if origin == "-" else origin,
                       "aliases": [], "variations": [], "ro": {"name": ro, "v": []}, "where": where}
            dishes.append(cur)
            continue
        if cur is None or ":" not in line:
            raise DishFileError(f"{where}: line outside a dish block: {line}")
        key, value = line.split(":", 1)
        key, value = key.strip(), value.strip()
        if key == "v":
            p = _split(value, None, where)
            if len(p) not in (7, 9):
                raise DishFileError(f"{where}: a 'v:' line needs 7 or 9 fields")
            v = {"region": p[0], "local": None if p[1] == "-" else p[1], "title": p[2], "description": p[4],
                 "flavours": _flavours(p[6], where), "title_ro": p[3], "description_ro": p[5]}
            if len(p) == 9:
                v["allergens"] = _codes(p[7])
                v["diet"] = _codes(p[8])
            cur["variations"].append(v)
            continue
        if "extend" in cur:
            raise DishFileError(f"{where}: a '+' block can only have 'v:' lines")
        if key == "alias":
            cur["aliases"] = [a.strip() for a in re.split(r"[,，、]", value) if a.strip()]
        elif key == "f":
            cur["flavours"] = _flavours(value, where)
        elif key == "a":
            cur["allergens"] = _codes(value)
        elif key == "d":
            cur["diet"] = _codes(value)
        elif key == "en":
            cur["overview"] = value
        elif key == "ro":
            cur["ro"]["o"] = value
        elif key == "i":
            en, ro = _split(value, 2, where)
            cur["ingredients"] = [x.strip() for x in en.split(",") if x.strip()]
            cur["ro"]["i"] = ro
        elif key == "h":
            en, ro = _split(value, 2, where)
            cur["history"] = en
            cur["ro"]["h"] = ro
        else:
            raise DishFileError(f"{where}: unknown key '{key}'")
    for d in dishes:
        if "extend" in d:
            continue
        for field in ("flavours", "allergens", "diet", "overview", "ingredients"):
            if field not in d:
                raise DishFileError(f"{d['where']}: {d['zh']} has no '{field}'")
        if "o" not in d["ro"]:
            raise DishFileError(f"{d['where']}: {d['zh']} has no 'ro:' line")
    return dishes


def check_allergens(dish: dict) -> list[str]:
    """Problems where the ingredients clearly imply an allergen or diet tag that is not listed."""
    text = " ".join(dish.get("ingredients", []))
    text_l = text.lower()
    problems = []
    for pattern, code in ALLERGEN_HINTS:
        cleaned = {"GLUTEN": NOT_GLUTEN, "MILK": NOT_MILK, "EGGS": NOT_EGG}.get(code)
        hits = re.findall(pattern, cleaned.sub("", text_l) if cleaned else text_l)
        if not hits:
            continue
        if code not in dish.get("allergens", []):
            problems.append(f"{dish['zh']}: ingredients mention '{hits[0]}' but allergens lack {code}")
    ing = " ".join(dish.get("ingredients", [])).lower()
    for pattern, code in DIET_HINTS:
        m = re.search(pattern, ing)
        if m and code not in dish.get("diet", []):
            # "(often)", "or" alternatives still count: better to warn a vegetarian.
            problems.append(f"{dish['zh']}: ingredients mention '{m.group(0)}' but diet lacks {code}")
    return problems


def load_all(folder: Path) -> tuple[list[dict], list[dict]]:
    """(new dishes, extension blocks) from every .txt file in the folder, in file-name order."""
    dishes, extensions = [], []
    for path in sorted(folder.glob("*.txt")):
        for d in parse_file(path):
            (extensions if "extend" in d else dishes).append(d)
    return dishes, extensions
