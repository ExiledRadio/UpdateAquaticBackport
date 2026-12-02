package com.exiledradio.updateaquaticbackport.ocean;

import com.exiledradio.backportcore.CoreConfig;
import com.exiledradio.backportcore.worldgen.BiomeWeights;
import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;
import com.exiledradio.updateaquaticbackport.selftest.Check;

import net.minecraft.init.Biomes;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.GenLayerVoronoiZoom;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraftforge.event.terraingen.WorldTypeEvent;

import java.util.Random;

/**
 * For the self-test: Backport Core's {@code biomes.weights} lines for the seven ocean biomes, as a new world's layers read
 * them. Weight 1 everywhere is 1.13's map; a weight scales its biome's share; shallow and deep lines are separate.
 */
public final class OceanWeightChecks {

    private static final String[] BIOMES = {"warm_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "cold_ocean",
            "deep_cold_ocean", "frozen_ocean", "deep_frozen_ocean"};
    private static final int SIDE = 256;
    private static final long SEED = 8675309L;

    private OceanWeightChecks() {
    }

    public static void run(Check c) {
        for (String b : BIOMES) {
            c.ok(BiomeWeights.registered(UpdateAquaticBackport.MOD_ID, b) != null, b + " is on Core's Biome Weights page");
            c.eq(1.0D, BiomeWeights.defaultWeight(UpdateAquaticBackport.MOD_ID, b), b + " default weight");
        }
        thresholds(c);
        String[] saved = CoreConfig.biomes.weights;
        try {
            maps(c);
        } finally {
            CoreConfig.biomes.weights = saved;
        }
    }

    /** The threshold arithmetic on the noise itself. */
    private static void thresholds(Check c) {
        c.ok(OceanWeights.thresholds(1, 1, 1, 1) == null, "every weight 1: 1.13's thresholds (null)");
        double[] same = OceanWeights.thresholds(1, 1, 1, 1.0000001D);
        c.ok(same != null && Math.abs(same[0] - 0.4D) < 0.01D && Math.abs(same[1] - 0.2D) < 0.01D
                && Math.abs(same[2] + 0.2D) < 0.01D && Math.abs(same[3] + 0.4D) < 0.01D,
                "weights of 1 through the quantiles land on 1.13's thresholds: " + java.util.Arrays.toString(same));
        OceanLayers.ImprovedNoise noise = new OceanLayers.ImprovedNoise(new Random(42L));
        int differ = 0;
        int[] base = new int[6], warm2 = new int[6], cold0 = new int[6], half = new int[6], none = new int[6], big = new int[6];
        double[] tw2 = OceanWeights.thresholds(2, 1, 1, 1), tc0 = OceanWeights.thresholds(1, 1, 0, 1);
        double[] th = OceanWeights.thresholds(1, 0.5D, 1, 0.5D), tn = OceanWeights.thresholds(0, 0, 0, 0);
        double[] tb = OceanWeights.thresholds(5, 5, 5, 5);
        int lost = 0;
        for (int x = -150; x < 150; x++) {
            for (int z = -150; z < 150; z++) {
                double t = noise.sample(x / 8.0D, z / 8.0D, 0.0D);
                int v = OceanLayers.Temperature.classify(t);
                differ += v == OceanLayers.Temperature.classify(t, OceanWeights.VANILLA) ? 0 : 1;
                base[v]++;
                int w = OceanLayers.Temperature.classify(t, tw2);
                warm2[w]++;
                lost += v == OceanLayers.WARM && w != OceanLayers.WARM ? 1 : 0;
                cold0[OceanLayers.Temperature.classify(t, tc0)]++;
                half[OceanLayers.Temperature.classify(t, th)]++;
                none[OceanLayers.Temperature.classify(t, tn)]++;
                big[OceanLayers.Temperature.classify(t, tb)]++;
            }
        }
        int n = 300 * 300;
        c.eq(0, differ, "classify at 1.13's thresholds is 1.13's classify");
        UpdateAquaticBackport.LOGGER.info("SELFTEST ocean temperature shares (warm, lukewarm, normal, cold, frozen) {} {} {} {} {}",
                share(base[1], n), share(base[2], n), share(base[3], n), share(base[4], n), share(base[5], n));
        c.ok(between(warm2[OceanLayers.WARM], base[OceanLayers.WARM], 1.6D, 2.4D), "warm 2: about twice the warm water ("
                + warm2[OceanLayers.WARM] + " of " + base[OceanLayers.WARM] + ")");
        c.eq(0, lost, "warm 2: every warm cell stays warm");
        c.eq(0, cold0[OceanLayers.COLD], "cold 0: no cold water");
        c.ok(between(cold0[OceanLayers.FROZEN], base[OceanLayers.FROZEN], 0.9D, 1.1D), "cold 0: frozen water unchanged");
        c.ok(between(half[OceanLayers.LUKEWARM], base[OceanLayers.LUKEWARM], 0.35D, 0.65D), "lukewarm 0.5: about half ("
                + half[OceanLayers.LUKEWARM] + " of " + base[OceanLayers.LUKEWARM] + ")");
        c.ok(between(half[OceanLayers.FROZEN], base[OceanLayers.FROZEN], 0.35D, 0.65D), "frozen 0.5: about half");
        c.eq(n, none[OceanLayers.NORMAL], "all four 0: only normal water");
        c.ok(big[OceanLayers.NORMAL] < n / 50, "all four 5: almost no normal water left (" + big[OceanLayers.NORMAL] + ")");
        c.ok(big[OceanLayers.WARM] > 0 && big[OceanLayers.LUKEWARM] > 0 && big[OceanLayers.COLD] > 0 && big[OceanLayers.FROZEN] > 0,
                "all four 5: every band still there");
    }

    /** End to end: the layers a world builds, over an ocean map that is shallow west of x 0 and deep east of it. */
    private static void maps(Check c) {
        int[] def = census(null);
        int warm = id(OceanContent.warm()), luke = id(OceanContent.lukewarm()), deepLuke = id(OceanContent.deepLukewarm());
        int cold = id(OceanContent.cold()), deepCold = id(OceanContent.deepCold());
        int frozen = id(OceanContent.frozen()), deepFrozen = id(OceanContent.deepFrozen());
        c.ok(def[warm] > 0 && def[luke] > 0 && def[deepLuke] > 0 && def[cold] > 0 && def[deepCold] > 0 && def[frozen] > 0
                && def[deepFrozen] > 0, "every weight 1: all seven oceans on the sample map");
        c.ok(java.util.Arrays.equals(def, census(new String[] {"othermod:warm_ocean=0", "othermod:deep_cold_ocean=3"})),
                "another mod's lines leave the map as it is");
        c.ok(java.util.Arrays.equals(def, census(new String[] {UpdateAquaticBackport.MOD_ID + ":cold_ocean=1"})),
                "a line at 1 leaves the map as it is");
        int[] noWarm = census(new String[] {UpdateAquaticBackport.MOD_ID + ":warm_ocean=0"});
        c.eq(0, noWarm[warm], "warm_ocean 0: no warm ocean");
        int[] luke2 = census(new String[] {UpdateAquaticBackport.MOD_ID + ":lukewarm_ocean=2"});
        c.ok(between(luke2[luke], def[luke], 1.5D, 2.5D), "lukewarm_ocean 2: about twice the lukewarm ocean (" + luke2[luke]
                + " of " + def[luke] + ")");
        c.eq(def[deepLuke], luke2[deepLuke], "lukewarm_ocean 2: deep lukewarm unchanged");
        int[] deepCold0 = census(new String[] {UpdateAquaticBackport.MOD_ID + ":deep_cold_ocean=0"});
        c.eq(0, deepCold0[deepCold], "deep_cold_ocean 0: no deep cold ocean");
        c.eq(def[cold], deepCold0[cold], "deep_cold_ocean 0: shallow cold unchanged");
        int[] frozenHalf = census(new String[] {UpdateAquaticBackport.MOD_ID + ":frozen_ocean=0.5"});
        c.ok(between(frozenHalf[frozen], def[frozen], 0.3D, 0.7D), "frozen_ocean 0.5: about half the frozen ocean ("
                + frozenHalf[frozen] + " of " + def[frozen] + ")");
        c.eq(def[deepFrozen], frozenHalf[deepFrozen], "frozen_ocean 0.5: deep frozen unchanged");
    }

    /** @return per biome id, the cells of sixty-four 256-cell tiles of the 1:4 map under Core's list (null: as it is) */
    private static int[] census(String[] lines) {
        if (lines != null) {
            CoreConfig.biomes.weights = lines;
        }
        final int shallow = id(Biomes.OCEAN), deep = id(Biomes.DEEP_OCEAN);
        GenLayer oceans = new GenLayer(0L) {
            @Override
            public int[] getInts(int x, int z, int w, int d) {
                int[] out = IntCache.getIntCache(w * d);
                for (int dz = 0; dz < d; dz++) {
                    for (int dx = 0; dx < w; dx++) {
                        out[dx + dz * w] = x + dx < 0 ? shallow : deep;
                    }
                }
                return out;
            }
        };
        WorldTypeEvent.InitBiomeGens event = new WorldTypeEvent.InitBiomeGens(WorldType.DEFAULT, SEED,
                new GenLayer[] {oceans, new GenLayerVoronoiZoom(10L, oceans), oceans});
        OceanLayers.onInitBiomeGens(event);
        GenLayer map = event.getNewBiomeGens()[0];
        int[] counts = new int[256];
        for (int tx = -4; tx < 4; tx++) {
            for (int tz = -4; tz < 4; tz++) {
                IntCache.resetIntCache();
                // West tiles all shallow, east all deep.
                int[] a = map.getInts(tx * 2048 + (tx < 0 ? 0 : SIDE), tz * 2048, SIDE, SIDE);
                // IntCache arrays can be longer than asked for: only the tile's cells.
                for (int i = 0; i < SIDE * SIDE; i++) {
                    if (a[i] >= 0 && a[i] < counts.length) {
                        counts[a[i]]++;
                    }
                }
            }
        }
        IntCache.resetIntCache();
        return counts;
    }

    private static int id(Biome b) {
        return Biome.getIdForBiome(b);
    }

    private static boolean between(int value, int of, double low, double high) {
        return of > 0 && value > of * low && value < of * high;
    }

    private static String share(int count, int n) {
        return String.format("%.2f%%", 100.0D * count / n);
    }
}
