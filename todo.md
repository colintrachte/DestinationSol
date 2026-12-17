# DestinationSol Fork — TODO

## Implementation status · 2026-12-17

The four phases below remain the system-by-system checklist. This pass reached each phase in order. The following results supersede the December baseline where they overlap.

| Phase | Implemented and exercised | Next evidence needed |
|---|---|---|
| 1 · Recovery and sessions | Two rotating checksummed checkpoints, legacy fallback, fractional balances, session-owned entities, deterministic discovery tie breaks and idempotent removal. Fault injection interrupts each member write. The optional desktop exercise delivers an expired timer callback and alternates module sets. | Run a real third-party override through disable, missing dependency and restore. Measure retained screens and subscriptions. Test power loss on the target filesystem. The current tests simulate failed writes. |
| 2 · Simulation | Saved generator order survives reload. Seeded asteroid candidates, silhouettes and scenery use independent streams. Exact negative chunk boundaries and origin startup are covered. A port reserves a ship once and saves before charging. Real Box2D tests cover oblique cuts and 30, 60 and 120 Hz gravity traces. | Repeat crowded station docking and verify actual arrival at overlapping ports against the map at several zooms. Compare dense gravity traces with sleeping enabled. Near the cutoff Box2D can zero a slow velocity on different frames. The integration comparison isolates this by keeping the body awake. |
| 3 · Gameplay | Shop and console share hull replacement. The desktop exercise switches between both Core starters and checks companion and waypoint ownership, spare engines and credits across the relevant transitions. A mixed legacy roster loads a valid Core ship after invalid entries. Only a lethal hit awards a kill. | Play the complete tutorial on empty and populated profiles before closing #701. Test actual last-page trading with mouse and keyboard, companion travel, death and respawn. Check faction-specific reactions to splash damage. No price policy changed. |
| 4 · Presentation and packaging | Legacy sound entry points share one implementation. A mock backend verifies retries, intervals and source cleanup. Controller listeners detach individually. Map and focus loss release flight actions. Ten source cycles and four packaged cycles passed. Four more passed outside the checkout using the JAR manifest and all four module JARs. Hashes of all 133 distribution files remained unchanged. | Check real audio, device loss, controller disconnect and rebinding, touch input and accessible text at two resolutions. Check station overlap and animation timing with an animated pack. Exercise native launchers separately. |

### Reproducing the checks

- Run `./gradlew --offline build --continue :desktop:distUnbundledJRE` with the dependency cache populated. The Windows checkout has spaces in its path. All 177 tests passed with no skips. Checkstyle, PMD and SpotBugs still report advisory findings.
- Run `./gradlew :desktop:sessionSmoke` for ten cycles or add `-Ppackaged -Pcycles=4` for both starters in both module configurations from staged JARs. The exercise uses seed `1728183`, checkpoint format 1, a hidden 1024 × 640 window and a fresh profile. It cancels the tutorial. It places the ship at the departure gate and releases mixed steering before interrupting alternate trips. Cursor steering can delay boarding even when no key is held. It checks the pre-fare checkpoint and delivers a second port update before removal.
- The separate local 450-frame asteroid experiment hit a group of rocks together at frame 260. Without demos, 25 hits on a field of 27 peaked at 51 rocks and 81 physics bodies. With demos, 22 hits on 36 peaked at 57 rocks and 84 bodies. Both stayed below the starting count plus hits. These runs used different fields and cannot measure the cost of toggling demos.
- In the ordinary run, frames 261–310 had median and 95th-percentile render callback times of 1.36 and 1.57 ms with 191 kB allocated per frame on the render thread. Up to 26 emitter drawables were active, 200 dormant and 1,304 particles visible to the counter. By frames 401–450, the corresponding peaks were 1, 125 and 4. Callback times exclude display pacing. The counter sampled emitters attached to live objects. No particle cap or gravity index was added.

## Whole-game upgrade plan · 2026-12-16

Start with **save recovery and repeatable sessions**. The December pass reproduced an old autosave overwriting a newer game and a native physics crash in the menu. This pass fixes both. The next highest risk is an interrupted save leaving the ship, world, companions and entities from different checkpoints.

### What the December pass established

- Each game owns its autosave. Tutorial exit leaves the regular ship file alone. Writes replace individual files only after encoding succeeds. Continue checks for the saved hull, distinguishes a ship-only legacy save from an unreadable world and checks spawn clearance after generation.
- A desktop exercise loaded seven menu ships, ran 3,600 updates with 11 live bodies, switched module sets, opened the map, advanced directly to the last tutorial step, continued with 111 credits and kept the subsequent 222-credit save past the old timer deadline. This covers the exit path of #701. Play the intervening steps before closing it.
- Asteroid generation, textured cuts, collision shapes and parallax belong to the engine. The optional Astro Bodies module supplies wireframe landmarks. A desktop stress run introduced 24 rocks, broke them together and finished at frame 450 with 50 rocks and 70 physics bodies. Peak body count was 79. In repeat runs the peak count stayed within the starting count plus the number of rocks hit, with demos both on and off. Recompute that bound for each field.
- Buy, sell, give and take share validation and selection handling. Faction relations resolve after all definitions load. The menu and game share ship discovery and animation decoding. Live map routes use the same positions as their icons.
- The desktop run task builds discovered module classes. The full test run passed 163 tests and staged four module JARs. Checkstyle, PMD and SpotBugs remain advisory. Inspect findings in changed paths before prioritizing bulk cleanup. For example, the nullable return from `SolObject.isMetal()` deliberately requests silence. Core and Astro Bodies have no module-local test sources. Engine integration tests exercise core content. Desktop exercises used disposable saves under the ignored build directory and are separate from the automated suite.

### 1. Make failures reproducible and recoverable

| Area and starting point | Next change | Evidence to collect |
|---|---|---|
| Persistence · `SaveManager`, `SaveFiles`, `SerialisationManager` | Introduce a versioned checkpoint index after testing the legacy reader. Write a complete generation before switching the index. Keep the last readable generation and preserve old files during migration. | Simulate failure between each write, reopen, and compare seed, ship, money, companions and entities. Include missing modules, fractional credits and an interrupted warp. |
| Application and desktop · `SolApplication`, `SolDesktop` | Turn the isolated session exercise into an optional desktop smoke test with a temporary data root, fixed seed and controllable clock. Track live screens, subscriptions, timers, worlds and asset environments. | Repeat new game, map, resize, tutorial, Continue and quit ten times. Assert no writes after exit, stable live counts and no writes to player storage. |
| Module loading and assets · `ModuleManager`, `AssetHelper`, `ShipConfig` | Define deterministic precedence for duplicate content and show the module and asset responsible when a selection is unusable. Check the assumptions in `docs/MODULE_SANDBOX_PLAN.md` against the running loader before any public API changes. | Toggle a ship override off and on, remove its dependency and test identical discovery from source and staged JARs. Verify menu and game select the same hull. |
| Engine services, DI and ECS · `SolGame`, `ObjectManager`, `entitysystem` | Record update order and ownership of session resources. Migrate one duplicated lifecycle at a time, starting with rubble and removal (#617, #659). Keep existing module entry points usable. | Pause, resume, unload and reload a chunk. Each object updates once, expires once and restores without duplicate visuals, drops or contact callbacks. |
| Build, tests and repository · `build-logic`, `desktop/build.gradle`, launch scripts | Keep one module discovery rule. Check staged artifacts on a clean checkout and from paths with spaces. Review legacy launcher copies and old issue lists before retiring anything. Investigate Gestalt processor warnings separately. | Compare discovered modules with packaged JARs, run the packaged launcher outside the checkout and confirm failure exit codes propagate. Keep slow graphics and profiling runs selectable. |

### 2. Stabilize the world and its simulation

Use the session exercise from phase 1 to compare the same scene before and after each change. Record the seed, module set, save format and input sequence. Vary one setting at a time.

| Area and starting point | Next change | Evidence to collect |
|---|---|---|
| Galaxy generation · `world`, `GalaxyFiller`, `game/chunk` | Separate generation randomness from rendering and ambient effects. Give generated systems and chunks stable identities. Include sparse planet tiers and maze boundaries. | Compare generation summaries across reloads, exploration orders and cosmetic module toggles. Test small and large galaxies and empty content pools (#719). |
| World physics · `ObjectManager`, planets, stations, wormholes and gates | Define which bodies can travel, how near and far objects exchange ownership, and when a reserved spawn becomes active. Check real fixtures where conservative spawn circles move a ship too far. | Dock and reload repeatedly at crowded stations (#720), cross a chunk edge during transit and confirm anchored stations stay put (#658). Verify no repeated fare or immediate return trip (#560). |
| Asteroid physics and art · `game/asteroid` | Extend fracture tests to repeated oblique cuts and narrow slivers. Compare the visible edge, UVs and collision outline. Tune gap and separation time together only after measuring first contact. | At several scales and speeds, small hits shed dust, larger cuts leave matching textured pieces, siblings start separated and unrelated contacts still work. Count fragments, contacts and fixtures until they settle. |
| Gravity · `modules/gravity` | Profile the body-by-well loop on dense seeds. Add a spatial index only if distance checks dominate. Keep a direct calculation for comparison. | Compare position and velocity traces near centres and cutoffs at different frame rates. Check finite impulses and equivalent acceleration across masses. |
| Astro Bodies · `modules/astro-bodies` | Keep the optional landmarks diagnostic. Compare parallax and silhouette contrast against the playable layer with demos on and off. | Repeatedly enter and leave a belt. Decorative rocks must have no physics bodies, loot, damage or persistent growth. Normal rocks must still work without this module. |
| Navigation and map · `MapDrawer`, `StarPort`, `MapScreen` | Capture coordinates at the near/far transition, check the route pairing for secondary and overlapping ports, and measure per-frame allocations before caching. | Compare icon, line endpoint and actual arrival at multiple zoom levels (#572). Confirm opening and closing the map clears held input (#614). |

### 3. Upgrade gameplay and content

| Area and starting point | Next change | Evidence to collect |
|---|---|---|
| Ships, flight and abilities · `game/ship`, `Hero`, `PlayerCreator` | Centralize loadout changes and ownership when changing ships, respawning or transferring equipment. Exercise ability timers during pause and transit. | Switch hulls, reload and respawn. Check one default engine, no orphan equipment and matching UI and simulation state (#715). |
| Factions, pilots and companions · `game/faction`, `FactionManager`, `mercenary` | Trace faction selection and reputation event ownership for each spawn path. Compare guard, trader, escort and temporary NPC behavior with the declared relationships (#488, #729, #731). | Replay a faction matrix with asymmetric relations. Verify one terminal event, correct bystander rewards and consistent allegiance after near/far conversion. |
| Inventory, trading and loot · `game/item`, `game/screens`, `InventoryScreen` | Exercise shared transfers through actual inputs. Decide on price persistence and rounding before changing balance. Preserve the current per-trader multiplier until then. | Test last item and last page by keyboard and mouse, full cargo, equipped items, departing vendors and exact funds. Check inventory and credit conservation after reload (#616, #712, #732). |
| Core content · `modules/core/assets`, engine schemas | Exercise all shipped starting ships and the asset references they use. Report the source module, file and key for missing hulls, icons, meshes, effects or faction references. Reuse the existing asset registry and schemas. | Load every selectable starter with Core alone and with all modules. Remove one optional asset in a fixture and verify a useful diagnostic and a usable menu. |
| Tutorial and progression · `game/tutorial`, `ui/nui` | Play all steps from a clean profile and a populated profile. Cover cancellation during travel, death, the final acknowledgement and immediate Continue. | Compare all ordinary save files before and after each path. Reproduce or retire #701 using the full sequence. |

### 4. Improve presentation and release confidence

| Area and starting point | Next change | Evidence to collect |
|---|---|---|
| Rendering, shaders and backgrounds · `DrawableManager`, `SpriteManager`, `menu/background` | Compare local sprite ordering with overlapping hulls and stations (#722). Review sheet timing and texture orientation with a real animated content pack (#723). | Capture menu, preview, flight and docking views at two resolutions. Compare draw calls and texture switches for the same scene. |
| Particles and Vector VFX · `DSParticleEmitter`, `modules/vfx-vector` | Profile dormant and actively emitting objects separately (#562). Compare ambient demos and ordinary effects. Bound simultaneous effects only where measured frame cost warrants it. | Record median and 95th-percentile frame times, allocations, active particles and live effects during a burst and cooldown. Confirm effects finish and can restart. |
| UI, controls and accessibility · `ui/nui`, `game/input`, `GameOptions` | Consolidate focus and action handling where legacy and NUI screens overlap. Check rebinding, text scaling, contrast, controller navigation and touch layouts. | Complete menus and trading without a mouse. Resize during play, switch focus and return from a modal without a stuck action or clipped text. |
| Audio and music · `game/sound`, asset loaders | Trace looping sounds and music across pause, unload and shutdown. Decide whether ECS needs an adapter only after documenting current ownership (#590). | Test sound enabled, muted and unavailable, repeated transitions and device loss. Confirm volume settings survive restart and loops stop with their source. |
| Distribution and documentation · `desktop`, `launcher`, `README.md` | Exercise staged builds with independent profiles, then reconcile launch, recovery and module instructions with those results. Keep platform-specific claims limited to tested targets. | Start, save, upgrade and Continue from the unpacked distribution. Compare a fresh install with an existing profile and confirm no writes in packaged resources. |

### Verification and priorities

Run focused tests during iteration. For a combined check use `./gradlew test --continue :desktop:moduleDist` or the Windows wrapper. Keep the interactive desktop pass separate. Use a disposable profile for fault injection. A single stress run cannot establish a performance trend.

The June entries below retain their historical status. Recheck an issue against the current fork before importing an old PR. The old price reroll expectation has been corrected to match the lifetime of `TradeContainer`.

## June 2026 issue review and manual test priorities

- #720 — spawn into station after save/load (most likely to have an observable edge case)
- #731 — fire rapidly at an enemy, kill them, check rep gained vs. expected; verify it works for each major faction pair
- #732 — compare prices at different traders, return to the same trader and verify its multiplier persists. Test a purchase with exactly enough money at 1.35× price.
- #722 — equip a weapon with isUnderneathHull: true and verify it renders under own hull but visible from outside when docked to a station
- #616/#712 — sell/drop the last item in inventory via both keyboard and mouse

Compiled from upstream issues and open PRs at [MovingBlocks/DestinationSol](https://github.com/MovingBlocks/DestinationSol) as of 2026-06-17.

---

## Upstream PRs to Cherry-pick / Review

These are open PRs in the upstream repo that haven't been merged yet. Each is a self-contained fix worth evaluating for this fork.

| PR | Title | Fixes |
|----|-------|-------|
| [#712](https://github.com/MovingBlocks/DestinationSol/pull/712) | Inventory UI fixes (crash on drop shield, crash on keyboard nav after all sold, highlight jumps to nearest remaining item) | #711 |
| [#724](https://github.com/MovingBlocks/DestinationSol/pull/724) | `UIAnimatedImage` widget — renders animated sprites in NUI; fixes menu background ship animation | #723 |
| [#730](https://github.com/MovingBlocks/DestinationSol/pull/730) | Reputation loss proportional to damage dealt (not constant per-hit); implements destroy penalty that was referenced but never applied | #729 |
| [#700](https://github.com/MovingBlocks/DestinationSol/pull/700) | Prevent saving during the tutorial so it can't overwrite the main-game save | #699 |
| [#728](https://github.com/MovingBlocks/DestinationSol/pull/728) | Steam Workshop support — JSON delta for NUI files, `DesktopLauncher` refactor, Steam facade extracted to separate repo | — |

> Note: PR #734 (Bifrost) is marked POC-only; skip for now.

---

## Bugs to Fix

### Crash / Blocker (Priority 1)

- [x] **#720** — Docking a ship at a station, saving, then continuing causes a collision (instant death / ejection). Ship spawn position on load collides with the docked station.
- [x] **#719** — `"bound must be positive"` crash when `planetsConfig.json` lacks one of each difficulty tier (easyOnly, hardOnly, general). Game calls `Random.nextInt(0)`.
- [x] **#718** — `imperialMedium`'s rigid body crashes the main menu when inserted into `menuBackgroundShipConfig.json`. Silent crash with no error in log.
- [x] **#715** — Unexpected engine equipping behavior when swapping ships. Engines get orphaned or double-equipped after the `make engines equippable` change (#704).
- [ ] **#701 — Crash at end of tutorial**
  - **Target:** `org.destinationsol.game.tutorial.TutorialManager` · `org.destinationsol.game.screens.MainGameScreen`
  - **Outcome:** Completing all tutorial stages transitions cleanly to the main menu or a fresh game session without throwing an unhandled NullPointerException.
  - **Acceptance:** Tutorial end callback properly unloads tutorial entities and initiates standard state transition; `./gradlew test` passes.
  - **Expected evidence:** Clean log output upon tutorial completion and passing automated test.

### Gameplay / Logic (Priority 2)

- [x] **#725** — Guards defined inside `temporaryEnemies` entries are silently ignored — no escorts spawn. The `guard` field is parsed for regular enemies but not wired up for temporary enemy spawn paths.
- [x] **#729** — Reputation loss is constant per-hit regardless of weapon damage (addressed by PR #730 above; track separately if not cherry-picking the whole PR).
- [ ] **#722 — Weapon sprites with isUnderneathHull: true render behind external ship hulls**
  - **Target:** `org.destinationsol.game.ship.ShipEngine` · `org.destinationsol.game.draw.Drawable`
  - **Outcome:** `isUnderneathHull: true` is treated as a ship-local Z-order rather than a global layer pass, ensuring weapons draw underneath the owning ship's hull while remaining visible in front of stations and external hulls when docked.
  - **Acceptance:** Equipping an underneath-hull weapon on player ship renders properly docked and in flight; does not disappear behind docked station sprites.
  - **Expected evidence:** In-game visual confirmation when docked at a station.
- [x] **#721** — Disabling a module that overrides `playerSpawnConfig` does not revert the ship-selection screen to the default ships. Stale config reference causes `NullPointerException` on new game.
- [x] **#699** — Starting a tutorial overwrites the main-game save (addressed by PR #700 above; standalone if not cherry-picking).

### Visual / UI (Priority 3)

- [ ] **#723 — Spritesheets shown instead of animations outside of gameplay**
  - **Target:** Cherry-pick PR #724 (`org.destinationsol.ui.nui.widgets.UIAnimatedImage`)
  - **Outcome:** Spritesheets are animated rather than rendered static on main menu background ships and ship preview screens.
  - **Acceptance:** Main menu background ships cycle animation frames at defined frame rates.
  - **Expected evidence:** Visual inspection of main menu ship previews.
- [x] **#616** — Minor UI quirks: keyboard navigation out-of-bounds crash and null-item equip crash fixed.
- [x] **#614** — If the ship is turning to follow the mouse cursor when the map is opened, it keeps spinning until the map is closed. Input state not cleared on map open.
- [x] **#567** — Getting crushed between a starport and a hub can result in negative HP. HP should floor at zero on crush damage.
- [ ] **#572 — Starport map sprites don't line up with their actual positions**
  - **Target:** `org.destinationsol.game.screens.MapScreen` · `org.destinationsol.game.StarPort`
  - **Outcome:** Map icon projection maps starport world coordinates to screen space with zero offset drift.
  - **Acceptance:** Clicking starport on map centers viewport precisely on physical starport entity.
  - **Expected evidence:** Alignment check between in-game map coordinates and physical world coordinates.

### Older / Lower Priority (Priority 4)

- [ ] **#658** — Wormholes grab trading posts and drag them away from planets.
- [ ] **#562** — Massive lag when many smoke/fire particles are active.
- [ ] **#560** — Problems with transport gates on the map ($10 gates).
- [x] **#535** — Starports sometimes push each other around.
- [ ] **#488** — Imperial ships don't fight back when starting as `Imperial Small`.

---

## Feature Requests to Consider

These are enhancement issues from upstream. Priority ordered by how much they interact with the factions/engine work already in this fork.

### High Relevance (builds on recent faction/AI changes)

- [x] **#731** — Gain reputation with a faction by killing its enemies. Requires defining enemy factions in faction config and applying a bonus on enemy-kill events. Works well with the factions rework (#703).
- [x] **#729 / #730** — Reputation loss proportional to damage (already in PR #730; low-hanging fruit).
- [ ] **#726** — Improve fixed-weapon aiming for ally/enemy ship AI. Currently enemies with fixed guns don't lead their shots accurately.
- [ ] **#727** — Ship AI as an equippable item (`ai/imperialAI/imperialAI.json`) with params like `fixedGunAccuracy`, `firingFrequency`, `preferredDistanceFromPlayer`. Large architectural change but unlocks per-faction AI tuning.

### Medium Relevance

- [ ] **#733** — Flexible loot drop definitions on enemies (explicit drop tables with weights/quantities instead of inheriting equipped items only).
- [x] **#732** — Variable item prices per station/system, with optional price fluctuation (`variability` field). Foundation for a trading loop.
- [x] **#705** — Allow slight drift movement when no engine is equipped (instead of complete stop), so ships feel physical even when engineless.
- [ ] **#717** — Electronic Counter Measures ability idea — jams enemy targeting/weapons temporarily.

### Low Priority / Long-term

- [ ] **#628** — Improve the in-game tutorial content and flow.
- [ ] **#532** — Engine sound effects and visual effects (exhaust plumes, etc.).
- [ ] **#429** — Event theming system — seasonal or triggered world-state events.

---

## Code Quality / Architecture

- [ ] **#659** — Follow-up cleanup items from the Gestalt-DI migration. Unfinished wiring and leftover legacy patterns.
- [ ] **#617** — Refactor ECS rubble further. Current implementation is an intermediate state.
- [x] NUI skin/widget warnings on startup: `UISkinFormat.java:150` fails to resolve `UIInputBind` (skips its style info), and `UIFormat.java:236` doesn't recognize the `image` field on `InteractHint`. Pre-existing, unrelated to the Java 25 migration.
- [ ] **#416** — Migrate desktop logging from log4j to Logback/SLF4J (PR #501 is a stale attempt at this).
- [ ] **#590** — ECS wrapper for the sound system (open PR, no reviewer activity).
- [ ] **#648** — Expand the API surface exposed to modules (open PR by BenjaminAmos).

---

## Documentation / Distribution

- [ ] **#714** — Add supported language list to F-Droid and Google Play store descriptions.
- [ ] **#657** — Update README with F-Droid link (open PR, trivial merge).
- [ ] **#419** — Box art for Twitch, GOG, and Steam store pages.
