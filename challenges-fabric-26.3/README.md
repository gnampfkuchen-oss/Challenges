# Challenges (Fabric, Minecraft 26.3)

Eine Mod mit mehreren einzeln zuschaltbaren Challenges. Alle Challenges sind standardmäßig **aus** und werden in `config/challenges.json` gespeichert.

## Enthaltene Challenges

### `all_and_only_mob_drops` — All & Only Mob Drops (inspiriert von BastiGHG)

* Natürlich generierte Blöcke droppen **nichts**; vom Spieler platzierte Blöcke droppen **genau einmal** (Positionen werden pro Dimension im Welt-Save gespeichert).
* Items kommen ausschließlich von Mobs (＋ selbst platzierte Blöcke); Kisten, Angeln, Handel usw. liefern keine Items.
* Es gibt immer **genau ein Ziel-Mob**. Alle möglichen Drops dieses Mobs — inklusive seltener Drops und gekochter/geschmolzener Varianten aus den Vanilla-Loot-Tabellen — müssen gesammelt werden, bevor automatisch das nächste Mob ausgewählt wird.
* Eine Boss-Bar zeigt Ziel-Mob und Fortschritt (`x/y`).
* Oben rechts zeigt ein Overlay die gesammelten Drops farbig und fehlende Drops grau.

### Softlock-Schutz

* **Fortschritt ist dauerhaft**: Einmal gesammelte Drops bleiben für das aktuelle Ziel-Mob gezählt — Verzehren, Craften, Platzieren oder Ablegen eines Items nimmt den Fortschritt nicht zurück.
* **Erreichbare Auto-Ziele**: Automatisch ausgewählte Ziele stammen nur aus der Overworld und sind ohne Nether/End-Portal oder gecraftete Beschwörungen erreichbar. Der erste Ziel-Mob ist immer der `iron_golem` (Eisen für einen Lava-Bucket, bevor feuerbasierte `cooked_*`/`baked_potato`-Drops freigeschaltet werden).
* **Alle Mobs manuell spielbar**: Nether-, End- und Struktur-Mobs bleiben über `/challenges mob select <mob>` auswählbar; `/challenges mob skip` bietet jederzeit einen Ausweg.
* **Verschachtelte Loot-Tabellen** (z. B. `gameplay/fishing/fish` in `guardian`) erben die Freigabe der übergeordneten Mob-Loot-Rolle, sodass keine erforderlichen Drops durch das Gating verloren gehen.
* **Sicherer Server-Start**: Die Challenge kann aktiviert in `config/challenges.json` gespeichert sein, ohne dass der Server beim Start abstürzt (`playerList` ist zu `SERVER_STARTING` noch nicht vorhanden).

Die Drop-Liste wird aus den Vanilla-Loot-Tabellen erzeugt (`tools/generate_mob_drops.py` → `src/main/resources/data/challenges/mob_drops.json`).

## Befehle

Alle Befehle benötigen **Operator-Level 2**.

| Befehl | Beschreibung |
| --- | --- |
| `/challenges` | Öffnet das Menü mit Kategorie-Tabs, Suche und Ein-/Ausschaltern |
| `/challenges list` | Listet alle Challenges mit Klick-UMschaltern |
| `/challenges toggle <id> [on\|off]` | Schaltet eine Challenge ein/aus |
| `/challenges status` | Zeigt Ziel-Mob, Fortschritt und fehlende Drops |
| `/challenges mob select <mob>` | Wählt ein bestimmtes Ziel-Mob (setzt den Drop-Fortschritt zurück) |
| `/challenges mob skip` | Überspringt das aktuelle Ziel-Mob |
| `/challenges mob reset` | Setzt den gesamten Fortschritt zurück |
| `/challenges reload` | Lädt `config/challenges.json` neu |

## Neue Challenges hinzufügen

`Challenge` implementieren, in `Challenges.onInitialize()` über `ChallengeRegistry.register(...)` registrieren und ggf. eigene Hooks nur bei `isEnabled()` ausführen. Menü, Config und Befehle übernehmen die Challenge automatisch.
