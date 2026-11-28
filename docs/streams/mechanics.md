# Stream Me: 1.13's behavior changes to existing things

Package `mechanics` (client part `mechanics/client`). Config `mechanics`: `leafDistance`, `squidBiomes`,
`floorItemFrames`, `shapedOutlines` (client), `cactusBreaksSigns`, `placementSounds`, `witchHutMushroom` (new
chunks), `creativeSleep`, `chestPairing`, and since 1.2.5 `furnaceXp`, `bannerMarkers`, `liquidsSpreadOnUpdate`,
`toolsBreakOnLastUse`, `minecartSteering`, `leverParticles` (client), `silkTouchSnow`, `sprucePodzol`, all on by
default, plus `beaconSounds`, `bedDeathMessage`, `mapsShowHighestBlock`, `advancementColors`, `playerListOrder`
(client), `creativeSearchSelect` (client). Entity id 30 (block 30-34): `updateaquaticbackport:item_frame`. Packet id
90 (block 90-94): banner markers. No blocks or items. Patches P7 to P16 (`docs/PATCHES.md`). From the family audit of 2026-11-16
(`family-notes/MECHANICS_AUDIT_2026-11-16.md`), its 1.13 rows.

## Changelog section

*   **Leaves stay up to 6 blocks from a log** (1.12.2: 4), so large trees keep their canopy. Every leaves block
    that uses vanilla's decay, modded ones included.
*   **Squid spawn only in oceans and rivers**, not in swamps, ponds or other water.
*   **Item frames can be placed on floors and ceilings.**
*   **The block outline follows the block's shape**: stairs, fences, panes, iron bars, hoppers, cauldrons,
    anvils, brewing stands and others are no longer outlined as a box.
*   **Signs and banners can be placed beside a cactus**, which breaks it.
*   **Signs, banners, heads and redstone dust make a sound when placed.**
*   **Witch huts have a red mushroom in their flower pot** (new chunks).
*   **Players in Creative can sleep with monsters nearby.**
*   **Chests join as in 1.13**: a chest placed while sneaking stays single, so two chests can stand side by side; a
    chest can be placed beside a double chest or between two chests; a chest joins only a single chest of its kind
    beside it that faces the same way (or, sneaking, the single chest whose side was clicked).

## How it works

*   **Leaves**: patch P7. 1.12.2's marking (`check_decay`, set when a log or leaf nearby goes) still decides when a
    leaf is checked; the check reaches 6 steps, and a broken log marks the leaves 6 around. Leaves 5 and 6 from a
    log stay, as in 1.13. Not done: 1.13 also decays, on a random tick, unmarked leaves already more than 6 from a
    log; in an existing world that would strip leaves 1.12.2 kept (and modded trees built to 1.12.2's rules).
*   **Squid** (`SquidSpawning`): 1.13.1 (18w31a) kept squid to rivers, oceans and beaches; 1.14 dropped the
    beaches, and current Java (1.14.4's biome classes and since) lists squid only in oceans and rivers. Current
    Java wins (`docs/PLAN.md`): at load complete, `EntitySquid`'s entry (that exact class) leaves the water creature
    list of every biome that is neither `OCEAN` nor `RIVER` in the biome dictionary (modded biomes included), and a
    natural squid spawn anywhere else (a later entry, `PotentialSpawns`) is refused. Spawners, eggs and commands
    are left alone. The ocean and river entries keep 1.12.2's weight (the dolphins are weighted against it).
    Needs a restart to change.
*   **Item frames on floors and ceilings** (`EntityFloorItemFrame`, `MechanicsContent.placeFrame`,
    `client/RenderFloorItemFrame`): 1.12.2's `EntityHanging` takes only the four sides, so a frame facing up or
    down is its own entity, a subclass of the vanilla frame (maps, comparators, rotating, breaking and dropping
    all work), with 1.14.4's `ItemFrameEntity` rules: pitch -90 or 90, a box 12 by 12 pixels and 1 thick against
    the block, held up by a solid block, and `Facing` saved as 1.13's index. Using an item frame on the top or
    bottom of a block fails in 1.12.2's item; that click then goes on as a plain item use (after the block had its
    chance to open or flip), where this places the frame along the player's own look and reach, plays its sound
    and uses up one frame (none in Creative). The renderer is 1.12.2's turned by the pitch first, as 1.14.4's.
    With the setting off, existing floor frames stay; no new ones are placed.
*   **Outlines** (`BlockShape`, `client/MechanicsClient`): 17w47a, "blocks with a collision box now have matching
    bounding boxes". 1.13 outlines a block by its shape and draws the shape's edges. Here a hopper, anvil and
    cauldron get 1.14.4's shapes; any other block whose collision is two or more boxes is outlined by them, cut at
    the block's top (fences and walls collide 1.5 high); a one-box block keeps 1.12.2's box. Edges are found as
    `VoxelShape.forEachEdge` finds them and drawn as vanilla's box (black at 40%, 2 pixels, no depth writes). Not
    done: what the crosshair can target is 1.12.2's (1.12.2's stairs already target by their parts).
*   **Cactus**: patch P8. **Witch hut**: patch P9. **Creative sleep**: patch P10.
*   **Chests** (`ChestPairing`, patch P11): the pairing is stored per chest (tile entity Forge data) and every 1.12.2
    reader of the neighbors asks it instead. First skipped (2026-11-17): 1.12.2 has no stored chest type and pairs by
    looking at neighbors in five places; doing it means replacing all of them, which looked too invasive for a
    low-impact item. Done after a player report, gated to vanilla's two chest blocks so other mods' chest subclasses
    (Quark's chests, say) keep their own pairing; Iron Chests and other mods with their own chest blocks are
    untouched. A mod that reads `adjacentChest*` on a vanilla chest sees the stored pairing.
*   **Placement sounds** (`MechanicsContent.placeSound`, 17w47a): 1.12.2's sign, head and redstone items are not
    `ItemBlock`s, and its banner item places on its own; none plays a sound. Forge's place event (server) gives the
    block placed; for a sign, banner, head or redstone dust placed by anything but another mod's `ItemBlock`
    (which plays its own), the block's place sound plays for everyone around at `ItemBlock`'s volume and pitch.

## 1.2.5: gaps from the xisumavoid audit

From `research/xisumavoid/reports/UpdateAquatic.md` (rows marked missing). Tests: `-Pselftest=parity`.

*   **Furnace experience**: patch P12 (`FurnaceXp`).
*   **Banner map markers** (`BannerMarkers`, 1.14.4's `MapBanner`, `MapData.tryAddBanner`, `removeStaleBanners`):
    a filled map used on a banner (Forge's right-click event, both sides answer success) toggles a marker for that map
    in world data `updateaquaticbackport_banner_markers` (by map name: block, base color, custom name). A player holding
    the map removes, every 10 ticks, the markers within 128 blocks whose banner is gone or changed (in loaded chunks, in
    the map's dimension). 1.12.2's map packet carries a decoration's type in 4 bits and no name, so markers go to
    clients in packet 90 (all of a map's, on change and at login) and the client puts them into its map data each
    frame as decorations that draw themselves through Forge's `MapDecoration.render` (1.13's banner icons, cut from
    the 1.13-1.19 `map_icons.png`, and the name under them as 1.14.4's renderer draws it), on held maps and in frames.
*   **Magma**: no random tick (`BubbleContent`), so 1.12.2's boiling never runs. Sneaking: 1.12.2's `Entity.move`
    already skips `onEntityWalk` for a sneaking player on the ground (as 1.14.4's does), so it took no damage before
    either; the audit row was wrong, the test covers it.
*   **Liquids** (`BlockChanges.preInit`): flowing water and lava stop ticking at random. Still lava keeps its random
    tick (fire), as in 1.13.
*   **Tools**, **minecarts**, **levers**: patches P13 to P15.
*   **Silk Touch snow** (`BlockChanges`, harvest drops event): layers, one per layer, as current Java.
*   **Spruce podzol** (`BlockChanges.Saplings`, Forge's terrain bus): a 2x2 spruce is grown here as 1.12.2's sapling
    grows it, then `WorldGenMegaPineTree.generateSaplings` places podzol, as 1.14.4's `MegaPineTree.place` ends.
*   **Recipes** (`BlocksContent.widen`): vanilla's carrot on a stick, dispenser, purpur slab and purpur stairs edited in
    place.
*   **"How Did We Get Here?"**: Backport Core 1.5.0's `advancement.AllEffects` edits the advancement; this mod
    registers Slow Falling, Conduit Power and Dolphin's Grace with it in pre-init (`BlockChanges.preInit`), each only
    while its stream registered the effect.
*   **Commands** (`Commands113`): `/time set noon|midnight` (not with Game Drops Backport, whose `/time` has them);
    `/give` over a stack, split as 1.13's `giveItem`, up to 100 stacks.
*   **Beacon sounds** (`BeaconSounds`, 1.14.4's `BeaconTileEntity`): 1.13's four sound files. After the world tick on
    each 80th tick (when 1.12.2's beacon updates its level) a working beacon hums, and a level that went from 0 or to 0
    since the last look plays the start or stop sound (a beacon seen for the first time, just loaded, plays none);
    breaking a working beacon plays the stop sound; a beacon screen whose powers changed plays the select sound.
*   **Bed explosions** (`BedExplosion`): the bed clicked where it explodes is noted, and its explosion (Forge's detonate
    event, same tick) deals 1.12.2's own damage and knockback itself with today's `badRespawnPoint` source, whose death
    message links MCPE-28723. Death message keys are today's, so the language tool takes Mojang's translations.
*   **Maps**: patch P16.
*   **Advancement colors** (`AdvancementHover`): the hover text of each advancement name in chat is rebuilt as 1.14.4's
    (title in the frame's color with the description appended, so it inherits the color), again after `/reload`.
*   **Client** (`client/ClientChanges`): the player list's ordering (a static final field) is replaced, once, with one
    that compares names ignoring case when the setting is on; a click on the Creative grid selects the search text
    (`setCursorPositionEnd`, `setSelectionPos(0)`), as 1.14.4's `handleMouseClick`. The Creative click is not covered
    by the automated client test.
*   **Turtle eggs** (`turtle/BlockTurtleEgg`): cracking is `block_change`, hatching and losing one of several eggs are
    `block_destroy` (26.3's `TurtleEggBlock`), through Backport Core's game events (nothing happens until a backport
    that listens, such as Wild Update Backport, turns them on). The last egg goes through `World.destroyBlock`, which
    Backport Core 1.5.0's patch P82 makes emit `block_destroy` itself, as today's `destroyBlock`.
*   **Already 1.12.2**: the witch's nose bob (M9): 1.12.2's `ModelWitch.setRotationAngles` has the same code as 1.14.4's.

Left from that report, and why:

*   O7 biome renames: F3 shows `Biome.biomeName`, which mods (Open Terrain Generator, Biomes O' Plenty, RTG configs)
    key on; renaming it is not safe, and F3's text is Backport Core's.
*   O9 Buffet world type: a world type and its screen; large.
*   W2 Distance Swum: the swim stream keeps 1.12.2's numbers on purpose (`swim.md`).
*   X4 all-sides mushroom blocks: 1.13 gives each face its own state (64 combinations); 1.12.2's block has 16 fixed
    variants in its metadata.
*   X12 infested blocks break instantly: 1.13 only; current Java takes half the time of the plain block, 0.75 for
    infested stone, which is 1.12.2's value already.
*   X20 repeater and comparator bottoms: 1.12.2's models already have a stone slab bottom face.
*   M8 new horse model: model and texture work. M13 instant-mining ghost blocks, M14 2-tick repeater into an
    observer, M15 rail placement: timing and client-server fixes inside vanilla methods, each a new patch with no
    clear 1.12.2 cause found yet.
*   U3 frame map marker fixes (MC-73): not clear from the video what changed.
*   U14 statistics: the absorbed, resisted and shield-blocked amounts exist only inside `damageEntity` and
    `attackEntityFrom`; exact numbers need a new patch there.
*   Cmd6 `/bossbar`, Cmd8 `/forceload`: `family-notes/COMMANDS.md` puts them in Core; Core 1.5.0 does not have them.

## Not done

*   The 1.13 anvil's detailed collision (its outline is 1.13's; walking against it is still 1.12.2's box).

## Tests (`-Pselftest=chests`)

Chests placed by a real player's item use: two placed side by side while sneaking stay single (pairing, container
size, `adjacentChest*` fields), through a block update and saved and read back; a normal placement joins a single
chest facing the same way, saved; a third chest beside a double is allowed and single, the double unchanged; a chest
placed between two singles joins the one on its left only; chests facing different ways do not join; sneaking against a
single chest's side joins it with its facing; a trapped chest and a chest never join, two trapped chests do; a hopper
sees 54 or 27 slots, a comparator reads the other half's items only for a double, the item handler has 54 or 27 slots;
the update packet and tag carry the pairing; breaking a half leaves the other single; two chests without a stored
pairing pair as 1.12.2 and get it stored; with the setting off the two singles are one double and a chest beside them is
refused again, and with it on again they are single. Client (`clientmech`): a pair placed while sneaking opens as 27
slots, a normal pair as 54, and `ua_mech_chests.png` shows the double and the two singles.

## Tests (`-Pselftest=mechanics`)

Leaves (distances, decay at 7, edges do not connect, setting off at 5, a broken log marks 6), squid (the lists of
oceans, rivers, this mod's oceans and seven other biomes; a natural spawn in a swamp refused, a spawner's not),
floor frames (valid on a floor and under a ceiling, not in the air, pitch, box, `Facing` saved as 1, read back
with its item, a real player looking down places one and uses one up, looking at nothing or with the setting off
does not), cactus (signs and banners allowed, setting off refused, the cactus breaks), sounds (sign, banner, head,
redstone dust through Forge's item placement; setting off silent), witch hut (red mushroom; setting off empty),
sleep (survival `NOT_SAFE`, Creative `OK`, setting off `NOT_SAFE`), outlines (stone none, a stair 18 edges, a corner
fence 18 edges 1 high, a lone post none, hopper, cauldron and anvil shapes, a fence gate none).

Client (`runClient -Pselftest=clientmech`, `ClientMechanicsTest`): in a flat Creative world the client has the
floor and ceiling frames, the crosshair lands on stairs, a corner fence and a hopper, and screenshots
(`eclipse/screenshots/ua_mech_*.png`) show three floor frames lying flat with their items, a ceiling frame lit under
stone (its eye height is 0, as 1.14.4's; 1.12.2's default read the light inside the block above and drew it black),
and the stairs, L-shaped fence (vanilla's square box with the setting off) and hopper outlined by their shapes.
