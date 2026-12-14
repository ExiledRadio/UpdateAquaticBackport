package com.exiledradio.updateaquaticbackport;

import com.exiledradio.backportcore.worldgen.BiomeWeights;
import com.exiledradio.updateaquaticbackport.common.Content;
import com.exiledradio.updateaquaticbackport.network.NetworkHandler;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Update Aquatic Backport: Minecraft 1.13's oceans, ocean mobs and their items for 1.12.2.
 *
 * <h2>Layout</h2>
 * One package per stream of content (see {@code docs/PLAN.md}): each registers its own blocks, items,
 * entities and sounds from its own {@code @Mod.EventBusSubscriber} class, behind its own config
 * category's {@code enabled} switch. {@code common} holds what several streams share. This class only
 * calls each stream's lifecycle hooks, one line per stream.
 *
 * <h2>Behavior source</h2>
 * Current Java Edition as minecraft.wiki describes it, with 1.14.4's decompiled code for the numbers the
 * wiki leaves out. Where today's game differs from 1.13, today's wins.
 */
@Mod(
        modid = UpdateAquaticBackport.MOD_ID,
        name = UpdateAquaticBackport.MOD_NAME,
        version = UpdateAquaticBackport.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        // Newer releases, read by Forge's update check and Backport Core's settings screen.
        updateJSON = "https://raw.githubusercontent.com/ExiledRadio/BackportCore/main/updates/updateaquaticbackport.json",
        dependencies = "required-after:backportcore@[1.9.0,)"
)
public final class UpdateAquaticBackport {

    public static final String MOD_ID = "updateaquaticbackport";
    public static final String MOD_NAME = "Update Aquatic Backport";
    public static final String VERSION = "@VERSION@";

    public static final Logger LOGGER = LogManager.getLogger(MOD_NAME);

    /**
     * How often each ocean biome generates: its line in Backport Core's {@code biomes.weights} list (Core 1.6.0), set on
     * Core's Biome Weights page. Each weight moves the temperature thresholds of 1.13's ocean layer (see OceanWeights).
     */
    public static final BiomeWeights BIOME_WEIGHTS = BiomeWeights.of(MOD_ID)
            .register("warm_ocean", 1.0D, "updateaquaticbackport:brain_coral_block")
            .register("lukewarm_ocean", 1.0D, "updateaquaticbackport:tropical_fish_bucket")
            .register("deep_lukewarm_ocean", 1.0D, "updateaquaticbackport:pufferfish_bucket")
            .register("cold_ocean", 1.0D, "updateaquaticbackport:salmon_bucket")
            .register("deep_cold_ocean", 1.0D, "updateaquaticbackport:cod_bucket")
            .register("frozen_ocean", 1.0D, "minecraft:ice")
            .register("deep_frozen_ocean", 1.0D, "minecraft:packed_ice");

    @Mod.Instance(MOD_ID)
    public static UpdateAquaticBackport instance;

    public UpdateAquaticBackport() {
        // Before any mod's pre-init: see FishContent.createWaterAmbient.
        com.exiledradio.updateaquaticbackport.fish.FishContent.createWaterAmbient();
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // 1.13's structure placement numbers, for Backport Core's table (seed parity with 1.13).
        com.exiledradio.updateaquaticbackport.structure.Placement113.register();
        com.exiledradio.updateaquaticbackport.common.VanillaIds.registerFixes();
        // This mod's spawn eggs in Miscellaneous where vanilla lists each mob's (Backport Core's creative placement).
        com.exiledradio.backportcore.creative.CreativePlacement.placeSpawnEggs(MOD_ID);
        NetworkHandler.init();
        com.exiledradio.updateaquaticbackport.common.VanillaSounds.init();
        // Today's triggers pack advancements may use; Backport Core tests their conditions (lightning and buckets are Core's own).
        com.exiledradio.backportcore.advancement.ModernTrigger.handles("minecraft:channeled_lightning");
        com.exiledradio.updateaquaticbackport.lookfeel.LookAndFeel.preInit();
        // Axe stripping is Backport Core's since 1.3.1 (the stripped logs are its shared blocks); this mod's switch.
        com.exiledradio.backportcore.shared.SharedBlocks.axeStripping(() -> ModConfig.woodset.axeStripping);
        com.exiledradio.updateaquaticbackport.structure.StructureContent.preInit();
        com.exiledradio.updateaquaticbackport.swim.SwimContent.preInit(event.getSide().isClient());
        com.exiledradio.updateaquaticbackport.mechanics.BlockChanges.preInit();

        // Client-only setup lives in a class a dedicated server never loads. The call names no client
        // type, so this class verifies on a server - a guarded method here would not.
        if (event.getSide().isClient()) {
            com.exiledradio.updateaquaticbackport.client.ClientSetup.init();
        }
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        Content.COMPOST.handOver();
        com.exiledradio.updateaquaticbackport.common.WaterSpawning.init();
        com.exiledradio.updateaquaticbackport.trident.TridentContent.init();
        com.exiledradio.updateaquaticbackport.structure.StructureContent.init();
        com.exiledradio.updateaquaticbackport.mechanics.BlockChanges.init();
        // Only with Hwyla: HwylaNames implements its API, so loading it without Hwyla fails.
        if (net.minecraftforge.fml.common.Loader.isModLoaded("waila")) {
            com.exiledradio.updateaquaticbackport.compat.HwylaNames.init();
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        com.exiledradio.updateaquaticbackport.turtle.TurtleContent.postInit();
        com.exiledradio.updateaquaticbackport.dolphin.DolphinContent.postInit();
        com.exiledradio.updateaquaticbackport.mobs.MobsContent.postInit();
        com.exiledradio.updateaquaticbackport.compat.RtgCompat.postInit();
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        // After every mod's post-init: their biomes' spawn lists are final.
        com.exiledradio.updateaquaticbackport.mechanics.SquidSpawning.loadComplete();
        com.exiledradio.updateaquaticbackport.compat.PillarCompat.loadComplete();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        com.exiledradio.updateaquaticbackport.mechanics.Commands113.register(event);
    }

    /**
     * Starts the headless self-test when a test build asks for one ({@code -Pselftest=<stream>}).
     *
     * <p>Reached by name, so a release jar - which has no test classes - never links against them.
     */
    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        String selftest = System.getProperty(MOD_ID + ".selftest");
        // The client tests (`client`, `clientwater`) make their own worlds and run on the client.
        if (selftest == null || selftest.isEmpty() || selftest.startsWith("client")) {
            return;
        }
        try {
            Class.forName("com.exiledradio.updateaquaticbackport.selftest.SelfTestRunner")
                    .getMethod("start", String.class).invoke(null, selftest);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("SELFTEST DONE pass=0 fail=1: '{}' requested but the test classes are not in this build.", selftest, e);
            // A test run must always end, or it holds its port and its log files.

            net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance().initiateShutdown();
        }
    }
}
