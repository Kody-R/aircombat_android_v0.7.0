# Verification and limitations

## Executed in the artifact environment

- Transfer reference Python unittest suite: 11 tests passed.
- Pure Kotlin domain compiled with Kotlin/JVM 1.9.0 on JRE 21 using `kotlinc`. This does not certify Android compilation with the configured Kotlin 2.1.21 plugin.
- Four fixture cases passed with absolute error less than 1e-9 for all adjusted ratings, phase ratings/targets/probabilities, primary rating, challenge and total success probability:
  - starter_patrol: 0.8444120335265576
  - damaged_classified: 0.04104418237866446
  - two_aircraft: 0.4033529633013989
  - duel: 0.5036230708082273
- Catalog checks: all 400 unique stable keys; all 220 aircraft, 2,640 original rating values, 110 full original classified definitions, 50 mission definitions, 13 profiles; runtime assets byte-identical to portable files.
- Career checks: starter loadout, deterministic S-rank and loss, reward/damage transactions, JSON round trip, stale/duplicate result rejection, repairs, practice duel isolation, crew bonuses, invalid ownership/compatibility/slot/copy checks, invalid saves and mastery.
- Attempted wrapper launch; it failed because the container could not resolve raw.githubusercontent.com. No Gradle distribution or Android SDK installed. No successful Android compilation, APK signature verification, emulator/device run or UI instrumentation result is claimed.
- Android/Compose dependencies remain unavailable; the v0.4.0 UI has not been compiled or device-tested.

- v0.2.0 domain economy suite: 12,000 deterministic draws verify category distribution and exclusion of classified cards; forced 30-rejection fallback, duplicate aircraft conversion, pack persistence, 12 rotating unique offers, direct purchase, unaffordable purchase rejection, recycling protection, acquisition and deployment, emergency recovery and stale preview rejection all passed.
- v0.3.0 domain tests passed: four-aircraft roster, invalid roster/preset rejection, shared inventory shortage detection, launch and recycling restrictions, leader-only crew, classified wingman ability, exact aggregate and all formation bonuses, preset round trip and leader promotion, per-aircraft damage/records, one mission reward and pilot win, grounded wingman restriction and repair, defeat, stale/duplicate prevention, solo duel and old report compatibility.
- All 39 manifest-listed files and runtime projections verified with tools/verify-transfer.py. GitHub workflow YAML parsed, but no remote run performed.

- v0.4.0 campaign domain tests cover 150 mission/difficulty combinations, sequential unlocks for all 50 missions, eight first-clear aircraft grants, duplicate conversion, replay protection, rank records, ranked aircraft wins, difficulty persistence, stale preview rejection and save round trips. Forced outcomes verify transactions, not real-world campaign balance.

## Reproduce

`bash tools/verify-domain.sh` requires kotlinc and java, not Android. `./gradlew :domain:test :app:lintDebug :app:assembleDebug` requires connected setup and SDK. Original reference tests: `cd reference/transfer-kit && python -m unittest discover -s tests -v`.

## Galaxy A16 acceptance checklist (not yet run)

1. Install debug APK and launch with airplane mode enabled; confirm no account or network prompt.
2. Verify fresh career 1,500 credits, F-5E, original starter inventory and 84.44% base patrol chance. Toggle Radar/crew and compare preview changes. Verify invalid slot/payload/copy combinations are blocked.
3. Browse all 400 cards, search `F-5E`, filter by ownership/category and compare with an unowned aircraft. Inspect a classified dossier and all 50 campaign missions. Scroll through long lists for jank or clipping.
4. Simulate patrol, skip animation, confirm rewards/damage/mastery and last debrief. Force stop and reopen; the same result is persisted and not applied twice. Repeat a duel and verify the career JSON is unchanged.
5. Repair damage and verify cost. Rotate through portrait/landscape during collection, comparison, mission preview, and animated debrief. Verify readable labels and 48dp tap targets at default and larger font sizes.
6. Export JSON via Files app, progress career, restore with confirmation and validate old balances/condition. Attempt malformed JSON and future schema; existing career must remain intact. Confirm restore cancellation changes nothing.
7. Check low-memory resume, Android Back behavior, long names, offline operation after restart, battery use and 15 minutes of browsing and sorties. Record screenshots, device firmware, Android version and crash logs.
8. Open packs, verify exactly 500 credits deducted and three card grants, rotate/force stop, review last pack without extra grants. Buy an affordable offered aircraft and select it in Hangar; buy extra equipment and recycle only unreserved duplicates. Verify dealership rotation after a sortie and no classified purchases.
9. Test grounded aircraft and insufficient repair credits: this original economy can softlock the starter. Verify emergency recovery is enabled only when all aircraft are grounded and no full repair is affordable; it restores one hull without charging credits.

10. Acquire three aircraft through the dealership or packs, add each as a wingman, inspect a shared inventory shortage and clear it by removing duplicate equipment or purchasing copies. Verify independent aircraft loadouts and repair costs; changing a wingman's loadout must not change the leader.
11. Switch all four formations; inspect squad rating and patrol probability. Select crew and compare leader/wingman ratings. Save preset A, change formation/crew/wingmen, restore A, restart and confirm persistence. Promote a wingman and confirm that a conflicting preset cannot load.
12. Deploy a four-aircraft patrol. Confirm per-aircraft reports, one global sortie and one reward, individual service records, and saved debrief after force stop. Ground a wingman and verify launch blocked until repaired or removed. Practice duel must be blocked until wingmen are removed, then leave career unchanged.

13. Open Campaign, verify ten chapter pages and locked mission buttons. Change difficulty and compare forecast; complete the first mission and confirm only the next mission unlocks. Lose a mission and confirm retry remains available.
14. Clear a reward milestone (Iron sky), inspect the aircraft grant, replay and verify it is not granted again. Test an already-owned reward via a test career. Confirm ranked wins per surviving aircraft and saved attempts/best/last rank after restart and backup/restore.

## Release boundaries / decisions

- Squadron deployments are implemented for campaign and repeatable patrols; practice duels require no wingmen and still use the selected formation. A/B/C presets preserve the original scope (no leader/loadout snapshot). Draft shortages are allowed to be saved but cannot launch; adding equipment cannot worsen a shortage. Promotion swaps leader and wingman. Recycling now also protects current combined squadron inventory; inactive presets are checked at deployment. Only native schema 1 envelopes are importable, not legacy Godot saves. No personal save was included.
- Native persistence uses a strict dependency-free JSON codec instead of kotlinx.serialization, retaining original keys under a versioned envelope. Settings use no preference dependency yet. Screen routing uses Compose state and ViewModel rather than Navigation Compose for the native rewrite. AtomicFile persists before debrief; no pending record is needed for the synchronous transaction. If the process dies before save, the old state remains; if after save, the last completed debrief can be reviewed.
- Original rating, damage, reward, mastery, repair, pilot and economy rules retained. RNG uses Kotlin and injected draws, not Python/Godot seed equivalence. A documented emergency recovery restores one hull only when every owned aircraft is grounded and no full repair is affordable. No real-money purchases.
- Upgrades, research unlocks, dynamic theater, individual artwork, and controller support are not implemented. Archive data is included intact. These systems remain on the roadmap, so this milestone is a limited playable slice, not full parity.
- The provided role SVGs have been simplified to Android VectorDrawable paths; original artwork remains byte-identical in the kit. Comparison is base stats only, with adjusted ratings in Hangar. Native app has no game engine or runtime network permission.

- Per-mission campaign records are a native enhancement; prior saves lacking these optional records retain their existing chapter counter, without inventing historical attempts. Difficulty is shared with patrols as in original source. No separate difficulty-gated rewards or achievements were added.
