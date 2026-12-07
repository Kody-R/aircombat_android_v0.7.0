# Data dictionary and ID contract

The files in `data/original` are exact copies of the Android v0.7.0 archive. `data/portable` is a derived convenience projection; it does not replace or rebalance original values. All ratings, weight, hull, ammo, range and weapon attributes are abstract fictional gameplay units.

| Source file | Structure |
|---|---|
| catalog.json | Object with planes, weapons, equipment, missions and parallel metadata arrays |
| secret_variants.json | 110 full classified project records |
| card_stats.json | 220 ordered aircraft stat records `{id,name,role,stats}` |
| pilots.json | 30 records `{name,effect}` |
| support.json | 15 records `{name,effect}` |
| maneuvers.json | 20 records `{id,name,effect,power,price}` |

## Stable identity

- Standard aircraft runtime IDs 0–109 are the original `catalog.planes` indices. Classified runtime IDs 110–219 are `110 + variant array index`. The classified record's own `id` is 10000–10109 and is **not** its runtime aircraft index. Keep both. `parent_id` points to the original standard aircraft index. Never reorder arrays or renumber IDs in a save-compatible release.
- Card keys are `planes:<index>`, `weapons:<index>`, `equipment:<index>`, `pilots:<index>`, `support:<index>`, `maneuvers:<index>`. Campaign IDs are `mission:<index>` (0–49). `owned` in the original save stores numerical aircraft indices; non-aircraft inventory uses card keys and integer counts. Classified aircraft inherit parent's compatible weapon index list and use rarity 5.
- Plane row `[name,hull,payload_capacity,slot_capacity,legacy_evasion]`; weapon row `[name,legacy_damage,legacy_range_band,weight,legacy_ammo,domain]`; equipment row `[name,weight]`; mission row `[name,domain,contacts]`. Domain air/ground/both for weapons; air/ground for missions. The old range band is archival, not a player control in Card Command.
- `roles`, `rarity`, `collections`, `compatibility` parallel the 110 standard planes. `weapon_rarity`, `equipment_rarity` parallel corresponding rows. `mission_meta` parallels missions with chapter, optional ace, optional standard aircraft reward ID, environment and reinforcement flag. Rarity 0–5 = Common, Uncommon, Rare, Epic, Legendary, Prototype. Pilots/support/maneuvers are rarity 0 under the original Android economy.
- Classified fields retain designation, nickname, role, hull/payload/slots/evasion, research thresholds (sorties/wins/ranked_wins/credits/scrap), focus, project_id, ability (name/effect/power/ap), lore and parent metadata. Ability AP is legacy metadata only; v0.7.0 treats the effect as a passive modifier.
- `stats`: air_combat, strike, agility, survivability, speed, payload, avionics, stealth, endurance, reliability, support, versatility. Base ratings are stored rather than recalculated. `payload` rating is not loadout capacity; `survivability` rating is not maximum hull.

## Portable files

`cards.json` is an array with globally unique string `id`, category, index, name, rarity, and category-specific named attributes. Aircraft include stats and compatibility; classified aircraft include full original variant_definition. For classified aircraft the convenience collection label is inherited from the parent (not a separate source category). Crew/maneuvers retain full `definition`. `missions.json` gives named rows and untouched metadata. `simulation_rules.json` contains extracted phase names, 13 weight tables, auxiliary weights, and constants. `starter_career.json` reconstructs fresh save state; it is not a recovered player save. `tests/simulation_vectors.json` contains deterministic numeric inputs/outputs produced by the new Python reference, not by Godot runtime.

## Artwork

Six SVG files correspond to Agile, Armored, Heavy, Interceptor, Multirole, Stealth roles, not individual aircraft. Android Compose can use converted VectorDrawable assets or a suitable SVG renderer. Preserve the originals in source. Third-party fictional content is present; review names and licensing before public distribution.
