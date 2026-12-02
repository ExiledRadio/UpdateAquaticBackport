# Architecture

Update Aquatic Backport is all of 1.13 on Minecraft 1.12.2; it needs Backport Core on both sides.

Code: `src/main/java/com/exiledradio/updateaquaticbackport/`. Entry points: `UpdateAquaticBackport` (the `@Mod`
class) and `ModConfig` (`config/updateaquaticbackport.cfg`).

## Layout

| Class | Path | Notes |
| --- | --- | --- |
| `ModConfig` | `ModConfig.java` | One category per stream, each with its own `enabled` switch. |
| `Content` | `common/Content.java` | Names and registers every stream's blocks and items. |
| `ClientSetup` | `client/ClientSetup.java` | Also starts the client self-tests (see below). |
| `Owners` | `common/Owners.java` | Blocks another family mod owns; `Owners.ours(name)` for other streams' items. |
| `NetworkHandler` | `network/NetworkHandler.java` | Packet ids by stream block (header comment). |
| `LookAndFeel` | `lookfeel/LookAndFeel.java` | Client side in `lookfeel/client/`. |

No other top-level classes. There is no `PatchCheck`, `BiomeWeights`, `ConfigMigration` or `GuiHandler`.
`common/` also holds the shared water code: `PseudoWater` (play without Fluidlogged API), `LegacyWater`,
`RequiredWater`, `WaterSpawning`, `OceanKind`, `ModernWorlds`, `SharedSounds`, `Compat` (soft integrations), and
`common/fluidlogged/FluidloggedAccess` (the only class that names a Fluidlogged API type).

## Features

| Package | What it is | Vanilla version |
| --- | --- | --- |
| `kelp` | Kelp, seagrass, underwater bonemeal | 1.13 |
| `coral` | Coral, coral blocks and fans, sea pickles on reefs | 1.13 |
| `fish` | Cod, salmon, pufferfish, tropical fish, fish buckets | 1.13 |
| `turtle` | Turtles, turtle eggs, scutes, turtle brewing | 1.13 |
| `dolphin` | Dolphins, Dolphin's Grace | 1.13 |
| `phantom` | Phantoms, insomnia, Slow Falling | 1.13 |
| `trident` | Trident and its enchantments, drowned | 1.13 |
| `conduit` | Conduit and Conduit Power | 1.13 |
| `structure` | Shipwrecks, ocean ruins, buried treasure and its map | 1.13 |
| `ocean` | Ocean biomes (temperatures from 1.13's noise, or Biomes O' Plenty's climate in its world type: `BopClimate`; Core's biome weights scale both, `OceanWeights`), icebergs, ocean terrain and monuments, underwater carvers | 1.13 |
| `bubble` | Bubble columns, boat rocking | 1.13 |
| `blocks` | Prismarine stairs and slabs, carved pumpkin, wood blocks, undyed shulker box, placement rules | 1.13 |
| `mobs` | Mob changes: undead sink, squid ink, polar bears on ice, parrots, skeleton horses | 1.13 |
| `mechanics` | 1.13's behavior changes to existing things (leaves, chests, furnace XP, banner markers, floor item frames...) | 1.13 |
| `water` | Water look and feel: biome water colors (`water/WaterColors`, config `water.colorOverrides`; BoP colors in `BopWaterColors`), fog, ambience, gradual air, floating items | 1.13 |
| `swim` | Swimming and crawling (pose engine in Core) | 1.13 |
| `babies` | 26.1's baby turtle model, shown while Game Drops Backport is installed (`babies/client/BabyModels`) | 26.1 |
| `lookfeel` | 1.13's look and feel through Core's presentation system | 1.13 |
| `asm` | The coremod | - |
| `client` | `ClientSetup` | - |
| `common` | Shared registration, ownership and water code | - |
| `compat` | Pillar, RTG (`RtgCompat`, `RtgOceans`), CraftTweaker water colors (`compat/crafttweaker/CtWaterColors`) | - |
| `network` | `NetworkHandler` | - |

Stream W's shared 1.13 blocks (the `woodset` stream) have no package here any more: they come from Core's
`shared.SharedBlocks`; only the `woodset` config category (`axeStripping`) stays.

## What comes from Backport Core

Checked against this repo's imports of `com.exiledradio.backportcore`. Full API: [Core's API](https://github.com/ExiledRadio/BackportCore/blob/main/docs/API.md).

- Waterlogging: `waterlog.Waterloggable`, `waterlog.Waterlogging` (kelp, seagrass, coral, conduit, bubble columns).
- Structures: `structure.*` (`ModernTemplate`, `TemplatePiece`, `ScatteredStructure`, `ScatteredPlacement`,
  `Structures`, `StartRules`...) and `locate.StructureLocate`.
- World generation: `worldgen.*` (`StructurePlacements`, `MonumentTerrain`, `SpawnPrechecks`, `FlatWorlds`) and
  `terrain.*` (`TerrainHeights`, `WorldHeights`, `ModernGeneration`).
- Poses: `pose.*` and `pose.client.PoseClient` (swimming, crawling).
- Look system: `presentation.Presentation`, `presentation.Contribution`, `presentation.client.FogPipeline`,
  `presentation.client.GameMusic`; `CoreConfig.lookAndFeel`; `hud.HudCompat` (air bar with HUD mods).
- Shared blocks: `shared.SharedBlocks` (sea pickle, axe stripping); ownership: `ownership.BlockOwnership`.
- Creative tabs: `creative.CreativePlacement`.
- Settings screen: `settings.Setting`.
- Game events: `gameevent.*` (turtle eggs).
- Advancements: `advancement.AllEffects`.

## Moving into Core 1.6.0

- Q1 (mob-model library, still testing on `claude/q1-model-lib`): `babies/client/model` (`ModelPart`, `Cube`,
  `CubeListBuilder`, `CubeDeformation`, `PartPose`, `PartDefinition`, `MeshDefinition`, `LayerDefinition`,
  `BabyModel`) moves to Core `client.model`. `babies/client/BabyModels` and `BabyTurtleModel` stay.
- Q3 (merged into Core `release-1128`; this repo's `claude/q3-helpers` not merged yet): the composter hand-over in
  `common/Compat` (`compost`, `init`) moves to Core `compat.Composting`.

## Coremod

`asm/UpdateAquaticPlugin` (named in the jar manifest and in `build.gradle` for the run tasks; no MixinBooter). Ten
transformers in `asm/`, one class per patch (`PumpkinHeadPatch`, `PumpkinGolemPatch`, `WoodPickBlockPatch`,
`LeafDecayPatch`, `CactusSignPatch`, `SwampHutPotPatch`, `CreativeSleepPatch`, `ChestPairingPatch`,
`FurnaceXpPatch`, `SmallMechanicsPatch`), sharing `asm/Patches`. Documented in [docs/PATCHES.md](docs/PATCHES.md),
which also lists the patches that moved to Core.

## Self-tests

Tests live in `src/selftest/java/com/exiledradio/updateaquaticbackport/selftest/`, compiled in only when
`-Pselftest` is set. The value is passed to the game as `updateaquaticbackport.selftest`; it is a comma-separated
list of test names, and `all` runs every test except `oceanlegacy`.

```
./gradlew runServer -Pselftest=all            # every server test; logs SELFTEST DONE pass=N fail=M
./gradlew runServer -Pselftest=kelp,coral     # by name (see SelfTestRunner.TESTS)
./gradlew runServer -Pselftest=oceanlegacy    # not in all
python tools/check_assets.py                  # after any run: every state and item can be drawn and named
./gradlew runClient -Pselftest=client         # title-screen look and feel (ClientLookFeelTest)
./gradlew runClient -Pselftest=clientwater    # also clientcmd, clientmech, clientbanner (see ClientSetup)
```

Build the release jar after the last test run: run tasks rewrite `build/libs` with an unobfuscated jar that
contains the test classes.

- `tools/flat/selftest.sh [preset]`: runs the `flat` group in a fresh superflat world, then restores
  `server.properties`.

## tools/

| Folder/script | What it does |
| --- | --- |
| `assets.py` | Shared helpers for the generators: textures, models, sounds and names from modern Minecraft; merges lang and sounds blocks |
| `check_assets.py` | Checks the self-test's state and item dumps against the resources |
| `kelp/`, `coral/`, `fish/`, `turtle/`, `dolphin/`, `phantom/`, `trident/`, `conduit/`, `bubble/`, `blocks/`, `mobs/`, `swim/`, `water/generate.py`, `common/generate.py` | Asset generators for each stream (`generate.py`) |
| `ocean/generate.py` | Config names; checks the biome names in code against 1.18's |
| `structure/generate.py` | Shipwreck and ocean ruin files, loot tables, the map icon and name, from the 26.3 jar |
| `water/bop_colors.py` | Writes `water/BopWaterColors` from modern Biomes O' Plenty's sources |
| `common/pseudo_water.py` | Blockstates for playing without Fluidlogged API (`blockstates/pseudo_water/`) |
| `babies/textures.py` | 26.1's baby textures from the 26.3 jar |
| `babies/png_rgba.py` | Rewrites keyed (tRNS) PNG transparency as alpha so 1.12.2 draws it |
| `flat/selftest.sh` | Superflat self-test run |
| `lang/` | `build_langs.py` (the 18 family languages), `vanilla_keys.py` (which keys take vanilla names), `vanilla_text.py` (Core's vanilla-text files), `langs.json`, `translations/` |

## docs/

Plain Markdown: hand-written plans, API notes, patch notes and checklists, read on GitHub and in the editor and
diffed with the code. Nothing is generated.

- [PLAN.md](docs/PLAN.md): scope, streams, shared-file rules, family integrations (written before the coremod;
  [PATCHES.md](docs/PATCHES.md) is current on patching).
- [PATCHES.md](docs/PATCHES.md): every bytecode patch.
- [streams/](docs/streams/): one file per stream, with its changelog section and what was tested.
- [MIXIN_DECISION.md](docs/MIXIN_DECISION.md): swimming, crawling and waterlogging design.
- [BACKPORT_CORE_WATERLOGGING.md](docs/BACKPORT_CORE_WATERLOGGING.md): what Core needed for waterlogging.
- [CORE_REQUESTS.md](docs/CORE_REQUESTS.md): requests to Backport Core.
- [CREATIVE_TABS.md](docs/CREATIVE_TABS.md): where each block and item sits in the vanilla tabs.
- [IN_GAME_CHECKLIST.md](docs/IN_GAME_CHECKLIST.md): what needs a look on a real client.
- [SESSION_BRIEFS.md](docs/SESSION_BRIEFS.md): briefs for the stream sessions.
- [curseforge/](docs/curseforge/): description, changelog, screenshots list and icons.
