package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;
import com.exiledradio.updateaquaticbackport.mechanics.SquidSpawning;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Biomes;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** A pack's guardians among the water creatures (RLCraft Dregora's Ravenous Jungle), with vanilla's own spawner. */
public final class WaterCreatureCapSelfTest implements SelfTest {

    private static final int ROUNDS = 1500;

    @Override
    public String name() {
        return "watercap";
    }

    @Override
    public void run(Check c) throws Exception {
        WorldServer world = c.world;
        BlockPos sea = world.getBiomeProvider().findBiomePosition(3000, 3000, 3000, Arrays.asList(Biomes.OCEAN, Biomes.DEEP_OCEAN), new Random(4));
        if (sea == null) {
            c.fail("no ocean found to test the water creatures in");
            return;
        }
        // The sea around the player becomes a biome that is neither ocean nor river, as the pack's lake is.
        Biome lake = Biomes.SWAMPLAND;
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                Arrays.fill(world.getChunk((sea.getX() >> 4) + x, (sea.getZ() >> 4) + z).getBiomeArray(), (byte) Biome.getIdForBiome(lake));
            }
        }
        List<Biome.SpawnListEntry> list = lake.getSpawnableList(EnumCreatureType.WATER_CREATURE);
        List<Biome.SpawnListEntry> was = new ArrayList<Biome.SpawnListEntry>(list);
        EnumDifficulty difficulty = world.getDifficulty();
        EntityPlayerMP player = c.player("watercap", new BlockPos(sea.getX(), 100, sea.getZ()));
        NetworkManager network = new NetworkManager(EnumPacketDirection.CLIENTBOUND) {
            @Override
            public void sendPacket(Packet<?> packet) {
            }
        };
        new NetHandlerPlayServer(world.getMinecraftServer(), network, player);
        world.getMinecraftServer().setDifficultyForAllWorlds(EnumDifficulty.HARD);
        world.playerEntities.add(player);
        world.getPlayerChunkMap().addPlayer(player);
        try {
            // Only chunks that have been ticked once are sent to players, and the spawner uses no others.
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    world.getChunk((sea.getX() >> 4) + x, (sea.getZ() >> 4) + z).onTick(false);
                }
            }
            for (int i = 0; i < 60; i++) {
                world.getPlayerChunkMap().tick();
            }
            // The other tests' dolphins and squid count toward the same limit.
            for (Entity e : new ArrayList<Entity>(world.loadedEntityList)) {
                if (e.isCreatureType(EnumCreatureType.WATER_CREATURE, true)) {
                    e.setDead();
                    world.removeEntityDangerously(e);
                }
            }
            int sent = 0;
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry((sea.getX() >> 4) + x, (sea.getZ() >> 4) + z);
                    sent += entry != null && entry.isSentToPlayers() ? 1 : 0;
                }
            }
            c.ok(sent > 150, "chunks the spawner uses around the player: " + sent + " of 225, "
                    + world.countEntities(EnumCreatureType.WATER_CREATURE, true) + " water creatures before");
            Biome.SpawnListEntry guardians = new Biome.SpawnListEntry(EntityGuardian.class, 25, 2, 3);
            Biome.SpawnListEntry squid = new Biome.SpawnListEntry(EntitySquid.class, 10, 1, 4);

            list.clear();
            list.add(guardians);
            int alone = spawn(world)[0];
            c.ok(alone > 100, "control: guardians without squid have no limit (" + alone + ")");

            list.clear();
            list.add(guardians);
            list.add(squid);
            c.eq(0, SquidSpawning.prune(lake), "squid taken out of a biome that lists guardians as water creatures");
            int[] both = spawn(world);
            UpdateAquaticBackport.LOGGER.info("SELFTEST watercap: {} guardians without squid; {} guardians and {} squid with them", alone, both[0], both[1]);
            c.ok(both[1] > 0, "squid spawn there (" + both[1] + ")");
            c.ok(both[0] < 60 && both[0] * 4 < alone, "guardians stop with them (" + both[0] + " guardians, " + both[1] + " squid; without squid " + alone + ")");

            list.clear();
            list.add(squid);
            c.eq(1, SquidSpawning.prune(lake), "squid taken out of an ordinary swamp");
        } finally {
            world.getPlayerChunkMap().removePlayer(player);
            world.playerEntities.remove(player);
            world.getMinecraftServer().setDifficultyForAllWorlds(difficulty);
            list.clear();
            list.addAll(was);
        }
    }

    /** @return the guardians and squid vanilla's spawner makes; they are taken away again */
    private static int[] spawn(WorldServer world) {
        Set<Entity> before = new HashSet<Entity>(world.loadedEntityList);
        WorldEntitySpawner spawner = new WorldEntitySpawner();
        for (int i = 0; i < ROUNDS; i++) {
            spawner.findChunksForSpawning(world, false, true, false);
        }
        int[] made = new int[2];
        for (Entity e : new ArrayList<Entity>(world.loadedEntityList)) {
            if (before.contains(e)) {
                continue;
            }
            if (e instanceof EntityGuardian) {
                made[0]++;
            } else if (e.getClass() == EntitySquid.class) {
                made[1]++;
            }
            e.setDead();
            world.removeEntityDangerously(e);
        }
        return made;
    }
}
