# Challenges (Fabric, Minecraft 26.3)

Eine Mod mit mehreren einzeln zuschaltbaren Challenges. `all_and_only_mob_drops` ist standardmäßig **aus** und wird in `config/challenges.json` gespeichert. `all_and_only_chests` wird **pro Welt** im Welt-Save gespeichert (`data/challenges/chest_challenge.dat`, `enabled`, Ziel-Tabelle, gesammelte Items und abgeschlossene Tabellen) — jede Welt hat ihren eigenen, unabhängigen Spiellauf.

## Enthaltene Challenges

### `all_and_only_mob_drops` — All & Only Mob Drops (inspiriert von BastiGHG)

* Natürlich generierte Blöcke droppen **nichts**; vom Spieler platzierte Blöcke droppen **genau einmal** (Positionen werden pro Dimension im Welt-Save gespeichert).
* Items kommen ausschließlich von Mobs (＋ selbst platzierte Blöcke); Kisten, Angeln, Handel usw. liefern keine Items.
* Es gibt immer **genau ein Ziel-Mob**. Alle möglichen Drops dieses Mobs — inklusive seltener Drops und gekochter/geschmolzener Varianten aus den Vanilla-Loot-Tabellen — müssen gesammelt werden, bevor automatisch das nächste Mob ausgewählt wird.
* Eine Boss-Bar zeigt Ziel-Mob und Fortschritt (`x/y`).
* Oben rechts zeigt ein Overlay die gesammelten Drops farbig und fehlende Drops grau.

### `all_and_only_chests` — All & Only Chests (inspiriert von BastiGHG)

* Items kommen **ausschließlich** aus Vanilla-**Chest-Loot-Tabellen** (`minecraft:chests/...`), die in generierten Struktur-Kisten/Containern geöffnet werden. Block-Drops, Mob-Drops, Angeln, Bartering, Archäologie, `/loot` und alle Nicht-Chest-Loot-Tabellen liefern nichts.
* Jede generierte Struktur-Kiste kann **nur einmal** geöffnet werden (Positionen werden pro Dimension im Welt-Save gespeichert), sodass Kisten nicht durch Zerbrechen und Wiederplatzieren gefarmt werden können.
* **Jede Chest-Loot-Tabelle ist ein eigenes Ziel** (z. B. `minecraft:chests/desert_pyramid`, `minecraft:chests/village/village_plains_house`). Es gibt immer genau eine aktive Ziel-Tabelle: Nur Kisten mit dieser Tabelle — oder mit bereits abgeschlossenen Tabellen — liefern Loot. Alle Items einer Tabelle (inklusive verschachtelter Loot-Tabellen) müssen gesammelt werden, bevor automatisch die nächste Tabelle gewählt wird.
* Boss-Bar und Overlay zeigen den **Gesamtfortschritt über alle Kisten-Loot-Tabellen** (`x/y` einzigartige Items, `abgeschlossene Tabellen/gesamte Tabellen`) sowie die aktuelle Ziel-Tabelle. Die fehlenden Items der Ziel-Tabelle werden im Overlay farbig/grau aufgelistet (bei aktiver Mob-Challenge stapelt sich das Panel darunter).
* Die beiden Challenges sind als alternative Spielmodi gedacht und sollten **nicht gleichzeitig** aktiviert werden (bei gleichzeitiger Aktivierung gelten die strengeren Kisten-Regeln).

### Softlock-Schutz

* **Fortschritt ist dauerhaft**: Einmal gesammelte Items/Drops bleiben für den gesamten Run gezählt — Verzehren, Craften, Platzieren oder Ablegen eines Items nimmt den Fortschritt nicht zurück (auch nicht beim Wechsel der Ziel-Tabelle/des Ziel-Mobs).
* **Erreichbare Auto-Ziele**: Automatisch ausgewählte Ziele stammen nur aus der Overworld und sind ohne Nether/End-Portal oder gecraftete Beschwörungen/Karten erreichbar. Der erste Ziel-Mob ist immer der `iron_golem` (Eisen für einen Lava-Bucket, bevor feuerbasierte `cooked_*`/`baked_potato`-Drops freigeschaltet werden); die erste Ziel-Loot-Tabelle ist immer `minecraft:chests/village/village_plains_house`.
* **Alle Ziele manuell spielbar**: Nether-, End- und spezielle Loot-Tabellen bleiben über `/challenges mob select <mob>` bzw. `/challenges chest select <tabelle>` auswählbar; `/challenges mob skip` und `/challenges chest skip` bieten jederzeit einen Ausweg.
* **Verschachtelte Loot-Tabellen** (z. B. `gameplay/fishing/fish` in `guardian` oder `trial_chambers/reward_common` in `trial_chambers/reward`) erben die Freigabe der übergeordneten Loot-Rolle, sodass keine erforderlichen Drops durch das Gating verloren gehen.
* **Pro Welt getrennt**: Ein-/Ausschalter, Ziel-Tabelle, Item-Fortschritt und bereits geöffnete Kisten liegen im Welt-Save (`SavedData`), nicht in der globalen Config. Mehrere Welten beeinflussen sich nicht.
* **Sicherer Server-Start**: Die Challenges können aktiviert gespeichert sein, ohne dass der Server beim Start abstürzt (`playerList` ist zu `SERVER_STARTING` noch nicht vorhanden).

Die Drop-Listen werden aus den Vanilla-Loot-Tabellen erzeugt:
`tools/generate_mob_drops.py` → `src/main/resources/data/challenges/mob_drops.json` und
`tools/generate_chest_loot.py` → `src/main/resources/data/challenges/chest_loot.json`.

## Befehle

Alle Befehle benötigen **Operator-Level 2**.

| Befehl | Beschreibung |
| --- | --- |
| `/challenges` | Öffnet das Menü mit Kategorie-Tabs, Suche und Ein-/Ausschaltern |
| `/challenges list` | Listet alle Challenges mit Klick-UMschaltern |
| `/challenges toggle <id> [on\|off]` | Schaltet eine Challenge ein/aus |
| `/challenges status` | Zeigt Ziel-Mob/Ziel-Tabelle, Gesamtfortschritt und fehlende Items |
| `/challenges mob select <mob>` | Wählt ein bestimmtes Ziel-Mob (setzt den Drop-Fortschritt zurück) |
| `/challenges mob skip` | Überspringt das aktuelle Ziel-Mob |
| `/challenges mob reset` | Setzt den Mob-Challenge-Fortschritt zurück |
| `/challenges chest select <tabelle>` | Wählt eine bestimmte Kisten-Loot-Tabelle (vollständige ID oder eindeutiger Name; Gesamtfortschritt bleibt erhalten) |
| `/challenges chest skip` | Überspringt die aktuelle Ziel-Loot-Tabelle |
| `/challenges chest reset` | Setzt den Kisten-Challenge-Gesamtfortschritt zurück |
| `/challenges reload` | Lädt `config/challenges.json` neu |

## Neue Challenges hinzufügen

`Challenge` implementieren, in `Challenges.onInitialize()` über `ChallengeRegistry.register(...)` registrieren und ggf. eigene Hooks nur bei `isEnabled()` ausführen. Menü, Config und Befehle übernehmen die Challenge automatisch.
