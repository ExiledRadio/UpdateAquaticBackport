package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.backportcore.pearl.EnderPearls;
import com.exiledradio.backportcore.pearl.PearlTickets;
import com.exiledradio.backportcore.pearl.ThrowableHooks;
import com.exiledradio.updateaquaticbackport.bubble.BlockBubbleColumn;
import com.exiledradio.updateaquaticbackport.bubble.BubbleColumns;
import com.exiledradio.updateaquaticbackport.bubble.BubbleContent;

import net.minecraft.block.Block;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.SaveHandler;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ITeleporter;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Ender pearls in bubble columns and the pearl stasis chamber (Backport Core's pearl/ThrowableHooks and
 * pearl/EnderPearls, patches P180 and P181; this mod's column push): a pearl rises in an upward column and stays at
 * its top, a whirlpool pulls it down, water drag and gravity in today's order, and a held pearl that is let go
 * teleports its owner, after the owner has logged out and back in, after a server stop, and from another dimension.
 * Pearls are ticked by hand, one {@code onUpdate} a tick, as the world would.
 */
public final class PearlSelfTest implements SelfTest {

    static boolean on;
    private static boolean required;

    @Override
    public String name() {
        return "pearl";
    }

    @Override
    public void run(Check c) throws Exception {
        WorldServer world = c.world;
        BlockBubbleColumn column = BubbleContent.column();
        if (column == null) {
            c.fail("no bubble column block");
            return;
        }
        if (!required) {
            required = true;
            EnderPearls.require(() -> on);
        }
        on = true;
        GameRules rules = world.getGameRules();
        String spawning = rules.getString("doMobSpawning");
        rules.setOrCreateGameRule("doMobSpawning", "false");
        List<EntityPlayerMP> players = new ArrayList<EntityPlayerMP>();
        try {
            off(c, world);
            motion(c, world);
            EntityPlayerMP owner = owner(c, world, "Pearl", players);
            hold(c, world, owner);
            whirlpool(c, world, owner);
            broken(c, world, owner);
            trapdoor(c, world, owner);
            death(c, world, owner);
            relog(c, world, players);
            restart(c, world, players);
            dimension(c, world, owner);
        } finally {
            on = false;
            rules.setOrCreateGameRule("doMobSpawning", spawning);
            for (EntityPlayerMP p : players) {
                if (world.getMinecraftServer().getPlayerList().getPlayers().contains(p)) {
                    world.getMinecraftServer().getPlayerList().playerLoggedOut(p);
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    // Rigs
    // ------------------------------------------------------------------------------------------

    /** A logged-in player standing on its own platform, far from every pool. */
    private static EntityPlayerMP owner(Check c, WorldServer world, String name, List<EntityPlayerMP> players) {
        EntityPlayerMP p = Players.connect(world, name);
        players.add(p);
        BlockPos at = c.area().add(16, 0, 16);
        p.connection.setPlayerLocation(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, 0.0F, 0.0F);
        heal(p);
        return p;
    }

    private static void heal(EntityPlayerMP p) {
        p.setHealth(p.getMaxHealth());
        p.hurtResistantTime = 0;
        p.fallDistance = 0.0F;
    }

    /** A pool {@code depth} deep with {@code base} under its column; the column formed. @return the base */
    private static BlockPos chamber(Check c, WorldServer world, int depth, Block base) {
        BlockPos floor = Pools.pool(c, depth);
        BlockPos b = floor.add(5, 0, 5);
        world.setBlockState(b, base.getDefaultState(), 3);
        BubbleColumns.runDue(world, Long.MAX_VALUE);
        return b;
    }

    private static EntityEnderPearl pearl(WorldServer world, EntityPlayerMP owner, double x, double y, double z) {
        EntityEnderPearl p = owner == null ? new EntityEnderPearl(world) : new EntityEnderPearl(world, owner);
        p.setPosition(x, y, z);
        p.motionX = p.motionY = p.motionZ = 0.0D;
        world.spawnEntity(p);
        return p;
    }

    /** Where the pearl was when it last began a tick: where it sends its owner if it lands in that tick. */
    private static double[] last;

    /** @return the ticks run before the pearl was gone, or {@code n} */
    private static int tick(Entity e, int n) {
        for (int i = 0; i < n; i++) {
            if (e.isDead) {
                return i;
            }
            last = new double[] {e.posX, e.posY, e.posZ};
            e.ticksExisted++;
            e.onUpdate();
        }
        return n;
    }

    private static boolean at(Entity e, double[] p) {
        return p != null && e.getDistance(p[0], p[1], p[2]) < 0.01D;
    }

    private static String pos(Entity e) {
        return String.format("%s (%.2f, %.2f, %.2f) dim %d", e.getName(), e.posX, e.posY, e.posZ, e.dimension);
    }

    // ------------------------------------------------------------------------------------------
    // Tests
    // ------------------------------------------------------------------------------------------

    private static void off(Check c, WorldServer world) {
        on = false;
        BlockPos base = chamber(c, world, 6, Blocks.SOUL_SAND);
        c.ok(!ThrowableHooks.blocksAct() && !EnderPearls.on(), "switched off below 1.16.2: 1.12.2's pearls");
        EntityEnderPearl p = pearl(world, null, base.getX() + 0.5D, base.getY() + 3.2D, base.getZ() + 0.5D);
        int ran = tick(p, 60);
        c.ok(p.isDead && ran < 60, "off, a pearl sinks through an upward column to the floor: " + ran + " ticks, " + pos(p));
        on = true;
    }

    private static void motion(Check c, WorldServer world) {
        BlockPos floor = Pools.pool(c, 8);
        EntityEnderPearl water = pearl(world, null, floor.getX() + 5.5D, floor.getY() + 8.5D, floor.getZ() + 5.5D);
        tick(water, 30);
        double y0 = water.posY;
        tick(water, 5);
        double speed = (water.posY - y0) / 5.0D;
        c.ok(!water.isDead && Math.abs(speed + 0.12D) < 0.002D, "in still water a pearl sinks at today's 0.12 a tick (1.12.2: 0.15): " + speed);
        water.setDead();

        EntityEnderPearl air = pearl(world, null, floor.getX() + 5.5D, floor.getY() + 30.0D, floor.getZ() + 5.5D);
        double a0 = air.posY;
        tick(air, 1);
        c.ok(Math.abs(air.posY - a0 + 0.0297D) < 1.0E-6D, "a resting pearl's first tick: gravity, drag, then the move (-0.0297): " + (air.posY - a0));
        tick(air, 19);
        double t0 = air.posY;
        tick(air, 1);
        double expected = -2.97D * (1.0D - Math.pow(0.99D, 21));
        c.ok(Math.abs(air.posY - t0 - expected) < 1.0E-4D, "its 21st tick in air, toward today's 2.97 a tick: " + (air.posY - t0) + ", expected " + expected);
        air.setDead();
    }

    private static void hold(Check c, WorldServer world, EntityPlayerMP owner) {
        BlockPos base = chamber(c, world, 6, Blocks.SOUL_SAND);
        int surface = base.getY() + 6; // the top water block
        EntityEnderPearl p = pearl(world, owner, base.getX() + 0.5D, base.getY() + 1.2D, base.getZ() + 0.5D);
        c.eq(owner.getUniqueID(), EnderPearls.ownerId(p), "a thrown pearl keeps its owner's UUID");
        tick(p, 80);
        c.ok(!p.isDead && p.posY > surface - 1.5D, "a pearl rises up a soul sand column to its top: " + pos(p));
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (int i = 0; i < 400 && !p.isDead; i++) {
            tick(p, 1);
            min = Math.min(min, p.posY);
            max = Math.max(max, p.posY);
        }
        c.ok(!p.isDead && min > surface - 1.0D && max < surface + 3.0D,
                String.format("and floats there, 400 ticks between y %.2f and %.2f (surface %d)", min, max, surface));
        c.ok(Math.abs(p.posX - base.getX() - 0.5D) < 0.01D && Math.abs(p.posZ - base.getZ() - 0.5D) < 0.01D, "without drifting: " + pos(p));
        ChunkPos chunk = new ChunkPos(p.getPosition());
        c.ok(PearlTickets.holds(world, p.getUniqueID(), chunk)
                        && ForgeChunkManager.getPersistentChunksFor(world).containsKey(new ChunkPos(chunk.x + 1, chunk.z - 1)),
                "while its owner is online it keeps the 3x3 chunks around it loaded");
        p.setDead();
    }

    private static void whirlpool(Check c, WorldServer world, EntityPlayerMP owner) {
        heal(owner);
        BlockPos base = chamber(c, world, 10, Blocks.MAGMA);
        EntityEnderPearl p = pearl(world, owner, base.getX() + 0.5D, base.getY() + 10.3D, base.getZ() + 0.5D);
        tick(p, 12);
        double y0 = p.posY;
        tick(p, 4);
        double speed = (p.posY - y0) / 4.0D;
        c.ok(speed < -0.2D, "a magma whirlpool pulls a pearl down faster than still water: " + speed);
        int ran = tick(p, 80);
        c.ok(p.isDead && ran < 80, "and onto the magma block, where it lands: " + pos(p));
        c.ok(at(owner, last), "its owner is teleported to it: " + pos(owner));
        c.ok(owner.getHealth() <= owner.getMaxHealth() - 5.0F + 0.01F, "taking 5 damage: " + owner.getHealth());
        heal(owner);
    }

    /** The column under a held pearl is broken: the pearl sinks, lands and teleports its far-away owner. */
    private static void broken(Check c, WorldServer world, EntityPlayerMP owner) {
        BlockPos base = chamber(c, world, 6, Blocks.SOUL_SAND);
        BlockPos home = owner.getPosition();
        EntityEnderPearl p = pearl(world, owner, base.getX() + 0.5D, base.getY() + 1.2D, base.getZ() + 0.5D);
        tick(p, 200);
        c.ok(!p.isDead && owner.getPosition().equals(home), "stasis: the pearl is held, the owner " + (int) owner.getDistance(p) + " blocks away");
        world.setBlockState(base, Blocks.STONE.getDefaultState(), 3);
        Pools.settle(world);
        c.ok(world.getBlockState(base.up()).getBlock() != BubbleContent.column(), "the soul sand broken, the column goes");
        int ran = tick(p, 200);
        c.ok(p.isDead && ran < 200, "the pearl sinks and lands: " + pos(p));
        c.ok(at(owner, last), "the owner is teleported to the chamber: " + pos(owner));
        heal(owner);
    }

    /** A pearl held under an open trapdoor; closing the trapdoor sets it off. */
    private static void trapdoor(Check c, WorldServer world, EntityPlayerMP owner) {
        BlockPos base = chamber(c, world, 4, Blocks.SOUL_SAND);
        BlockPos door = base.up(5);
        world.setBlockState(door, Blocks.TRAPDOOR.getDefaultState().withProperty(BlockTrapDoor.FACING, EnumFacing.NORTH)
                .withProperty(BlockTrapDoor.OPEN, true).withProperty(BlockTrapDoor.HALF, BlockTrapDoor.DoorHalf.BOTTOM), 3);
        EntityEnderPearl p = pearl(world, owner, base.getX() + 0.5D, base.getY() + 1.2D, base.getZ() + 0.5D);
        tick(p, 200);
        c.ok(!p.isDead && p.posY > base.getY() + 3.0D, "under an open trapdoor the pearl is held at the top: " + pos(p));
        world.setBlockState(door, world.getBlockState(door).withProperty(BlockTrapDoor.OPEN, false), 3);
        int ran = tick(p, 100);
        c.ok(p.isDead && ran < 100, "closing the trapdoor sets it off: " + pos(p));
        c.ok(at(owner, last), "and the owner comes: " + pos(owner));
        heal(owner);
    }

    private static void death(Check c, WorldServer world, EntityPlayerMP owner) {
        BlockPos base = chamber(c, world, 6, Blocks.SOUL_SAND);
        EntityEnderPearl p = pearl(world, owner, base.getX() + 0.5D, base.getY() + 1.2D, base.getZ() + 0.5D);
        tick(p, 20);
        GameRules rules = world.getGameRules();
        boolean had = rules.hasRule(EnderPearls.VANISH_RULE);
        String before = had ? rules.getString(EnderPearls.VANISH_RULE) : null;
        rules.setOrCreateGameRule(EnderPearls.VANISH_RULE, "false");
        owner.setHealth(0.0F);
        tick(p, 2);
        c.ok(!p.isDead, "enderPearlsVanishOnDeath false: a dead owner's pearl stays");
        rules.setOrCreateGameRule(EnderPearls.VANISH_RULE, "true");
        tick(p, 2);
        c.ok(p.isDead, "true (the default): it vanishes");
        rules.setOrCreateGameRule(EnderPearls.VANISH_RULE, had ? before : "true");
        heal(owner);
    }

    private static int stashed(WorldServer world, EntityPlayerMP player) throws Exception {
        File file = new File(((SaveHandler) world.getSaveHandler()).getWorldDirectory(), "playerdata/" + player.getCachedUniqueIdString() + ".dat");
        if (!file.isFile()) {
            return -1;
        }
        NBTTagCompound tag = CompressedStreamTools.readCompressed(new FileInputStream(file));
        return tag.getCompoundTag("ForgeData").getTagList(EnderPearls.STASH, Constants.NBT.TAG_COMPOUND).tagCount();
    }

    /** The owner logs out with a pearl held and back in: the pearl leaves and comes back with the owner, and works. */
    private static void relog(Check c, WorldServer world, List<EntityPlayerMP> players) throws Exception {
        MinecraftServer server = world.getMinecraftServer();
        EntityPlayerMP first = owner(c, world, "PearlRelog", players);
        BlockPos base = chamber(c, world, 6, Blocks.SOUL_SAND);
        EntityEnderPearl p = pearl(world, first, base.getX() + 0.5D, base.getY() + 1.2D, base.getZ() + 0.5D);
        tick(p, 120);
        java.util.UUID id = p.getUniqueID();
        server.getPlayerList().playerLoggedOut(first);
        c.ok(p.isDead, "the owner logs out: its pearl leaves the world");
        c.eq(1, stashed(world, first), "and is in the owner's saved data");
        EntityPlayerMP second = Players.connect(world, "PearlRelog");
        players.add(second);
        heal(second);
        Entity back = world.getEntityFromUuid(id);
        c.ok(back instanceof EntityEnderPearl && !back.isDead && back.getDistance(p) < 0.01D, "logging back in puts the pearl back where it was");
        c.ok(back != null && EnderPearls.owner((EntityEnderPearl) back) == second, "owned by the player's new entity");
        c.ok(second.getEntityData().getTagList(EnderPearls.STASH, Constants.NBT.TAG_COMPOUND).tagCount() == 0, "and leaves the player's data");
        if (!(back instanceof EntityEnderPearl)) {
            return;
        }
        BlockPos home = c.area().add(16, 0, 16);
        second.connection.setPlayerLocation(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 0.0F, 0.0F);
        tick(back, 40);
        world.setBlockState(base, Blocks.STONE.getDefaultState(), 3);
        Pools.settle(world);
        tick(back, 200);
        c.ok(back.isDead && at(second, last), "let go after the relog, it teleports the owner: " + pos(second));
    }

    /** The server stops with a pearl held (its players' pearls saved with them), and the owner logs in again. */
    private static void restart(Check c, WorldServer world, List<EntityPlayerMP> players) {
        EntityPlayerMP owner = owner(c, world, "PearlRestart", players);
        BlockPos base = chamber(c, world, 6, Blocks.SOUL_SAND);
        EntityEnderPearl p = pearl(world, owner, base.getX() + 0.5D, base.getY() + 1.2D, base.getZ() + 0.5D);
        tick(p, 120);
        java.util.UUID id = p.getUniqueID();
        EnderPearls.serverStopping();
        c.ok(p.isDead && owner.getEntityData().getTagList(EnderPearls.STASH, Constants.NBT.TAG_COMPOUND).tagCount() == 1,
                "the server stopping saves the pearl with its owner, not with the chunk");
        c.eq(1, EnderPearls.restore(owner), "the next login spawns it again");
        Entity back = world.getEntityFromUuid(id);
        c.ok(back instanceof EntityEnderPearl && PearlTickets.holds(world, id, new ChunkPos(back.getPosition())), "and loads its chunks");
        if (back != null) {
            back.setDead();
        }
    }

    /** The owner is in the Nether when the overworld chamber is set off. */
    private static void dimension(Check c, WorldServer world, EntityPlayerMP owner) {
        BlockPos base = chamber(c, world, 6, Blocks.SOUL_SAND);
        EntityEnderPearl p = pearl(world, owner, base.getX() + 0.5D, base.getY() + 1.2D, base.getZ() + 0.5D);
        tick(p, 100);
        owner.changeDimension(-1, new ITeleporter() {
            @Override
            public void placeEntity(World w, Entity e, float yaw) {
                e.setLocationAndAngles(8.5D, 140.0D, 8.5D, yaw, 0.0F);
            }
        });
        heal(owner);
        c.eq(-1, owner.dimension, "the owner goes to the Nether");
        tick(p, 60);
        c.ok(!p.isDead && PearlTickets.holds(world, p.getUniqueID(), new ChunkPos(p.getPosition())),
                "the pearl is still held, and keeps its chunks loaded with the owner in another dimension");
        world.setBlockState(base, Blocks.STONE.getDefaultState(), 3);
        Pools.settle(world);
        tick(p, 200);
        c.ok(p.isDead && owner.dimension == 0 && at(owner, last), "set off, it brings the owner back from the Nether: " + pos(owner));
        c.ok(owner.getHealth() <= owner.getMaxHealth() - 5.0F + 0.01F, "with the pearl's 5 damage through the dimension change: " + owner.getHealth());
        heal(owner);
    }
}
