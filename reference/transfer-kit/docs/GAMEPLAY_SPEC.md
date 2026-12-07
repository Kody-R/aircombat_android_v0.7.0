# Card Command v0.7.0 — source-derived gameplay specification

This document describes the recovered implementation, not an aspirational feature list. Exact source is archived under reference/legacy_godot. The new native UI may be entirely different. All values are fictional game parameters.

## Loop and modes

Collect → select mission → construct deployment deck → preview mission ratings/chance → simulate once → reveal phases or instant debrief → persist career → repair/upgrade/research. No manual actions during resolution. Campaign (50 sequential missions with replay); repeatable patrol (mission 0); parent prototype trial (mission 0, different profile); dynamic warfare; one-aircraft practice duel vs stock stats of any of the 220 cards. Squadrons of up to four are used in missions; duel requires no wingmen. There is no full AI rival loadout, tournament bracket, manual battle or PvP implementation. Dynamic Tournament is only a scoring profile. All mission types share the five-phase victory rule; legacy scan/survival objective metadata is not directly resolved as actions.

## Deployment legality and adjustments

Leader + up to 3 distinct owned aircraft; no grounded aircraft (damage >= hull). Each aircraft has independent equipment/weapon list, total weight <= its payload_capacity, count <= slot_capacity. All weapons must be in that aircraft's compatibility list. Count copies of each equipment/weapon across the deployed squadron and reject shortages. One owned pilot and one owned support card (optional); up to three distinct owned maneuver cards. Pilot/support/maneuvers affect leader only; classified ability applies to each classified aircraft. Formation is shared. Default loadout adds weapons:7 then weapons:0 if owned and compatible; original lazily initializes this per aircraft, so legality still has to be checked.

For each weapon, bonus = clamp(legacy_damage × .16 + legacy_ammo × .6, 2, 12). Add to air_combat for air/both and strike for ground/both. No ammo expenditure or range actions in v0.7.0.

Equipment power = 3 + 2 × (1 + substring `mk ii` + substring `mk iii` + 2 × substring `advanced`), case-insensitive. The literal original substring behavior counts `mk ii` inside `mk iii`, so stock/Mk II/Mk III/Advanced powers are 5/7/9/9. Families: radar→avionics; ECM→stealth + half survivability; chaff/flares→survivability; fuel tank→endurance; targeting pod→strike + half avionics; armor→survivability and −2 agility; flight computer→reliability + half versatility; recon pod→avionics + half support; engine upgrade→speed + half agility.

Upgrades: performance tier ×2 to speed and endurance; survivability tier ×3 to survivability; systems tier ×2 to avionics; mastery ×0.6 to reliability. Pilot effect power = 5 + level (level min(5, floor(wins/3))); support effect power=8; maneuver effect power clamp(power×.25,2,8); classified effect power clamp(power×.3,3,12). All are passive, deterministic bonuses in this version, not conditional rolls.

Effect mapping (power P): accuracy/focus/lock/scan → avionics +P; guard/heal → survivability +P; evade → agility +P; energy/fuel → endurance +P; range → speed +P; damage → air_combat +P, strike +.65P; assist → support +P, air_combat +.5P; equipment → versatility +P. After all modifiers multiply each stat by .65 + .35×clamp((hull−damage)/hull,0,1), then clamp to [0,115].

## Squad aggregation and five-phase simulation

For each attribute, squad stat = .65×max(individual stats) + .35×mean(individual stats) + 3×(number of aircraft−1). Formation: Balanced neutral; Arrow +4 air_combat; Shield +4 survivability; Reserve +4 endurance. No squad-level clamp in original.

The exact 13 mission weight maps and auxiliary weights are in `data/portable/simulation_rules.json`, extracted from source. Primary = sum(stat×weight). Phase 3 (Primary objective) rating is primary. Other phases blend .68×primary + .32×auxiliary weighted score. Weather Night, Storm, Interference subtracts 3 from own phase ratings. Normal missions target challenge plus phase offsets [−3,0,+3,+1,−4]. Duel targets the opponent's corresponding phase rating from stock stats. Phase probability clamp(1/(1+exp(−(own−target)/12)),.08,.92). Compute overall success exactly via Poisson-binomial dynamic programming: dp[0]=1, for each p update descending dp[j]=dp[j]×(1−p)+dp[j−1]×p, dp[0]×=(1−p); win chance = dp[3]+dp[4]+dp[5]. Do not average phase probabilities. Preview must use the same immutable deck as resolve.

Five independent random draws; phase passes if random uniform < p. Win if >=3 passes. Rank 0–2=D, 3=B, 4=A, 5=S. For each aircraft exposure=(5−passes)×.045+uniform(.01,.055); protection=clamp(survivability/120,0,.9); extra damage=round(hull×exposure×(1−.55×protection)); new damage=min(hull, old+extra). No permanent aircraft loss. Debrief reveals already-resolved phases, never rerolls. Practice duels do not persist rewards, damage, XP or history. Even a successful mission may sustain damage.

## Mission construction

Campaign uses mission domain (ground→Deep strike; else Air superiority); campaign air ace changes profile to Ace hunt. Trial→Prototype trial; dynamic operation overrides profile. Contacts from operation or mission row, difficulty from theater (1 Normal,2 Hard,3 Elite), weather from op or campaign metadata, ace from op or campaign metadata. Challenge = 49 + 4×contacts + 7×(difficulty−1) + (campaign? index/5 : 0). If ace present add 3+min(5, prior dynamic rival wins). Add 4 for reinforcement or Survival. Campaign index is zero-based. Duels use Duel profile, clear weather and opponent card phase scores. The deck and mission challenge display is the primary weighted score, not the weather-adjusted phase mean.

## Economy and persistence

Starter 1500 credits, aircraft 0, two copies weapons:0; one each weapons:7, equipment:0, pilots:0, support:0, maneuvers:0; no pilot/support/maneuver selected. See starter_career.json for all keys. Standard aircraft cost 600+600×rarity. Non-aircraft cards cost 150+100×rarity (legacy maneuver price metadata not used by Android). All credits/scrap are in-game only. Classified cannot be purchased or drawn in ordinary packs. Duplicate aircraft →10 scrap. Other cards retain copies; recycle only when >1 and not needed by any individual saved loadout; yield 5+5×rarity. Repairs restore full hull for 2 credits per missing hull point. Dealership 12 standard aircraft, shuffle seeded with sorties+2026 (Godot RNG; owned offers may appear but cannot be bought again). Pack costs 500, 3 draws; each draw chooses one of six categories uniformly, selects a random index, accepts with probability .55^rarity, otherwise resamples up to 30 attempts, then grants last candidate. This is category-first, not uniform over all 400 cards.

Non-duel sortie increments global sorties; on win increment wins, credits=400 + (dynamic? 100×difficulty : 0) + (rank S?200:0); scrap 25 for trial/dynamic, otherwise 10. Loss gives no credits/scrap. Selected pilot gains one win on mission success. Each deployed aircraft records sortie and persists resulting damage; aircraft wins only if mission won and aircraft remains below max damage; ranked wins for campaign/trial/dynamic (not ordinary patrol). Campaign next available mission index increments only on first-clear of current mission; grant metadata reward if present. Replay does not regrant first-clear reward. Simulation history keeps latest 100 non-duel sorties. Original presets A/B/C store wingmen, formation, pilot, support_card and maneuver_deck only (not leader or loadout snapshot).

## Mastery and Skunk Works

Mastery=min(10,floor(aircraft wins/3)+floor(sorties/5)). Three independent upgrade branches, tiers 1–3, mastery gates [2,5,8], cost 750×tier credits + 15×tier scrap each. Classified research requires parent ownership and exact per-variant thresholds from secret_variants.json. Charge credits and scrap once, grant classified runtime ID, preserve parent. All 220 may independently develop mastery and upgrades. Research does not automatically require max mastery. Original trial can use wingmen; if redesigning that rule, mark it a change.

## Dynamic theater

Regions order Sunreach, Green March, Silver Coast, Highlands, Amber Basin, North Gate. Initial Solari control [70,30,50,50,60,40]; Verdant complement. Start Solari day 0, difficulty 1, both reputation zero. Six offers, one per region, type index (day×3+i)%11. Ordered types: Scramble, Escort, Fleet defense, Reconnaissance, Survival, Prototype trial, Ace hunt, Rescue, Deep strike, Tournament, Experimental encounter. Godot RNG seeded day+100 gives contacts 1–3, Clear/Storm/Interference, ace Viper/Reaper/Ghost/Longbow/Blackout for Ace hunt. Resolve territory ±12 on victory / −8 on defeat from selected faction perspective (clamp 0–100), rep +10/−2 min 0, increment rival encounter/win when named, keep latest 100 history records, day +1. Switching factions retains both reputations/control. Campaign ace names include additional names in original metadata; only dynamic operations update rivalry records in current source.

## Save implementation and native rewrite improvements

Original JSON schema 7 (`user://career.json`) has fields in starter_career.json. Older schemas attempt backup and add missing keys; writing uses temp+rename. No actual player save included. For native rewrite use typed/versioned persistence (Room or atomic serialized file), immutable pending deployment snapshots, transactional result application, explicit one-time reward/mission IDs, validation of malformed IDs, count and bounds; save before debrief. Provide optional user-selected JSON import, validate and never overwrite without backup. A separate Android application ID avoids old signing/data conflicts. These are recommendations, not features already present in old source.

## Intentional known limitations to revisit

- Balance ratings generated from legacy role/rarity/hull values; do not assume real performance or hand-balanced numbers. Lower rarity can be outclassed; test progression and repair economy.
- All maneuvers/support/classified effects passive, all objectives same threshold. No phase-triggered animation logic, specialized win conditions or full enemy decks. Add only after base engine parity.
- The original source UI validates selections, but imported/corrupt saves need stronger validation (including unique max-three maneuvers). Default loadouts can overuse shared inventory. Original practice preview may lazily initialize loadouts; no career rewards/damage from duels.
- No explicit recovery grant if all aircraft grounded and broke; design a fair anti-softlock rule in native release and document as new behavior.
- Source was not runtime-verified in Godot during this transfer. Portable reference is newly transcribed; numeric fixtures and independent probability tests validate its behavior, not actual original app execution.
