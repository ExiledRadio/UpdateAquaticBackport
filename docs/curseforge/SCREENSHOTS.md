# Images

`DESCRIPTION.md` names each image by its file name. Once a shot is on the project's Images tab, put its URL in the
table and swap the file name in `DESCRIPTION.md` for it, as Village & Pillage's page does.

Scenes are in the `Backport Showcase` instance. The 2026-12 revamp (R2-R5 in
`Releases/screenshot-scenes/REVAMP_PLAN.md`) replaced most of them. Its scenes were built on the
`G:\VBPTest\showcase-uabb` rig, in `AquaticBeesShowcase`, a copy of the instance's seed 171 world, so the
coordinates below are the instance's. The finals are in `Releases/screenshot-scenes/uabb-review/finals/`, named as below: shot with Complementary Reimagined r5.7.1 (default settings) under OptiFine HD U G5, from a client with the instance's mods joined to the rig, so the instance itself was not used.

| File | Where it sits | Replaces | Scene | Taken | URL |
| --- | --- | --- | --- | --- | --- |
| `ua-coral-reef-hero.jpg` | header | `ua-coral-reef-dolphins` | Hero reef | yes | |
| `ua-frozen-ocean-icebergs.jpg` | Oceans | | 23 (`SCENES.md`) | no | |
| `ua-shipwreck-kelp-forest.jpg` | Oceans | | 8 (`SCENES.md`) | yes | |
| `ua-turtle-beach-sunset.jpg` | Sea life | | 9 (`SCENES.md`) | yes | |
| `ua-turtle-eggs-hatching.jpg` | Sea life | new | Turtle hatch | yes | |
| `ua-dolphins-boat.jpg` | Sea life | new | Dolphins | yes | |
| `ua-dolphins-leaping.gif` | Sea life | new | Dolphins GIF | yes | |
| `ua-riptide-rain.jpg` | The drowned and phantoms | `ua-beach-house-interior` | Riptide | yes | |
| `ua-riptide-rain.gif` | The drowned and phantoms | new | Riptide | yes | |
| `ua-drowned-phantoms-dusk.jpg` | The drowned and phantoms | `ua-drowned-trident-phantoms` | Drowned at dusk | yes | |
| `ua-conduit-active.jpg` | Shipwrecks, ruins and treasure | `ua-ocean-ruins-sea-lanterns` | Conduit | yes | |
| `ua-conduit-switching-on.gif` | Shipwrecks, ruins and treasure | new | Conduit GIF | yes | |
| `ua-swimming.jpg` | Swimming | `ua-swimming` | Swimming | yes | |
| `ua-bubble-column-lift.gif` | Swimming | `ua-kelp-forest-bubble-columns` | Bubble columns | yes | |
| `ua-whirlpool-boat.gif` | Swimming | new | Bubble columns | yes | |
| `ua-tide-pool.jpg` | Everything else | `ua-coral-aquarium-clear` | Seaside | yes | |
| `ua-seaside-cottage.jpg` | Everything else | `ua-new-blocks-beach-house` | Seaside | yes | |
| `ua-settings.png` | Everything else | | none, see below | no | |

All URLs are prefixed with `https://media.forgecdn.net/attachments/`. Delete each replaced image from the Images tab
once its replacement is live.

## Building the revamp scenes in the instance

Each scene is a command list in `G:\VBPTest\showcase-uabb\scenes\<scene>.txt`, written by the script of the same
name in `G:\VBPTest\showcase-uabb\tools\scenes\`. To build one in another copy of the world, copy the `.txt` into
that server's scenes folder and run `/sch file <scene>` (ShowcaseHelper). Never build over plain RCON.

*   `ua_hero_reef`, `ua_drowned_dusk`, `ua_turtle_hatch`, `ua_seaside`, `ua_conduit_day`, `ua_dolphins_boat`.
*   `ua_rigs`: the bubble column and whirlpool and the barrier pen for the dolphins and riptide.
*   `ua_seaside` replaces scene 25's shack and aquarium on the bay island.
*   For the conduit GIF, rebuild with `python ua_conduit_day.py gif`, which leaves out the sea lantern at
    `198 60 826`.

Set `/gamerule drowningDamage false` and give water breathing for the underwater shots.

## Stills

| Scene | Teleport | Time | Notes |
| --- | --- | --- | --- |
| Hero reef | `/tp @p 192.5 56 779.5 180 -6` | 6000 | 8 blocks down. Every ocean mob in a semicircle of coral mounds, frozen. |
| Drowned at dusk | `/tp @p 197.5 64 630.5 90 2` | 13000 | Sun just set ahead. Hidden light blocks keep the drowned readable. |
| Turtle hatch | `/tp @p 251.5 64 637.5 0 24` | 1000 | Eggs at every crack stage, hatchlings heading for the cove. |
| Dolphins | `/tp @p 334.5 63 744.5 180 -6` | 5000 | Standing on a post at the waterline; dolphins frozen mid-leap by a boat. |
| Swimming | `/tp @p 192.5 57.6 771.0 0 6` | 6000 | F5 twice for the front view, sprint-swim along the reef, F2 while moving. |
| Riptide | `/tp @p 334.5 60.0 737.5 180 -40` | 6000 | `/weather rain`, hold a Riptide II trident (`/enchant @p updateaquaticbackport:riptide 2`). Draft camera: `342.5 64.6 731.0`, yaw 90, pitch -16; in the instance use F5 once, charge and release. |
| Conduit | `/tp @p 193.5 60 823.5 -45 24` | 6000 | 7 blocks down. The conduit wakes a second or two after the chunk loads. |
| Seaside cottage | `/tp @p 215.5 65 667.5 0 -5` | 9000 | End of the dock. |
| Tide pool | `/tp @p 226.5 66.5 676.5 0 52` | 6000 | Looking down into the pool: live coral in the water, dead coral on the dry rim. |

## GIFs

4 to 6 seconds, daylight, full opaque frames with one palette, under 4 MB. Stand still unless the notes say otherwise.

| GIF | Teleport | Time | Setup |
| --- | --- | --- | --- |
| Bubble column lift | `/tp @p 306.5 54.1 740.5 0 -15` | 6000 | Soul sand column. Adventure mode, F5 twice. Teleport back to the bottom every 2.4 seconds; three lifts. |
| Whirlpool boat | `/tp @p 318.5 63 744 180 32` | 6000 | `/setblock 318 53 740 minecraft:sand`, `/summon minecraft:boat 318.5 62.6 740.5 {Type:"spruce"}`, start recording, then `/setblock 318 53 740 minecraft:magma` after 1.5 seconds. |
| Dolphins leaping | `/tp @p 334.5 62 744 180 8` | 6000 | Boat at `333.5 62.6 738.5`. Summon six dolphins at y 59.5 in the pen with `{Air:60}` to `{Air:200}` so they race up and leap. Record about 20 seconds and cut. |
| Riptide in the rain | `/tp @p 341.5 60.0 737.5 90 -40` | 6000 | Rain, Riptide II trident. Camera south of the pen at `337.0 64.2 746.0`, yaw 180, pitch -14, so the launch crosses the frame in front of the land and mountain. Wait for the far chunks before recording. One charged throw, 2 seconds. |
| Conduit switching on | as the Conduit still | 6000 | Scene built with `gif`. Start recording, then `/setblock 198 60 826 minecraft:sea_lantern` after 2.5 seconds. |

## Shots without a scene

*   **Settings.** Main menu, Mods, Mod Options, Update Aquatic's page in Backport Core's settings screen, the same
    framing as `vp-settings-new.png`.

## Icon

`docs/curseforge/icon.png` is the 512x512 CurseForge avatar: the family's Update Aquatic icon,
`docs/curseforge/family-icons/update-aquatic-backport.png` in Village & Pillage's repository, copied
unchanged, in the same frame as the rest of the family. `icon-400.png` is CurseForge's stated 400x400.

`src/main/resources/pack.png` is the same icon at 128x128, the logo in the in-game mod list
(`"logoFile": "pack.png"` in `mcmod.info`).

Both smaller sizes are Lanczos downscales of the 512 file. To regenerate them after the family icon
changes, from the repository root:

```
python -c "from PIL import Image; im = Image.open('docs/curseforge/icon.png').convert('RGBA'); im.resize((400, 400), Image.LANCZOS).save('docs/curseforge/icon-400.png'); im.resize((128, 128), Image.LANCZOS).save('src/main/resources/pack.png')"
```
