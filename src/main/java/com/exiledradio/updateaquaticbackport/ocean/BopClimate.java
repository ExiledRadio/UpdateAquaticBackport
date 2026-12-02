package com.exiledradio.updateaquaticbackport.ocean;

import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;

import net.minecraft.world.gen.layer.GenLayer;
import net.minecraft.world.gen.layer.GenLayerZoom;
import net.minecraft.world.gen.layer.IntCache;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

/**
 * Ocean temperatures from Biomes O' Plenty's own climate, for its world type.
 *
 * <p>BoP's map ({@code BiomeProviderBOP}) gives every ocean cell plain ocean or deep ocean, whatever its climate, so
 * 1.13's independent temperature noise would put frozen oceans beside savanna. In a BoP map the temperature comes
 * from BoP's temperature layer instead: the one its {@code tempScheme} setting chose (latitude bands, small, medium or
 * large zones, or random), the same instance {@code GenLayerClimate} reads to place the land biomes. Its heat runs from
 * 0 (ice cap and tundra) to 8 (tropical, hot desert and wasteland) and maps 1/2/3/2/1 onto frozen, cold, normal,
 * lukewarm and warm, about the shares 1.13's noise gives. The coast rule and deep forms stay 1.13's.</p>
 *
 * <p>BoP is never linked against: the climate is found by walking the finished map's layers, which also counts the
 * zooms from BoP's biome cells (256 blocks at the default biome size) to the map. Any other map returns null and keeps
 * the noise, so vanilla worlds are unchanged.</p>
 */
public final class BopClimate {

    private static final String BIOME_LAYER = "biomesoplenty.common.world.layer.GenLayerBiomeBOP";
    private static final long ZOOM_SEED = 1000L;

    /** Test hook: true makes BoP maps use the noise again, as before this existed. */
    public static boolean disabled;

    private BopClimate() {
    }

    /**
     * @param map a finished 4-block biome map
     * @param extraZooms zooms past the 4-block scale (2 for block scale)
     * @return BoP's temperature as ocean temperature codes at the map's scale, or null if the map is not BoP's
     */
    @Nullable
    public static GenLayer temperature(GenLayer map, int extraZooms) {
        if (disabled) {
            return null;
        }
        try {
            Found found = find(map, 0, Collections.newSetFromMap(new IdentityHashMap<>()));
            if (found == null) {
                return null;
            }
            Object climate = field(found.layer, "climateLayer");
            GenLayer heat = climate == null ? null : (GenLayer) field(climate, "temperature");
            if (heat == null) {
                return null;
            }
            UpdateAquaticBackport.LOGGER.debug("Ocean temperatures follow Biomes O' Plenty's climate ({} zooms, {})",
                    found.zooms, heat.getClass().getSimpleName());
            return GenLayerZoom.magnify(ZOOM_SEED, new Heat(heat), found.zooms + extraZooms);
        } catch (ReflectiveOperationException | RuntimeException e) {
            UpdateAquaticBackport.LOGGER.warn("Could not read Biomes O' Plenty's climate; its oceans keep the noise temperature.", e);
            return null;
        }
    }

    /** BoP's heat 0-8 as an ocean temperature code. */
    public static int code(int heat) {
        if (heat <= 0) {
            return OceanLayers.FROZEN;
        }
        if (heat <= 2) {
            return OceanLayers.COLD;
        }
        if (heat <= 5) {
            return OceanLayers.NORMAL;
        }
        return heat <= 7 ? OceanLayers.LUKEWARM : OceanLayers.WARM;
    }

    private static final class Found {
        final GenLayer layer;
        final int zooms;

        Found(GenLayer layer, int zooms) {
            this.layer = layer;
            this.zooms = zooms;
        }
    }

    @Nullable
    private static Found find(GenLayer layer, int zooms, Set<GenLayer> seen) throws IllegalAccessException {
        if (layer == null || !seen.add(layer) || seen.size() > 512) {
            return null;
        }
        if (layer.getClass().getName().equals(BIOME_LAYER)) {
            return new Found(layer, zooms);
        }
        int below = layer instanceof GenLayerZoom ? zooms + 1 : zooms;
        for (GenLayer child : children(layer)) {
            Found found = find(child, below, seen);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** Every layer this one holds: its parent and any other GenLayer fields (BoP keeps its branches in its own). */
    private static List<GenLayer> children(GenLayer layer) throws IllegalAccessException {
        List<GenLayer> out = new ArrayList<>();
        for (Class<?> c = layer.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && GenLayer.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object value = f.get(layer);
                    if (value != null) {
                        out.add((GenLayer) value);
                    }
                }
            }
        }
        return out;
    }

    @Nullable
    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        for (Class<?> c = owner.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(owner);
            } catch (NoSuchFieldException ignored) {
                // up a class
            }
        }
        return null;
    }

    /**
     * BoP's temperature layer read through, as ocean codes. It is BoP's own instance and keeps BoP's seeding: BoP never
     * seeds it past its constructor, so neither does this (each value depends only on the world seed and position).
     */
    private static final class Heat extends GenLayer {
        private final GenLayer heat;

        Heat(GenLayer heat) {
            super(0L);
            this.heat = heat;
        }

        @Override
        public int[] getInts(int areaX, int areaY, int areaWidth, int areaHeight) {
            int[] in = this.heat.getInts(areaX, areaY, areaWidth, areaHeight);
            int[] out = IntCache.getIntCache(areaWidth * areaHeight);
            for (int i = 0; i < areaWidth * areaHeight; i++) {
                out[i] = code(in[i]);
            }
            return out;
        }
    }
}
