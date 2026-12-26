package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.updateaquaticbackport.ModConfig;
import com.exiledradio.updateaquaticbackport.common.AquaticWorlds;
import com.exiledradio.updateaquaticbackport.fish.EntityCod;
import com.exiledradio.updateaquaticbackport.kelp.KelpGenerator;
import com.exiledradio.updateaquaticbackport.trident.EntityDrowned;

import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DimensionType;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.gen.ChunkGeneratorFlat;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.common.eventhandler.Event;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Another mod's ocean dimension gets nothing of this mod by itself, unless the setting asks for it. */
public final class ModdedDimensionSelfTest implements SelfTest {

    private static DimensionType type;

    /** A sea 20 deep, deep ocean everywhere. */
    public static final class Sea extends WorldProvider {
        @Override
        protected void init() {
            this.hasSkyLight = true;
            this.biomeProvider = new BiomeProviderSingle(Biomes.DEEP_OCEAN);
        }

        @Override
        public IChunkGenerator createChunkGenerator() {
            return new ChunkGeneratorFlat(this.world, 1L, false, "3;minecraft:bedrock,39*minecraft:stone,3*minecraft:sand,20*minecraft:water;24;");
        }

        @Override
        public DimensionType getDimensionType() {
            return type;
        }
    }

    @Override
    public String name() {
        return "moddeddimension";
    }

    @Override
    public void run(Check c) {
        int id = DimensionManager.getNextFreeDimId();
        type = DimensionType.register("uaselftestsea", "_uaselftestsea", id, Sea.class, false);
        DimensionManager.registerDimension(id, type);
        WorldServer sea = c.world.getMinecraftServer().getWorld(id);
        try {
            c.ok(sea != null && sea.provider instanceof Sea, "the test's own dimension loads");
            if (sea == null) {
                return;
            }
            c.ok(AquaticWorlds.at(c.world), "the overworld has this mod's plants and mobs");
            c.ok(!AquaticWorlds.at(sea), "another mod's dimension does not");
            c.ok(plants(sea, 0) == 0, "no kelp or seagrass generates in its ocean");
            List<Biome.SpawnListEntry> list = spawns(sea, EnumCreatureType.MONSTER, EntityDrowned.class, EntityZombie.class);
            c.ok(list.size() == 1 && list.get(0).entityClass == EntityZombie.class, "drowned leave its spawn list, its own mobs stay: " + list);
            c.ok(spawn(sea) == Event.Result.DENY, "a natural cod is refused");
            c.ok(spawns(c.world, EnumCreatureType.MONSTER, EntityDrowned.class, EntityZombie.class).size() == 2, "the overworld's list is left alone");
            ModConfig.oceans.moddedDimensions = true;
            c.ok(AquaticWorlds.at(sea) && plants(sea, 20) > 0, "with the setting on, they generate there");
            c.ok(spawns(sea, EnumCreatureType.MONSTER, EntityDrowned.class, EntityZombie.class).size() == 2, "and drowned spawn there");
        } finally {
            ModConfig.oceans.moddedDimensions = false;
            DimensionManager.setWorld(id, null, c.world.getMinecraftServer());
            DimensionManager.unregisterDimension(id);
        }
    }

    @SafeVarargs
    private static List<Biome.SpawnListEntry> spawns(WorldServer world, EnumCreatureType kind, Class<? extends net.minecraft.entity.EntityLiving>... mobs) {
        List<Biome.SpawnListEntry> in = new ArrayList<Biome.SpawnListEntry>();
        for (Class<? extends net.minecraft.entity.EntityLiving> mob : Arrays.asList(mobs)) {
            in.add(new Biome.SpawnListEntry(mob, 10, 1, 1));
        }
        List<Biome.SpawnListEntry> out = ForgeEventFactory.getPotentialSpawns(world, kind, new BlockPos(8, 50, 8), in);
        return out == null ? new ArrayList<Biome.SpawnListEntry>() : out;
    }

    private static Event.Result spawn(WorldServer world) {
        EntityCod cod = new EntityCod(world);
        cod.setPosition(8.5, 50, 8.5);
        return ForgeEventFactory.canEntitySpawn(cod, world, 8.5F, 50F, 8.5F, false);
    }

    /** Runs the kelp generator over 16 chunks. @return the kelp and seagrass there */
    private static int plants(WorldServer world, int from) {
        for (int x = from; x <= from + 5; x++) {
            for (int z = 0; z <= 5; z++) {
                world.getChunk(x, z);
            }
        }
        for (int i = 0; i < 16; i++) {
            new KelpGenerator().generate(new Random(i), from + i % 4, i / 4, world, null, world.getChunkProvider());
        }
        int found = 0;
        for (BlockPos p : BlockPos.getAllInBoxMutable(new BlockPos(from * 16, 43, 0), new BlockPos(from * 16 + 95, 63, 95))) {
            Block b = world.getBlockState(p).getBlock();
            if (b != Blocks.WATER && b != Blocks.FLOWING_WATER && b != Blocks.AIR && b != Blocks.SAND) {
                found++;
            }
        }
        return found;
    }
}
