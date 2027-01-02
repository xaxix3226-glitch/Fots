# Road to Pro — DESIGN.md

Living design and architecture specification. Keep this file updated in every stage.

## 1. Identity

- **App name:** Road to Pro
- **`applicationId` (permanent, never change):** `com.roadtopro.career`
- **Source `namespace`:** `com.example` (kept unchanged from project template)

## 2. Rules for Every Stage

- Read the whole prompt first. Do not guess. If anything is missing, unclear, or contradictory, ask numbered questions and wait for answers before writing code.
- Build only what the current stage asks. No fake buttons, sample features, or placeholder stats.
- Do not remove or change working features unless told to.
- When done, list what was built, the files changed, and anything that could not be done or tested.
- Keep `DESIGN.md` updated in every stage.

## 3. Tech & Constraints

- Kotlin + Jetpack Compose (Material 3)
- Portrait orientation only (`android:screenOrientation="portrait"`)
- Smooth performance on a weak tablet with 4 GB RAM:
  - No heavy animations or 3D
  - Lean APK (unused template dependencies commented out in `app/build.gradle.kts`)
  - Compile-time Moshi code generation (no heavy runtime reflection)
- Fully offline: no accounts, ads, analytics, or network calls
- Game rules and domain models live strictly outside UI code (`com.example.domain` and `com.example.data` vs `com.example.ui`)
- Static game data (nations, etc.) lives in JSON files under `app/src/main/assets/` so it can be updated independently of code

## 4. Design Direction

- Clean, uncluttered interface
- Dark navy palette with a teal accent
- **No orange and no pure black**
- Controls stay hidden until needed: show the chosen value and open a chooser on tap
- No quick presets, tap-grid pickers, or unnecessary labels
- Typography: bundled offline Google Fonts (`Outfit` for display/headings, `Plus Jakarta Sans` for UI/body)
- Minimum `48.dp` touch targets and accessible content descriptions on interactive elements

### Color Palette

- Deep Navy Background: `#0B192C`
- Surface Navy: `#12263F`
- Elevated Navy Surface: `#193252`
- Subtle Border / Outline: `#27466B`
- Primary Teal Accent: `#2DD4BF`
- Primary Container Teal: `#115E59`
- On Primary Teal: `#062422`
- Primary Text: `#F0F6FC`
- Secondary Text: `#9BB1C9`
- Error / Damaged Save (rose, no orange): `#F28B82` on `#351F2D`

## 5. Screens

### Stage 1
1. **Start Screen**
   - Displays the app name (`Road to Pro`) and emblem
   - Shows `New career`
   - Shows `Continue` only if a valid local save exists
   - If the save file exists but is damaged: shows the damaged-save message immediately, hides `Continue`, keeps `New career` visible, and never deletes or overwrites the damaged file automatically
   - In Stage 4+, tapping `Continue` returns to:
     - **Reveal Screen** if `revealCompleted == false` (preserving `Reroll` if unused)
     - **Wheel Screen** if `revealCompleted == true && wheelAccepted == false` (showing any saved unaccepted result without animating again)
     - **Career Screen** (reserved for Stage 5) if `wheelAccepted == true`

### Stage 2
2. **Create Player Screen**
   - Fields: `name` (2–30 chars after trimming; letters including accented ones, spaces, hyphens, apostrophes; at least one letter), `nationality` (tap chooser), `position` (tap chooser)
   - `Create` button stays disabled until all three fields are valid
   - If a valid or damaged save already exists, an in-app confirmation dialog opens when tapping `Create` (old file stays untouched until confirmed; damaged files are backed up first)
3. **Reveal Screen**
   - Shows name, nationality, position, archetype, special skills (each with name, rarity, and one-line description), family wealth + starting cash (e.g. `Comfortable · R200`), and attribute groups collapsed by default until tapped
   - Never shows hidden growth rate, hidden scout visibility, hidden fractional progress, or any overall rating
   - One `Reroll` per career with in-app confirmation: regenerates archetype, special skills, and attributes only
   - Saves immediately on creation and on reroll so closing the app cannot grant extra rolls
   - `Continue` marks `revealCompleted = true`, saves immediately, and opens the **Wheel Screen**

### Stage 4
4. **Starting Spin Wheel Screen**
   - Four slices sized to match real chances:
     - `HIGH` (High-tier academy): `10%` (`36°`)
     - `MID` (Mid-tier academy): `25%` (`90°`)
     - `HOME_TEAM` (Home-based team): `35%` (`126°`)
     - `NONE` (No academy): `30%` (`108°`)
   - Dark navy & teal palette (no orange, no pure black), readable labels, fixed top pointer, no sound.
   - Picks the outcome first using the odds, saves `academyTier`, `respinUsed`, and `wheelAccepted` **before** animating, then smoothly spins (~3 seconds, decelerating to stop) straight to that slice under the pointer.
   - `Spin` button disabled while spinning.
   - Result copy:
     - `HIGH`: Top coaches and facilities. Fastest development, tough competition.
     - `MID`: Good coaching and regular organised football.
     - `HOME_TEAM`: Local football with basic coaching.
     - `NONE`: No coach yet. Practise, play street football and earn trials.
   - Shows `Keep` and `Respin` after initial spin. One `Respin` per career with in-app confirmation stating the new result is final even if it is worse. After respinning, shows only `Continue`.
   - Reopening a saved unaccepted result shows it immediately without re-animating.
5. **Career Screen (Stage 5)**
   - Shows player name, age, month & year, starting place, injury status (when injured), and energy bar (emerald-green `60–100`, muted yellow `30–59`, rose-red `0–29`; no orange, no pure black).
   - Actions: `Plan`, `Attributes`, `Play month`.
   - One turn = one month; age increments by `1` every January.
6. **Monthly Planner Screen (Stage 5)**
   - `16` numbered monthly slots (unused slots default to `Rest`). Activities: `Rest`, or the 7 outfield groups (`Goalkeeping` for `GK` only).
   - Collapsible per-group intensity chooser (`Light`, `Normal`, `Intense`; default `Normal`).
   - Optional specialisation chooser (`+25%` gains in chosen group, `-15%` in all others).
   - Controls stay hidden until tapped; no recommendations, no gain previews, no presets, no tap-grid pickers. Plan repeats every month and saves immediately on change.
7. **Attributes Screen (Stage 5)**
   - Read-only view matching Reveal: collapsed-by-default groups, whole numbers only, no hidden progress, growth rate, scout visibility, or overall rating.
8. **Month Report Screen (Stage 5)**
   - Shows month/year, age after, energy (`start → end`), whole-point attribute changes only, injuries (new, recovered, and any major physical `-1` loss), and one short coach (`HOME_TEAM`/`MID`/`HIGH`) or self (`NONE`) comment.
   - Saved with `showingMonthReport = true` immediately after simulating so closing the app cannot reroll or lose the report.

## 6. Data Model

Strict rule: **No overall rating shown or stored, and no potential value anywhere in the model or UI.**

### Enums

- **`Position`**: `GK`, `CB`, `LB`, `RB`, `CDM`, `CM`, `CAM`, `LM`, `RM`, `LW`, `RW`, `ST`
- **`FamilyWealth`**: `STRUGGLING`, `COMFORTABLE`, `WEALTHY`
- **`AcademyTier`**: `NONE`, `HOME_TEAM`, `MID`, `HIGH` *(nullable on `Player` until assigned)*
- **`InjurySeverity`**: `MINOR`, `MAJOR`

### `Nation` (loaded from `app/src/main/assets/nations.json`)

Each entry contains:
- `id`: `String`
- `name`: `String`
- `countryCode`: `String`
- `flagEmoji`: `String`

Supported nations (12):
| `id` | `name` | `countryCode` | `flagEmoji` |
|---|---|---|---|
| `south_africa` | South Africa | `RSA` | 🇿🇦 |
| `england` | England | `ENG` | 🏴󠁧󠁢󠁥󠁮󠁧󠁿 |
| `spain` | Spain | `ESP` | 🇪🇸 |
| `germany` | Germany | `GER` | 🇩🇪 |
| `france` | France | `FRA` | 🇫🇷 |
| `italy` | Italy | `ITA` | 🇮🇹 |
| `brazil` | Brazil | `BRA` | 🇧🇷 |
| `argentina` | Argentina | `ARG` | 🇦🇷 |
| `portugal` | Portugal | `POR` | 🇵🇹 |
| `netherlands` | Netherlands | `NED` | 🇳🇱 |
| `nigeria` | Nigeria | `NGA` | 🇳🇬 |
| `ghana` | Ghana | `GHA` | 🇬🇭 |

### `Injury`

- `id`: `String`
- `name`: `String`
- `severity`: `InjurySeverity` (`MINOR` or `MAJOR`)
- `daysRemaining`: `Int` (`>= 0`)
- `recurrenceCount`: `Int` (`>= 0`)

### `AttributeValue`

- `value`: `Int` (whole number `1..25`)
- `progress`: `Double` (hidden fractional progress between whole points, `0.0` to `< 1.0`)

### `PlayerAttributes`

- **Ball control:** `firstTouch`, `dribbling`, `weakFoot`, `flair`
- **Passing and set pieces:** `passing`, `vision`, `crossing`, `corners`, `freeKicks`, `penalties`
- **Attacking:** `shooting`, `heading`
- **Defending:** `tackling`, `marking`, `positioning`, `anticipation`
- **Speed:** `pace`, `acceleration`, `agility`, `balance`
- **Power and fitness:** `strength`, `stamina`, `jumping`, `naturalFitness`
- **Mentality:** `composure`, `concentration`, `decisions`, `aggression`, `workRate`, `teamwork`, `determination`, `leadership`
- **Goalkeeping** (`GoalkeeperAttributes?`): `handling`, `reflexes`, `oneOnOnes`, `distribution`
  - **Rule:** Must be `null`/absent for all outfield players and non-null for `GK`.

### `Player`

- `firstName`: `String` (non-blank; `1–20` chars required for new careers)
- `lastName`: `String` (`1–20` chars required for new careers; may be `""` for migrated single-name legacy saves)
- `name`: computed full display name (`if (lastName.isBlank()) firstName else "$firstName $lastName"`)
- `nationalityId`: `String` (references `Nation.id`)
- `position`: `Position`
- `archetypeId`: `String` (string ID for now; exact list comes in Stage 2)
- `specialSkills`: `List<String>` (list of string IDs; exact list comes in Stage 2)
- `age`: `Int` (starts at `12`, `>= 12`)
- `gameDate`: `String` (ISO `YYYY-MM-DD`, starts at `"2027-01-01"`)
- `attributes`: `PlayerAttributes`
- `hiddenGrowthRate`: `Double` (`0.85..1.15`)
- `energy`: `Int` (`0..100`)
- `happiness`: `Int` (`0..100`)
- `school`: `Int` (`0..100`)
- `reputation`: `Int` (`0..100`)
- `hiddenScoutVisibility`: `Int` (`0..100`)
- `money`: `Long` (whole number in South African rand for all nationalities, never negative `>= 0`)
- `familyWealth`: `FamilyWealth`
- `academyTier`: `AcademyTier?` (nullable until assigned)
- `injuries`: `List<Injury>` (empty at start)

## 7. Player Generation (Stages 2–3)

- **Assets:** `app/src/main/assets/archetypes.json` and `app/src/main/assets/special_skills.json`.
- **Archetype:** Chosen uniformly at random from the archetypes matching the player's position.
- **Special skills (35 total, cannot be learned later):**
  - Stored with `id`, `name`, `rarity` (`C` Common, `R` Rare, `L` Legendary), `description`, `bonuses` (map of attribute key to integer bonus), `effectId` (nullable), and position eligibility (`allowedPositions` / `excludedPositions`).
  - Match, injury, school, scouting, and ageing effects are stored only — not executed yet.
  - Count: none `40%`, one `45%`, two `15%`, no duplicates.
  - **Eligibility:**
    - Outfield players (`CB`, `LB`, `RB`, `CDM`, `CM`, `CAM`, `LM`, `RM`, `LW`, `RW`, `ST`): all 31 non-goalkeeper skills (cannot get `cat_reflexes`, `safe_hands`, `penalty_stopper`, `sweeper`).
    - Goalkeepers (`GK`): 20 skills total — the 4 GK skills (`cat_reflexes`, `safe_hands`, `penalty_stopper`, `sweeper`), `visionary`, `press_resistant`, `silk_touch`, `ankle_breaker`, `two_footed`, `rapid_pace`, `tank`, `cat_balance`, `quick_healer`, `iron_joints`, `ageless`, and all 5 Character skills (`born_leader`, `fast_learner`, `big_game`, `super_sub`, `scout_magnet`).
  - **Selection weight:** Base weight `C = 10`, `R = 3`, `L = 1`. Multiply by `5` if any attribute in `skill.bonuses` is one of the archetype's key attributes. Weighted sampling without replacement.
  - **Skill list (35):**
    - *Attacking (7):* `clinical` [C] shooting +2, `bullet_header` [C] heading +2, `sky_king` [C] jumping +2, `fox_in_the_box` [C] anticipation +2, `curve_master` [C] freeKicks +2, `ice_veins` [R] penalties +2 / composure +1, `rocket_boot` [R] effect `better_long_shots`.
    - *Playmaking (7):* `visionary` [R] passing +2 / vision +2, `drift_king` [C] dribbling +2, `silk_touch` [C] firstTouch +2, `ankle_breaker` [C] agility +2, `press_resistant` [C] composure +2, `whip_cross` [C] crossing +2, `two_footed` [R] weakFoot +2.
    - *Defending (5):* `long_tackle` [C] tackling +2 / effect `longer_tackle_reach`, `the_wall` [C] marking +2, `mind_reader` [R] positioning +2, `pitbull` [C] aggression +2 / workRate +1, `last_ditch` [R] effect `stop_certain_goals`.
    - *Physical (7):* `rapid_pace` [R] pace +2 / acceleration +2, `engine` [C] stamina +2, `tank` [C] strength +2, `cat_balance` [C] balance +2, `quick_healer` [C] effect `shorter_injuries`, `iron_joints` [R] effect `fewer_injuries`, `ageless` [L] effect `slower_decline`.
    - *Character (5):* `born_leader` [C] leadership +2, `fast_learner` [C] effect `better_school_progress`, `big_game` [L] effect `better_in_finals`, `super_sub` [C] effect `better_off_the_bench`, `scout_magnet` [R] effect `noticed_more`.
    - *Goalkeeper only (4):* `cat_reflexes` [C] reflexes +2, `safe_hands` [C] handling +2, `penalty_stopper` [R] effect `better_penalty_saves`, `sweeper` [C] oneOnOnes +2.
- **Attributes:**
  1. Base roll: every attribute starts at `2..8` using a symmetric triangular distribution (weights `1,2,3,4,3,2,1`, peaking at `5`).
  2. Source bonuses:
     - Archetype: add `+2..+4` per key attribute, capped at `12` after each addition.
     - Special skills: apply each selected skill's fixed `bonuses` (replaces the old `+2..+4` skill roll), capped at `12` after each addition.
  3. Rare rolls (once per attribute afterwards): attributes belonging to the archetype's key attributes or any selected skill's `bonuses` have a `0.1%` chance of becoming `16..25` (exponentially weighted so higher values are much rarer) and a `3.0%` chance of becoming `13..15`. Other attributes have a `0.2%` chance of becoming `13..15`.
  - Goalkeeper attributes exist only for `GK`. All attributes start with `progress = 0.0`.
- **Other starting values:**
  - Age `12`, gameDate `"2027-01-01"`
  - Energy `100`, happiness `70`, school `70`, reputation `0`, hiddenScoutVisibility `0`
  - Hidden growth rate: `0.85..1.15`, triangular distribution peaking at `1.0`
  - Family wealth: `STRUGGLING` `35%` (`R50`), `COMFORTABLE` `50%` (`R200`), `WEALTHY` `15%` (`R600`)
  - Academy tier: `null`; injuries: empty list.
- **Reroll:** One per career; regenerates archetype, special skills, and attributes only. Persists immediately.

## 8. Saving & Migration

- **Single local save slot:** `filesDir/save.json`
- **Format:** Versioned JSON file (`SaveGame`)
  - `schemaVersion`: `Int` (current version `13`)
  - `savedAtIso`: `String` (ISO date/timestamp string)
  - `player`: `Player` (starting place saved in `player.academyTier`, includes `firstName`, `lastName`, and `hometown`)
  - `rerollUsed`: `Boolean` (`false` on new player creation; `true` after reroll; migrated v1 saves default `false`)
  - `revealCompleted`: `Boolean` (`false` until Reveal screen's `Continue` is tapped; migrated v1 saves default to `true`)
  - `respinUsed`: `Boolean` (`false` on initial spin; `true` after the single respin)
  - `wheelAccepted`: `Boolean` (`false` until `Keep` / `Continue` on Wheel screen; migrated v3 saves default to `player.academyTier != null`)
  - `trainingPlan`: `MonthlyPlan` (`16` `PlanSlot` entries defaulting to `REST`, per-group intensities defaulting to `NORMAL`, nullable `specialisedGroup`)
  - `neglectStreaks`: `Map<AttributeGroup, Int>` (consecutive months with 0 training slots per eligible group)
  - `lastMonthReport`: `MonthReport?` (last completed month summary including Stage 6 finances/reputation/report card and Stage 7 league summaries/notices)
  - `showingMonthReport`: `Boolean` (`true` until the player taps `Continue` on Month Report so closing the app cannot reroll)
  - Stage 6 persisted state: `recentMatchRatings`, `daysSinceLastMatch`, `schoolFractionCarry`, `tournamentsBlockedBySchool`, `activeJobId`, `jobOffers`, `tournamentOffers`, `activeTournament`, `activeTournamentMatch`, `activeMonthRun`, `bigMomentTimerEnabled` (`false` by default), `offersInitializedForDate`
  - Stage 7 persisted state: `clubId`, `coachTrust` (`0..100`, default `50`), `teammateHarmony` (`0..100`, default `50`), `academyWarningActive`, `lastClubAgeGroup`, `openTrials`, `trialInvites`, `trialCooldowns`, `academyOffers`, `proContractOffer`, `proPromiseClubId`, `foreignWatchlist`, `age15OpenTrialGranted`, `activeTrial`, `signedProContract`, `totalMatchesPlayed`, `totalTrophiesWon`, `bestMatchRating`, `scoutNotices`, `lastSeasonYearChecked`, `offersV7InitializedForDate`
  - Stage 8 persisted state: `seenScenarioIds`, `followUpQueue` (`scenarioId`, `dueDate`), `activeScenario` (`scenarioId`, `seed`, `chosenChoiceIndex`, `chosenOutcomeIndex`, `resultSummary`), `nextMatchSuccessMod` (`-15..+15`), `scenarioRolledForDate`
  - Prompt 11 persisted state: `customClub`, `clubWheelOptions`, `clubWheelCompleted`
  - Prompt 12 persisted state: `matchFeedSpeed` (`1` or `2`), plus enhanced `ActiveMatchState` (`phase`, `displayMinute`, `competitionName`, `teamName`, `opponentName`, `isStarterRole`, `formAtStart`, `energyAtStart`, `lastFeedMinute`, `nextFeedInterval`, `usedFeedLines`, `halfTimeChoice`, `extraEnergyCost`, `goalsScored`, `assists`, `tacklesWon`, `savesMade`, `momentRatingDeltas`, `scheduledBgGoals`)
  - Prompt 13 persisted state: `proCareer` (`ProCareerState?` storing `currentWeekOfMonth`, `contractClubId`, `loanClubId`, `contractEndYear`, `monthlyWage`, `role`, `isStarterInRotation`, `fitStartHistory`, `rivalInjuryWeeks`, `frozenOut`, `refusingToPlay`, `transferRequested`, `loanRecalledThisWindow`, `highestTierReached`, `proMatches`, `proStarts`, `proGoals`, `proAssists`, `proTrophies`, `clubHistory`, `inbox`, `activeWeekRun`, `careerEnded`, plus `MonthReport.isProReport`)
  - Prompt 14 persisted state: `trophies` (`List<TrophyEntry>`, newest first, storing `id`, `kind` [`TROPHY`/`MEDAL`], `tournamentName`, `monthYear`, `age`, `team`, `averageRating`) and `ActiveTournamentState.teamName`
- **Version upgrades:** `SaveMigrator` inspects raw JSON `schemaVersion` before full deserialization and applies ordered migration steps up to `CURRENT_SAVE_SCHEMA_VERSION` (`13`):
  - `v1 -> v2`: adds `rerollUsed = false`, `revealCompleted = true`.
  - `v2 -> v3`: does NOT change attributes; renames legacy skill IDs inside `player.specialSkills` (`natural_finisher -> clinical`, `aerial_predator -> sky_king`, `elasticity -> ankle_breaker`, `natural_leader -> born_leader`, `defensive_instinct -> mind_reader`) and keeps all other IDs.
  - `v3 -> v4`: adds `respinUsed = false` and `wheelAccepted = (player.academyTier != null)`.
  - `v4 -> v5`: adds default `trainingPlan` (`16` `Rest` slots, `Normal` intensities, no specialisation), empty `neglectStreaks`, `lastMonthReport = null`, `showingMonthReport = false`.
  - `v5 -> v6`: converts legacy `trainingPlan.slots` (`null` / `"GROUP"`) to `PlanSlot` objects (`{"type":"REST","group":null}` / `{"type":"TRAIN","group":"GROUP"}`) and seeds default Stage 6 fields (`recentMatchRatings`, `daysSinceLastMatch`, `schoolFractionCarry`, `tournamentsBlockedBySchool`, `activeJobId`, `jobOffers`, `tournamentOffers`, `activeTournament`, `activeTournamentMatch`, `activeMonthRun`, `bigMomentTimerEnabled`, `offersInitializedForDate`).
  - `v6 -> v7`: seeds default Stage 7 fields (`clubId = null`, `coachTrust = 50`, `teammateHarmony = 50`, `academyWarningActive = false`, `lastClubAgeGroup = null`, empty trial/offer/watchlist/notice lists and cooldown map, `signedProContract = null`, career stat counters at `0`). On load, `Stage7Engine.backfillClubIfNeeded` assigns a random club matching `player.nationalityId` and `player.academyTier` (`HIGH=A`, `MID=B`, `HOME_TEAM=C`, `NONE=null`).
  - `v7 -> v8`: seeds default Stage 8 fields (`seenScenarioIds = []`, `followUpQueue = []`, `activeScenario = null`, `nextMatchSuccessMod = 0`, `scenarioRolledForDate = null`).
  - `v8 -> v9`: splits legacy `player.name` at the first space into `firstName` and `lastName` (`""` for single-word names).
  - `v9 -> v10`: assigns `player.hometown` (random hometown from the player's nation if missing), `customClub = null`, `clubWheelOptions = []`, `clubWheelCompleted = wheelAccepted`.
  - `v10 -> v11`: adds `matchFeedSpeed = 1` and upgrades any open `ActiveMatchState` (`activeTournamentMatch`, `activeTrial.pendingMatch`, `activeMonthRun.pendingMatch`) with Prompt 12 live/pre-match/stat defaults (`phase = if (finished) "FINISHED" else "LIVE"`).
  - `v11 -> v12`: adds `proCareer = null` and `lastMonthReport.isProReport = false` (`MigrationV11ToV12`); saves with `signedProContract != null` continue seamlessly via `"Continue career"` on `ContractSummaryScreen`.
  - `v12 -> v13`: adds `trophies = []` (`MigrationV12ToV13`); past wins count only if already saved in `trophies` (never invented from legacy `totalTrophiesWon`).
  - Unsupported future versions, missing versions, malformed JSON, or failed domain validation return `SaveLoadResult.Corrupted`.
- **Atomic writes:** Saves write to a temporary file (`save.json.tmp`) before replacing `save.json`.
- **Damaged save protection:**
  - Never crash on a damaged save.
  - Never silently delete or overwrite a damaged `save.json`.
  - Replacing a damaged save requires explicit confirmation (`confirmOverwriteDamaged = true`) and creates a backup copy first (`save_damaged_backup_<timestamp>.json`) before writing the new save.

## 9. Stage Log

### Stage 1 — Foundation (Completed)
- Set app name to `Road to Pro` and permanent `applicationId` to `com.roadtopro.career`.
- Configured portrait-only manifest, custom adaptive launcher icon, dark navy + teal Material 3 theme, and bundled offline fonts.
- Added `app/src/main/assets/nations.json` with 8 nations (`id`, `name`, `countryCode`).
- Implemented pure Kotlin domain models and validation rules (no overall rating, no potential).
- Implemented versioned JSON save repository (`filesDir/save.json`) with migration pipeline, validation, atomic writes, and backup-before-replace protection for damaged files.
- Implemented Start screen, empty Create Player screen with back button, and empty Continue screen with back button.
- Added JUnit unit tests for domain validation, `nations.json` parsing, and save load/corrupted/backup protection.

### Stage 2 — Player Creation & Generation (Completed)
- Added `archetypes.json` and `special_skills.json` assets with exact descriptions and GK `natural_finisher` exclusion.
- Added `PlayerNameValidator`, `AttributeKey`/`AttributeGroup`, `Archetype`, `SpecialSkill`, and pure Kotlin `PlayerGenerator` (including reroll).
- Upgraded `SaveGame` to `schemaVersion = 2` with `rerollUsed` and `revealCompleted` plus `v1 -> v2` migration.
- Implemented Create Player screen (name validation, tap choosers for nationality and position, disabled Create until valid, overwrite confirmation on Create with backup for damaged saves).
- Implemented Reveal screen (tier + cash, exact skill descriptions, collapsed-by-default attribute groups, no hidden/overall values, single confirmed Reroll with immediate save, Continue to empty next screen).
- Added 10,000-player statistical unit test plus migration and asset-loading tests.

### Stage 3 — 35 Special Skills Upgrade (Completed; spin wheel moved to Stage 4)
- Replaced the 10 special skills in `special_skills.json` with all 35 skills (rarities `C`/`R`/`L`, fixed `bonuses`, stored-only `effectId`, plain descriptions, GK vs outfield eligibility).
- Updated `SpecialSkill` model with `SkillRarity`, `bonuses: Map<AttributeKey, Int>`, and nullable `effectId`.
- Updated `PlayerGenerator` to use `C=10, R=3, L=1` weights (×5 if any bonus attribute matches archetype keys) and fixed skill bonuses capped at `12` before rare rolls.
- Updated Reveal screen to display each skill's name, rarity badge (slate/teal/periwinkle — no orange/black), and description.
- Upgraded `SaveGame` to `schemaVersion = 3` with `v2 -> v3` skill ID rename migration leaving attributes untouched.
- Updated 10,000-player test for eligibility, rarity weighting, and caps.

### Stage 4 — Starting Spin Wheel (Completed)
- Added pure Kotlin `StartingWheel` with proportional slices (`HIGH` 10%, `MID` 25%, `HOME_TEAM` 35%, `NONE` 30%), exact top-pointer angle math, and single-respin state guards.
- Upgraded `SaveGame` to `schemaVersion = 4` with `respinUsed` and `wheelAccepted` plus `v3 -> v4` migration.
- Built lightweight dark-navy and teal Wheel screen (~3s decelerating spin, no sound, saves before animating, confirms one final respin, shows unaccepted saved results without re-animating).
- Replaced the empty Stage 3 screen with the Wheel screen; accepting opens the empty Stage 5 Career screen showing only player name and starting place.
- Added 10,000-spin odds/pointer unit test, single-respin guard test, and `v3 -> v4` migration tests.

### Stage 5 — Calendar, Monthly Planner, Training & Energy (Completed)
- Added `app/src/main/assets/injuries.json` with exact minor (`Twisted ankle`, `Bruised knee`, `Tight hamstring`, `Sore back`, `Bruised foot`) and major (`Torn hamstring`, `Broken foot`, `Knee ligament injury`) definitions.
- Added `app/src/main/assets/comments.json` with exact coach/self lines picked by priority `injury > tired > progress > no progress` (`NONE` uses self; others use coach).
- Confirmed rules implemented in pure Kotlin `MonthSimulator` and `GameCalendar` (`minSdk 24` safe):
  - Intensity per training group; new careers default to `16` `Rest`, all groups `Normal`, no specialisation.
  - All multipliers (`specialisation 1.25/0.85`, `NONE`/`HOME_TEAM` limits, skill boost `1.25`, red energy `0.7`) multiply together; at level `25` gains stop and `progress = 0.0`.
  - Neglect borrows `1` whole point when progress drops below `0.0` (floor `value = 1, progress = 0.0`). Any month with injured days pauses the neglect counter and causes **no** decay.
  - Each slot lasts `30/16` (`1.875`) days. After an injury, later slots count as `Rest` while `daysRemaining > 0`, reducing `daysRemaining` per passing slot and carrying into later months (`recurrenceCount` stays `0`).
  - Major injury removes `1` point from one random `Speed` or `Power and fitness` attribute **above `1`** (including `naturalFitness`).
  - Energy is recovered `+50` (max `100`) at month start; current energy before each slot drives gain penalty and injury risk; energy is clamped `0..100` after each slot; activities are interleaved evenly across the 16 slots.
- Upgraded `SaveGame` to `schemaVersion = 5` with `trainingPlan`, `neglectStreaks`, `lastMonthReport`, `showingMonthReport`, and token-streaming `MigrationV4ToV5`.
- Built `CareerScreen`, `PlannerScreen`, `AttributesScreen` (read-only collapsed groups, whole numbers only), and `MonthReportScreen`.
- Verified with `compile_applet` and `./gradlew :app:testDebugUnitTest` (35/35 tests passing, 0 skipped, 0 failures, 0 errors).
- 36-month balanced simulation (`14` training slots across 7 outfield groups + `2` Rest, `Normal` intensity, start avg `6.00`, `200` careers/tier):
  - `HIGH`: `8.91` avg (`8.87` limited, `8.94` unlimited), `1.94` avg injuries
  - `MID`: `8.58` avg (`8.38` limited, `8.78` unlimited), `1.76` avg injuries
  - `HOME_TEAM`: `7.54` avg (`7.14` limited, `7.94` unlimited), `1.92` avg injuries
  - `NONE`: `7.01` avg (`6.24` limited, `7.78` unlimited), `1.83` avg injuries

### Stage 6 — Street Matches, Tournaments, School, Money & Jobs (Completed)
- Added verbatim Stage 6 JSON assets under `app/src/main/assets/`: `moments.json` (54 moments across `ATT`/`DEF`/`MID`/`WIDE`/`GK`), `jobs.json` (14 jobs available in all 8 nations), and `tournaments.json` (5 tournament names + 5 commentary lines), plus Moshi asset repositories (`AssetStage6Repositories.kt`).
- Extended `MonthlyPlan` to `PlanSlot` (`REST`, `TRAIN`, `STREET_MATCH`, `INFORMAL_CHALLENGE`, `STUDY` under 18, `FRIENDS`, locked `JOB` slots) with `sanitizedForPosition(position, lockedJobSlots, age)` and `MonthlyPlan.fromGroups(...)`.
- Implemented pure Kotlin `MatchEngine` (deterministic seeded RNG keyed on saved `seed` + moment index so closing never rerolls): Poisson unbounded moment counts (`DEF`/`GK` reverse team/opp diff, red energy `×0.6`), no repeated moments within a match, background Poisson goals + half-time/full-time commentary, `Big Game` `+8%` in finals, rating start `6.0` (`±0.3`/`±1.0`, `H` risk `+0.2`, win/loss `±0.2`, stronger opp `+0.3`, clamped `1..10`), `+0.02` used attr gain on success and `+0.015` decisions/composure/concentration per match (all gains `×0.8` when happiness `< 40`), 50/50 tournament shootouts, and Stage 5 injury rules.
- Implemented `Stage6MonthCoordinator`: interactive month runner pausing cleanly on `STREET_MATCH` and `INFORMAL_CHALLENGE`, monthly `0–2` tournament offers (struggling + rep `10+` gets 20% local coach sponsor), tournament day modes (`Play fully` / `Play carefully` / `Rest`), `3×`/`1×` prizes, monthly `3–5` job offers from age `15` (`Tutor` requires school `70+`, `Kids' coach` gives `+0.05` leadership/mo), allowances (`R20`/`R80`/`R250`), `Fast Learner` (`4.5`/study slot), June/November report cards (`Good` `70+`, `Passing` `40–69`, `Struggling` `<40`), `<40 → 45` tournament block hysteresis, permanent stop of school decay/report cards/blocks at age `18`, and `90`-day form reset (`5,4,3,2,1` weights, displayed as word only).
- Active special skills now: `Fast Learner`, `Iron Joints`, `Quick Healer`, `Big Game` (all others remain stored-only).
- Upgraded `SaveGame` to `schemaVersion = 6` with `MigrationV5ToV6` converting legacy `trainingPlan.slots` (`null`/`"GROUP"`) into `PlanSlot` objects.
- Built/updated UI screens: `CareerScreen` (Form word, Money, Happiness, School hidden at `18+`, `Tournaments` & age-`15+` `Jobs` buttons, resume labels), `PlannerScreen` (Stage 6 activities + locked `Job · locked` slots), `MonthReportScreen` (finances, reputation, matches/challenges, June/Nov report card), `MatchScreen` (text-only commentary, score, minute, rating, choices with success % & risk, `Sim the rest`, optional `8s` big-moment timer off by default auto-picking safest on timeout), `TournamentScreen`, `JobsScreen`, and `InformalChallengeDialog`.
- Saves immediately after every single match moment, challenge pause/continue, tournament action, and job accept/quit.
- Verified with `compile_applet` (succeeded) and `./gradlew :app:testDebugUnitTest` (`44/44` tests passing, 0 skipped, 0 failures, 0 errors; no emulator/ADB available).

### Stage 7 — Scouting, Trials, Academy & First Pro Contract (Completed)
- Added `app/src/main/assets/clubs.json` with all 48 fictional clubs verbatim across all 8 nations (2 `A`, 2 `B`, 2 `C` per nation), `ClubRepository`, and `AssetClubRepository` (`AssetStage7Repositories.kt`).
- Added Stage 7 domain models (`Stage7Models.kt`) and pure Kotlin `Stage7Engine`:
  - **Club assignment & backfill:** Random nation-matched club matching `academyTier` (`HIGH=A`, `MID=B`, `HOME_TEAM=C`, `NONE=null`), including automatic backfill for old saves on load. Club level needed: `C = 3 + (age-12)*1.1`, `B = +1.5`, `A = +3.0`.
  - **Scouting:** Hidden visibility drops `2` in a month with no match. Tournament scout chance `vis/200 + 3%`, street match `vis/600`, `Scout Magnet` (`noticed_more`) `×1.5`. Origins in tournaments: own `80%`, neighbour `15%` (Europe `ENG/FRA/GER/ESP/ITA`, South America `BRA/ARG`, South Africa falls back to far), far `5%` (tournaments only). Judges `keyAvg + (lastFormRating - 6) + rep/20 + rand(-2..+2)` vs club level. Domestic pass gives a `2`-month trial invite; foreign under `18` adds to `foreignWatchlist` with `"We'll keep watching you"` and rechecks at `18`. Age `15` with no club and no invite grants one open `C` trial (`cost = R0`).
  - **Trials & Opportunities:** `0–3` open trials monthly (`R0–R100`). `3`-day trial flow: Day 1 match, Day 2 challenge (pass `7.5`, fail `5.0`), Day 3 match; `10` energy/day. Offer earned at avg `>= C 6.3 / B 6.8 / A 7.3`; rejection gives weakest archetype key reason (`"Your {attribute} needs work."`) + `6`-month cooldown per club.
  - **Academy:** Age groups `U13 (12)`, `U15 (13–14)`, `U16 (15)`, `U19 (16–19)`. `4` free `Normal` academy training slots per month (zero energy/injury cost, using `C=1.0 / B=1.25 / A=1.5`) per position group (`GK`: GK 2, Power 1, Mentality 1; `DEF`: Def 2, Power 1, Speed 1; `MID`: Pass 2, Ball ctrl 1, Mentality 1; `WIDE`: Speed 2, Ball ctrl 1, Pass 1; `ATT`: Att 2, Ball ctrl 1, Speed 1). `4` monthly league matches run inside `Play month` without using the 16 planner slots (`14` energy, `Normal` risk); selection score `keyAvg + trust/20 + formBonus(-1,0,1,2) - (2 if red)` vs `clubLevel + rand(-1..+2)`; coach may rest red-energy players; unselected has `30%` cameo (`1–2` moments).
  - **Trust, Harmony, June Review & Switch:** Coach trust `0..100` (start `50`; rating `7+` `+3`, `<5.5` `-3`, all-Rest skipped training `-5`, injured `-2`, recovered fit `+3`; new age group or `10%` yearly coach change resets to `40 + rep/5`). Harmony `0..100` (start `50`; `Friends` `+2`, big moment success `+1`). Every June review: `<30` warns, consecutive `<30` releases. Academy switches open in June only with `"Parents agreed"` confirmation.
  - **First Pro Contract:** Min age `17` (England) / `16` (others). Age `15` written promise (`keyAvg >= needed + 1` and `trust >= 55`, honoured if not released and `trust >= 45`). Monthly wages `C R3000 / B R12000 / A R40000`. `Accept`, `Ask for more` (`50%` `+15%`, `40%` unchanged, `10%` withdrawn; once per offer), `Wait`. Released at age `20` without a contract. Signing saves `"Version 1 complete"` `ContractSummary`, viewable anytime from `Continue` and `CareerScreen`.
- Upgraded `MatchEngine` (`cameoMaxMoments`, `bigMomentSuccesses`, `LEAGUE_MATCH`/`TRIAL_MATCH` `Normal` risk) and `Stage6MonthCoordinator` (free academy slots, league matches, scouting hooks, end-of-month lifecycle, career totals).
- Upgraded `SaveGame` to `schemaVersion = 7` with `MigrationV6ToV7` and Stage 7 DTOs in `JsonDtos.kt`.
- Added `OpportunitiesScreen.kt` and `ContractSummaryScreen.kt`; updated `CareerScreen.kt`, `MonthReportScreen.kt`, `MainViewModel.kt`, `MainActivity.kt`, and `strings.xml` (dark navy + teal, zero orange, zero pure black).
- Verified with `compile_applet` (succeeded) and `./gradlew :app:testDebugUnitTest` (`55/55` tests passing: `DomainAndSaveTest` 17, `Stage7Test` 10, `MonthSimulatorTest` 9, `Stage6Test` 8, `PlayerGeneratorTest` 4, `StartingWheelTest` 3, `ExampleRobolectricTest` 3, `ExampleUnitTest` 1; 0 skipped, 0 failures, 0 errors).
- Could not test: live emulator/on-device UI rendering, animation pacing, touch feel, or process-kill resume on hardware (no Android Emulator or ADB available in this container).

### Stage 8 — Career Scenarios (Completed)
- Implemented `Prompt_8_v2` verbatim in `app/src/main/assets/scenarios.json` (`45` main scenarios `s01–s45` + `10` follow-ups `f01–f10`), `ScenarioRepository`, and `AssetScenarioRepository` (`AssetStage8Repositories.kt`).
- Added Stage 8 domain models (`Stage8Models.kt`) with compact effect token parser and guaranteed-money-cost helper, plus pure Kotlin `Stage8Engine`:
  - **Trigger & queue:** Rolls at the start of `Play month` before energy recovery, decay, academy slots, planner slots, or league matches; pauses and saves immediately so closing resumes on it. Stops once a pro contract is signed. At most one scenario per month: earliest eligible due follow-up (`3–9` months random delay) beats the `25%` monthly chance; ineligible follow-ups stay queued waiting.
  - **Conditions:** `ANY`, `NO_CLUB`, `CLUB`, `JOB` (`age >= 15 && activeJobId != null`), `SCHOOL` (`age < 18`). Each scenario fires once per career (`seenScenarioIds`).
  - **No rerolls & hidden odds:** Choices never show odds or effects beforehand. Outcomes roll deterministically from `ActiveScenarioState.seed` and save immediately before displaying a plain factual summary (omitting `T`/`A` when there is no club). Calling `resolveChoice` again is a no-op.
  - **Money & effects:** If every outcome of a choice costs money, it is disabled unless affordable (`"Not enough money"`); otherwise allowed and clamped at `0`. `F` stacks within `-15..+15`, applies to every moment of the single next match (street, tournament, league, or trial), and clears when that match starts. Attribute progress adds directly (carrying whole points up to `25`); `injury` rolls a random minor injury from `injuries.json` respecting `Quick Healer`; `trialA/B/C` adds free `R0`, 2-month nation-matched invites via `Stage7Engine.createScenarioTrialInvite`.
- Upgraded `SaveGame` to `schemaVersion = 8` with `MigrationV7ToV8`, added `ScenarioScreen` (dark navy + teal, no orange, no pure black), updated `CareerScreen` (`Resume scenario`), `MainViewModel`, `MainActivity`, `MatchEngine`, `Stage6MonthCoordinator`, `Stage7Engine`, `JsonDtos`, and `strings.xml`.
- Verified with `compile_applet` (succeeded) and `./gradlew :app:testDebugUnitTest` (`64/64` tests passing: `DomainAndSaveTest` 18, `Stage7Test` 10, `MonthSimulatorTest` 9, `Stage6Test` 8, `Stage8Test` 8, `PlayerGeneratorTest` 4, `StartingWheelTest` 3, `ExampleRobolectricTest` 3, `ExampleUnitTest` 1; 0 skipped, 0 failures, 0 errors).
- Could not test: live emulator/on-device UI rendering, layout spacing, touch interactions, or hardware process-kill/resume on `ScenarioScreen` (no Android Emulator or ADB available in this container).

### Polish Update — Skill Reveal, Archetype Popup, Countries/Flags, Split Name & Wheel (Completed)
- **Skill Reveal (`SkillRevealScreen`, `AppRoute.SKILL_REVEAL`):** Plays right after `Create` and `Reroll` (after the roll is already saved; never changes the roll). Shows `"0, 1 or 2 skills"` landing on the saved count; with `0`, shows `"No special skill. Yours will be earned."`; with `1` or `2`, plays one card reel per skill cycling eligible position skill names, slowing over `2` seconds, and landing on the saved skill with rarity badge and bonus summary. Includes an always-visible `Skip` button.
- **Archetype Info Popup & Descriptions:** Added Prompt 9/10 `description` (with `"Boosts ..."`) to all 29 archetypes in `archetypes.json` (`Archetype.description`). On `RevealScreen`, shows only the archetype name with a small info icon (`48.dp` touch target) opening a popup dialog with the description and `"Boosts ..."` text (replaces always-visible archetype text).
- **Boosted Attribute Markers:** Inside **opened** attribute groups on `RevealScreen`, shows a small key (`Archetype` teal dot, `Special skill` star), marking archetype key attributes with a teal dot and skill-boosted attributes with a star.
- **Nations, Flags, Clubs & Neighbours:** Added `flagEmoji` to all 12 nations in `nations.json` (`Nation.displayWithFlag`), shown in the nationality chooser and on `RevealScreen`. Added Portugal, Netherlands, Nigeria, and Ghana with 6 clubs each (2 `A`, 2 `B`, 2 `C` in exact order; `72` clubs total in `clubs.json`). Added symmetrical neighbour rules (`portugal <-> spain`; `netherlands <-> england, germany, france`; `nigeria <-> ghana`; `south_africa` remains empty).
- **Wheel Polish:** Kept wheel slice percentage labels upright (drawn outside the canvas rotation transform) and larger (`16.dp`), lightened `WheelNoneBg` (`#334E68`) and `WheelHomeBg` (`#1D4E78`) for clear contrast against `NavySurface`, and added borders to legend dots so `"No academy"` is clearly visible.
- **Split Name & `schemaVersion = 9`:** Replaced single `Name` input with required `First name` and `Last name` (`1–20` chars each, same allowed characters via `PlayerNameValidator.validatePart`). `Player` stores `firstName` + `lastName` with computed `name` so full names appear everywhere. Added `MigrationV8ToV9` splitting legacy `player.name` at the first space (`""` last name for single-word legacy names).
- **Verification:** `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **`71/71`** (`DomainAndSaveTest` 18, `Stage7Test` 10, `MonthSimulatorTest` 9, `Stage6Test` 8, `Stage8Test` 8, `Prompt9And10Test` 7, `PlayerGeneratorTest` 4, `StartingWheelTest` 3, `ExampleRobolectricTest` 3, `ExampleUnitTest` 1; 0 skipped, 0 failures, 0 errors).
- **Could not test:** Live emulator/on-device rendering of the skill reveal animation timing, upright wheel label appearance, flag emoji glyph rendering, legend dot contrast, archetype popup feel, or touch targets (no Android Emulator or ADB available in this container).

### Prompt 11 Update — Hometowns, English Clubs & Club Wheel (Completed)
- **Hometowns (`nations.json`, `NationHometowns`, `CreatePlayerScreen`):** Added exact hometown lists for all 12 nations. Added required `"Hometown"` tap chooser right after Nationality on `CreatePlayerScreen` (disabled until a country is chosen; changing country clears it).
- **English Clubs (`clubs.json`, `ClubDefinition`):** Kept the 11 other nations' 6 clubs unchanged (`localCity = null`, `legacy = false`) and kept England's 2 `C` clubs (`eng_elm_park`, `eng_harbour_athletic`). Replaced active English `A`/`B` clubs with **20 Premier League (`A`)**, **24 Championship (`B`, `midGroup = 1`)**, and **24 League One (`B`, `midGroup = 2`, `levelOffset = 1.0`, i.e., `B minus 0.5`)**, each with exact `localCity` tags (`136` active clubs, `4` legacy fictional English A/B clubs kept hidden with `legacy = true` so old saves still resolve).
- **Club Wheel (`ClubWheel.kt`, `ClubWheelScreen.kt`, `AppRoute.CLUB_WHEEL`):** Runs after the first wheel is accepted:
  - `HIGH`: all active `A` clubs of that country. `MID`: England rolls `65%` Championship (`midGroup = 1`) or `35%` League One (`midGroup = 2`); other nations use their `B` clubs.
  - Draws up to `8` distinct clubs weighted `4` (local) vs `1` (non-local) without replacement; proportional slice sizes; spins once using those exact weights (no respin).
  - Upright `16.dp` bold slice numbers (`1`–`N`) drawn outside rotation, dark navy + teal palette (no orange, no pure black), fixed top pointer at `270°`, legend mapping slice numbers to full club names, subtle `Local` badge, and exact `%`.
  - Saves `clubWheelOptions` and winning `clubId` **before** animating; closing resumes on the saved result without re-rolling or re-animating.
  - `HOME_TEAM`: skips spinning and creates a custom `C`-tier club `"{Hometown} "` + random `Rovers`, `United`, `Athletic`, or `Youth` stored in `SaveGame.customClub` (treated as the player's own `C` club everywhere via `Stage7Engine.getClub(save)`).
  - `NONE`: no spin, no club, routes directly to Career.
- **Active Club & League One Integration:** All scouting rolls, open trials, scenario invites, and starting-club assignments strictly filter `!club.legacy`. `Stage7Engine.clubLevel(age, club)` uses `club.effectiveLevelOffset` so League One uses `1.0` instead of `1.5`. `Stage6MonthCoordinator` and `MainViewModel` resolve the active club via `getClub(save)`. Switching academies, signing a pro contract for another club, or release clears `customClub`. `backfillClubIfNeeded` skips saves still awaiting the club wheel.
- **Save `schemaVersion = 10` (`MigrationV9ToV10`):** Adds `player.hometown` (random hometown from the player's nation list for old saves), `customClub = null`, `clubWheelOptions = []`, and `clubWheelCompleted = wheelAccepted` so old saves keep their current club and skip the club wheel.
- **Defaults Applied:** League One `B minus 0.5` adjusts `levelOffset` (`1.0` vs `1.5`) while keeping `B` trial threshold (`6.8`), academy training multiplier (`1.25`), and pro wage (`R12,000`). Legacy English A/B clubs remain hidden (`legacy = true`) for old-save resolution only. Non-wheel English `MID` starting-club assignment also uses the `65%`/`35%` split; scouting/open trials/invites draw from both groups.
- **Verification:** `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **`78/78`** (`DomainAndSaveTest` 18, `Stage7Test` 10, `MonthSimulatorTest` 9, `Stage6Test` 8, `Stage8Test` 8, `Prompt11Test` 7, `Prompt9And10Test` 7, `PlayerGeneratorTest` 4, `StartingWheelTest` 3, `ExampleRobolectricTest` 3, `ExampleUnitTest` 1; 0 skipped, 0 failures, 0 errors).
- **Could not test:** Live emulator/on-device rendering of the Hometown chooser, `ClubWheelScreen` spin animation timing, upright slice numbers and legend layout on small screens, `HOME_TEAM` confirmation card visual polish, or hardware process-kill/resume mid-animation (no Android Emulator or ADB available in this container).

### Prompt 12 Update — Match Experience (Completed)
- **Scope:** Improves match experience only while keeping existing odds, ratings, `moments.json`, saves, and no-reroll behaviour intact.
- **1. Pre-Match (`MatchPhase.PRE_MATCH`):**
  - Displays competition name, both teams, opponent strength comparison (`"Stronger opponent"`, `"Even opponent"`, `"Weaker opponent"` where `"Even"` means `|teamStrength - opponentStrength| <= 1`), player role (`"Starter"` or `"Cameo"`), current form, energy, and `"Kick off"` button.
  - Street matches: `"{Hometown} Street XI"` vs random `"Northside XI"`, `"Eastside XI"`, `"Southside XI"`, or `"Westside XI"`.
  - Tournaments: same team naming (`"{Hometown} Street XI"` vs random `"Northside/Eastside/Southside/Westside XI"`), with the tournament name shown as the competition.
  - League matches: player's club vs domestic opponent club (`"Academy League"`). Trial matches: `"{Club} Trial XI"` vs regional opponent (`"Trial · Day X"`).
- **2. Live Feed (`MatchPhase.LIVE`):**
  - Minute ticks forward `1..90` with `1x` (`250 ms` per match minute) / `2x` (`125 ms` per match minute) speed toggle and existing `"Sim the rest"`, pausing automatically at moments and half time. Kept light for a 4 GB RAM tablet (writes to `save.json` only on phase transitions, feed/goal additions, active moment pauses, or leaving the match screen).
  - Adds a feed commentary line every `6–10` minutes with zero repeats in a match:
    - *Even:* `"A scrappy spell in midfield."`, `"Both sides probing."`, `"A throw-in deep in their half."`, `"The tempo drops."`, `"Bodies flying into tackles."`, `"The crowd wants more."`
    - *Team on top* (`teamGoals > oppGoals`, or tied with `teamStrength - opponentStrength > 1`): `"Your side keeps the ball well."`, `"Wave after wave of attacks."`, `"A corner comes to nothing."`, `"Their keeper is busy."`
    - *Under pressure* (`teamGoals < oppGoals`, or tied with `opponentStrength - teamStrength > 1`): `"They pin your side back."`, `"A shot flies just wide."`, `"Your defence holds, just."`, `"Your keeper shouts for help."`
- **3. Moment Context Line:**
  - Single line above a moment when applicable, by strict priority (`final > losing > level > one goal ahead`; late-game conditions apply from minute `75` onward):
    1. Final: `"A final. Everyone is watching."`
    2. Losing from minute `75`: `"Your side needs you."`
    3. Level from minute `75`: `"All level, time running out."`
    4. One goal ahead from minute `75`: `"Hold your nerve."`
- **4. Moment Chains:**
  - After a successful small attacking moment (`ATT`, `WIDE`, `MID` only), `30%` chance to lead straight into an unused big moment from the same position group.
  - For `DEF` and `GK`: after a failed small moment, `30%` chance to lead straight into an unused big moment from the same position group.
- **5. Half Time (`MatchPhase.HALF_TIME`):**
  - Pauses at `45'` showing score and rating with one second-half choice:
    - `"Take risks"`: `H`-risk choices `+5%`, `L`-risk `-5%`.
    - `"Play safe"`: `L`-risk `+5%`, `H`-risk `-5%`.
    - `"Work harder"`: about `20%` more second-half moments (deterministic Poisson draw of unused moments), and subtracts `5` extra energy at full time.
- **6. Full Time (`MatchPhase.FINISHED`):**
  - Displays score, rating, `"Player of the match"` badge when `rating >= 8.0`, a moment-by-moment rating list showing each moment's `+` or `-` delta, goals, assists, tackles won (outfield, counting successful defending/tackling moments) or saves (GK, counting successful save moments).
  - Any successful big `"Square it"`, `"Thread it"`, `"Pull back"`, or `"Whip it"` choice that scores counts as an **assist**, not a goal.
- **7. Save & Verification:**
  - Save bumped to `schemaVersion = 11` with `MigrationV10ToV11` upgrading open legacy matches cleanly (`matchFeedSpeed = 1`).
  - `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **`86/86`** (`DomainAndSaveTest` 18, `Stage7Test` 10, `MonthSimulatorTest` 9, `Prompt12Test` 8, `Stage6Test` 8, `Stage8Test` 8, `Prompt11Test` 7, `Prompt9And10Test` 7, `PlayerGeneratorTest` 4, `StartingWheelTest` 3, `ExampleRobolectricTest` 3, `ExampleUnitTest` 1; 0 skipped, 0 failures, 0 errors).
  - **Could not test:** Live emulator/on-device rendering of `MatchScreen` phases, `1x`/`2x` live minute pacing feel on a `4 GB` RAM tablet, commentary auto-scroll / full-time `LazyColumn` scroll feel, or hardware process-kill/resume mid-live-feed (no Android Emulator or ADB available in this container).

### Prompt 13 Update — Senior Pro Career (to Age 23) (Completed)
- **Transition & Scope (`ProCareerEngine`, `ProCareerModels.kt`):**
  - Replaces `"Version 1 complete"` on `ContractSummaryScreen` with `"Continue career"` up to the end of the season (`end of May`) in which the player turns `23`, when `proCareer.careerEnded = true` and the full **Career Summary** screen unlocks.
  - Signing a pro contract stops youth tournaments, jobs, allowance, school, trials, and Stage 8 youth scenarios; `PlannerScreen` enters `isProMode` (`4` weekly slots, hiding `STREET_MATCH`, `STUDY`, and `JOB`).
- **Calendar, Scaling & Energy (`ProCareerEngine`):**
  - **Aug–May:** `1` turn = `1` week (`4` weeks/month, `4` planner slots/week, `1` league match/week via `PRO_LEAGUE_MATCH`). Weekly energy recovery is `+25` (cap `100`), match energy cost stays `14` (plus `5` extra on `"Work harder"`), wages pay `monthlyWage / 4` per week, happiness carries `-0.75/week`, `7/8` inactivity days/week, and the `12`-week neglect streak pauses while injured.
  - **June & July:** `1` off-season turn each (`16` planner slots = `4×` weekly plan, `+50` energy recovery, full `monthlyWage`, `0` matches). Age increments every **January**; **January** and **July** are transfer windows.
- **Divisions, Selection, Role & Trust:**
  - Pro division levels and wages: `A = 15 (R40,000/mo)`, `B = 12 (R12,000/mo)`, `England League One = 11 (R8,000/mo)`, `C = 8 (R3,000/mo)`, with random opponent `-1..+1`.
  - Squad selection compares `keyAvg + trust/20 + form(-1,0,1,2) - (2 if red)` against `clubLevel + rand(-1..+2)` (`+3` edge while rival is injured; `4%/week` rival injury for `2–8` weeks). Starts if `>= rival`, `35%` cameo (`1–2` moments) if within `2` below, otherwise unused (`0` moments).
  - Roles (`Starter 70%+`, `Rotation 40–69%`, `Backup 10–39%`, `Youth < 10%`) recompute monthly from the last `8` fit weeks' start rate.
  - Coach trust (`0..100`): match rating `>= 7.0` gives `+3`, `< 5.5` gives `-3`, injured weeks `-1`, fit recovery `+2`, `< 20` freezes out (`"You are not in my plans."`); `25%` off-season manager change resets trust to `40 + rep/5`.
- **Loans, Transfers, Renewals & Free Agency (`MessagesScreen`):**
  - `CareerScreen` adapts in pro mode to show Club (and parent club while on loan, or `"Free agent"`), Division, Role, Contract ends June YYYY, current Week/Month period, and `Messages` button with unread badge.
  - `MessagesScreen` houses Coach trust, Role, Transfer window status, `Request loan` (`Youth`/`Backup` `80%`, `Rotation` `30%`, `Starter` `0%`; trust `-3` / `-8` if refused; `1–3` offers 1 level lower until May; parent recall on injury or `50%` in Jan if `avg >= 7.3`), `Request transfer` (`trust -10`, `+30%` acceptance), `Refuse to play` (`rep -5`, `+20%` acceptance, unused until window), and actionable Offer cards (`Accept`/`Decline`, accepting withdraws others; unaccepted offers expire when the window closes).
  - Contract renewals are offered in May of the final contract year when `trust >= 45`. Unrenewed contracts expire after June into July **Free Agency** (`1–3` monthly offers at/below `keyAvg`, with `C`-level fallback).
- **Save & Verification:**
  - Save bumped to `schemaVersion = 12` with `MigrationV11ToV12` (`proCareer = null`, `isProReport = false`).
  - `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **`92/92`** (`DomainAndSaveTest` 18, `Stage7Test` 10, `MonthSimulatorTest` 9, `Prompt12Test` 8, `Stage6Test` 8, `Stage8Test` 8, `Prompt11Test` 7, `Prompt9And10Test` 7, `Prompt13Test` 6, `PlayerGeneratorTest` 4, `StartingWheelTest` 3, `ExampleRobolectricTest` 3, `ExampleUnitTest` 1; 0 skipped, 0 failures, 0 errors).
  - 100-career simulation (first contract to age 23): `STARTER = 87`, `ROTATION = 6`, `BACKUP = 4`, `YOUTH = 3`; highest levels reached `{15: 3, 12: 38, 11: 15, 8: 44}`; average `190.53` matches, `145.08` goals, `38` free-agency signings.
  - **Could not test:** Live emulator/on-device rendering, scrolling, and touch interaction across `CareerScreen` (pro mode), `MessagesScreen`, `PlannerScreen` (`4`-slot pro mode), and age-23 `ContractSummaryScreen` (no Android Emulator or ADB available in this container).

### Prompt 14 Update — Trophy Cabinet & Tournament Academy Eligibility (Completed)
- **Trophies & Medals (`TrophyEntry`, `TrophyKind`, `TrophyCabinetScreen`):**
  - Winning a tournament final adds a `TROPHY` (`TrophyEntry`) with `tournamentName`, `monthYear`, `age`, `team` (`"{Hometown} Street XI"`), and `averageRating` (or `null` if all days rested).
  - Losing a tournament final (runner-up) adds a `MEDAL` (`TrophyEntry`) with the same fields (`totalTrophiesWon` still counts tournament wins only).
  - No `"Player of the tournament"` award yet (deferred to Prompt 15 with simulated rivals).
  - `CareerScreen` includes a `"Trophies"` button both before and after turning pro, opening `TrophyCabinetScreen` (`AppRoute.TROPHIES`) listed newest first, or `"No trophies yet"` when empty, with simple dark navy and teal cup and medal icons.
  - Past wins before `schemaVersion = 13` are never invented from `totalTrophiesWon`.
- **Tournament Academy Eligibility & Sneaking In (`Stage6MonthCoordinator`, `TournamentScreen`):**
  - Players without an academy (`NONE`) and home-based players (`HOME_TEAM` / tier `C`) enter tournaments freely.
  - `MID` and `HIGH` academy players require coach permission: allowed when `coachTrust >= 40` and `EnergyBand.fromEnergy(energy) != RED`; otherwise the refusal reason is shown.
  - When denied only by coach permission (not injured, school-blocked, active tournament, pro, or short on money/sponsor), `MID`/`HIGH` players may choose `"Sneak in"` (even with red energy):
    - `35%` chance of being caught: blocked from that tournament offer, `coachTrust` drops `12` (clamped `0..100`), and no entry fee is charged.
    - `65%` chance not caught: pays and enters normally, playing with actual energy (including red-energy effects and injury risk).
  - No new tournaments are offered or enterable after signing a pro contract.
- **Save Migration & Verification:**
  - `CURRENT_SAVE_SCHEMA_VERSION = 13` with `MigrationV12ToV13` adding `trophies = []` and preserving `totalTrophiesWon` without inventing entries.
  - `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **`100/100`** (`DomainAndSaveTest` 18, `Stage7Test` 10, `MonthSimulatorTest` 9, `Prompt12Test` 8, `Stage6Test` 8, `Stage8Test` 8, `Prompt11Test` 7, `Prompt9And10Test` 7, `Prompt13Test` 6, `Prompt14Test` 6, `PlayerGeneratorTest` 4, `ExampleRobolectricTest` 3, `StartingWheelTest` 3, `MomentGeneratorTest` 2, `ExampleUnitTest` 1; 0 skipped, 0 failures, 0 errors).
  - **Could not test:** Live emulator/on-device visual rendering, layout, custom Cup/Medal Canvas icons, and tap flows across `CareerScreen`, `TrophyCabinetScreen`, and `TournamentScreen` sneak-in UI (no Android Emulator or ADB available in this container).

### Prompts 15–17 Update — Academy League Hub, Tournament History, Rivals & Individual Awards (Completed)
- **Academy League Hub (Prompt 15 — `LeagueAndRivalsEngine`, `Stage6MonthCoordinator`, `LeagueScreen`):**
  - 6-club league per nation: player's club (including `HOME_TEAM` clubs) + 5 other active clubs from the same nation (same tier first, then nearest tiers).
  - Circle-method round-robin schedule across 4 cycles: **20 matches per club**, **4 per month**, **2 home and 2 away per opponent**, **60 total fixtures**. Active seasons run **Jan–May** and **Jul–Nov** with **no league matches in June or December** (June reviews stay).
  - Replaces the old random academy match schedule. When injured, rested, or unselected, the player's team still plays and other league ties resolve without fabricating user stats.
  - Club switches, academy release, and signing a pro contract clear active `leagueSeason` (keeping `lastCompletedLeagueSeason`).
  - `LeagueScreen` (from `"League"` button on `CareerScreen`, hidden for clubless or pro players) renders one tab at a time: **Table** (P/W/D/L/GF/GA/GD/Pts 3/1/0, last 5, sorted by points DESC, GD DESC, GF DESC, name ASC, user club highlighted), **Fixtures** (grouped by month; tap played match for scorers, assists & ratings), **Stats** (top 10 scorers, assisters, avg ratings 5+ matches, tackles, saves, clean sheets; tap player for season card), **My stats** (apps, starts, goals, assists, tackles, saves, rating, form), plus **Awards race** button.
- **Tournament History (Prompt 16 — `TournamentHistoryScreen`):**
  - Saves each entered tournament when it ends for the player: name, month/year, age, team, final position (`Winner`, `Runner-up`, or knockout round), entry fee, prize, every match/score including shootouts, and player stats.
  - If knocked out or withdrawn injured, remaining rounds simulate automatically so a champion, final score, award winners, and top 5 scorers/assisters are always recorded.
  - `TournamentHistoryScreen` (from `"History"` button on `TournamentScreen`) shows a summary line (`played`, `won`, `runners-up`, `goals`, `assists`), newest-first list, and hidden-until-tapped 4-tab details (`Results`, `My team`, `Top`, `My stats`) plus **Awards race**.
  - Never invents legacy history. Keeps at most **100** detailed records, dropping oldest details while preserving `tournamentHistoryTotals` and trophies.
- **Simulated Rivals & Individual Awards (Prompt 17 — `Stage15Models.kt`, `AwardsRaceDialog`):**
  - Named 11-player squads (`GK, CB, CB, LB, RB, CDM, CM, CAM, LM, RM, ST`) at the player's age with strength `teamLevel -2..+3` drawn from the 16×16 prompt first/last name lists (including multi-word surname `De Vries`).
  - Every league and tournament match produces scorers, assists, tackles, saves, and ratings with exact goal totals (`homeScorers.size == homeGoals`, `awayScorers.size == awayGoals`). Results and rivals persist deterministically and never reroll.
  - Replaces fixed targets (including Prompt 14's `7.5` rule). **Tournament awards** (min `2` matches): `Golden Boot`, `Playmaker`, `Golden Glove` (GK saves), `Best Defender` (DEF tackles), `Player of the Tournament`. **Season awards** (min `10` matches): `Top Scorer`, `Top Assists`, `Golden Glove`, `Player of the Season`, and `Young Player` (pro `<21`). Ties break by fewer matches played, then higher average rating, then name ASC.
  - `"Awards race"` dialog shows the top 5 per category with user rows highlighted in teal; user-won awards are added to the trophy cabinet as `TrophyKind.AWARD` with a teal star icon.
- **Save Migration & Verification:**
  - `CURRENT_SAVE_SCHEMA_VERSION = 14` with `MigrationV13ToV14` adding `leagueSeason = null`, `lastCompletedLeagueSeason = null`, `tournamentHistory = []`, and zeroed `tournamentHistoryTotals`. Uses `StatEntry` instead of `kotlin.Pair` for Moshi codegen compatibility.
  - `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **`106/106`** (0 skipped, 0 failures, 0 errors), including `Prompt15To17Test` covering 6-club schedule/2H2A/no break months, rival name lists, table math/goal totals/no rerolls, awards min matches/tie-breakers, knockout remaining-round simulation/100-record cap, and `v13 -> v14` migration + Moshi round-trip.
  - **Could not test:** Live emulator/on-device rendering, scrolling, tablet frame rate on a 4 GB device, horizontal table scroll feel, and tap flows across `LeagueScreen`, `TournamentHistoryScreen`, `AwardsRaceDialog`, and `TrophyCabinetScreen` (no Android Emulator or ADB available in this container).

### Reconciliation Update — Reconnect Prompts 15–17 with Tally/Season History (Completed, `schemaVersion = 15`)
- Reconnected Prompt 15–17 (`leagueSeason`, `lastCompletedLeagueSeason`, `tournamentHistory`, `tournamentHistoryTotals`, `LeagueAndRivalsEngine`, awards & history caps) while keeping the newer `monthTally`, `seasonTally`, `careerTally`, and `seasonHistory` changes intact.
- `MigrationV14ToV15` idempotently upgrades both older save layouts (`v13` with tallies and `v14` with Prompt 15–17 league/history) without deleting saves or inventing past results.
- Verified with `compile_applet` and `./gradlew :app:testDebugUnitTest` (including dual-layout migration tests in `Prompt15To17Test`).

### Prompt 21 Update — Relationships (Completed, `schemaVersion = 16`)
- **Confirmed User Answers Recorded:**
  1. Relatives show by role only (`Mom`, `Dad`, `Granny`, `Grandpa`, `Aunt`, `Uncle`, `Guardian`). Family, friends, and youth head coach start at `60`; new club coaches/teammates start at `50`; best friend persists and keeps bond across club switches.
  2. `Spend time` is a planner slot: one person per slot, `2` energy, available in both youth and pro (`+6` bond).
  3. Monthly decay applies in pro too: family `-1` without a `Rest` slot or `Spend time` with family; friends `-2` without a `Friends` slot or `Spend time`; partner `-3` without a `Friends` slot or `Spend time` (leaves below `15`).
  4. Under-18 family block on club switch/transfer (`5%` Close, `15%` Good/Neutral, `50%` Strained) removes **that offer only**; other offers can arrive next window.
  5. Head coach (from age `15`) gives first-team training (`+5%` gains) and bench flavor from `16` at `50+`, with **no senior appearance before pro**. Signing pro for his club transfers his bond to manager trust (`coachTrust`); signing for another club uses `50` (legacy/no-head-coach saves preserve existing `coachTrust`).
- **People, Effects & Screen (`RelationshipModels.kt`, `RelationshipsEngine.kt`, `RelationshipsScreen.kt`):**
  - Family odds: Mom & Dad `55%`, one parent `25%` (`50/50`), Grandparent `10%` (`50/50`), Aunt or Uncle `8%` (`50/50`), Guardian `2%`.
  - Named contacts drawn from Prompt 15's 16×16 first/last name lists. Bars: `70+` Close, `50–69` Good, `30–49` Neutral, `<30` Strained.
  - Effects: Family avg Close slows happiness loss by `1`/mo, heals injuries `10%` faster, `10%`/mo chance they pay a tournament fee; Strained halves allowance and applies `-2` extra happiness/mo. Partner (`18+`, rep `20+`, `10%`/mo) gives `+2` happiness/mo when Close. Teammate mentor Close gives `+10%` mentality training gains. Agent signed takes `5%` wage cut and grants `+5%` offer bonus (`+10%` total when Close).
  - `"Relationships"` button on `CareerScreen` (youth & pro) opens grouped list (bar + word; details on tap only). `Family: {summary}` appears on `AttributesScreen`.
- **Save Migration & Verification:** `CURRENT_SAVE_SCHEMA_VERSION = 16` with `MigrationV15ToV16` (`familyRolled = false`, rolled once on load/new career). Unit tests in `Prompt21Test` cover odds, roles-only labels, starting bonds, best-friend persistence, `Spend time`, decay/breakup, family block removing only that offer, head coach rules, agent bonus stacking, and `v15 -> v16` migration.

### Prompt 22 Update — Inbox (Completed, `schemaVersion = 17`)
- **Confirmed User Answers Recorded:**
  6. Paid sponsor formula is `round(2000 * (reputation / 40))` whole rand, `12` months, one at a time. Agents are **dismissible** from Inbox; signed agent (`+5%`) + Agent Close (`+5%`) stack to **`+10%`** max offer bonus (with `5%` wage cut).
  7. Monthly non-offer cap is **6**, prioritised strictly: **doctor, fitness, coach, school, team news, then social**. Unanswered offers within `1` month of expiry pop up **once** before playing on with **`Accept`, `Decline`, or `Later`**.
  8. Save schema bumped to `17` with `MigrationV16ToV17`.
- **Screen & Engine (`InboxModels.kt`, `InboxEngine.kt`, `InboxScreen.kt`):**
  - Single `"Inbox"` button with unread badge on `CareerScreen` for both youth and pro.
  - Tabs: **Personal** (family, friends, partner, teammates, school report cards) and **Professional** (coaches, fitness, doctor, scouts, clubs, sponsors, agent, team news; no national call-ups). Newest first.
  - Existing trial invites, academy offers, pro contract, loan, and transfer offers surface inside Inbox with their original rules and zero duplicates.
  - Non-offers clear after `6` months; unanswered offers stay until expiry. Replies are saved permanently so nothing ever rerolls.
  - Messages implemented verbatim: Family (`20%`/mo, school line `<18` only), Family Strained, Friend (`20%`/mo), Partner (`25%`/mo), Teammate extra session, School report cards, Academy coach selection, Head coach first notice (once), Fitness (`energy < 30`), Doctor (injury / cleared), Team news, Free boots sponsor (once, age `15+`, rep `30+`), Paid sponsor (`10%`/mo, age `18+`, rep `40+`, Negotiate `50% +20% / 40% same / 10% withdrawn`), and Pro Agent offer (`10%`/mo).
- **Could not test (Prompts 21 & 22):** Live emulator/on-device visual rendering, tab switching, `Spend time` person picker modal, `RelationshipsScreen` expand/collapse animation, `InboxScreen` scroll performance on a `4 GB` RAM tablet, and hardware process-kill/resume (no Android Emulator or ADB available in this container).

### Maintenance Update — BackHandler Safety, Save Mutex/Cache & Pro rivalLevel Tuning (Completed)
- **BackHandler Audit & Safety Fixes:** Every screen except `StartScreen` already had a `BackHandler` (including `MonthReportScreen` calling `onContinue` and `TournamentHistoryScreen` closing detail view before leaving; open Compose dialogs intercept back via `onDismissRequest` first). Tightened three cases so back never skips or chooses an action:
  - `SkillRevealScreen.kt`: changed `BackHandler(onBack = onFinished)` to `BackHandler(onBack = {})` so back does not skip the reveal animation.
  - `ContractSummaryScreen.kt`: changed `BackHandler(onBack = primaryAction)` to `BackHandler(onBack = onBackToCareer)` so back does not trigger `Continue career` / mutate `introCompleted`.
  - `OpportunitiesScreen.kt`: changed the Day 2 trial challenge `AlertDialog` `onDismissRequest` to `{}` so back does not auto-acknowledge the trial day.
- **Save Repository Mutex & Valid-State Cache (`JsonFileSaveRepository.kt`):**
  - Added a single FIFO `Mutex` (`ioMutex`) acquired **before** switching to `ioDispatcher` on both `loadSave()` and `writeSave(...)`, preserving atomic temp-file writes and damaged-save backups.
  - Added in-memory `knownFileValid` caching (set `true` after a valid `loadSave()` or successful `writeSave()`, reset to `false` on non-valid loads or failed writes) so repeated writes skip re-parsing the old save when known valid, while still re-checking, requiring confirmation, and backing up damaged saves when unknown or after a failed write.
  - Added `JsonFileSaveRepositoryTest.kt` (5 tests covering 40 rapid writes ending with the last loaded, unknown damaged-save confirmation/backup, cache-after-load, cache-after-write, and cache-reset-after-failed-write).
- **Pro Career `rivalLevel` Tuning (`ProCareerEngine.kt`):**
  - Changed `rivalLevel` from `clubLvl + matchRng.nextInt(-1, 3)` (`-1..+2`) to `clubLvl + matchRng.nextInt(1, 5)` (`+1..+4`).
  - 100-career simulation (`Prompt13Test`): **`STARTER = 53`** (target `50–65` **met**), `ROTATION = 6`, `BACKUP = 30`, `YOUTH = 11`; highest levels `{15: 5, 12: 34, 11: 18, 8: 43}`; average `144.2` matches, `111.9` goals, `31` free-agency signings.
- **Verification:** `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **21 suites, 133 tests, 0 failures, 0 errors, 0 skipped**.
- **Could not test:** Live emulator/on-device hardware back-button presses and dialog dismissal order (no Android Emulator or ADB available in this container).

### Academy League & Weekly Calendar Overhaul (Completed, `schemaVersion = 18`)
- **Confirmed Design Rules:**
  1. **Match Weeks & Intensity:** `4` weeks per month. Aug and May play league matches in **Weeks 1 and 3** (`2` each); Sep–Apr play in **Weeks 1–3** (`3` each) = **28 rounds** (`112` fixtures), **none** in June or July. `LIGHT` intensity (`0.7x` progress, `-5` energy, `0.0005` risk) runs in **Sep–Apr Week 3** (3rd consecutive match week); `HARD` intensity (`1.3x`, `-12` energy, `0.002` risk — double Normal) runs in free non-match weeks once past first August (`awaitingNextAugustLeague == false && hasReachedFirstAugust == true`); `NORMAL` intensity (`1.0x`, `-8` energy, `0.001` risk) runs in all other match weeks and pre-first-August / post-migration free weeks.
  2. **Weekly Eligibility & Mid-Season Join:** Weekly calendar runs for **all academy players** (`clubId != null` including `HOME_TEAM`, `proCareer == null`, `signedProContract == null`) during Aug–May (`1..5, 8..12`). June (`6`), July (`7`), clubless (`NONE`), and Pro play stay unchanged. New careers (`2027-01-01`) join an Aug–May `(year - 1)/year` league mid-season with rounds `0..13` pre-simulated (`userStatLine = null`) and **14 remaining Jan–May games**.
  3. **8-Team Division Pools:** Same `nationId` & division (`tier`, plus `midGroup` for England Tier B), excluding `legacy == true` clubs, padded deterministically with made-up academy clubs when `< 8`.
  4. **Weekly Layout & Team Focus (`AcademyWeeklyEngine.kt`, `AcademyWeeklyModels.kt`):**
     - Mon own day, Tue team training (**1st** position focus), Wed own day *(locked by `activeJobId` using job slot energy; monthly pay paid at Week 4)*, Thu team training (**alternates** 2nd focus on odd weeks / 3rd on even weeks), Fri rest (`+15` energy), Sat league match (`-14` energy) or free day, Sun own day. Max `100` energy; **no `+50` monthly top-up** in weekly Aug–May mode.
     - Both team sessions healthy grant `coachTrust + 1`. Below `30` energy, the player can toggle sitting out team training before starting the week (`0` cost/progress, `coachTrust - 2`). Injured players miss training and matches while healing daily.
     - Interactive own days (Mon, Wed, Sun): tap to choose **Rest** (`+15`), **Train yourself** (`-8`, Normal `1.0x`, `0.001` risk), **Study** (`0` energy, `< 18`), **Friends** (`0` energy, separate from Family), **Family** (`SPEND_TIME` for family relatives only, `0` energy), **Street match** (`-10`), or **Informal challenge** (`-6`). Defaults to `REST` and carries week-to-week; monthly events run once at Week 4.
- **UI, Schema & Migration (`v17 -> v18`):**
  - `SaveGame.schemaVersion = 18` (`AcademyWeeklyState`, `ActiveAcademyWeekRun`, `LeagueFixture.weekNumber`, `LeagueSeasonRecord.isMidSeasonJanJoin`).
  - `MigrationV17ToV18`: clears any unfinished `leagueSeason` (`completed != true -> null`), preserves `lastCompletedLeagueSeason`, `seasonHistory`, and `trophies`, and sets `awaitingNextAugustLeague = true` for active non-August academies so the new 8-team Aug–May league starts next August.
  - `CareerScreen.kt` adds `"Month YYYY · Week N of 4"` subtitle, hides `"Plan"` during weekly mode, shows `"Play week"` / `"Resume week"`, `AcademyWeeklyCalendarCard` (intensity badge, `<30` sit-out switch, 7-day preview showing only the chosen own-day activity until tapped), and `AcademyOwnDayPickerDialog`; `LeagueScreen.kt` sorts fixtures chronologically Aug–May by month and week number.
- **Verification:** `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **22 suites, 138 tests, 0 failures, 0 errors, 0 skipped** (`AcademyOverhaulTest` 5 tests, `Prompt15To17Test` 8 tests, `Stage7Test` 10 tests, plus all existing suites).
- **Could not test:** Live emulator/on-device rendering and interactive taps on Mon/Wed/Sun calendar rows, `AcademyOwnDayPickerDialog`, sit-out switch, and `"Play week"` flow (no Android Emulator or ADB available in this container).

### Shop Feature (Completed, `schemaVersion = 19`)
- **Access & UI (`ShopScreen.kt`, `CareerScreen.kt`):**
  - `"Shop"` button added to `CareerScreen` (youth and pro).
  - Opens `ShopScreen` in dark navy and teal (no orange, no pure black, no presets, no grids) showing player money, energy, active best boot bonus, and the **three collapsed categories** (`Boots`, `Energy`, `Equipment`).
  - Progressive disclosure: items render **only** after tapping a category; item description, ownership/status line, and **`Buy`** button render **only** after tapping an item.
  - `Buy` is disabled when unaffordable (`player.money < price`) or ineligible (already owned, Surge already bought in the current period, or Physio without an unused active injury) and always opens a confirmation dialog before spending `player.money`. `BackHandler` closes the confirmation dialog first, otherwise returns to `CareerScreen`.
- **Catalog & Mechanics (`ShopModels.kt`, `ShopEngine.kt`):**
  - **Boots** (made-up brands, wear out after **12 months**, only the best active owned pair counts toward `MatchEngine.computeSuccessPercent`):
    - **R150** (`+1%`): `"Veldra Street Fox"`, `"Koro Dust Devil"`
    - **R600** (`+2%`): `"Zentak Night Viper"`, `"Aero9 Falcon Strike"`
    - **R2,000** (`+3%`): `"Kingsford Phantom Crown"`, `"Volcrest Thunder X"`
  - **Energy:** `"Surge"` drink (**R15**): `+10` energy immediately (capped at `100`), max once per week (`once per month` in monthly play: June/July, clubless `NONE`, and Pro off-season).
  - **Equipment:**
    - `"Ball"` (**R100**, bought once): `+5%` attribute progress from `Train yourself` (`TRAIN` slots; does not boost academy Tue/Thu team training or June/July free slots).
    - `"Cones and ladder"` (**R250**, bought once): `+10%` progress when training `SPEED` yourself (adds up with Ball: `1.15x` total).
    - `"Recovery kit"` (**R300**, bought once): `+3` energy on each rest day (Monthly `REST`, Pro `REST`, Academy weekly own-day `REST`, Friday team rest day, and injured rest days).
    - `"Physio visit"` (**R400**, immediate): cuts active `Injury.daysRemaining` by `25%` (`(days * 0.75).roundToInt().coerceAtLeast(1)`), once per injury (`Injury.physioUsed`).
- **Save Schema & Migration (`v18 -> v19`):**
  - `CURRENT_SAVE_SCHEMA_VERSION = 19` (`SaveGame.shopState`, `Injury.physioUsed`, `ActiveMatchState.bootsSuccessModifier`, `OwnedBoots`).
  - `MigrationV18ToV19` upgrades v18 saves with an empty `shopState` and preserves all existing career state.
- **Verification:** `compile_applet` succeeded; `./gradlew :app:testDebugUnitTest` passed **23 suites, 145 tests, 0 failures, 0 errors, 0 skipped** (`ShopTest` 7 tests covering catalog prices, best-only boots match bonus and 12-month wear-out, Surge weekly vs monthly limits and unaffordability, Ball + Cones additive SPEED multiplier and team-training exclusion, Recovery kit rest-day bonuses across monthly/academy/pro, Physio per-injury usage, and `v18 -> v19` migration + repository round-trip).
- **Could not test:** Live emulator/on-device rendering and interactive taps across `CareerScreen -> ShopScreen` category/item expansion and purchase confirmation dialogs (no Android Emulator or ADB available in this container).

### Prompt 14 Update — 15-Point Effort Planner (`schemaVersion = 20`)
- **Monthly Effort Budget (`TrainingModels.kt`, `PlannerScreen.kt`):**
  - Replaced the 16 monthly slots, Specialise, and Intensities with **`MONTHLY_EFFORT_BUDGET = 15`** effort points per month, persisted and repeated each month until changed.
  - Shows points left and expected end-of-month energy at the top. Team training remains automatic.
  - **Study** row stays hidden while `SchoolRules.frozen = true` (no grade changes or school benching).
- **Rows & Rules:**
  - **Drill 1 / Drill 2** (`0–6` points each, `0` = no gain): gain scales by `points / 5` × grade × level. Energy cost is **`EFFORT_DRILL_ENERGY_COST = 8`** per drill point. Each point above **`3`** adds **`1%`** injury risk, doubled when energy is red.
    - **Strikers** keep the drill chooser, 25 levels, mini-games, and Skip (`100%`).
    - **Other positions** pick a training group suited to their position and receive the Skip grade (`100%`).
  - **Rest:** restores **`15`** energy per point (`EFFORT_REST_ENERGY_RESTORE = 15`).
  - **Friends and family:** raises happiness (`+4`/pt) and all active bonds (`+2`/pt) together.
  - **Job:** shown only when `15+` and employed; max **`5`** points, pay = `monthlyPay * points / 3`.
  - **Street match / Informal challenge:** `2` points each, shown only when currently available.
- **Migration (`v19 -> v20`):** `MigrationV19ToV20` converts existing saves' 16-slot plans into monthly effort points.

### Inbox, Shop & Tournament History Wiring Update (Completed, `schemaVersion = 20`)
- **Navigation (`AppRoute`, `MainActivity.kt`, `MainViewModel.kt`):**
  - Added `AppRoute.INBOX`, `AppRoute.SHOP`, and `AppRoute.TOURNAMENT_HISTORY`.
  - Removed `AppRoute.MESSAGES` after moving full parity into `InboxScreen` (`coachTrust`, `role`, frozen-out status when `coachTrust < 20`, refusing-to-play status, loan/transfer/refuse-to-play actions, and offers). `MessagesScreen.kt` remains on disk unreferenced and unrouted.
  - `CareerScreen` shows **Messages** (displaying `InboxEngine.totalUnreadCount`) and **Shop** (`career_shop_button`) in a 2-column row for **both** youth/school/academy and pro careers, and pairs `League table` and `Relationships` in a single row to keep the bottom bar compact.
  - `TournamentScreen` adds a **History** button opening `TournamentHistoryScreen`; back navigation returns to `Tournaments`.
- **Inbox Rules & Team News (`InboxEngine.kt`, `AcademyWeeklyEngine.kt`, `ProCareerEngine.kt`, `Stage6MonthCoordinator.kt`):**
  - **School & academy:** Doctor, Fitness, Family, Best friend, Partner (only if one exists), Teammate extra session (only if a mentor exists), Free boots (`15+`, rep `30+`), and Paid sponsor (`18+`, rep `40+`). Non-academy senders are `"Doctor"` and `"Fitness"` (academy/pro use `"Club Doctor"` and `"Fitness Coach"`).
  - **Academy only:** Head coach noticed you, Squad selection, and Team news. School report cards stay skipped while `SchoolRules.frozen == true`. Agent stays pro only.
  - Generates **once per new in-game month** (tracked via `lastGeneratedMonthKey`; never weekly, never rerolled on reopen). Non-pro sponsor payouts run in `Stage6MonthCoordinator.finalizeCompletedMonth`.
  - `InboxScreen` marks **only the currently open tab** as read (`LaunchedEffect(selectedTab)`), and `ExpiringOfferDialog` displays once on `CareerScreen` when no pending challenge is blocking.
  - `InboxEngine.addLeagueMatchTeamNews` posts team news **once after every league match** across all modes (academy weekly injured/rested/played fixtures, monthly played and missed/rested rounds, and pro league matches); the duplicate monthly `teamNewsLine` in `ProCareerEngine` was removed.
  - All Inbox replies, loan/transfer/refuse actions, and offer accepts/declines are guarded by `isProcessingInboxAction` and saved immediately via `saveRepository.writeSave`.
- **Shop Wiring (`MainViewModel.kt`, `ShopScreen.kt`):**
  - Wired to `ShopEngine.itemStatus` and `ShopEngine.purchase`, checking money and limits, guarded against double taps by `isBuyingShopItem`, and saved immediately on purchase.
- **Tournament Bracket & History Recording (`Stage6MonthCoordinator.kt`):**
  - `enterTournamentInternal` initializes the bracket via `LeagueAndRivalsEngine.initializeTournamentBracket` and stores `teams` and `remainingTeamIds` on `ActiveTournamentState`.
  - `startTournamentDay` pulls the paired bracket opponent (`t_team_0`'s partner) for name, strength, and squads; `REST` mode uses bracket team strengths for deterministic scores with `userStatLine = null`.
  - `finalizeTournamentMatch` forwards real match goals, shootout result, and `MatchPlayerStatLine` to `finishTournamentDay`.
  - `finishTournamentDay` guards against re-running finished tournaments, checks active injury withdrawal, calls `LeagueAndRivalsEngine.advanceTournamentRoundAndMaybeFinish` (simulating other matches and remaining rounds after knockout or injury withdrawal), and on finish records the tournament via `buildHistoryRecord` + `appendTournamentHistory` (deduped by record ID; no legacy history invented).
- **Verification:**
  - `compile_applet` succeeded.
  - `./gradlew :app:testDebugUnitTest --console=plain --info` passed (including new `WiringAndSimulationTest` covering shop limits/persistence, school vs academy inbox rules/senders/once-per-month/tab-read/saved replies, and 12 simulated 1/2/3-day tournaments + 3 academy weekly months / 12 weeks).
  - Simulation output: `SIM_SUMMARY: tournaments=12, wins=4, runnersUp=5, goals=9, assists=11, leagueFixturesPlayed=32, teamNewsMsgs=12`.
  - Confirmed `CoreAttributes.kt`, `HomeHeader.kt`, and `FinishingDrillScreen.kt` (plus other drill screens) are present on disk.
- **Could not test:**
  - No `.git` repository exists in this container, so `git pull` from `main` could not be executed.
  - No Android Emulator or ADB is available for live rendering, touch/tap flows, double-tap UI timing, tab switching, `ExpiringOfferDialog` dismissal, scrolling, or hardware back-button checks.

### Club Squads, Euro Currency, Market Value & Players Screen (Completed, `schemaVersion = 21`)
- **No Overall Rating:** No overall rating is computed, stored, or displayed anywhere for the user or any club player.
- **Currency Conversion (`Currency.kt`, `R20 = €1`, rounded half-up):**
  - Converted all money values, assets (`jobs.json`, `scenarios.json`), `strings.xml`, shop prices (`ShopModels.kt`), club wages (`Stage7Models.kt`, `Stage7Engine.kt`), starting family wealth (`PlayerGenerator.kt`), allowances/entry fees (`Stage6MonthCoordinator.kt`), sponsor pay (`InboxEngine.kt`), and UI strings (`ShopScreen`, `RevealScreen`, `PlannerScreen`, `InboxScreen`, `TournamentHistoryScreen`, `Stage8Engine`).
  - `MigrationV20ToV21` (`SaveMigrator.kt`) converts existing save money fields (`money`, `entryFee`, `prize`, `cost`, `monthlyWage`, `monthlyPay`, `sponsorMonthlyPay`, `moneyDelta`, `allowanceEarned`, `jobEarned`) and text summaries/notices (`body`, `lastDaySummary`, `replyOutcomeText`, `notices`, `scoutNotices`) from Rand to Euro at `R20 = €1`.
  - Fixed `InboxEngine.paidSponsorMonthlyPay` multiplication order (`(100.0 * reputation.toDouble()) / 40.0`) so half-up rounding is exact.
- **Persisted 6-Level Club Squads (`ClubSquadModels.kt`, `ClubSquadEngine.kt`, `SquadBuilder.kt`):**
  - Generates once per club: `6` levels (`U13`, `U15`, `U16`, `U19`, `U21`, `First team`), `18` players per level including the user at their level (`107` generated players), and `1` coach per level (`6` coaches).
  - Age ranges: `U13 = 12`, `U15 = 13–14`, `U16 = 15`, `U19 = 16–18`, `U21 = 19–21`, `First team = 17–33`.
  - Nationalities: `U13–U16` all match the club's nation; `U19+` `85%` domestic and `15%` other nations.
  - Saved once on `SaveGame.clubSquad` and never rerolled; changing clubs discards the old squad and generates a new one. `SquadBuilder` reuses saved coach and level teammates whenever `clubSquad.clubId == club.id`.
  - Lifecycle hooks in `Stage6MonthCoordinator` and `ProCareerEngine` call `ensureClubSquad`, `ageSquadForNewYear` (January), `startNewSeasonForSquad` (June, saving `seasonBaseline`), `recordLeagueMatchStats` (also in `AcademyWeeklyEngine`), and `updateMarketValuesIfDue` (January & July).
- **Market Value Engine (`MarketValueEngine.kt`):**
  - `value = base × age × level × form × stats` with `base = 1,000,000 × 1.5^(keyAvg - 12)`.
  - Age, level (`U13: 0.05` through `First team A: 20.0`), form (`1 + (avgRating - 7) × 0.15`, clamped `0.85..1.25`, `1.0` with 0 games), and stats (`1.0..1.20` using G/A per game for attackers/midfielders and clean sheets/tackles/saves for defenders/GK) match the confirmed table.
  - Bounds: `€5,000..€300m`; rounded to `5k` (<100k), `25k` (<1m), `100k` (<10m), else `500k`. Calibration: age 24, `keyAvg = 17`, top club (A), average form (`7.0`) = `€167m`; great form exceeds `€200m`.
  - Updates in January and July only, keeping up to `20` history entries per player (`MarketValueEntry`) shown with up/down changes.
- **Players Screen & Shared Player ID (`PlayersScreen.kt`, `AttributesScreen.kt`, `CareerScreen.kt`, `MainViewModel.kt`, `MainActivity.kt`):**
  - Separate `Players` button (`career_players_button`) on `CareerScreen`, hidden when `currentClub == null`; `Relationships` stays unchanged. No transfer market screen yet.
  - Flat `LazyColumn` showing the user's current-level coach at the top (age, nationality, style) followed by all club players including the user (no team headings/tabs), sorted highest market value first by default.
  - Each row shows avatar, name, nationality, position, age, apps, goals, assists, average rating, and market value. Filter button opens a team level, position, and sort (`Value`, `Age`, `Goals`) dialog with `rememberSaveable` state.
  - Tapping a player opens the shared `AttributesScreen` Player ID (back returns to `Players`): hides `Family` for other players, keeps pitch/highlight/all 18 outfield (+ 4 GK for GK) attributes with `seasonBaseline` deltas, displays market value and 20-entry history, and starts History/Honours empty for others.
- **Verification:**
  - `./gradlew :app:testDebugUnitTest --console=plain` passed (`197/197` tests green, including new `ClubSquadAndMarketValueTest` and updated euro assertions in `PlayerGeneratorTest`, `Prompt13Test`, `Prompt22Test`, `ShopTest`, `Stage6Test`, `Stage7Test`, `Stage8Test`, and `WiringAndSimulationTest`).
  - `compile_applet` result verified after final edit.
- **Could not test:**
  - No Android Emulator or ADB is available to verify live rendering, `PlayersScreen` scrolling, Filter dialog interactions, Player ID navigation and back-button state preservation, or frame-rate smoothness on a 4 GB tablet.

### Prompts 4 & 5 — Match Strength Model, Position Weights, 11 Formations & Team Colour Bars (Completed, `schemaVersion = 23`, Room `v2`)
- **Position-Weighted Player Scores (`MatchStrengthEngine.kt`):**
  - Attributes capped at `1..20` per match calculation (never shown in UI).
  - Exact position-weighted `attackScore` and `defenceScore` formulas across `CB`, `LB`/`RB`, `CDM` (defensive mid), `CM`/`LM`/`RM` (balanced mids), `CAM`/`LW`/`RW` (attacking mids/wingers), `ST`, and `GK`.
  - **Hidden keeper height (`heightCm`):** `+0.1` per cm above `188 cm`, `-0.1` per cm below `188 cm`, clamped to `±1.0`. Missing GK heights are backfilled deterministically during `MigrationV22ToV23` (saves) and `WorldPlayerRepository` (`WorldDatabase.MIGRATION_1_2`); current saves preserve `heightCm` losslessly. Never shown in UI.
- **Starting 11 Ratings, 11 Formations & Team Colours (`FormationStyle`, `TeamColorsCatalog`):**
  - 11 `FormationStyle` entries with unique IDs (`4-3-3`, `4-2-3-1`, `4-4-2`, `4-4-2-diamond`, `4-1-4-1`, `4-3-2-1`, `4-2-2-2`, `3-5-2`, `3-4-3`, `5-3-2`, `5-4-1`); every club deterministically maps to a formation ID and generated primary/secondary team colours.
  - Team `Attack` & `Defence` ratings derive strictly from the active Starting 11 on pitch (team weights: `ST` `3/0.3`, `LW/RW/CAM` `2.5/0.5`, `CM/LM/RM` `1.75/1.75`, `CDM/LB/RB` `1.0/2.5`, `CB` `0.3/3.0`, `GK` `0.0/3.5`).
  - Recalculated dynamically after every substitution (AI & user) and rare injury; user active moments also scale with opposing active defender & keeper quality.
- **Expected Goals & Chance Conversion:**
  - `xG = base * 1.15^(attack - oppDefence) * formMod * fatigueMult` (`1.5` Home, `1.2` Away, `1.35` Neutral; Pro/Trial fixtures roll Home/Away 50/50; form up to `±7%`, tired `-5%`).
  - `Chances = Poisson(xG / 0.12)`; per-chance conversion `12% + 2%*(att - def) - 1%*(gk - keeperBaseline)`, clamped `3%..30%`. Better attackers receive higher chance involvement.
- **Pre-Kickoff UI (`MatchScreen.kt`, `strings.xml`):**
  - Shows **Attack** and **Defence** horizontal comparison bars filled in each club's generated team colours prior to kickoff, without displaying numbers, weights, or keeper heights.
- **Verification & 120-Season Simulation:**
  - `./gradlew :app:testDebugUnitTest --console=plain` passed (`215/215` tests green, 0 failures, 0 skipped, including `MatchStrengthAndSeasonSimTest`, `DomainAndSaveTest`, `TeammateScoringTest`).
  - `MatchStrengthAndSeasonSimTest.prompt5Required_strongDefenderLowersStarStrikerScoring`: star striker (19) scored `443` vs weak def (6) vs `114` vs strong def (19) over 200 matches.
  - 120-season simulation results:
    - Premier League (50 seasons, 19,000 matches): `2.805` goals/match, avg top scorer `24.68` (range `18..37`).
    - Championship (50 seasons, 27,600 matches): `2.692` goals/match, avg top scorer `29.04` (range `21..40`).
    - Academy across U13–U21 (20 seasons total, 2,240 matches): U13 `2.540`, U15 `2.661`, U16 `2.817`, U19 `2.645`, U21 `2.842` goals/match (combined `2.701`).
- **Could not test:** Live Android emulator/ADB rendering of pre-kickoff team colour bars on `MatchScreen` (no emulator or ADB available in this container).

