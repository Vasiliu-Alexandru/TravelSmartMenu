"""Builds app/src/main/assets/ro.json (Romanian dish text) from tools/data/ro_dishes.json and ro_parts.tsv.

Variations are keyed "REGION#n" (n = how many earlier variations of the same dish share that region),
which the app recomputes from the database rows in id order. Run after editing the Romanian files.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(Path(__file__).resolve().parent))
import dish_text  # noqa: E402
DATA = ROOT / "tools" / "data"


def main() -> None:
    curated = json.loads((DATA / "curated_dishes.json").read_text(encoding="utf-8"))["dishes"]
    ro = json.loads((DATA / "ro_dishes.json").read_text(encoding="utf-8"))
    extra, extensions = dish_text.load_all(DATA / "dishes")
    curated += extra
    by_zh = {d["zh"]: d for d in curated}
    for ext in extensions:
        by_zh[ext["extend"]]["variations"] = by_zh[ext["extend"]].get("variations", []) + ext["variations"]
    # Dishes from the compact files carry their Romanian text inline.
    for d in curated:
        if "ro" in d:
            ro[d["zh"]] = {"name": d["ro"]["name"], "o": d["ro"].get("o"), "h": d["ro"].get("h"), "i": d["ro"].get("i"), "v": []}
    # Variations from the compact files (also those added to older dishes) carry their Romanian text too.
    for d in curated:
        t = ro.get(d["zh"])
        if t is None:
            continue
        old = t.get("v", [])
        t["v"] = [old[k] if k < len(old) else [v["title_ro"], v["description_ro"]]
                  for k, v in enumerate(d.get("variations", []))]
    dishes = {}
    for d in curated:
        t = ro.get(d["zh"])
        if t is None:
            print("missing Romanian text:", d["zh"])
            continue
        variations, seen = {}, {}
        for v, (title, desc) in zip(d.get("variations", []), t.get("v", [])):
            n = seen.get(v["region"], 0)
            seen[v["region"]] = n + 1
            variations[f"{v['region']}#{n}"] = [title, desc]
        if len(t.get("v", [])) != len(d.get("variations", [])):
            print("variation count differs:", d["zh"])
        dishes[d["zh"]] = {"name": t["name"], "o": t.get("o"), "h": t.get("h"), "i": t.get("i"), "v": variations}

    parts = {}
    for line in (DATA / "ro_parts.tsv").read_text(encoding="utf-8").splitlines():
        if line.startswith("#") or "\t" not in line:
            continue
        term, meaning = line.split("\t", 1)
        parts[term.strip()] = meaning.strip()
    terms = [l.split("|")[0].strip() for l in (DATA / "name_parts.txt").read_text(encoding="utf-8").splitlines()
             if l.strip() and not l.startswith("#")]
    missing = [t for t in terms if t not in parts]
    if missing:
        print("parts without Romanian meaning:", " ".join(missing))

    out = ROOT / "app" / "src" / "main" / "assets" / "ro.json"
    out.write_text(json.dumps({"dishes": dishes, "parts": parts}, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"wrote {out.name}: {len(dishes)} dishes, {len(parts)} parts")


if __name__ == "__main__":
    main()
