#!/usr/bin/env python3
"""Generate src/main/resources/data/challenges/mob_drops.json from Minecraft's vanilla loot tables.

For every entity loot table (data/minecraft/loot_table/entities/<mob>.json) the script
collects all item ids that can be produced by the table, including:

* nested loot tables (e.g. coloured sheep),
* expanded item tags (e.g. creeper music discs),
* furnace_smelt variants (e.g. cooked chicken, baked potato).

Conditions that only apply to special sub-variants (specific vehicles or baby mobs)
are ignored so the generated list contains drops an ordinary mob of that type canyield.
"""

import argparse
import json
import pathlib
import zipfile

PROJECT_ROOT = pathlib.Path(__file__).resolve().parent.parent
OUTPUT = PROJECT_ROOT / "src/main/resources/data/challenges/mob_drops.json"
ENTITIES_PREFIX = "data/minecraft/loot_table/entities/"
RECIPES_PREFIX = "data/minecraft/recipe/"
TAGS_PREFIX = "data/minecraft/tags/item/"

# Entities that are not hunted in the challenge (players drop their own inventory).
EXCLUDED_MOBS = {"minecraft:player"}


def find_minecraft_jar(explicit: str | None) -> pathlib.Path:
    if explicit:
        path = pathlib.Path(explicit)
        if not path.is_file():
            raise SystemExit(f"Minecraft jar not found: {path}")
        return path

    home = pathlib.Path.home()
    candidates = sorted(
        (home / ".gradle/caches/fabric-loom/minecraftMaven/net/minecraft").glob(
            "minecraft-common-deobf/*/minecraft-common-deobf-*.jar"
        ),
        reverse=True,
    )
    candidates += sorted(
        (PROJECT_ROOT / ".gradle/loom-cache/minecraftMaven/net/minecraft").glob(
            "minecraft-common-*/26.3/*.jar"
        ),
        reverse=True,
    )
    candidates.append(home / ".gradle/caches/fabric-loom/26.3/minecraft-common.jar")
    for candidate in candidates:
        if candidate.is_file():
            return candidate
    raise SystemExit("Could not find a Minecraft jar; pass --jar <path>")


def read_json(zf: zipfile.ZipFile, name: str):
    try:
        return json.loads(zf.read(name))
    except KeyError:
        return None


def is_variant_only_condition(condition) -> bool:
    """True for conditions that restrict a drop to a vehicle or baby variant."""
    if not isinstance(condition, dict):
        return False
    ctype = condition.get("type", "")
    if ctype == "minecraft:entity_properties":
        entity = condition.get("entity")
        predicate = condition.get("predicate", {})
        if entity == "this":
            if "minecraft:vehicle" in predicate:
                return True
            flags = predicate.get("minecraft:flags", {})
            if flags.get("is_baby") is True:
                return True
    if ctype == "minecraft:all_of":
        return any(is_variant_only_condition(t) for t in condition.get("terms", []))
    if ctype == "minecraft:any_of":
        return all(is_variant_only_condition(t) for t in condition.get("terms", []))
    return False


def load_smelt_map(zf: zipfile.ZipFile) -> dict[str, str]:
    smelt = {}
    for name in zf.namelist():
        if not name.startswith(RECIPES_PREFIX) or not name.endswith(".json"):
            continue
        recipe = read_json(zf, name)
        if not isinstance(recipe, dict) or recipe.get("type") != "minecraft:smelting":
            continue
        ingredient = recipe.get("ingredient")
        result = recipe.get("result")
        if isinstance(ingredient, str) and isinstance(result, dict) and isinstance(result.get("id"), str):
            smelt[ingredient] = result["id"]
    return smelt


def load_tags(zf: zipfile.ZipFile) -> dict[str, list[str]]:
    tags = {}
    for name in zf.namelist():
        if not name.startswith(TAGS_PREFIX) or not name.endswith(".json"):
            continue
        tag_id = "minecraft:" + name[len(TAGS_PREFIX):-len(".json")]
        data = read_json(zf, name)
        if isinstance(data, dict):
            tags[tag_id] = [v for v in data.get("values", []) if isinstance(v, str) and not v.startswith("#")]
    return tags


def collect_from_table(
    zf: zipfile.ZipFile,
    table_path: str,
    smelt: dict[str, str],
    tags: dict[str, list[str]],
    items: set[str],
    visited: set[str],
):
    if table_path in visited:
        return
    visited.add(table_path)
    table = read_json(zf, table_path)
    if not isinstance(table, dict):
        return
    def handle_entry(entry):
        if not isinstance(entry, dict) or is_variant_only_condition(entry.get("condition")):
            return
        etype = entry.get("type")
        if etype == "minecraft:item":
            item = entry.get("name")
            if isinstance(item, str):
                items.add(item)
                modifiers = entry.get("modifier", [])
                if isinstance(modifiers, dict):
                    modifiers = [modifiers]
                for modifier in modifiers:
                    if isinstance(modifier, dict) and modifier.get("type") == "minecraft:furnace_smelt":
                        cooked = smelt.get(item)
                        if cooked:
                            items.add(cooked)
        elif etype == "minecraft:tag":
            tag = entry.get("items")
            if isinstance(tag, str) and tag.startswith("#"):
                items.update(tags.get(tag[1:], []))
        elif etype == "minecraft:loot_table":
            ref = entry.get("value") or entry.get("name")
            if isinstance(ref, str):
                if not ref.endswith(".json"):
                    ref += ".json"
                if ref.startswith("minecraft:"):
                    ref = "data/minecraft/loot_table/" + ref[len("minecraft:"):]
                elif not ref.startswith("data/"):
                    ref = "data/minecraft/loot_table/" + ref
                collect_from_table(zf, ref, smelt, tags, items, visited)
        elif etype == "minecraft:alternatives":
            for child in entry.get("children", []):
                handle_entry(child)

    for pool in table.get("pools", []):
        if is_variant_only_condition(pool.get("condition")):
            continue
        for entry in pool.get("entries", []):
            handle_entry(entry)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", help="Path to a Minecraft client/common jar")
    args = parser.parse_args()

    jar_path = find_minecraft_jar(args.jar)
    with zipfile.ZipFile(jar_path) as zf:
        smelt = load_smelt_map(zf)
        tags = load_tags(zf)
        result = {}
        for name in sorted(zf.namelist()):
            if not name.startswith(ENTITIES_PREFIX) or not name.endswith(".json"):
                continue
            relative = name[len(ENTITIES_PREFIX):-len(".json")]
            if "/" in relative:  # colour variants, referenced by sheep.json
                continue
            mob_id = "minecraft:" + relative
            if mob_id in EXCLUDED_MOBS:
                continue
            items: set[str] = set()
            collect_from_table(zf, name, smelt, tags, items, set())
            if items:
                result[mob_id] = sorted(items)

    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Wrote {len(result)} mobs to {OUTPUT}")


if __name__ == "__main__":
    main()
