# Native Android release notes

## v0.4.0 — Campaign Command
- All 50 playable original missions, ten chapter pages, sequential unlocks, mission details and replays.
- Persist Normal/Hard/Elite; original contacts, mission index scaling, weather, ace, reinforcement and domain/profile rules.
- Eight original first-clear aircraft reward milestones, duplicate grant conversion, and ranked victories for surviving aircraft.
- Persistent mission records and reward details in debrief; atomic career changes and replay protection.
- Native schema and package ID retained; versionCode 4. GitHub Actions artifact name updated.

## v0.3.0 — Squadron Command
- Up to four distinct owned aircraft, leader promotion, reserve roster, individual equipment and repair screens.
- All four original formation bonuses; exact squad aggregation; leader-only passive crew, per-aircraft classified ability.
- Shared inventory counters and launch blocking; draft shortages may be corrected incrementally; recycling protects current deployment.
- Three persistent A/B/C presets (wingmen, formation, crew only); overwrite confirmation, load and clear.
- Full-squadron patrol previews, damage, individual service records/mastery, once-per-mission rewards and multi-aircraft saved reports.
- Single-aircraft practice duels require removing wingmen, preserve career exactly.
- Original data and runtime assets unchanged. Existing v0.1/0.2 save imports supported; versionCode 3; same application ID and CI signing option.
- GitHub Actions artifact version updated; added regression tests for roster, inventory, leader-only crew, all formations, presets, repairs, legacy saves and multi-aircraft career transactions.

## v0.2.0
- Acquisition economy: supply packs, rotating dealership, direct non-aircraft purchases, recycling, persistent last pack and rarity reveal.
- Protect inventory reserved by any owned aircraft's saved or implicit default loadout.
- Aircraft selection and deployment now meaningful in fresh careers; acquired cards available in Hangar.
- Emergency recovery at one hull if every owned aircraft is grounded and no full repair is affordable (new native rule).
- Version code 2; application ID and native schema unchanged; v0.1.0 backups supported.
- GitHub Actions updated for push/PR/manual builds, Node 24-compatible upload-artifact v6, SHA256 and APK signature verification, optional persistent private debug key via repository secret. No remote repository modifications made.
- Full original catalog and rules remain preserved, with 39 manifest hash checks and expanded Kotlin economy tests.

## v0.1.0
- Native offline foundation: cards, comparison, solo loadouts, patrol/duel simulation, repair, saves and reference fixtures.
