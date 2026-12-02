package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.backportcore.CoreConfig;
import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;
import com.exiledradio.updateaquaticbackport.ocean.BopClimate;
import com.exiledradio.updateaquaticbackport.ocean.OceanContent;

import net.minecraft.init.Biomes;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.IntCache;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

/**
 * Biomes O' Plenty's world type: ocean temperatures follow BoP's climate for every {@code tempScheme}, and vanilla
 * maps are untouched; Backport Core's ocean weights scale the shares there too. Writes before/after maps of a latitude
 * world to {@code selftest/bopocean-*.png}.
 * Needs BoP in the mods folder; without it only the vanilla checks run.
 */
public final class BopOceanSelfTest implements SelfTest {

    private static final String[] SCHEMES = {"latitude", "small_zones", "medium_zones", "large_zones", "random"};
    private static final long SEED = 20261202L;
    /** Ocean codes as BopClimate.code returns them. */
    private static final int WARM = 1, LUKEWARM = 2, NORMAL = 3, COLD = 4, FROZEN = 5;

    private final Map<Integer, Integer> codes = new HashMap<>();

    @Override
    public String name() {
        return "bopocean";
    }

    @Override
    public void run(Check c) throws Exception {
        put(OceanContent.warm(), WARM);
        put(OceanContent.lukewarm(), LUKEWARM);
        put(OceanContent.deepLukewarm(), LUKEWARM);
        put(Biomes.OCEAN, NORMAL);
        put(Biomes.DEEP_OCEAN, NORMAL);
        put(OceanContent.cold(), COLD);
        put(OceanContent.deepCold(), COLD);
        put(OceanContent.frozen(), FROZEN);
        put(OceanContent.deepFrozen(), FROZEN);

        vanilla(c);
        if (!Loader.isModLoaded("biomesoplenty")) {
            c.ok(true, "no Biomes O' Plenty: BoP checks skipped");
            return;
        }
        WorldType bop = WorldType.byName("BIOMESOP");
        c.ok(bop != null, "BoP world type registered");
        for (String scheme : SCHEMES) {
            scheme(c, bop, scheme);
        }
        String[] saved = CoreConfig.biomes.weights;
        try {
            for (String scheme : new String[] {"latitude", "medium_zones", "small_zones"}) {
                weights(c, bop, scheme);
            }
        } finally {
            CoreConfig.biomes.weights = saved;
        }
        BopClimate.disabled = true;
        try {
            map(provider(bop, "latitude"), new File("selftest/bopocean-before.png"));
        } finally {
            BopClimate.disabled = false;
        }
        map(provider(bop, "latitude"), new File("selftest/bopocean-after.png"));
        c.ok(true, "maps written to selftest/bopocean-before.png and -after.png");
    }

    private void put(Biome biome, int code) {
        this.codes.put(Biome.getIdForBiome(biome), code);
    }

    /** Vanilla and large biome maps are the same with and without the BoP climate code. */
    private static void vanilla(Check c) throws Exception {
        for (WorldType type : new WorldType[] {WorldType.DEFAULT, WorldType.LARGE_BIOMES, WorldType.AMPLIFIED}) {
            int[] on = sample(new BiomeProvider(info(type, "")));
            BopClimate.disabled = true;
            int[] off;
            try {
                off = sample(new BiomeProvider(info(type, "")));
            } finally {
                BopClimate.disabled = false;
            }
            c.ok(Arrays.equals(on, off), type.getName() + ": biome map unchanged");
            c.ok(BopClimate.temperature(top(new BiomeProvider(info(type, ""))), 0) == null, type.getName() + ": no BoP climate found");
        }
    }

    private void scheme(Check c, WorldType bop, String scheme) throws Exception {
        BiomeProvider provider = provider(bop, scheme);
        GenLayer mix = top(provider);
        GenLayer parent = (GenLayer) ReflectionHelper.findField(GenLayer.class, "parent", "field_75909_a").get(mix);
        GenLayer expected = BopClimate.temperature(parent, 0);
        if (!c.ok(expected != null, scheme + ": BoP climate found")) {
            return;
        }
        expected.initWorldGenSeed(SEED);

        BopClimate.disabled = true;
        GenLayer noise;
        try {
            noise = top(provider(bop, scheme));
        } finally {
            BopClimate.disabled = false;
        }

        int[] counts = new int[6];
        int oceans = 0, exact = 0, coast = 0, wrong = 0, noiseFar = 0;
        int size = 256;
        for (int bx = -4; bx < 4; bx++) {
            for (int bz = -4; bz < 4; bz++) {
                int x = bx * size, z = bz * size;
                IntCache.resetIntCache();
                int[] got = mix.getInts(x, z, size, size).clone();
                int[] want = expected.getInts(x, z, size, size).clone();
                int[] old = noise.getInts(x, z, size, size).clone();
                for (int i = 0; i < size * size; i++) {
                    Integer code = this.codes.get(got[i]);
                    if (code == null) {
                        continue;
                    }
                    oceans++;
                    counts[code]++;
                    int w = want[i];
                    if (code == w) {
                        exact++;
                    } else if ((w == WARM && code == LUKEWARM) || (w == FROZEN && code == COLD)) {
                        coast++;
                    } else {
                        wrong++;
                    }
                    Integer before = this.codes.get(old[i]);
                    if (before != null && Math.abs(before - w) >= 2) {
                        noiseFar++;
                    }
                }
            }
        }
        String summary = String.format("%s: %d ocean cells, %d exact, %d coast rule, %d wrong; warm %d lukewarm %d normal %d cold %d frozen %d;"
                        + " the noise was 2+ steps off the climate in %d", scheme, oceans, exact, coast, wrong,
                counts[WARM], counts[LUKEWARM], counts[NORMAL], counts[COLD], counts[FROZEN], noiseFar);
        com.exiledradio.updateaquaticbackport.UpdateAquaticBackport.LOGGER.info("SELFTEST {}", summary);
        c.ok(oceans > 10000, scheme + ": the sample has oceans (" + oceans + ")");
        c.eq(0, wrong, scheme + ": every ocean has its climate's temperature (or the coast rule's)");
        int kinds = 0;
        for (int k = WARM; k <= FROZEN; k++) {
            kinds += counts[k] > 0 ? 1 : 0;
        }
        c.ok(kinds >= 4, scheme + ": at least four temperatures present (" + kinds + ")");
    }

    // ------------------------------------------------------------------------------------------------ biome weights

    /** One world under one weights list: the final map's biome ids and BoP's climate as shallow ocean codes. */
    private static final class Census {
        final int[] map;
        final int[] climate;

        Census(int[] map, int[] climate) {
            this.map = map;
            this.climate = climate;
        }

        int climate(int code) {
            int n = 0;
            for (int v : this.climate) {
                n += v == code ? 1 : 0;
            }
            return n;
        }

        int biome(Biome biome) {
            int id = Biome.getIdForBiome(biome), n = 0;
            for (int v : this.map) {
                n += v == id ? 1 : 0;
            }
            return n;
        }
    }

    /**
     * 8192 tiles of 8 x 8 cells of the 1:4 map, scattered over 128k blocks each way, under Core's list (null: none).
     * Many small tiles: BoP's zones and the smooth offset are thousands of blocks wide, so a few big tiles see too few of
     * them, and a grid sees only a few phases of the latitude bands.
     */
    private static Census census(WorldType bop, String scheme, String... lines) throws Exception {
        CoreConfig.biomes.weights = lines == null ? new String[0] : lines;
        GenLayer mix = top(provider(bop, scheme));
        GenLayer parent = (GenLayer) ReflectionHelper.findField(GenLayer.class, "parent", "field_75909_a").get(mix);
        GenLayer climate = BopClimate.temperature(parent, 0);
        climate.initWorldGenSeed(SEED);
        int size = 8, tiles = 8192, per = size * size;
        int[] map = new int[tiles * per], codes = new int[map.length];
        java.util.Random r = new java.util.Random(SEED);
        for (int t = 0, k = 0; t < tiles; t++, k += per) {
            int x = r.nextInt(32768) - 16384, z = r.nextInt(32768) - 16384;
            if ((t & 63) == 0) {
                IntCache.resetIntCache();
            }
            System.arraycopy(mix.getInts(x, z, size, size), 0, map, k, per);
            System.arraycopy(climate.getInts(x, z, size, size), 0, codes, k, per);
        }
        IntCache.resetIntCache();
        return new Census(map, codes);
    }

    /**
     * Core's ocean weights on BoP's world type: 1 changes nothing, 0.5 and 2 halve and double a band's share of BoP's
     * climate, 0 removes it, and a band only ever grows into the heat beside it.
     */
    private void weights(Check c, WorldType bop, String scheme) throws Exception {
        String m = UpdateAquaticBackport.MOD_ID + ":";
        Census base = census(bop, scheme, (String[]) null);
        Census ones = census(bop, scheme, m + "warm_ocean=1", m + "lukewarm_ocean=1", m + "cold_ocean=1", m + "frozen_ocean=1",
                m + "deep_lukewarm_ocean=1", m + "deep_cold_ocean=1", m + "deep_frozen_ocean=1");
        c.ok(Arrays.equals(base.map, ones.map), scheme + " weights: every weight 1 leaves the map as it is");
        UpdateAquaticBackport.LOGGER.info("SELFTEST {} weights: map hash {}", scheme, Arrays.hashCode(base.map));
        band(c, bop, scheme, base, "warm_ocean", WARM, LUKEWARM, OceanContent.warm());
        band(c, bop, scheme, base, "frozen_ocean", FROZEN, COLD, OceanContent.frozen());
    }

    /** One band's weight at 0.5, 2 and 0: its share of BoP's climate and of the map, and where it grows. */
    private void band(Check c, WorldType bop, String scheme, Census base, String biome, int code, int next, Biome ocean)
            throws Exception {
        String line = UpdateAquaticBackport.MOD_ID + ":" + biome + "=";
        int climate = base.climate(code), oceans = base.biome(ocean);
        StringBuilder table = new StringBuilder();
        table.append(String.format("%s %s: climate share 1 -> %.2f%%, %s cells %d", scheme, biome,
                100.0D * climate / base.climate.length, biome, oceans));
        for (double w : new double[] {0.5D, 2.0D, 0.0D}) {
            Census got = census(bop, scheme, line + w);
            int gc = got.climate(code), go = got.biome(ocean);
            table.append(String.format("; %s -> climate %.2f%% (x%.2f), %s cells %d (x%.2f)", w,
                    100.0D * gc / got.climate.length, (double) gc / climate, biome, go, (double) go / Math.max(1, oceans)));
            int strays = 0;
            for (int i = 0; i < got.climate.length; i++) {
                int was = base.climate[i], now = got.climate[i];
                if (now == code && was != code && (w < 1.0D || was != next)) {
                    strays++;
                }
            }
            String what = scheme + " " + biome + " " + w;
            // The zooms break ties at random, so a few cells along a moved edge change either way (most where small
            // zones put unlike heats side by side).
            c.ok(strays <= Math.max(50, Math.max(gc, climate) / 20), what + ": it only grows into the band beside it, and not when lowered ("
                    + strays + " cells elsewhere)");
            if (w == 0.0D) {
                c.eq(0, gc, what + ": none in the climate");
                c.eq(0, go, what + ": none on the map");
            } else {
                double low = w < 1.0D ? 0.4D : 1.7D, high = w < 1.0D ? 0.6D : 2.3D;
                c.ok(climate > 1000 && gc > climate * low && gc < climate * high,
                        what + ": climate share x" + String.format("%.2f", (double) gc / climate));
                c.ok(oceans > 500 && go > oceans * (low - 0.15D) && go < oceans * (high + 0.4D),
                        what + ": map cells x" + String.format("%.2f", (double) go / Math.max(1, oceans)));
            }
        }
        UpdateAquaticBackport.LOGGER.info("SELFTEST {}", table);
    }

    private static WorldInfo info(WorldType type, String options) {
        WorldSettings settings = new WorldSettings(SEED, GameType.SURVIVAL, true, false, type);
        settings.setGeneratorOptions(options);
        return new WorldInfo(settings, "bopocean");
    }

    private static BiomeProvider provider(WorldType bop, String scheme) throws Exception {
        Class<?> cls = Class.forName("biomesoplenty.common.world.BiomeProviderBOP");
        return (BiomeProvider) cls.getConstructor(long.class, WorldType.class, String.class)
                .newInstance(SEED, bop, "{\"tempScheme\":\"" + scheme + "\"}");
    }

    private static GenLayer top(BiomeProvider provider) throws Exception {
        Field f = ReflectionHelper.findField(BiomeProvider.class, "genBiomes", "field_76944_d");
        return (GenLayer) f.get(provider);
    }

    private static int[] sample(BiomeProvider provider) {
        Biome[] biomes = provider.getBiomesForGeneration(null, -512, -512, 1024, 1024);
        int[] out = new int[biomes.length];
        for (int i = 0; i < biomes.length; i++) {
            out[i] = Biome.getIdForBiome(biomes[i]);
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------------ maps

    /** 12288 x 12288 blocks around 0,0, one pixel per 16 blocks. */
    private void map(BiomeProvider provider, File file) throws Exception {
        int px = 768, step = 4, tile = 192;
        BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_RGB);
        int origin = -px * step / 2;
        for (int tx = 0; tx < px; tx += tile) {
            for (int tz = 0; tz < px; tz += tile) {
                Biome[] b = provider.getBiomesForGeneration(null, origin + tx * step, origin + tz * step, tile * step, tile * step);
                for (int z = 0; z < tile; z++) {
                    for (int x = 0; x < tile; x++) {
                        img.setRGB(tx + x, tz + z, color(b[x * step + z * step * tile * step]));
                    }
                }
            }
        }
        file.getParentFile().mkdirs();
        ImageIO.write(img, "png", file);
    }

    private int color(Biome biome) {
        int id = Biome.getIdForBiome(biome);
        Integer code = this.codes.get(id);
        if (code != null) {
            int rgb;
            switch (code) {
                case WARM: rgb = 0x2BD9C9; break;
                case LUKEWARM: rgb = 0x3A8EE0; break;
                case COLD: rgb = 0x56659A; break;
                case FROZEN: rgb = 0xC4DCF4; break;
                default: rgb = 0x26489E; break;
            }
            boolean deep = biome == Biomes.DEEP_OCEAN || biome == OceanContent.deepLukewarm()
                    || biome == OceanContent.deepCold() || biome == OceanContent.deepFrozen();
            return deep ? darker(rgb) : rgb;
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN)) {
            return 0x26489E;
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.RIVER)) {
            return 0x4A80E8;
        }
        if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.BEACH)) {
            return biome.isSnowyBiome() ? 0xE0E6E0 : 0xE8DCA0;
        }
        float t = biome.getDefaultTemperature();
        if (biome.isSnowyBiome() || t < 0.2F) {
            return 0xF2F6F8;
        }
        if (t < 0.5F) {
            return 0x4F7A5E;
        }
        if (t < 0.95F) {
            return 0x4E9A3A;
        }
        if (t < 1.5F) {
            return 0x9FAE3A;
        }
        return 0xD8B860;
    }

    private static int darker(int rgb) {
        int r = (rgb >> 16 & 255) * 4 / 5, g = (rgb >> 8 & 255) * 4 / 5, b = (rgb & 255) * 4 / 5;
        return r << 16 | g << 8 | b;
    }
}
