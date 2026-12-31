# Advanced Rocketry

**Minecraft 1.21.1 · NeoForge · Active development**　|　English · [简体中文](README.zh-CN.md)

<p align="center">
  <img src="LOGO.jpg" alt="Advanced Rocketry logo" width="200"><br>
  <sub>AI-generated logo</sub>
</p>

Build a rocket block by block, fly it to the Moon, and keep your first outpost pressurized. Once you have a foothold in orbit, you can expand your station, mine the planet below and take the whole station to another world.

This is the NeoForge port of the original Minecraft 1.12.2 mod. The main journey is ready for playtesting. Some features from the original are still being ported, and saves made with development builds can change between versions.

No additional mods are required. Recommended integrations include Create, JEI or EMI, Create: Aeronautics and Mekanism.

**Please help us test.** Try one flight in a fresh world and [tell me what happened](https://github.com/passplease-organization/AdvancedRocketry/issues/new/choose). A confusing instruction, a machine that gives no feedback or a recipe that blocks survival progression is worth reporting even when the game never crashes. Reports in English and Chinese are welcome.

![The same rocket before ignition and lifting off beside the factory](docs/images/advanced-rocketry/liftoff.png)

[Releases](https://github.com/passplease-organization/AdvancedRocketry/releases) · [Gameplay overview and screenshots](MOD_DESCRIPTION.md) · [Open issues](https://github.com/passplease-organization/AdvancedRocketry/issues)

## Development and playtesting

Start with the **Ponder guide on aluminum ore**. Its two chapters cover the first Moon flight and the journey from a station module to a warp jump. Back up any world you want to keep before testing a new build.

**What have I tested?** While working on the port with Codex, I wrote GameTests to check how the mod behaves. I've also tried launching rockets and deploying space stations myself. I'm maintaining this project on my own, and there's only so much I can test. If anything goes wrong, please [open an issue](https://github.com/passplease-organization/AdvancedRocketry/issues/new/choose).

**Want to improve the artwork?** The current interfaces, textures, LOGO and Ponder scenes were all designed and made with AI. I have no art background, and honestly, I trust the AI's eye more than my own. I don't have a style guide or a list of requirements. If you have a better design in mind, please send the change as a [pull request](https://github.com/passplease-organization/AdvancedRocketry/pulls). I can't turn art suggestions into finished assets myself, so I'm only taking hands-on contributions for visual changes.

### Sending useful feedback

[Search existing reports](https://github.com/passplease-organization/AdvancedRocketry/issues) or [open an issue](https://github.com/passplease-organization/AdvancedRocketry/issues/new/choose). Include the mod, Minecraft and NeoForge versions, relevant add-ons, game mode and server type. Describe the steps, what you expected and what happened. For a crash, attach the crash report and relevant lines from `logs/latest.log` after removing private information.

For a machine problem, a screenshot showing the controller, ports and surrounding blocks helps me rebuild it. If you get stuck in Ponder, name the scene and the step. Art, translation and tutorial contributions are welcome. Much of this port and its draft artwork was developed with AI assistance, and hands-on review is especially valuable.

## How the mod is organized

A launch crosses several systems. Follow the same rocket through the code to see where each decision is made.

1. **Blocks become a vehicle.** [TileRocketBuilder](src/main/java/passplease/advancedRocketry/tile/multiblock/TileRocketBuilder.java) checks access and the pad. [RocketScanner](src/main/java/passplease/advancedRocketry/rocket/RocketScanner.java) calculates mass, thrust, seats and fuel requirements. [RocketEntity](src/main/java/passplease/advancedRocketry/entity/RocketEntity.java) captures the structure and its block entity data.
2. **The server flies the rocket.** [RocketFlight](src/main/java/passplease/advancedRocketry/entity/RocketFlight.java) handles countdown, ascent, transit and descent. [FlightPlan](src/main/java/passplease/advancedRocketry/rocket/FlightPlan.java) resolves destinations and reserves a landing site. [RocketEvent](src/main/java/passplease/advancedRocketry/api/RocketEvent.java) exposes flight events to integrations.
3. **Orbit changes persistent world state.** [DimensionManager](src/main/java/passplease/advancedRocketry/dimension/DimensionManager.java) connects celestial bodies to dimensions. [StationModule](src/main/java/passplease/advancedRocketry/stations/StationModule.java) carries the packed structure. [StationManager](src/main/java/passplease/advancedRocketry/dimension/StationManager.java) and [StationDeployment](src/main/java/passplease/advancedRocketry/dimension/StationDeployment.java) place it and commit the station on successful deployment. Packing alone allocates no station ID.
4. **The client shows the result.** [Network handlers](src/main/java/passplease/advancedRocketry/network/NetworkRegister.java) carry player actions and state updates. [Client rendering](src/main/java/passplease/advancedRocketry/client) and [Ponder scenes](src/main/java/passplease/advancedRocketry/ponder) handle visuals and tutorials.

Two other useful starting points are the [atmosphere system](src/main/java/passplease/advancedRocketry/atmosphere) for sealing, exposure and protection, and the [data pack](src/main/resources/data/advancedrocketry) for planet definitions, multiblock layouts, rocket fuels and recipes.

## Building and checking changes

Use **JDK 21** and the checked-in Gradle wrapper. The project pins NeoForge **21.1.252** in [gradle.properties](gradle.properties). On Windows, replace `./gradlew` with `gradlew.bat`.

| Command | Purpose |
| --- | --- |
| `./gradlew runClient` | Start the development client for gameplay, rendering and Ponder checks. |
| `./gradlew build` | Build the JAR under `build/libs` and check packaged GameTest templates. |
| `./gradlew runGameTestServer` | Run server-side behavior tests in a GameTest world. |

A build checks the test resources. Running the server exercises the behavior. See [verified cases](src/main/java/passplease/advancedRocketry/gametest/FINISHED.md) for results and their test environments, [pending checks](src/main/java/passplease/advancedRocketry/gametest/TODO.md) for gaps and [test notes](src/main/java/passplease/advancedRocketry/gametest/STATUS.md) for implementation progress. Several engineering notes are in Chinese.

[MIT license](LICENSE)
