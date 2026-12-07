# AirCombat: Tactical Command — Card Command v0.7.0

Android / Godot 4.7 target / Compatibility renderer / offline / landscape. This is an **uncompiled source release**. No APK is included. The latest source actually available for this build was Android v0.5.0; v0.6.0 assets from the separate development workspace were not available. The original five data files are unmodified. This release adds six reusable role silhouettes, not individual aircraft artwork, and a new UI theme.

## Play

1. Open `project.godot` in Godot and press F5.
2. Select Campaign, Theater Command, repeatable patrol, or a practice Aircraft Duel.
3. At the deployment preview, select the leader (Hangar), change weapon and equipment slots (Edit loadout), or assign wingmen, pilot, support and maneuvers (Squadron / cards). Each new career has basic pilot/support/maneuver cards in its inventory, which can be selected in the squadron menu.
4. Review the mission weights, adjusted card ratings, phase success chances and total success probability. Shared inventory, slots, compatibility and airframe condition are validated before simulation.
5. Select **SIMULATE MISSION**. No AP, manual weapon firing, range controls or interactive flight. Reveal five already-resolved phase cards or choose Instant debrief. Rewards and damage are applied once, before the reveal screen.
6. Repair, improve the loadout, buy packs, research variants and repeat. Practice duels use a stock opposing aircraft, one player aircraft and no persistent rewards, damage or progression.

## Simulation design

All 220 aircraft use fictional 1–100 ratings for air combat, strike, agility, survivability, speed, payload, avionics, stealth, endurance, reliability, support and versatility. `data/card_stats.json` is editable; `tools/generate_card_stats.py` rebuilds it deterministically from the original catalog and variant definitions. Regeneration overwrites custom ratings. These are abstract game ratings and do not represent actual aircraft capabilities. Original physical loadout capacity and hull use the existing catalog units, not the normalized ratings.

- Each weapon modifies air and/or strike ratings based on its existing abstract card attributes. All ten equipment families add or modify ratings. Pilots, support, maneuvers, classified abilities, upgrades, mastery, aircraft condition and formations contribute deterministic passive modifiers. Pilot/support/maneuver effects apply to the leader; wingmen have separate aircraft/loadouts. Ratings may reach 115 after bonuses; squadron ratings may exceed that with formation and squadron bonuses.
- A squadron combines 65% of its best rating, 35% of its average rating, plus 3 per additional aircraft for each attribute. Arrow, Shield and Reserve give small specialized bonuses; Balanced is neutral.
- 13 scoring profiles cover all 11 dynamic operation types, ordinary air/ground campaign profiles and practice duels. All 50 existing mission entries remain accessible via sequential unlock. Replay uses campaign metadata but grants no repeat first-clear aircraft reward. Campaign rival metadata affects challenge; dynamic rivals retain their progression. Environmental effects use a flat rating penalty.
- Five independent phases use weighted card scores, challenge scores and a bounded logistic probability. Three or more phase successes win. Preview uses exact Poisson-binomial probability, not a mean of phase chances. Damage is generated from failed phases, survivability and random exposure. Success ranks are B/A/S for 3/4/5 phases; D otherwise. No manual combat inputs affect outcomes; reveal order cannot alter the result.
- **Provisional simplifications:** all mission types share the five-phase victory rule (different weights), and the opposing deck in practice is a stock aircraft only. No full rival deck builder, distinct phase-triggered card animation, squadron-vs-squadron AI deck mode, tournament brackets, or individual aircraft artwork. No specialized physical modeling. Balance needs device playtesting.

## Save compatibility

Existing `user://career.json` is loaded and new schema/history fields initialized. A copy is attempted at `user://career.pre-v070.json` for older schemas. Save updates use a temporary file and rename. The Android package identifier remains `com.aircombat.tacticalcommand`, version code 7. Upgrade installation depends on using the same signing key; a GitHub-generated debug APK may have a different key, so back up your old save before uninstalling or replacing the old app. The legacy v0.5.0 archive is not modified. Migration and device behavior are not runtime-tested.

## Build a debug APK on Windows (recommended local route)

1. Install Godot 4.7 (or the matching available stable Godot 4.x editor compatible with this project) and its corresponding Android export templates via Editor > Manage Export Templates.
2. Install JDK 17 and Android Studio / command-line SDK tools. Install Android SDK Platform 35/36 and Build Tools 35.0.0/36.0.0 or the versions requested by your Godot editor.
3. In Godot **Editor > Editor Settings > Export > Android**, configure Java SDK Path and Android SDK Path. If needed create a debug keystore (Godot may create one automatically). In **Project > Export**, select Android. Keep Debug enabled and ARM64 checked.
4. Export to `build/aircombat-v0.7.0-debug.apk`. If the build errors, check the Godot editor/export template versions, SDK tools and Java path. The included preset is for debug export; signed production distribution is not configured.
5. Copy the APK to your Galaxy A16 and open it. Android may ask to allow installation from that source. Or use `adb install -r build/aircombat-v0.7.0-debug.apk` with developer options enabled. A signature mismatch means the installed app was signed with another key; do not uninstall until you have backed up any important save.

## Build using GitHub Actions

Create a repository and upload the **contents** of this extracted project folder, including hidden `.github/workflows/android.yml`, so `project.godot` is at the repository root. Open Actions > AirCombat Android APK > Run workflow. The optional Godot release tag defaults to `4.7-stable`; choose a published compatible stable release if that tag is unavailable. The workflow downloads the corresponding editor and templates, configures Android SDK and Java, runs portable tests plus Godot headless simulation tests, exports, verifies the APK signature and uploads the `aircombat-v0.7.0-debug-apk` artifact. Download the artifact from a successful workflow and extract the APK. The workflow has not been run here; the exact release tag and SDK configuration must be verified in CI.

Linux/macOS with Godot, Python 3, unzip and the SDK already configured can also run `bash tools/build_apk.sh`.

## Validation

- `python tests/test_data.py`: portable catalog, stable IDs, effects, compatibility, artwork existence, mission weight normalization, exact probability reference and manual-combat removal checks.
- `godot --headless --path . --script res://tests/test_simulation.gd`: actual GDScript simulation test suite (seed determinism, damage, observed probability, modifiers, war state). **Not run here** because Godot was unavailable.
- Manual tests: clean install, upgrade save, starter patrol, deck changes, compare, practice duel, two-aircraft shared inventory validation, failed mission repair, research unlock, campaign first-clear reward, replay, dynamic operation, restart, airplane mode, touch targets, controller focus, landscape on Galaxy A16.
- Java is installed in the build environment, but Godot, matching export templates, Android SDK and network access to GitHub are not. No APK or runtime-tested game is claimed. The original game contained fan fictional aircraft; rights review is required before public distribution.
