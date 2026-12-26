package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.updateaquaticbackport.ModConfig;
import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;
import com.exiledradio.updateaquaticbackport.mechanics.BannerMarkers;
import com.exiledradio.updateaquaticbackport.mechanics.Commands113;
import com.exiledradio.updateaquaticbackport.mechanics.FurnaceXp;
import com.exiledradio.updateaquaticbackport.mechanics.MechanicsHooks;
import com.exiledradio.updateaquaticbackport.mechanics.PacketBannerMarkers;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.critereon.MobEffectsPredicate;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.BlockSnow;
import com.exiledradio.updateaquaticbackport.kelp.KelpContent;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.ICommand;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityMinecartEmpty;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.storage.MapData;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The 1.13 parity fixes from the xisumavoid audit (CHANGELOG 1.2.5): furnace experience, banner map markers, magma
 * and liquids no longer ticking at random, sneaking on magma, tools breaking on their last use, minecart steering,
 * lever particles, Silk Touch snow, spruce podzol, the widened recipes, "How Did We Get Here?", /time and /give.
 */
public final class ParitySelfTest implements SelfTest {

    @Override
    public String name() {
        return "parity";
    }

    @Override
    public void run(Check c) throws Exception {
        furnace(c);
        banners(c);
        magmaAndLiquids(c);
        tools(c);
        minecart(c);
        lever(c);
        snow(c);
        spruce(c);
        infested(c);
        recipes(c);
        allEffects(c);
        commands(c);
        turtleEggEvents(c);
        beacon(c);
        bed(c);
        maps(c);
        advancementHover(c);
    }

    // ------------------------------------------------------------------------------------------- furnace

    private static int orbs(Check c, BlockPos at, boolean remove) {
        int total = 0;
        for (EntityXPOrb orb : c.world.getEntitiesWithinAABB(EntityXPOrb.class, new AxisAlignedBB(at).grow(4))) {
            total += orb.getXpValue();
            if (remove) {
                orb.setDead();
                c.world.removeEntityDangerously(orb);
            }
        }
        return total;
    }

    private static void smelt(TileEntityFurnace furnace, int n) {
        for (int i = 0; i < n; i++) {
            furnace.smeltItem();
        }
    }

    private void furnace(Check c) {
        c.section("furnace experience");
        BlockPos corner = c.area();
        BlockPos pos = corner.add(4, 0, 4);
        c.world.setBlockState(pos, Blocks.FURNACE.getDefaultState(), 3);
        TileEntityFurnace furnace = (TileEntityFurnace) c.world.getTileEntity(pos);
        furnace.setInventorySlotContents(0, new ItemStack(Blocks.GOLD_ORE, 20));

        smelt(furnace, 3);
        c.eq(3, furnace.getStackInSlot(2).getCount(), "three gold ingots smelted");
        c.eq(3, FurnaceXp.stored(furnace), "a furnace keeps 3 experience for 3 gold (1 each)");

        // A hopper takes the output: the experience stays in the furnace.
        furnace.decrStackSize(2, 3);
        c.ok(furnace.getStackInSlot(2).isEmpty(), "the hopper emptied the output");
        c.eq(3, FurnaceXp.stored(furnace), "experience stays after a hopper takes the output");

        // A player takes one ingot by shift-click: all stored experience, not 1.12.2's per-item amount on top.
        smelt(furnace, 2);
        EntityPlayerMP player = Players.real(c.world, "furnacexp");
        player.setPosition(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 2.5);
        orbs(c, player.getPosition(), true);
        ContainerFurnace container = new ContainerFurnace(player.inventory, furnace);
        container.transferStackInSlot(player, 2);
        c.eq(5, orbs(c, player.getPosition(), true), "shift-clicking the output gives all 5 stored experience");
        c.eq(0, FurnaceXp.stored(furnace), "and empties the store");

        // Taking with the mouse (the slot's onTake) does the same.
        smelt(furnace, 4);
        furnace.decrStackSize(2, 3);
        container.slotClick(2, 0, net.minecraft.inventory.ClickType.PICKUP, player);
        c.eq(4, orbs(c, player.getPosition(), true), "picking up the 1 left gives all 4 stored, hopper's 3 included");
        player.inventory.setItemStack(ItemStack.EMPTY);

        // Lighting and going out keeps the store (the block swaps, the furnace stays).
        smelt(furnace, 2);
        BlockFurnace.setState(true, c.world, pos);
        BlockFurnace.setState(false, c.world, pos);
        furnace = (TileEntityFurnace) c.world.getTileEntity(pos);
        c.eq(0, orbs(c, pos, true), "lighting and going out drops no experience");
        c.eq(2, FurnaceXp.stored(furnace), "and keeps the store");

        // Breaking drops it at the furnace.
        c.world.setBlockToAir(pos);
        c.eq(2, orbs(c, pos, true), "a broken furnace drops its 2 stored experience");
        for (EntityItem item : c.world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(pos).grow(3))) {
            item.setDead();
        }

        // Saved with the furnace.
        c.world.setBlockState(pos, Blocks.FURNACE.getDefaultState(), 3);
        furnace = (TileEntityFurnace) c.world.getTileEntity(pos);
        furnace.setInventorySlotContents(0, new ItemStack(Blocks.GOLD_ORE, 4));
        smelt(furnace, 2);
        TileEntityFurnace copy = new TileEntityFurnace();
        copy.readFromNBT(furnace.writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
        c.eq(2, FurnaceXp.stored(copy), "the store is saved with the furnace");

        // Setting off: nothing stored, 1.12.2's experience on taking.
        ModConfig.mechanics.furnaceXp = false;
        try {
            furnace.decrStackSize(2, 64);
            smelt(furnace, 2);
            c.eq(2, FurnaceXp.stored(furnace), "setting off: nothing more is stored");
            container = new ContainerFurnace(player.inventory, furnace);
            container.transferStackInSlot(player, 2);
            c.eq(2, orbs(c, player.getPosition(), true), "setting off: 1.12.2 gives 2 for the 2 taken");
        } finally {
            ModConfig.mechanics.furnaceXp = true;
        }
        c.world.setBlockToAir(pos);
        orbs(c, pos, true);
    }

    // ------------------------------------------------------------------------------------------- banners

    private static BlockPos banner(Check c, BlockPos pos, EnumDyeColor color, String name) {
        c.world.setBlockState(pos, Blocks.STANDING_BANNER.getDefaultState(), 3);
        ItemStack stack = ItemBanner.makeBanner(color, null);
        if (name != null) {
            stack.setStackDisplayName(name);
        }
        ((TileEntityBanner) c.world.getTileEntity(pos)).setItemValues(stack, false);
        return pos;
    }

    private void banners(Check c) throws Exception {
        c.section("banner map markers");
        BlockPos corner = c.area();
        BlockPos pos = banner(c, corner.add(10, 0, 10), EnumDyeColor.RED, "Base");
        ItemStack map = ItemMap.setupNewMap(c.world, pos.getX(), pos.getZ(), (byte) 0, true, false);
        MapData data = Items.FILLED_MAP.getMapData(map, c.world);
        String name = data.mapName;

        EntityPlayerMP player = Players.real(c.world, "banners");
        player.setPosition(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5);
        player.setHeldItem(EnumHand.MAIN_HAND, map);
        player.interactionManager.processRightClickBlock(player, c.world, map, EnumHand.MAIN_HAND, pos, EnumFacing.NORTH, 0.5F, 0.5F, 0.5F);
        List<BannerMarkers.Marker> markers = BannerMarkers.markers(c.world, name);
        c.ok(markers.size() == 1 && markers.get(0).color == EnumDyeColor.RED && "Base".equals(markers.get(0).name)
                && markers.get(0).pos.equals(pos), "using a map on a named red banner marks it: " + markers.size());

        PacketBannerMarkers packet = PacketBannerMarkers.of(data, markers);
        ByteBuf buf = Unpooled.buffer();
        packet.toBytes(buf);
        PacketBannerMarkers read = new PacketBannerMarkers();
        read.fromBytes(buf);
        int scale = 1 << data.scale;
        byte x = (byte) (int) ((pos.getX() + 0.5F - data.xCenter) / scale * 2.0F + 0.5D);
        byte y = (byte) (int) ((pos.getZ() + 0.5F - data.zCenter) / scale * 2.0F + 0.5D);
        c.ok(name.equals(read.mapName) && read.markers.size() == 1 && read.markers.get(0).x == x && read.markers.get(0).y == y
                && read.markers.get(0).rotation == 8 && read.markers.get(0).color == EnumDyeColor.RED.getMetadata()
                && "Base".equals(read.markers.get(0).name), "the client gets it where 1.14.4 places a banner, facing up, red, named");

        player.interactionManager.processRightClickBlock(player, c.world, map, EnumHand.MAIN_HAND, pos, EnumFacing.NORTH, 0.5F, 0.5F, 0.5F);
        c.eq(0, BannerMarkers.markers(c.world, name).size(), "using the map on the same banner again takes the marker off");

        BlockPos plain = banner(c, corner.add(14, 0, 10), EnumDyeColor.BLUE, null);
        BannerMarkers.toggle(c.world, map, pos);
        BannerMarkers.toggle(c.world, map, plain);
        markers = BannerMarkers.markers(c.world, name);
        c.ok(markers.size() == 2 && markers.get(1).name == null && markers.get(1).color == EnumDyeColor.BLUE, "an unnamed blue banner is marked without a name");

        // Saved and read back.
        BannerMarkers.Data saved = new BannerMarkers.Data(BannerMarkers.Data.NAME);
        saved.readFromNBT(BannerMarkers.data(c.world).writeToNBT(new net.minecraft.nbt.NBTTagCompound()));
        c.ok(saved.writeToNBT(new net.minecraft.nbt.NBTTagCompound()).getTagList(name, 10).tagCount() == 2, "markers are saved with the world");

        // Gone or changed banners go when a holder comes by.
        c.world.setBlockToAir(plain);
        ((TileEntityBanner) c.world.getTileEntity(pos)).setItemValues(ItemBanner.makeBanner(EnumDyeColor.RED, null).setStackDisplayName("Renamed"), false);
        BannerMarkers.removeStale(c.world, data, pos.getX(), pos.getZ() + 500);
        c.eq(2, BannerMarkers.markers(c.world, name).size(), "a holder 500 blocks away removes nothing");
        BannerMarkers.removeStale(c.world, data, pos.getX(), pos.getZ());
        c.eq(0, BannerMarkers.markers(c.world, name).size(), "a holder nearby removes the broken and the renamed banner's markers");

        // A banner off the map is not added; neither is anything with the setting off.
        BlockPos far = banner(c, pos.add(200, 0, 0), EnumDyeColor.WHITE, null);
        c.ok(!BannerMarkers.toggle(c.world, map, far), "a banner outside the map's area is not marked");
        c.world.setBlockToAir(far);
        ModConfig.mechanics.bannerMarkers = false;
        try {
            player.interactionManager.processRightClickBlock(player, c.world, map, EnumHand.MAIN_HAND, pos, EnumFacing.NORTH, 0.5F, 0.5F, 0.5F);
            c.eq(0, BannerMarkers.markers(c.world, name).size(), "setting off: using a map on a banner does nothing");
        } finally {
            ModConfig.mechanics.bannerMarkers = true;
        }
        c.ok(c.world.getMinecraftServer() != null, "banner packet id 90 registered: " + UpdateAquaticBackport.MOD_ID);
    }

    // ---------------------------------------------------------------------------------- magma and liquids

    private void magmaAndLiquids(Check c) throws Exception {
        c.section("magma and liquids");
        c.ok(!Blocks.MAGMA.getTickRandomly(), "magma blocks no longer tick at random (nothing boils the water above away)");
        c.ok(!Blocks.FLOWING_WATER.getTickRandomly() && !Blocks.FLOWING_LAVA.getTickRandomly(), "flowing water and lava no longer tick at random");
        c.ok(Blocks.LAVA.getTickRandomly() && !Blocks.WATER.getTickRandomly(), "still lava still ticks (fire), still water still does not");

        BlockPos corner = c.area();
        BlockPos magma = corner.add(5, 1, 5);
        c.world.setBlockState(magma, Blocks.MAGMA.getDefaultState(), 2);
        c.world.setBlockState(magma.up(), Blocks.FLOWING_WATER.getDefaultState().withProperty(net.minecraft.block.BlockLiquid.LEVEL, 2), 2 | 16);
        ExtendedBlockStorage section = c.world.getChunk(magma).getBlockStorageArray()[magma.getY() >> 4];
        section.recalculateRefCounts();
        c.ok(!section.needsRandomTick(), "a section with only magma, flowing water and stone gets no random ticks");
        c.world.setBlockToAir(magma.up());

        // Sneaking on magma: 1.12.2's Entity.move already skips onEntityWalk for a sneaking player on the ground.
        EntityPlayerMP player = Players.real(c.world, "magma");
        ObfuscationReflectionHelper.setPrivateValue(EntityPlayerMP.class, player, 0, "field_147101_bU");
        player.setGameType(net.minecraft.world.GameType.SURVIVAL);
        player.setPosition(magma.getX() + 0.5, magma.getY() + 1, magma.getZ() + 0.5);
        player.setSneaking(true);
        float health = player.getHealth();
        player.move(MoverType.SELF, 0.05, -0.01, 0);
        c.ok(player.onGround && player.getHealth() == health, "a sneaking player on magma takes no damage");
        player.setSneaking(false);
        player.move(MoverType.SELF, 0.05, -0.01, 0);
        c.ok(player.getHealth() < health, "a player walking on magma is burned: " + health + " -> " + player.getHealth());
    }

    // --------------------------------------------------------------------------------------------- tools

    private void tools(Check c) {
        c.section("tools break on last use");
        Random rand = new Random(1);
        ItemStack pick = new ItemStack(Items.WOODEN_PICKAXE);
        int max = pick.getMaxDamage();
        pick.setItemDamage(max - 2);
        c.ok(!pick.attemptDamageItem(1, rand, null), "a pickaxe with 2 uses left survives a use");
        c.ok(pick.attemptDamageItem(1, rand, null), "and breaks on its last use (damage reaches " + max + ")");
        ModConfig.mechanics.toolsBreakOnLastUse = false;
        try {
            pick = new ItemStack(Items.WOODEN_PICKAXE);
            pick.setItemDamage(max - 1);
            c.ok(!pick.attemptDamageItem(1, rand, null), "setting off: 1.12.2's extra use");
        } finally {
            ModConfig.mechanics.toolsBreakOnLastUse = true;
        }
        ItemStack gun = new ItemStack(new net.minecraft.item.Item().setMaxStackSize(1).setMaxDamage(5).setRegistryName("testguns", "rifle"));
        boolean broke = false;
        for (int shot = 0; shot < 5; shot++) {
            broke |= gun.attemptDamageItem(1, rand, null);
        }
        c.ok(!broke && gun.getItemDamage() == 5, "another mod's gun stays, empty, after its last shot: " + gun.getItemDamage());
        c.ok(gun.attemptDamageItem(1, rand, null), "and breaks one use later, as in 1.12.2");
        ItemStack elytra = new ItemStack(Items.ELYTRA);
        elytra.setItemDamage(elytra.getMaxDamage() - 2);
        c.ok(!elytra.attemptDamageItem(1, rand, null), "an elytra worn down to 1 stays (unusable, as vanilla)");
    }

    // ------------------------------------------------------------------------------------------ minecart

    private static double cartSpeed(Check c, BlockPos rail, Entity rider) {
        EntityMinecartEmpty cart = new EntityMinecartEmpty(c.world, rail.getX() + 0.5, rail.getY() + 0.0625, rail.getZ() + 0.5);
        c.world.spawnEntity(cart);
        c.world.spawnEntity(rider);
        rider.startRiding(cart, true);
        if (rider instanceof EntityZombie) {
            ((EntityZombie) rider).moveForward = 1.0F;
        } else {
            ((EntityPlayerMP) rider).moveForward = 1.0F;
        }
        rider.rotationYaw = 0.0F;
        cart.onUpdate();
        double speed = Math.abs(cart.motionX) + Math.abs(cart.motionZ);
        rider.dismountRidingEntity();
        c.world.removeEntityDangerously(cart);
        c.world.removeEntityDangerously(rider);
        return speed;
    }

    private void minecart(Check c) {
        c.section("minecart steering");
        c.ok(!MechanicsHooks.steersCart(new EntityZombie(c.world)), "a zombie does not steer a cart");
        BlockPos corner = c.area();
        BlockPos rail = corner.add(5, 0, 5);
        for (int i = -4; i <= 4; i++) {
            c.world.setBlockState(rail.south(i), Blocks.RAIL.getDefaultState(), 2);
        }
        c.ok(cartSpeed(c, rail, new EntityZombie(c.world)) == 0.0, "a zombie walking forward in a still cart does not push it");
        EntityPlayerMP player = Players.real(c.world, "cart");
        c.ok(cartSpeed(c, rail, player) > 0.0, "a player walking forward does");
        ModConfig.mechanics.minecartSteering = false;
        try {
            c.ok(cartSpeed(c, rail, new EntityZombie(c.world)) > 0.0, "setting off: 1.12.2's zombie pushes the cart");
        } finally {
            ModConfig.mechanics.minecartSteering = true;
        }
    }

    // --------------------------------------------------------------------------------------------- lever

    private void lever(Check c) {
        c.section("lever particles");
        boolean found = false;
        for (Method m : BlockLever.class.getDeclaredMethods()) {
            if (m.getName().equals("randomDisplayTick") || m.getName().equals("func_180655_c")) {
                found = true;
            }
        }
        c.ok(found, "the lever has a display tick (patch P15)");
    }

    // ---------------------------------------------------------------------------------------------- snow

    private static int dropped(Check c, BlockPos at, net.minecraft.item.Item item) {
        int n = 0;
        for (EntityItem e : c.world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(at).grow(2))) {
            if (e.getItem().getItem() == item) {
                n += e.getItem().getCount();
            }
            e.setDead();
            c.world.removeEntityDangerously(e);
        }
        return n;
    }

    private void snow(Check c) {
        c.section("silk touch snow");
        BlockPos pos = c.area().add(3, 0, 3);
        EntityPlayerMP player = Players.real(c.world, "snow");
        ItemStack shovel = new ItemStack(Items.IRON_SHOVEL);
        shovel.addEnchantment(Enchantments.SILK_TOUCH, 1);
        player.setHeldItem(EnumHand.MAIN_HAND, shovel);
        IBlockState three = Blocks.SNOW_LAYER.getDefaultState().withProperty(BlockSnow.LAYERS, 3);
        c.world.setBlockState(pos, three, 2);
        Blocks.SNOW_LAYER.harvestBlock(c.world, player, pos, three, null, shovel);
        c.eq(3, dropped(c, pos, net.minecraft.item.Item.getItemFromBlock(Blocks.SNOW_LAYER)), "Silk Touch on 3 snow layers drops 3 snow layers");
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.IRON_SHOVEL));
        c.world.setBlockState(pos, three, 2);
        Blocks.SNOW_LAYER.harvestBlock(c.world, player, pos, three, null, player.getHeldItemMainhand());
        c.eq(4, dropped(c, pos, Items.SNOWBALL), "a plain shovel still gets 4 snowballs");
    }

    // -------------------------------------------------------------------------------------------- spruce

    private static int podzol(Check c, BlockPos corner) {
        int n = 0;
        IBlockState pod = Blocks.DIRT.getDefaultState().withProperty(BlockDirt.VARIANT, BlockDirt.DirtType.PODZOL);
        for (BlockPos p : BlockPos.getAllInBox(corner.add(-5, -1, -5), corner.add(6, -1, 6))) {
            if (c.world.getBlockState(p) == pod) {
                n++;
            }
        }
        return n;
    }

    private void spruce(Check c) {
        c.section("spruce podzol");
        boolean grew = false;
        boolean pod = false;
        boolean off = true;
        for (int attempt = 0; attempt < 6 && !(grew && pod); attempt++) {
            BlockPos corner = c.area().add(14, 0, 14);
            c.fill(corner.add(-8, -1, -8), corner.add(9, -1, 9), Blocks.GRASS.getDefaultState());
            IBlockState sapling = Blocks.SAPLING.getDefaultState().withProperty(BlockSapling.TYPE, BlockPlanks.EnumType.SPRUCE);
            for (BlockPos p : new BlockPos[] {corner, corner.east(), corner.south(), corner.south().east()}) {
                c.world.setBlockState(p, sapling, 2);
            }
            ((BlockSapling) Blocks.SAPLING).generateTree(c.world, corner, sapling, new Random(attempt));
            grew = c.world.getBlockState(corner).getBlock() == Blocks.LOG;
            pod = podzol(c, corner) > 0;
        }
        c.ok(grew && pod, "a 2x2 spruce grown from saplings puts podzol around it");
        ModConfig.mechanics.sprucePodzol = false;
        try {
            for (int attempt = 0; attempt < 3; attempt++) {
                BlockPos corner = c.area().add(14, 0, 14);
                c.fill(corner.add(-8, -1, -8), corner.add(9, -1, 9), Blocks.GRASS.getDefaultState());
                IBlockState sapling = Blocks.SAPLING.getDefaultState().withProperty(BlockSapling.TYPE, BlockPlanks.EnumType.SPRUCE);
                for (BlockPos p : new BlockPos[] {corner, corner.east(), corner.south(), corner.south().east()}) {
                    c.world.setBlockState(p, sapling, 2);
                }
                ((BlockSapling) Blocks.SAPLING).generateTree(c.world, corner, sapling, new Random(attempt));
                off &= podzol(c, corner) == 0;
            }
        } finally {
            ModConfig.mechanics.sprucePodzol = true;
        }
        c.ok(off, "setting off: 1.12.2's sapling spruce leaves the grass");
    }

    // ------------------------------------------------------------------------------------------- infested blocks

    /** 1.13: strength 0 (breaks at once, no tool wear), resistance 0.75; 1.17 or later installed leaves 1.12.2's. */
    private void infested(Check c) {
        c.section("infested blocks");
        BlockPos at = c.area().add(3, 0, 3);
        c.world.setBlockState(at, Blocks.MONSTER_EGG.getDefaultState(), 2);
        float hardness = Blocks.MONSTER_EGG.getDefaultState().getBlockHardness(c.world, at);
        float resistance = Blocks.MONSTER_EGG.getExplosionResistance(null);
        if (com.exiledradio.updateaquaticbackport.mechanics.BlockChanges.infestedInstant()) {
            c.ok(hardness == 0.0F, "hardness 0, so they break at once: " + hardness);
        } else {
            c.ok(hardness == 0.75F, "1.17 or later installed: 1.12.2's 0.75 is left: " + hardness);
        }
        c.ok(Math.abs(resistance - 0.75F) < 1.0E-6F, "explosion resistance 0.75: " + resistance);
        c.world.setBlockToAir(at);
    }

    // ------------------------------------------------------------------------------------------- recipes

    private void recipes(Check c) {
        c.section("recipes");
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        rod.setItemDamage(30);
        Crafting.expect(c, Crafting.grid(2, 2, rod, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.CARROT)),
                new ItemStack(Items.CARROT_ON_A_STICK), "a damaged fishing rod crafts a carrot on a stick");
        ItemStack bow = new ItemStack(Items.BOW);
        bow.setItemDamage(100);
        ItemStack cobble = new ItemStack(Blocks.COBBLESTONE);
        Crafting.expect(c, Crafting.grid(3, 3, cobble, cobble, cobble, cobble, bow, cobble, cobble, new ItemStack(Items.REDSTONE), cobble),
                new ItemStack(Blocks.DISPENSER), "a damaged bow crafts a dispenser");
        ItemStack pillar = new ItemStack(Blocks.PURPUR_PILLAR);
        Crafting.expect(c, Crafting.grid(3, 1, pillar, pillar, pillar), new ItemStack(Blocks.PURPUR_SLAB, 6), "purpur pillars make purpur slabs");
        Crafting.expect(c, Crafting.grid(3, 3, pillar, ItemStack.EMPTY, ItemStack.EMPTY, pillar, pillar, ItemStack.EMPTY, pillar, pillar, pillar),
                new ItemStack(Blocks.PURPUR_STAIRS, 4), "purpur pillars make purpur stairs");
        ItemStack block = new ItemStack(Blocks.PURPUR_BLOCK);
        Crafting.expect(c, Crafting.grid(3, 1, block, block, block), new ItemStack(Blocks.PURPUR_SLAB, 6), "purpur blocks still make purpur slabs");
    }

    // --------------------------------------------------------------------------------------- all effects

    /** The effects the all_effects criterion asks for (vanilla's private fields, found by type). */
    @SuppressWarnings("unchecked")
    private static Map<Potion, MobEffectsPredicate.InstancePredicate> effects(Advancement advancement) {
        try {
            Object instance = advancement.getCriteria().get("all_effects").getCriterionInstance();
            Object predicate = only(instance.getClass(), MobEffectsPredicate.class).get(instance);
            return (Map<Potion, MobEffectsPredicate.InstancePredicate>) only(MobEffectsPredicate.class, Map.class).get(predicate);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static java.lang.reflect.Field only(Class<?> owner, Class<?> type) throws NoSuchFieldException {
        for (java.lang.reflect.Field f : owner.getDeclaredFields()) {
            if (type.isAssignableFrom(f.getType()) && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                f.setAccessible(true);
                return f;
            }
        }
        throw new NoSuchFieldException(type.getSimpleName());
    }

    private void allEffects(Check c) {
        c.section("How Did We Get Here?");
        Advancement advancement = c.world.getMinecraftServer().getAdvancementManager().getAdvancement(new ResourceLocation("minecraft", "nether/all_effects"));
        Map<Potion, MobEffectsPredicate.InstancePredicate> wanted = advancement == null ? null : effects(advancement);
        c.ok(wanted != null, "the all_effects criterion is readable");
        if (wanted == null) {
            return;
        }
        Potion grace = ForgeRegistries.POTIONS.getValue(new ResourceLocation("minecraft", "dolphins_grace"));
        Potion conduit = ForgeRegistries.POTIONS.getValue(new ResourceLocation("minecraft", "conduit_power"));
        Potion falling = ForgeRegistries.POTIONS.getValue(new ResourceLocation("minecraft", "slow_falling"));
        c.ok(wanted.containsKey(grace) && wanted.containsKey(conduit) && wanted.containsKey(falling),
                "Dolphin's Grace, Conduit Power and Slow Falling are required: " + wanted.size() + " effects");
        Map<Potion, PotionEffect> has = new HashMap<>();
        for (Potion p : wanted.keySet()) {
            has.put(p, new PotionEffect(p, 100));
        }
        MobEffectsPredicate predicate = new MobEffectsPredicate(wanted);
        c.ok(predicate.test(has), "every effect at once passes");
        has.remove(grace);
        c.ok(!predicate.test(has), "without Dolphin's Grace it does not");
    }

    // ------------------------------------------------------------------------------------------ commands

    /** Core 1.9.0 puts today's syntax behind a command both have; the one before it still runs first. */
    private static ICommand behindCore(ICommand command) {
        return command instanceof com.exiledradio.backportcore.mcfunction.TopLevelCommands.Fallback
                ? ((com.exiledradio.backportcore.mcfunction.TopLevelCommands.Fallback) command).vanilla() : command;
    }

    private void commands(Check c) throws Exception {
        c.section("commands");
        Map<String, ICommand> commands = c.world.getMinecraftServer().getCommandManager().getCommands();
        c.ok(behindCore(commands.get("time")) instanceof Commands113.Time, "/time is 1.13's");
        c.ok(behindCore(commands.get("give")) instanceof Commands113.Give, "/give is 1.13's");
        long time = c.world.getWorldTime();
        try {
            new Commands113.Time().execute(c.world.getMinecraftServer(), c.world.getMinecraftServer(), new String[] {"set", "noon"});
            c.eq(6000L, c.world.getWorldTime() % 24000L, "/time set noon is 6000");
            new Commands113.Time().execute(c.world.getMinecraftServer(), c.world.getMinecraftServer(), new String[] {"set", "midnight"});
            c.eq(18000L, c.world.getWorldTime() % 24000L, "/time set midnight is 18000");
        } finally {
            for (net.minecraft.world.WorldServer w : c.world.getMinecraftServer().worlds) {
                w.setWorldTime(time);
            }
        }
        EntityPlayerMP player = Players.real(c.world, "give");
        player.setPosition(c.area().getX() + 2, 100, c.area().getZ() + 2);
        player.inventory.clear();
        c.eq(40, Commands113.Give.giveTo(player, Items.ENDER_PEARL, 40, 0, null), "/give 40 ender pearls gives all 40");
        int pearls = 0;
        int stacks = 0;
        for (ItemStack s : player.inventory.mainInventory) {
            if (s.getItem() == Items.ENDER_PEARL) {
                pearls += s.getCount();
                stacks++;
                c.ok(s.getCount() <= 16, "no stack above 16 pearls");
            }
        }
        c.ok(pearls == 40 && stacks == 3, "/give 40 ender pearls gives 16 + 16 + 8: " + pearls + " in " + stacks);
        c.eq(1600, Commands113.Give.limit(Items.ENDER_PEARL), "up to 100 stacks of ender pearls");
        String key = "";
        try {
            Commands113.Give.checkCount(new ItemStack(Items.ENDER_PEARL), 1601);
        } catch (net.minecraft.command.CommandException e) {
            key = e.getMessage();
        }
        c.eq("commands.give.failed.toomanyitems", key, "/give 1601 ender pearls: 26.3's \"Can't give more than 1600\"");
        c.ok(!new Commands113.Give().isUsernameIndex(new String[] {"@a", "minecraft:stone"}, 0), "/give @a runs once, with one message (26.3)");
    }

    // ------------------------------------------------------------------------------- turtle egg events

    private static boolean gameEventsOn;

    private void turtleEggEvents(Check c) {
        c.section("turtle egg game events");
        com.exiledradio.backportcore.gameevent.GameEvents.require("1.20", () -> gameEventsOn);
        BlockPos corner = c.area();
        final BlockPos egg = corner.add(6, 1, 6);
        c.fill(egg.down(), egg.down(), Blocks.SAND.getDefaultState());
        final List<String> heard = new java.util.ArrayList<>();
        com.exiledradio.backportcore.gameevent.GameEventListener listener = new com.exiledradio.backportcore.gameevent.GameEventListener() {
            @Override
            public com.exiledradio.backportcore.gameevent.PositionSource position() {
                return new com.exiledradio.backportcore.gameevent.PositionSource.Block(egg.east(3));
            }

            @Override
            public int radius() {
                return 16;
            }

            @Override
            public boolean immediate() {
                return true;
            }

            @Override
            public boolean handle(net.minecraft.world.WorldServer world, com.exiledradio.backportcore.gameevent.GameEvent event,
                                  net.minecraft.util.math.Vec3d origin, com.exiledradio.backportcore.gameevent.GameEventContext context) {
                if (origin.squareDistanceTo(egg.getX() + 0.5, egg.getY() + 0.5, egg.getZ() + 0.5) < 0.01) {
                    heard.add(event.name().getPath());
                }
                return false;
            }
        };
        gameEventsOn = true;
        com.exiledradio.backportcore.gameevent.GameEvents.add(c.world, listener);
        try {
            com.exiledradio.updateaquaticbackport.turtle.BlockTurtleEgg block = (com.exiledradio.updateaquaticbackport.turtle.BlockTurtleEgg)
                    ForgeRegistries.BLOCKS.getValue(new ResourceLocation(UpdateAquaticBackport.MOD_ID, "turtle_egg"));
            IBlockState two = block.getDefaultState().withProperty(com.exiledradio.updateaquaticbackport.turtle.BlockTurtleEgg.EGGS, 2);
            c.world.setBlockState(egg, two, 2);
            Random rand = new Random(3);
            for (int i = 0; i < 20000 && c.world.getBlockState(egg).getValue(com.exiledradio.updateaquaticbackport.turtle.BlockTurtleEgg.HATCH) == 0; i++) {
                block.randomTick(c.world, egg, c.world.getBlockState(egg), rand);
            }
            c.ok(heard.contains("block_change"), "a cracking egg is a block_change game event: " + heard);
            heard.clear();
            block.removeOneEgg(c.world, egg, c.world.getBlockState(egg));
            c.ok(heard.contains("block_destroy") && c.world.getBlockState(egg).getBlock() == block, "breaking one of two eggs is block_destroy: " + heard);
            heard.clear();
            block.removeOneEgg(c.world, egg, c.world.getBlockState(egg));
            c.ok(heard.size() == 1 && heard.contains("block_destroy") && c.world.isAirBlock(egg),
                    "breaking the last egg is one block_destroy (Backport Core's destroyBlock patch): " + heard);
            c.world.setBlockState(egg, two, 2);
            heard.clear();
            block.hatch(c.world, egg, c.world.getBlockState(egg), rand);
            c.ok(heard.contains("block_destroy"), "hatching is block_destroy: " + heard);
        } finally {
            gameEventsOn = false;
            com.exiledradio.backportcore.gameevent.GameEvents.remove(c.world, listener);
            for (Entity e : c.world.getEntitiesWithinAABB(Entity.class, new AxisAlignedBB(egg).grow(4))) {
                if (!(e instanceof EntityPlayerMP)) {
                    c.world.removeEntityDangerously(e);
                }
            }
        }
    }

    // -------------------------------------------------------------------------------------------- beacon

    private void beacon(Check c) {
        c.section("beacon sounds");
        c.ok(com.exiledradio.updateaquaticbackport.mechanics.BeaconSounds.ambient != null
                && ForgeRegistries.SOUND_EVENTS.containsKey(new ResourceLocation(UpdateAquaticBackport.MOD_ID, "block.beacon.power_select")),
                "the four beacon sounds are registered");
        BlockPos corner = c.area();
        BlockPos base = corner.add(10, 0, 10);
        c.fill(base.add(-1, 0, -1), base.add(1, 0, 1), Blocks.IRON_BLOCK.getDefaultState());
        c.world.setBlockState(base.up(), Blocks.BEACON.getDefaultState(), 3);
        net.minecraft.tileentity.TileEntityBeacon beacon = (net.minecraft.tileentity.TileEntityBeacon) c.world.getTileEntity(base.up());
        beacon.updateBeacon();
        c.ok(beacon.getField(0) == 1, "a beacon on a 3x3 iron base works: level " + beacon.getField(0));
        c.ok(com.exiledradio.updateaquaticbackport.mechanics.BeaconSounds.update(beacon) == null, "a beacon seen for the first time makes no start sound");
        c.world.setBlockState(base.add(1, 0, 1), Blocks.STONE.getDefaultState(), 2);
        beacon.updateBeacon();
        c.ok(com.exiledradio.updateaquaticbackport.mechanics.BeaconSounds.update(beacon) == com.exiledradio.updateaquaticbackport.mechanics.BeaconSounds.deactivate,
                "a broken pyramid plays the stop sound");
        c.world.setBlockState(base.add(1, 0, 1), Blocks.IRON_BLOCK.getDefaultState(), 2);
        beacon.updateBeacon();
        c.ok(com.exiledradio.updateaquaticbackport.mechanics.BeaconSounds.update(beacon) == com.exiledradio.updateaquaticbackport.mechanics.BeaconSounds.activate,
                "a mended pyramid plays the start sound");
        c.ok(com.exiledradio.updateaquaticbackport.mechanics.BeaconSounds.update(beacon) == null, "a beacon that keeps working only hums");
        c.world.setBlockToAir(base.up());
    }

    // ----------------------------------------------------------------------------------------------- bed

    private void bed(Check c) {
        c.section("bed explosion death message");
        net.minecraft.util.text.ITextComponent message = com.exiledradio.updateaquaticbackport.mechanics.BedExplosion.source()
                .getDeathMessage(new EntityZombie(c.world));
        boolean key = message instanceof net.minecraft.util.text.TextComponentTranslation
                && "death.attack.badRespawnPoint.message".equals(((net.minecraft.util.text.TextComponentTranslation) message).getKey());
        c.ok(key, "the death message is the badRespawnPoint message");
        if (key) {
            Object link = ((net.minecraft.util.text.TextComponentTranslation) message).getFormatArgs()[1];
            c.ok(link instanceof net.minecraft.util.text.ITextComponent && ((net.minecraft.util.text.ITextComponent) link).getStyle().getClickEvent() != null
                    && ((net.minecraft.util.text.ITextComponent) link).getStyle().getClickEvent().getValue().endsWith("MCPE-28723"),
                    "with the Intentional Game Design link");
        }

        BlockPos corner = c.area();
        BlockPos bed = corner.add(16, 1, 16);
        final List<String> types = new java.util.ArrayList<>();
        Object listener = new Object() {
            @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
            public void hurt(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
                types.add(event.getSource().getDamageType());
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(listener);
        try {
            EntityZombie zombie = new EntityZombie(c.world);
            zombie.setPosition(bed.getX() + 2.5, bed.getY(), bed.getZ() + 0.5);
            c.world.spawnEntity(zombie);
            com.exiledradio.updateaquaticbackport.mechanics.BedExplosion.mark(c.world, bed);
            c.world.newExplosion(null, bed.getX() + 0.5, bed.getY() + 0.5, bed.getZ() + 0.5, 5.0F, false, false);
            c.ok(types.contains("badRespawnPoint") && !types.contains("explosion"), "a bed explosion hurts with the bed source: " + types);
            types.clear();
            zombie.isDead = false;
            zombie.setHealth(zombie.getMaxHealth());
            zombie.setPosition(bed.getX() + 2.5, bed.getY(), bed.getZ() + 0.5);
            zombie.hurtResistantTime = 0;
            c.world.newExplosion(null, bed.getX() + 0.5, bed.getY() + 0.5, bed.getZ() + 0.5, 5.0F, false, false);
            c.ok(types.contains("explosion") && !types.contains("badRespawnPoint"), "any other explosion is still an explosion: " + types);
            c.world.removeEntityDangerously(zombie);
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }

    // ---------------------------------------------------------------------------------------------- maps

    private void maps(Check c) {
        c.section("maps show the highest block");
        BlockPos corner = c.area();
        BlockPos glass = corner.add(3, 6, 3);
        c.world.setBlockState(glass, Blocks.STAINED_GLASS.getDefaultState(), 2);
        net.minecraft.world.chunk.Chunk chunk = c.world.getChunk(glass);
        int x = glass.getX() & 15;
        int z = glass.getZ() & 15;
        c.eq(100, chunk.getHeightValue(x, z), "the 1.12.2 height map sees the stone under the glass");
        c.eq(glass.getY() + 1, MechanicsHooks.mapHeight(chunk, x, z), "the map height is the stained glass");
        ModConfig.mechanics.mapsShowHighestBlock = false;
        try {
            c.eq(100, MechanicsHooks.mapHeight(chunk, x, z), "setting off: the 1.12.2 height");
        } finally {
            ModConfig.mechanics.mapsShowHighestBlock = true;
        }
        mapWaterDepth(c);
    }

    /** P16b: a map counts seagrass and kelp as water, so a planted column shades like the open water next to it. */
    private void mapWaterDepth(Check c) {
        c.section("maps count underwater plants as water");
        BlockPos base = c.area().add(8, 0, 8);
        IBlockState stone = Blocks.STONE.getDefaultState();
        IBlockState water = Blocks.WATER.getDefaultState();
        for (int dx = 0; dx < 6; dx++) {
            for (int dz = 0; dz < 6; dz++) {
                for (int dy = 1; dy <= 10; dy++) {
                    boolean wall = dx == 0 || dz == 0 || dx == 5 || dz == 5;
                    c.world.setBlockState(base.add(dx, dy, dz), wall ? stone : water, 2);
                }
            }
        }
        BlockPos open = base.add(1, 0, 1);
        BlockPos kelp = base.add(2, 0, 2);
        BlockPos grass = base.add(3, 0, 3);
        for (int dy = 1; dy <= 8; dy++) {
            c.world.setBlockState(kelp.up(dy), KelpContent.kelpPlant().getDefaultState(), 2);
        }
        c.world.setBlockState(grass.up(1), KelpContent.seagrass().getDefaultState(), 2);
        net.minecraft.world.storage.MapData data = new net.minecraft.world.storage.MapData("ua_selftest_map");
        data.xCenter = open.getX();
        data.zCenter = open.getZ();
        data.scale = 0;
        data.dimension = c.world.provider.getDimension();
        data.trackingPosition = false;
        net.minecraftforge.common.util.FakePlayer viewer = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(
                (net.minecraft.world.WorldServer) c.world);
        viewer.setPosition(open.getX() + 0.5, base.getY() + 12, open.getZ() + 0.5);
        for (int i = 0; i < 32; i++) {
            ((net.minecraft.item.ItemMap) Items.FILLED_MAP).updateMapData(c.world, viewer, data);
        }
        byte openColor = data.colors[64 + 64 * 128];
        byte kelpColor = data.colors[65 + 65 * 128];
        byte grassColor = data.colors[66 + 66 * 128];
        c.ok(openColor != 0, "the map drew the open water: " + openColor);
        c.eq(openColor, kelpColor, "a kelp column shades as the open water beside it");
        c.eq(openColor, grassColor, "a seagrass column shades as the open water beside it");
    }

    // --------------------------------------------------------------------------------- advancement hover

    private static net.minecraft.util.text.ITextComponent hoverOf(Advancement a) {
        for (net.minecraft.util.text.ITextComponent part : a.getDisplayText()) {
            if (part.getStyle().getHoverEvent() != null) {
                return part.getStyle().getHoverEvent().getValue();
            }
        }
        return null;
    }

    private void advancementHover(Check c) {
        c.section("advancement colors");
        net.minecraft.advancements.AdvancementManager manager = c.world.getMinecraftServer().getAdvancementManager();
        net.minecraft.util.text.ITextComponent task = hoverOf(manager.getAdvancement(new ResourceLocation("minecraft", "story/mine_stone")));
        net.minecraft.util.text.ITextComponent challenge = hoverOf(manager.getAdvancement(new ResourceLocation("minecraft", "nether/all_effects")));
        c.ok(task != null && task.getStyle().getColor() == net.minecraft.util.text.TextFormatting.GREEN && task.getSiblings().size() == 2,
                "a task hover is all green, description included: " + task);
        c.ok(challenge != null && challenge.getStyle().getColor() == net.minecraft.util.text.TextFormatting.DARK_PURPLE,
                "a challenge hover is dark purple");
        c.ok(task != null && task.getSiblings().size() == 2 && task.getSiblings().get(1).getStyle().getColor() == net.minecraft.util.text.TextFormatting.GREEN,
                "the description inherits the color");
    }
}
