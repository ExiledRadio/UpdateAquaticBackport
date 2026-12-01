package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.backportcore.ownership.CopyRemapping;
import com.exiledradio.backportcore.shared.AxeStripping;
import com.exiledradio.backportcore.shared.BlockSeaPickle;
import com.exiledradio.backportcore.shared.SharedBlocks;
import com.exiledradio.backportcore.shared.Wood;
import com.exiledradio.updateaquaticbackport.ModConfig;
import com.exiledradio.updateaquaticbackport.common.Owners;

import net.minecraft.block.Block;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockPressurePlate;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.registries.IForgeRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stripped logs and wood, the five woods' trapdoors, buttons and pressure plates, blue ice and sea pickles, which this
 * mod had until 1.3.1 and Backport Core has since 1.5.1 (its shared blocks): registration, every state, crafting,
 * smelting, stripping (with this mod's {@code woodset.axeStripping} switch), redstone, blue ice and sea pickles, and
 * the renames of a world saved with this mod's or Village &amp; Pillage's. The same checks as before, now on Core's
 * blocks, in this mod's game.
 */
public final class WoodsetSelfTest implements SelfTest {

    @Override
    public String name() {
        return "woodset";
    }

    private static Block block(String name) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation("backportcore", name));
    }

    private static Item item(String name) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation("backportcore", name));
    }

    @Override
    public void run(Check c) throws Exception {
        WorldServer world = c.world;
        c.ok(SharedBlocks.registers("stripped_oak_log") && SharedBlocks.registers("sea_pickle"), "Backport Core registers them");

        // 1. registration -----------------------------------------------------------------------
        List<String> names = new ArrayList<String>();
        for (Wood w : Wood.values()) {
            names.add("stripped_" + w.name + "_log");
            names.add("stripped_" + w.name + "_wood");
        }
        for (Wood w : Wood.values()) {
            if (w.hasOwnRedstone()) {
                names.add(w.name + "_trapdoor");
                names.add(w.name + "_button");
                names.add(w.name + "_pressure_plate");
            }
        }
        names.add("blue_ice");
        for (String n : names) {
            Block b = block(n);
            c.ok(b != null && new ResourceLocation("backportcore", n).equals(b.getRegistryName()), "block " + n);
            c.ok(item(n) instanceof ItemBlock && Item.getItemFromBlock(b) == item(n), "item " + n);
            c.ok(b != null && b.getCreativeTab() != null
                    && b.getCreativeTab() == com.exiledradio.backportcore.creative.VanillaOrder.tab("minecraft:" + n),
                    "vanilla creative tab " + n);
        }
        c.eq(29, SharedBlocks.blocks().size(), "block count, with the sea pickle");
        for (Block b : SharedBlocks.blocks()) {
            for (IBlockState s : b.getBlockState().getValidStates()) {
                c.ok(b.getStateFromMeta(b.getMetaFromState(s)) == s, "meta round trip " + s);
            }
        }

        // 2. crafting ----------------------------------------------------------------------------
        for (Wood w : Wood.values()) {
            ItemStack log = new ItemStack(block("stripped_" + w.name + "_log"));
            ItemStack bark = new ItemStack(block("stripped_" + w.name + "_wood"));
            ItemStack planks4 = new ItemStack(Blocks.PLANKS, 4, w.planksMeta());
            Crafting.expect(c, Crafting.grid(1, 1, log), planks4, w.name + " planks from stripped log");
            Crafting.expect(c, Crafting.grid(1, 1, bark), planks4, w.name + " planks from stripped wood");
            Crafting.expect(c, Crafting.grid(2, 2, log, log, log, log), new ItemStack(bark.getItem(), 3), w.name + " stripped wood");
            ItemStack p = new ItemStack(Blocks.PLANKS, 1, w.planksMeta());
            if (w.hasOwnRedstone()) {
                Crafting.expect(c, Crafting.grid(3, 2, p, p, p, p, p, p), new ItemStack(block(w.name + "_trapdoor"), 2), w.name + " trapdoor");
                Crafting.expect(c, Crafting.grid(1, 1, p), new ItemStack(block(w.name + "_button")), w.name + " button");
                Crafting.expect(c, Crafting.grid(2, 1, p, p), new ItemStack(block(w.name + "_pressure_plate")), w.name + " pressure plate");
            } else {
                Crafting.expect(c, Crafting.grid(3, 2, p, p, p, p, p, p), new ItemStack(Blocks.TRAPDOOR, 2), "oak trapdoor");
                Crafting.expect(c, Crafting.grid(1, 1, p), new ItemStack(Blocks.WOODEN_BUTTON), "oak button");
                Crafting.expect(c, Crafting.grid(2, 1, p, p), new ItemStack(Blocks.WOODEN_PRESSURE_PLATE), "oak pressure plate");
            }
        }
        for (String r : new String[] {"trapdoor", "wooden_button", "wooden_pressure_plate"}) {
            c.ok(ForgeRegistries.RECIPES.getValue(new ResourceLocation("minecraft", r)) != null, "vanilla recipe kept " + r);
        }
        ItemStack pi = new ItemStack(Blocks.PACKED_ICE);
        Crafting.expect(c, Crafting.grid(3, 3, pi, pi, pi, pi, pi, pi, pi, pi, pi), new ItemStack(block("blue_ice")), "blue ice");

        // 3. smelting, fuel, fire, ore dictionary ------------------------------------------------
        for (Wood w : Wood.values()) {
            for (String kind : new String[] {"_log", "_wood"}) {
                Block b = block("stripped_" + w.name + kind);
                c.ok(Crafting.same(FurnaceRecipes.instance().getSmeltingResult(new ItemStack(b)), new ItemStack(Items.COAL, 1, 1)), "charcoal " + b);
                c.eq(300, TileEntityFurnace.getItemBurnTime(new ItemStack(b)), "fuel " + b);
                c.ok(Blocks.FIRE.getFlammability(b) == 5 && Blocks.FIRE.getEncouragement(b) == 5, "flammable " + b);
                c.ok(Crafting.containsItem(OreDictionary.getOres("logWood"), new ItemStack(b)), "logWood " + b);
            }
            if (w.hasOwnRedstone()) {
                c.eq(100, TileEntityFurnace.getItemBurnTime(new ItemStack(block(w.name + "_button"))), "fuel button " + w.name);
                c.eq(300, TileEntityFurnace.getItemBurnTime(new ItemStack(block(w.name + "_trapdoor"))), "fuel trapdoor " + w.name);
                c.eq(300, TileEntityFurnace.getItemBurnTime(new ItemStack(block(w.name + "_pressure_plate"))), "fuel plate " + w.name);
            }
        }

        BlockPos origin = c.area().up();
        EntityPlayerMP player = Players.real(world, "woodset");

        // 4. axe stripping, through the server's real right-click path -------------------------
        player.interactionManager.setGameType(GameType.SURVIVAL);
        int i = 0;
        for (Block logBlock : new Block[] {Blocks.LOG, Blocks.LOG2}) {
            for (IBlockState s : logBlock.getBlockState().getValidStates()) {
                BlockPlanks.EnumType type = logBlock == Blocks.LOG ? s.getValue(BlockOldLog.VARIANT) : s.getValue(BlockNewLog.VARIANT);
                Wood w = Wood.of(type);
                BlockLog.EnumAxis axis = s.getValue(BlockLog.LOG_AXIS);
                BlockPos at = origin.add(i % 16 * 2, 0, i / 16 * 2);
                i++;
                world.setBlockState(at, s);
                ItemStack axe = new ItemStack(Items.IRON_AXE);
                player.setHeldItem(EnumHand.MAIN_HAND, axe);
                EnumActionResult r = player.interactionManager.processRightClickBlock(player, world, axe, EnumHand.MAIN_HAND, at,
                        EnumFacing.UP, 0.5F, 1.0F, 0.5F);
                IBlockState got = world.getBlockState(at);
                Block want = block("stripped_" + w.name + (axis == BlockLog.EnumAxis.NONE ? "_wood" : "_log"));
                BlockLog.EnumAxis wantAxis = axis == BlockLog.EnumAxis.NONE ? BlockLog.EnumAxis.Y : axis;
                c.eq(EnumActionResult.SUCCESS, r, "strip result " + s);
                c.ok(got.getBlock() == want && got.getValue(BlockLog.LOG_AXIS) == wantAxis, "strip " + s + " -> " + got);
                c.eq(1, axe.getItemDamage(), "axe damage");
                click(player, world, axe, at);
                c.ok(world.getBlockState(at) == got && axe.getItemDamage() == 1, "strip twice " + got);
            }
        }
        c.eq(24, i, "strip cases");
        BlockPos at = origin.add(0, 0, 8);
        IBlockState spruce = Blocks.LOG.getDefaultState().withProperty(BlockOldLog.VARIANT, BlockPlanks.EnumType.SPRUCE)
                .withProperty(BlockLog.LOG_AXIS, BlockLog.EnumAxis.X);
        world.setBlockState(at, spruce);
        ItemStack stick = new ItemStack(Items.STICK);
        player.setHeldItem(EnumHand.MAIN_HAND, stick);
        click(player, world, stick, at);
        c.ok(world.getBlockState(at) == spruce, "stick does not strip");
        ItemStack gold = new ItemStack(Items.GOLDEN_AXE);
        player.setHeldItem(EnumHand.MAIN_HAND, gold);
        ModConfig.woodset.axeStripping = false;
        click(player, world, gold, at);
        c.ok(world.getBlockState(at) == spruce, "axeStripping=false");
        ModConfig.woodset.axeStripping = true;
        click(player, world, gold, at);
        c.ok(world.getBlockState(at).getBlock() == block("stripped_spruce_log")
                && world.getBlockState(at).getValue(BlockLog.LOG_AXIS) == BlockLog.EnumAxis.X, "golden axe strips");
        c.ok(AxeStripping.isAxe(new ItemStack(Items.DIAMOND_AXE)) && !AxeStripping.isAxe(new ItemStack(Items.IRON_PICKAXE)), "is an axe");
        c.ok(AxeStripping.stripped(Blocks.PLANKS.getDefaultState()) == null, "planks not strippable");

        // 5. logs place with an axis and are wood ------------------------------------------------
        at = origin.add(0, 0, 10);
        world.setBlockState(at, Blocks.STONE.getDefaultState());
        Block slog = block("stripped_birch_log");
        ItemStack held = new ItemStack(slog);
        player.setHeldItem(EnumHand.MAIN_HAND, held);
        held.getItem().onItemUse(player, world, at, EnumHand.MAIN_HAND, EnumFacing.EAST, 1.0F, 0.5F, 0.5F);
        IBlockState placed = world.getBlockState(at.east());
        c.ok(placed.getBlock() == slog && placed.getValue(BlockLog.LOG_AXIS) == BlockLog.EnumAxis.X, "log placed on east face " + placed);
        c.ok(slog.isWood(world, at.east()) && slog.canSustainLeaves(placed, world, at.east()), "log is wood");
        c.eq("axe", slog.getHarvestTool(placed), "log harvest tool");
        c.eq(BlockLog.EnumAxis.Z, placed.withRotation(Rotation.CLOCKWISE_90).getValue(BlockLog.LOG_AXIS), "log rotates");

        // 6. trapdoors, buttons and plates behave as the oak ones -------------------------------
        for (Wood w : Wood.values()) {
            if (!w.hasOwnRedstone()) {
                continue;
            }
            BlockPos row = origin.add(0, 0, 12 + w.ordinal() * 3);
            trapdoor(c, world, player, row, block(w.name + "_trapdoor"), w.name);
            trapdoor(c, world, player, row.add(6, 0, 0), Blocks.TRAPDOOR, "oak");
            button(c, world, player, row.add(12, 0, 0), block(w.name + "_button"), w.name);
            plate(c, world, row.add(18, 0, 0), block(w.name + "_pressure_plate"), w.name);
            c.eq(Blocks.WOODEN_BUTTON.tickRate(world), block(w.name + "_button").tickRate(world), "button tick rate " + w.name);
        }

        // 7. blue ice -----------------------------------------------------------------------------
        Block blue = block("blue_ice");
        BlockPos area = c.area().up();
        world.setBlockState(area, blue.getDefaultState());
        c.ok(Math.abs(blue.getSlipperiness(blue.getDefaultState(), world, area, null) - 0.989F) < 1e-6, "blue ice slipperiness");
        c.ok(blue.getDrops(world, area, blue.getDefaultState(), 0).isEmpty(), "blue ice drops nothing");
        c.ok(blue.canSilkHarvest(world, area, blue.getDefaultState(), player), "blue ice silk touch");
        c.ok(!blue.getTickRandomly() && blue.getDefaultState().getMaterial() == Material.PACKED_ICE, "blue ice never melts");
        c.eq("pickaxe", blue.getHarvestTool(blue.getDefaultState()), "blue ice pickaxe");

        // 8. sea pickles ----------------------------------------------------------------------------
        seaPickleRegistered(c);
        Block pickle = block("sea_pickle");
        Item pickleItem = Item.getItemFromBlock(pickle);
        at = area.add(4, 0, 0);
        world.setBlockState(at, Blocks.STONE.getDefaultState());
        ItemStack pickles = new ItemStack(pickleItem, 8);
        player.setHeldItem(EnumHand.MAIN_HAND, pickles);
        pickleItem.onItemUse(player, world, at, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 1.0F, 0.5F);
        BlockPos p = at.up();
        IBlockState ps = world.getBlockState(p);
        c.ok(ps.getBlock() == pickle && ps.getValue(BlockSeaPickle.PICKLES) == 1 && !ps.getValue(BlockSeaPickle.WATERLOGGED), "pickle placed dry " + ps);
        c.eq(0, ps.getLightValue(world, p), "dry pickle dark");
        for (int n = 2; n <= 5; n++) {
            boolean added = pickle.onBlockActivated(world, p, world.getBlockState(p), player, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 0.5F, 0.5F);
            c.eq(n <= 4, added, "add pickle " + n);
        }
        c.eq(4, world.getBlockState(p).getValue(BlockSeaPickle.PICKLES), "four pickles");
        // Current Java: water beside a pickle does nothing; only water in it (waterlogged) lights it.
        world.setBlockState(p.north(), Blocks.WATER.getDefaultState(), 3);
        c.eq(0, world.getBlockState(p).getLightValue(world, p), "water beside does not light it");
        world.setBlockToAir(p.north());
        com.exiledradio.backportcore.waterlog.Waterlogging.setWater(world, p, true, 3);
        c.eq(15, world.getBlockState(p).getLightValue(world, p), "four waterlogged pickles give 15");
        com.exiledradio.backportcore.waterlog.Waterlogging.setWater(world, p, false, 3);
        c.eq(0, world.getBlockState(p).getLightValue(world, p), "drained goes dark");
        c.eq(pickle, world.getBlockState(p).getBlock(), "and is not broken by draining");
        for (int n = 1; n <= 4; n++) {
            IBlockState wet = pickle.getDefaultState().withProperty(BlockSeaPickle.PICKLES, n).withProperty(BlockSeaPickle.WATERLOGGED, true);
            c.eq(3 + 3 * n, wet.getLightValue(), "light " + n);
        }
        world.setBlockToAir(at);
        c.ok(world.isAirBlock(p), "pickle pops without support");
        c.eq(4, countDrops(world, p, pickleItem), "pickle drops 4");

        // 9. a world saved with this mod's or Village & Pillage's ----------------------------------
        @SuppressWarnings("unchecked")
        IForgeRegistry<Block> blocks = (IForgeRegistry<Block>) (Object) ForgeRegistries.BLOCKS;
        List<RegistryEvent.MissingMappings.Mapping<Block>> old = new ArrayList<RegistryEvent.MissingMappings.Mapping<Block>>();
        int id = 4000;
        for (String mod : new String[] {Owners.VILLAGE_AND_PILLAGE, "updateaquaticbackport"}) {
            for (String n : new String[] {"stripped_spruce_log", "acacia_button", "blue_ice", "sea_pickle"}) {
                old.add(new RegistryEvent.MissingMappings.Mapping<Block>(blocks, blocks, new ResourceLocation(mod, n), id++));
            }
        }
        RegistryEvent.MissingMappings.Mapping<Block> other = new RegistryEvent.MissingMappings.Mapping<Block>(blocks, blocks,
                new ResourceLocation(Owners.VILLAGE_AND_PILLAGE, "lectern"), id++);
        List<RegistryEvent.MissingMappings.Mapping<Block>> all = new ArrayList<RegistryEvent.MissingMappings.Mapping<Block>>(old);
        all.add(other);
        new CopyRemapping().blocks(new RegistryEvent.MissingMappings<Block>(new ResourceLocation("minecraft", "blocks"), blocks, all));
        for (RegistryEvent.MissingMappings.Mapping<Block> m : old) {
            c.ok(m.getAction() == RegistryEvent.MissingMappings.Action.REMAP && m.getTarget() == block(m.key.getPath()),
                    m.key + " becomes Core's");
        }
        c.ok(other.getAction() != RegistryEvent.MissingMappings.Action.REMAP, "Village & Pillage's other blocks left alone");
    }

    /**
     * The sea pickle, Backport Core's since 1.5.1: registered whatever else is installed, in vanilla's creative tab and
     * place, smelting to lime dye, and the names older worlds use (this mod's, Village &amp; Pillage's) point at it.
     */
    private static void seaPickleRegistered(Check c) {
        Block pickle = block("sea_pickle");
        c.ok(pickle instanceof BlockSeaPickle && pickle == SharedBlocks.seaPickle(), "Core's sea pickle is registered: " + pickle);
        c.ok(item("sea_pickle") instanceof ItemBlock && Item.getItemFromBlock(pickle) == item("sea_pickle"), "item sea_pickle");
        c.ok(pickle.getCreativeTab() != null
                && pickle.getCreativeTab() == com.exiledradio.backportcore.creative.VanillaOrder.tab("minecraft:sea_pickle"),
                "sea pickle in vanilla's creative tab: " + pickle.getCreativeTab());
        c.eq("backportcore", com.exiledradio.backportcore.ownership.BlockOwnership.owner("sea_pickle"),
                "Backport Core owns sea pickles");
        c.ok(com.exiledradio.backportcore.ownership.BlockOwnership.block("sea_pickle") == pickle, "the ownership table finds Core's");
        c.ok(ForgeRegistries.BLOCKS.getValue(new ResourceLocation("updateaquaticbackport", "sea_pickle")) == Blocks.AIR,
                "this mod registers no sea pickle of its own");
        for (IBlockState s : pickle.getBlockState().getValidStates()) {
            c.ok(pickle.getStateFromMeta(pickle.getMetaFromState(s)) == s, "meta round trip " + s);
        }
        c.ok(Crafting.same(FurnaceRecipes.instance().getSmeltingResult(new ItemStack(pickle)), new ItemStack(Items.DYE, 1, 10)), "pickle -> lime dye");
        for (String mod : new String[] {Owners.VILLAGE_AND_PILLAGE, "updateaquaticbackport"}) {
            c.ok(CopyRemapping.target(ForgeRegistries.ITEMS, new ResourceLocation(mod, "sea_pickle"), "backportcore") == item("sea_pickle"),
                    mod + "'s sea pickle item becomes Core's");
        }
    }

    private static void click(EntityPlayerMP player, WorldServer world, ItemStack stack, BlockPos at) {
        player.interactionManager.processRightClickBlock(player, world, stack, EnumHand.MAIN_HAND, at, EnumFacing.UP, 0.5F, 1.0F, 0.5F);
    }

    private static void trapdoor(Check c, WorldServer world, EntityPlayerMP player, BlockPos at, Block trapdoor, String what) {
        world.setBlockState(at, Blocks.STONE.getDefaultState());
        ItemStack held = new ItemStack(trapdoor);
        player.setHeldItem(EnumHand.MAIN_HAND, held);
        held.getItem().onItemUse(player, world, at, EnumHand.MAIN_HAND, EnumFacing.SOUTH, 0.5F, 0.75F, 1.0F);
        BlockPos t = at.south();
        IBlockState s = world.getBlockState(t);
        c.ok(s.getBlock() == trapdoor && s.getValue(BlockTrapDoor.FACING) == EnumFacing.SOUTH
                && s.getValue(BlockTrapDoor.HALF) == BlockTrapDoor.DoorHalf.TOP && !s.getValue(BlockTrapDoor.OPEN), what + " trapdoor placed " + s);
        trapdoor.onBlockActivated(world, t, s, player, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 0.5F, 0.5F);
        c.ok(world.getBlockState(t).getValue(BlockTrapDoor.OPEN), what + " trapdoor opens by hand");
        trapdoor.onBlockActivated(world, t, world.getBlockState(t), player, EnumHand.MAIN_HAND, EnumFacing.UP, 0.5F, 0.5F, 0.5F);
        world.setBlockState(t.south(), Blocks.REDSTONE_BLOCK.getDefaultState(), 3);
        c.ok(world.getBlockState(t).getValue(BlockTrapDoor.OPEN), what + " trapdoor opens by redstone");
        world.setBlockToAir(t.south());
        c.ok(!world.getBlockState(t).getValue(BlockTrapDoor.OPEN), what + " trapdoor closes without redstone");
    }

    private static void button(Check c, WorldServer world, EntityPlayerMP player, BlockPos at, Block button, String what) {
        world.setBlockState(at, Blocks.STONE.getDefaultState());
        ItemStack held = new ItemStack(button);
        player.setHeldItem(EnumHand.MAIN_HAND, held);
        held.getItem().onItemUse(player, world, at, EnumHand.MAIN_HAND, EnumFacing.EAST, 1.0F, 0.5F, 0.5F);
        BlockPos b = at.east();
        IBlockState s = world.getBlockState(b);
        c.ok(s.getBlock() == button && s.getValue(BlockButton.FACING) == EnumFacing.EAST && !s.getValue(BlockButton.POWERED), what + " button placed " + s);
        button.onBlockActivated(world, b, s, player, EnumHand.MAIN_HAND, EnumFacing.EAST, 0.5F, 0.5F, 0.5F);
        s = world.getBlockState(b);
        c.ok(s.getValue(BlockButton.POWERED) && s.getWeakPower(world, b, EnumFacing.EAST) == 15 && world.isBlockPowered(at), what + " button powers");
        c.ok(world.isUpdateScheduled(b, button), what + " button scheduled release");
    }

    private static void plate(Check c, WorldServer world, BlockPos at, Block plate, String what) {
        world.setBlockState(at, Blocks.STONE.getDefaultState());
        world.setBlockState(at.up(), plate.getDefaultState());
        EntityItem item = new EntityItem(world, at.getX() + 0.5, at.getY() + 1.05, at.getZ() + 0.5, new ItemStack(Items.STICK));
        world.spawnEntity(item);
        plate.onEntityCollision(world, at.up(), world.getBlockState(at.up()), item);
        IBlockState s = world.getBlockState(at.up());
        c.ok(s.getValue(BlockPressurePlate.POWERED) && world.isBlockPowered(at), what + " plate pressed by an item " + s);
        item.setDead();
    }

    static int countDrops(WorldServer world, BlockPos at, Item want) {
        int n = 0;
        for (EntityItem e : world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(at).grow(2))) {
            if (!e.isDead && e.getItem().getItem() == want) {
                n += e.getItem().getCount();
            }
            e.setDead();
        }
        return n;
    }

    @SuppressWarnings("unused")
    private static final List<String> UNUSED = Collections.emptyList();
}
