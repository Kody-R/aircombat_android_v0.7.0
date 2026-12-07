# AirCombat: Tactical Command — Native Android v0.4.0

An offline, native Android aviation collectible card strategy game rebuilt from the supplied Card Command v0.7.0 transfer kit. Kotlin + Jetpack Compose + Material 3; no game engine, manual combat, or action points.

## Quick start

**GitHub (recommended):** extract the ZIP, upload the contents of this directory (including `.github`) into your existing GitHub repository. Open Actions → Native Android APK → Run workflow (or push a commit). When the job succeeds, download the `AirCombat-Native-v0.4.0-debug` artifact, extract it, and install the APK on the Galaxy A16. A debug APK is not included in this ZIP and the workflow has not been executed here.

**Android Studio:** install JDK 17 and Android SDK Platform 35 / Build Tools 35.0.0. Before opening the project, run the wrapper bootstrap once (Windows: `gradlew.bat --version` from Command Prompt; Linux: `bash ./gradlew --version`). Open this directory as the Android Studio project, set Gradle JDK to 17, sync, and Run on an Android device. For details see [INSTALL.md](INSTALL.md).

## What is playable in v0.4.0

- Command Center, searchable 400-card collection with ownership labels, aircraft details, all 12 base ratings, full classified dossiers, base-stat side-by-side comparison, role artwork.
- Squadron Hangar with leader and up to three distinct owned wingmen, per-aircraft loadouts, shared inventory validation, and compatible weapons/equipment, payload/slots/inventory validation, passive pilot/support/maneuver selection, condition and repair, adjusted ratings.
- Repeatable patrols with exact statistical preview, five-phase automated outcomes, ranks, rewards, damage, mastery and pilot progression. Practice duels against any of 220 aircraft have no career effects.
- Portrait bottom navigation and landscape navigation rail, adaptive card grid, animated debrief with skip, replay last committed report.
- Automatic local atomic versioned JSON career saves; user-controlled backup/export and validated restore with pre-import copy.
- All 50 original campaign missions are playable in sequence and replayable after clearing; all 13 scoring profiles remain in the domain. New career begins with the original F-5E and starter inventory. Upgrades, classified unlocks and dynamic theater remain staged for later releases.

- Market (retained from v0.2.0): 500-credit three-card supply packs with persistent sequential reveal, 12-offer rotating aircraft dealership, direct purchase of 180 non-aircraft cards, protected duplicate recycling, and immediate use of acquired aircraft and cards in the Hangar. Original economy formulas retained. Dealer rotation uses Kotlin RNG seeded by sorties+2026, not identical Godot seed output.
- Native emergency recovery: only if every owned aircraft is grounded and no full repair is affordable, restore the active aircraft to one hull for free. This deliberate new rule prevents softlocks.
- Settings is accessible via the gear in the header. Existing native v0.1.0 and v0.2.0 saves load without destructive migration; the optional last_pack field is saved only after a purchase.

## Squadron Command (retained from v0.3.0)

- Choose up to four owned aircraft in Hangar. Assign one leader and up to three distinct wingmen; promote a wingman to leader by swapping positions, or select a reserve aircraft. Edit and repair each aircraft independently without changing the leader.
- Choose Balanced, Arrow (+4 air combat), Shield (+4 survivability), or Reserve (+4 endurance). Original squad score: 0.65 × max + 0.35 × mean + 3 × (size − 1), plus formation bonus; no squad-level clamp. Pilot/support/maneuvers apply only to the leader; classified abilities apply per aircraft.
- Shared inventory counts all deployed weapons and equipment. Drafts may temporarily contain shortages (e.g., inherited default loadouts), but mission launch is blocked until resolved. Buying extra copies or editing individual loadouts resolves shortages. Recycling preserves individual saved loadouts and current squadron allocations. Reserve aircraft do not consume deployed inventory.
- Save/load three presets A/B/C. Presets intentionally store only wingmen, formation and passive crew, as in the reference. They do not store leader, individual loadouts or condition; loading a preset containing the current leader is rejected until another leader is chosen. Preset overwrite confirmation and clearing are available.
- Repeatable patrols now use the whole squadron. Five-phase forecast and debrief show every deployed aircraft; each records a sortie and damage, and surviving aircraft gain wins when the mission succeeds. Rewards and pilot wins occur once per successful mission. Practice duels require removing all wingmen and do not change career.
- Prior native save envelope and package ID retained; versionCode 4. Multi-aircraft debriefs add optional fields to the existing save and preserve the original leader fields. Export a backup before upgrading; older builds do not support squadron saves.

## Campaign Command (new in v0.4.0)

- Missions → Open campaign: ten chapters, five original missions each, sequential unlocks, replay of cleared missions and chapter progress. Inspect locked missions without deploying them.
- Mission challenge follows the original index/5 scaling, contacts, global difficulty, ace/rival and reinforcement rules. Air, ground and air-ace profiles are preserved; weather applies the original phase penalty. Normal/Hard/Elite persist in the career and also affect patrols; duel difficulty and ordinary rewards do not change.
- First clear advances the original `chapter` counter and grants the original aircraft reward on eight specific missions. Already-owned rewards grant 10 additional scrap. Replays grant ordinary victory rewards but never repeat a first-clear grant. Surviving aircraft receive ranked wins on successful campaign missions.
- New optional `campaign_records` map stores per-mission attempts, wins, best rank, last rank and last difficulty. Campaign reward details are included in the saved last result. All progress, rewards, damage and records commit together before debrief animation.
- Save schema 1 and package identity remain unchanged. Older native saves do not need a destructive migration. Do not downgrade after playing the campaign; export a backup first.

## Verification status

The pure Kotlin domain compiled using the available Kotlin/JVM compiler and passed the supplied four deterministic vectors plus catalog integrity, career transactions, campaign transactions, squadron transactions and economy tests (including 12,000 sampled pack draws). Original Python tests passed (11/11). All 39 manifest-listed files and runtime data projections matched. The Android SDK and Gradle were absent in the build environment, and DNS blocked retrieval of the official wrapper JAR. The ZIP contains the wrapper scripts, pinned distribution configuration and checksum-verifying first-run bootstrap, but **not the official wrapper binary**. The scripts obtain it on a connected machine. The Compose UI, Android integration, APK build, actual phone behavior and GitHub workflow are not verified here. See [docs/VERIFICATION.md](docs/VERIFICATION.md).

## Architecture

`:domain` is a pure Kotlin/JVM module with no Android dependency or external runtime libraries. `:app` contains the Android ViewModel, Compose screens, local AtomicFile repository and SAF import/export. All static data is bundled in `app/src/main/assets/data`. The complete unmodified transfer kit is under `reference/transfer-kit`, including the six original JSON files, portable reference implementation, rules, source archives' excerpts and fixtures. The old GDScript is archival only and never compiled or executed by the app. No internet permission is declared.

All 400 card keys, aircraft runtime IDs, classified project IDs and campaign IDs are kept verbatim. Aircraft artwork is a converted role silhouette, not exact individual aircraft art. Third-party fictional content requires rights review before distribution. All gameplay ratings are fictional.
