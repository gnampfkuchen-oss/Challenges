#!/usr/bin/env python3
"""Generate src/main/resources/data/challenges/chest_loot.json from Minecraft's chest loot tables.

Every vanilla loot table under data/minecraft/loot_table/chests/ that is actually assigned to a
chest container becomes its own challenge target with all item ids it can produce (including
nested loot tables, item tags and smelt variants), mirroring tools/generate_mob_drops.py.
Nested-only tables (e.g. trial_chambers/reward_common) are excluded as targets but their items
are included in the parent table that references them.
"""

import json
import zipfile

import generate_mob_drops as mob_drops

OUTPUT = mob_drops.PROJECT_ROOT / "src/main/resources/data/challenges/chest_loot.json"
CHESTS_PREFIX = "data/minecraft/loot_table/chests/"
# The spawn bonus chest is not part of a generated structure and therefore not a valid target.
NON_STRUCTURE_TABLES = {"minecraft:chests/spawn_bonus_chest"}


def collect_nested_refs(value, refs):
    if isinstance(value, dict):
        if value.get("type") == "minecraft:loot_table":
            ref = value.get("value") or value.get("name")
            if isinstance(ref, str):
                refs.add(ref)
        for child in value.values():
            collect_nested_refs(child, refs)
    elif isinstance(value, list):
        for child in value:
            collect_nested_refs(child, refs)


def main():
    jar_path = mob_drops.find_minecraft_jar(None)
    with zipfile.ZipFile(jar_path) as zf:
        smelt = mob_drops.load_smelt_map(zf)
        tags = mob_drops.load_tags(zf)
        chest_tables = {}
        nested_refs = set()
        for name in sorted(zf.namelist()):
            if not name.startswith(CHESTS_PREFIX) or not name.endswith(".json"):
                continue
            table_id = "minecraft:chests/" + name[len(CHESTS_PREFIX):-len(".json")]
            data = json.loads(zf.read(name))
            chest_tables[table_id] = name
            collect_nested_refs(data, nested_refs)

        result = {}
        for table_id, path in chest_tables.items():
            if table_id in nested_refs or table_id in NON_STRUCTURE_TABLES:
                continue
            items = set()
            mob_drops.collect_from_table(zf, path, smelt, tags, items, set())
            if items:
                result[table_id] = sorted(items)

    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Wrote {len(result)} chest loot tables to {OUTPUT}")


if __name__ == "__main__":
    main()
