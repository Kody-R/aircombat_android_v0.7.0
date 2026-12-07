# AirCombat: Tactical Command — Native Android Transfer Kit

**Source:** Android v0.7.0 Card Command (recovered original ZIP). This is a redevelopment package, not an APK, Godot project or newly implemented Android application. The new app should be built from scratch in native Android, with no Godot dependency.

## Start here

1. Upload the ZIP to a new ChatGPT development conversation. Ask it to read `START_NEW_CHAT.md`, `docs/GAMEPLAY_SPEC.md`, `docs/DATA_DICTIONARY.md` and the data before writing code.
2. Use `data/portable/cards.json` (400 named records), `missions.json` (50 records) and `simulation_rules.json` for a convenient import. All six source JSONs remain byte-for-byte in `data/original/` and are authoritative for fidelity.
3. Port `reference/portable/engine.py` to a pure Kotlin domain module. Use `tests/simulation_vectors.json` as cross-language test fixtures and run the Python reference tests first if desired. It requires only Python 3, not Godot.
4. Treat `reference/legacy_godot/` as archival source evidence, not a dependency or UI to port. The optional legacy Python v0.9.0 excerpts document earlier endgame ideas, not current simulation rules.

## Preserved content

| Definition | Count |
|---|---:|
| Standard aircraft | 110 |
| Classified aircraft | 110 |
| Weapons | 75 |
| Equipment | 40 |
| Pilots | 30 |
| Support | 15 |
| Maneuvers | 20 |
| Total collectible cards | 400 |
| Aircraft stat values | 2,640 (220 × 12) |
| Campaign missions | 50 |
| Mission weighting profiles | 13 |
| Dynamic operation types | 11 |
| Regions / factions | 6 / 2 |
| Reusable role silhouettes | 6 |

The design retains card collection, loadout preparation, probability previews and automated mission outcomes. No action points, manual combat, manual missile selection or Godot runtime. No personal save file was supplied; `starter_career.json` is a reconstructed fresh-career template, not a player's saved progress.

## Validation and boundaries

Run `python -m unittest discover -s tests -v` from this folder. `MANIFEST.json` lists SHA-256 hashes of the preserved source data and other files. `VALIDATION.txt` records the actual checks. The Python engine is a new reference transcription; it uses Python's RNG, not Godot's, so the same seed does not guarantee cross-engine random rolls. Deterministic scores and exact probabilities are the intended compatibility baseline. Original GDScript was not executed during export. The native Android app and APK are intentionally not included. Aircraft statistics are fictional game ratings, not real-world performance data. Third-party fictional names/content and artwork require rights review before public distribution.
