<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="engine/src/main/resources/org/destinationsol/assets/textures/mainMenu/mainMenuLogo.png">
    <source media="(prefers-color-scheme: light)" srcset="readMeLogo.png">
    <img alt="Destination Sol" src="readMeLogo.png">
  </picture>
</p>

[![Gitpod Ready-to-Code](https://img.shields.io/badge/Gitpod-ready--to--code-blue?logo=gitpod)](https://gitpod.io/#https://github.com/MovingBlocks/DestinationSol)
[![Discord](https://img.shields.io/discord/270264625419911192.svg?label=discord)](http://discord.gg/Terasology)

**This is a personal development fork of Destination Sol (v2.1.0)**, forked from [MovingBlocks/DestinationSol](https://github.com/MovingBlocks/DestinationSol). It incorporates upstream bug fixes and open pull requests not yet merged there, along with additional crash-debugging improvements and gameplay fixes. See [todo.md](todo.md) for the full change log and known issues.

Destination Sol is an arcade space shooter originally started by Milosh Petrov and a small team on [Steam](http://store.steampowered.com/app/342980/). After releasing as an indie title, the team moved on to other projects and open-sourced the game. The open source group MovingBlocks behind [Terasology](http://terasology.org) stepped in to maintain it.

Destination Sol is licensed under the [Apache 2.0 License](http://www.apache.org/licenses/LICENSE-2.0.html) (except the soundtrack — see its section below).

You can download the official release on [Steam](http://store.steampowered.com/app/342980/) or the [Google Play Store](https://play.google.com/store/apps/details?id=com.miloshpetrov.sol2.android&hl=en). To build this fork from source see the section below.

Gameplay
--------

You start at the edge of a solar system as a pilot in a small ship. You are free to explore space, land on planets, fight with enemies, upgrade your ship and equipment, hire mercenaries, mine asteroids, and so on.

Enemy ships are orange icons, allies are blue. Enemies can be marked with a skull icon - beware! They are likely stronger than you. Improve your ship and equipment and fight them later!

Your ship has a certain number of hit points (your armor), which will recover if you have consumable repair kits in your inventory and stay idle for a short while. You may also have a shield that takes damage first. Each is vulnerable to different weapons, both on your ship and others.

Weapons and special abilities often need consumables to function (like Bullets or Slo Mo Charges) and take time to rearm.

You can destroy asteroids for easy money, even with the starting ship's ammo-less but weak gun.

Warnings get posted if you get close to dangerous ships or may soon collide with something on your current course. Blue dots along the edge of the screen indicate a planet is nearby.

Watch out about buying a new ship if you can only barely afford it - you might need to buy new compatible weaponry too!

Mercenaries will follow you around and start with a compatible weapon. They'll pick up items as well and keep them, greedy little buggers! But then they drop everything again on death, so ...

Controls
--------

Note: You can select either pure keyboard, keyboard + mouse, or controller (in the settings). Exact details may change over time. Below are the default key mappings (no mouse). You can change these in-game.

*Main screen*

* [Space] - Fire main gun
* [Ctrl] - Fire secondary gun (if equipped)
* [Shift] - Use ship ability
* [Left,Right] - Turn the ship
* [Up] - Thrust. There are no brakes! You have to turn and burn to change direction or slow down
* [Tab] - Show the map
* [I] - Show inventory
* [T] - Talk (interact with a station)
* [ESC] - Menu / close screens

*With map up*

* [Up, Down] - Zoom in and out on the map

*With inventory up*

* [Left, Right] - change page
* [Page Up, Page Down] - scroll up and down
* [Space] - equip / unequip item *OR* buy / sell if talking to a station
* [D] - discard selected item


Building and running from source
--------

Use **JDK 25** for this fork. The [Gradle daemon](gradle/gradle-daemon-jvm.properties) and [Java compilation](build-logic/src/main/groovy/destination-sol-java.gradle) both target 25. The checked-in wrapper downloads Gradle and dependencies on first use. Run direct wrapper commands from the project root.

### Quick start (Windows)

The batch launchers call the matching PowerShell scripts. You can invoke either by path from another directory.

| Action | Command Prompt | PowerShell |
|---|---|---|
| Compile desktop and engine | `setup.bat` | `.\setup.ps1` |
| Launch from source | `run.bat` | `.\run.ps1` |
| Test modules | `test.bat` | `.\test.ps1` |
| Test modules and engine | `test.bat engine` | `.\test.ps1 -IncludeEngine` |

Setup checks `JAVA_HOME` and then `PATH`. If Java is absent, setup attempts to install the pinned JDK using `winget`. After installation, reopen the terminal and repeat setup. If Java is installed but Gradle cannot locate the required toolchain, point `JAVA_HOME` at a JDK 25 installation.

Use `.\test.ps1 -Rerun` to force execution. For all suites, including desktop, use `.\gradlew.bat test --continue`. The run scripts print the log path and propagate launch failures.

### Manual steps (Windows, Linux, macOS)

**Verify Java:**
```sh
java -version   # use JDK 25
```

**Download dependencies and compile (first time only):**
```sh
# Windows
gradlew.bat :desktop:classes

# Linux / macOS — make the wrapper executable first if needed
chmod +x gradlew
./gradlew :desktop:classes
```

**Run from source:**
```sh
# Windows
gradlew.bat :desktop:run

# Linux / macOS
./gradlew :desktop:run
```

### Logs and crash reports

When running from source, the Gradle run task automatically enables debug-level file logging. Messages at DEBUG level and above are written to **`destinationsol.log`** in the project root (rolls over at 10 MB, keeps 3 backups). This is the first place to look after any crash.

The tracked `devBuild` marker enables development mode. Development saves, settings and timestamped `crash-<date>.log` files live in `desktop/run/`, outside the packaged resources and Gradle cleanup directories. On first launch, if this directory is absent, the desktop launcher copies existing saves and settings from `engine/src/main/resources/` and leaves the originals intact. Keep `debugOptions.ini` in the resources directory. Packaged builds still use local storage.

### Save recovery

Game saves use two rotating slots under `checkpoints/` in the profile directory. Each slot contains the ship, companions, world, entities and a versioned `index.json`. The newest complete slot wins. If a write stops halfway through or a member fails its checksum, the game uses the previous complete slot. Old loose files are read when there is no complete slot and stay in place during migration. Back up the whole profile together. Editing one member invalidates its slot.

### Modules and verification

The [whole-game upgrade plan](todo.md) tracks current priorities, follow-up checks for each system and the original June issue review. A source launch compiles each discovered module before starting the game.

Normal play includes textured asteroid fields, fragments and parallax scenery. Set `asteroidDemos=true` in [debugOptions.ini](engine/src/main/resources/debugOptions.ini) to also exercise the optional Gravity test field, Astro Bodies landmarks and Vector VFX ambient arcs. Leave it off when checking ordinary spawning.

Gradle discovers modules under [modules/](modules/) by `module.json` or an explicit build file. Manifest-only modules use [the shared module convention](build-logic/src/main/groovy/destination-sol-module.gradle). Shared JUnit setup lives in [destination-sol-common.gradle](build-logic/src/main/groovy/destination-sol-common.gradle). Gravity declares its Box2D test natives in [its own build file](modules/gravity/build.gradle).

- [Core](modules/core/) contains the base game content.
- [Astro Bodies](modules/astro-bodies/) draws decorative rocks. The engine owns the shared procedural geometry.
- [Gravity](modules/gravity/) handles orbital forces and Box2D integration.
- [Vector VFX](modules/vfx-vector/) handles lightning and trails.

Use `./gradlew :desktop:sessionSmoke` for ten hidden-window cycles of new game, map, focus loss, hull change, tutorial cancellation and Continue. The task alternates Core-only games with all installed modules, interrupts a starport journey on alternate cycles and deliberately delivers a stale autosave callback. It checks the selected hull, spare engines, credits and save location. Each run uses a new profile and log under `desktop/build/smoke/`. It needs a graphics context and runs with audio disabled.

Use `./gradlew :desktop:sessionSmoke -Ppackaged -Pcycles=4` to run the same exercise against the unbundled distribution. Four cycles cover both Core starters in both module configurations. The task loads the desktop JAR through its manifest and discovers module JARs in `desktop/build/distributions/app-unbundled/modules/`. It bypasses the platform launcher and uses the local JVM.

Test failures fail the build. `--continue` runs independent tasks so you can see other failures in the same run. Open each project's `build/reports/tests/test/index.html` for details. The build also runs advisory Checkstyle, PMD and SpotBugs analysis. Their reports live under that project's `build/reports/`.

### Other Gradle tasks

| Task | Command |
|------|---------|
| Test all projects | `gradlew test --continue` |
| Test modules only | `gradlew -p modules test --continue` |
| Generate engine coverage | `gradlew :engine:jacocoTestReport` |
| Compile only | `gradlew :desktop:classes` |
| Build distributable zip (no bundled JRE) | `gradlew :desktop:distZipUnbundledJRE` |
| Build distributable zip (with bundled JREs) | `gradlew :desktop:distZipBundleJREs` |

The ZIP files appear in `desktop/build/distributions/`. `DestinationSol-unbundled.zip` requires a local Java 25 runtime. From its extracted directory use `java -jar libs/solDesktop.jar` on Windows. `DestinationSol.zip` includes the platform runtimes.

### Troubleshooting

| Symptom | Fix |
|---------|-----|
| `'java' is not recognized` / `java: command not found` | Select an installed JDK 25 using `JAVA_HOME` or run setup on Windows |
| Build fails with `UnsupportedClassVersionError` | Check the Java launcher and daemon with `gradlew --version` and select JDK 25 |
| `gradlew: Permission denied` (Linux / macOS) | Run `chmod +x gradlew` first |
| Game crashes immediately on launch | Open `destinationsol.log` in the project root — the full stack trace is there |
| Gradle hangs downloading dependencies | Check your internet connection; corporate proxies may need configuring in `~/.gradle/gradle.properties` |
| `.\setup.ps1` blocked by execution policy | Use `.\gradlew.bat :desktop:classes` directly |

IntelliJ IDEA imports the project automatically when you open the project directory — a pre-configured **Desktop** run configuration is included. Use the project root as the working directory so the launcher can find `devBuild` and `modules/`.

For Android a little extra setup is needed. See instructions [here](https://github.com/MovingBlocks/DestSolAndroid).

[Steam Release Process](steam/SteamRelease.md)
------------

Contributors
------------
[GitHub contribution stats](https://github.com/MovingBlocks/DestinationSol/graphs/contributors)
[Contribution Leaderboard](http://destinationsol.org/contribute)

* Original creators: [Milosh Petrov](https://github.com/miloshpetrov), [Nika Burimenko](https://github.com/NoiseDoll), Kent C. Jensen, Julia Nikolaeva

* Contributors on GitHub: [Cervator](https://github.com/Cervator), [Rulasmur (PrivateAlpha)](https://github.com/Rulasmur), [theotherjay](https://github.com/theotherjay), [LinusVanElswijk](https://github.com/LinusVanElswijk), [SimonC4](https://github.com/SimonC4), [grauerkoala](https://github.com/grauerkoala), [rzats](https://github.com/rzats), [LadySerenaKitty](https://github.com/LadySerenaKitty), [askneller](https://github.com/askneller), [JGelfand](https://github.com/JGelfand), [AvaLanCS](https://github.com/Avalancs), [scirelli](https://github.com/scirelli), [Sigma-One](https://github.com/Sigma-One), [vampcat](https://github.com/vampcat), [Malanius](https://github.com/Malanius), [AonoZan](https://github.com/AonoZan), [ererbe](https://github.com/ererbe), [SurajDutta](https://github.com/SurajDuta), [jasyohuang](https://github.com/jasyohuang), [Steampunkery](https://github.com/Steampunkery), [Graviton48](https://github.com/Graviton48), [Adrijaned](https://github.com/Adrijaned), [MaxBorsch](https://github.com/MaxBorsch), [sohil123](https://github.com/sohil123), [FieryPheonix909](https://github.com/FieryPheonix909), [digitalripperynr](https://github.com/digitalripperynr), [NicholasBatesNZ](https://github.com/NicholasBatesNZ), [Pendi](https://github.com/ZPendi), [Torpedo99](https://github.com/Torpedo99), [AndyTechGuy](https://github.com/AndyTechGuy), [BenjaminAmos](https://github.com/BenjaminAmos), [dannykelemen](https://github.com/dannykelemen), [msteiger](https://github.com/msteiger), [oniatus](https://github.com/oniatus), [arpitkamboj](https://github.com/arpitkamboj), [manas96](https://github.com/manas96), [IsaacLic](https://github.com/IsaacLic), [Mpcs](https://github.com/Mpcs), [ZPendi](https://github.com/ZPendi), [nailorcngci](https://github.com/nailorcngci), [FearlessTobi](https://github.com/FearlessTobi), [ujjman](https://github.com/ujjman), [ThisIsPIRI](https://github.com/ThisIsPIRI), [Esnardo](https://github.com/Esnardo), [IsaiahBlanks](https://github.com/IsaiahBlanks), [DarkWeird](https://github.com/DarkWeird), [Mystic-Slice](https://github.com/Mystic-Slice), [superusercode](https://github.com/superusercode), [AdamJonsson](https://github.com/AdamJonsson), [sagarg22](https://github.com/sagarg22), [jankeromnes](https://github.com/jankeromnes)
... and your name here? :-) More coming!

* Soundtrack - Provided by [NeonInsect](https://github.com/NeonInsect) ([Soundcloud](https://soundcloud.com/neon-insect)) and copyrighted by him [CC-NC 4.0](https://creativecommons.org/licenses/by-nc/4.0/), free for our use with Destination Sol.
* All sprites from MillionthVector are licensed under a Creative Commons Attribution 4.0 International License - originally reachable at millionthvector.blogspot.id

Apologies in advance for any omissions, contact [Cervator](http://forum.terasology.org/members/cervator.2/) if you believe you've been missed :-)
