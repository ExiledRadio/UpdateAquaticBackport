package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.backportcore.settings.Setting;
import com.exiledradio.backportcore.settings.SettingsModel;
import com.exiledradio.updateaquaticbackport.ModConfig;
import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;
import com.exiledradio.updateaquaticbackport.water.WaterColors;

import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Pack makers' water and fog colors ({@code water.colorOverrides}, {@code WaterColors.override}): an entry applies
 * through Forge's water color event (the one both sides ask), {@code modid:*} covers a mod's biomes and loses to a
 * biome's own entry, code wins over config, a color left out falls through, bad entries are skipped and logged
 * once, and with nothing set every biome's colors are what they were. Biomes O' Plenty's built-in table applies only
 * with BoP loaded, and every override beats it.
 */
public final class WaterColorOverridesSelfTest implements SelfTest {

    private static final int DEF = 0x3F76E4, FOG = 0x050533;

    @Override
    public String name() {
        return "watercolors";
    }

    @Override
    public void run(Check c) throws Exception {
        String[] saved = ModConfig.water.colorOverrides;
        try {
            c.eq(0, saved.length, "no color overrides by default");
            c.ok(WaterColors.active(), "biome colors active on the server");
            Map<Biome, int[]> before = snapshot();
            config(c);
            code(c);
            bad(c);
            ModConfig.water.colorOverrides = new String[0];
            WaterColors.clearOverrides();
            bop(c);
            ModConfig.water.colorOverrides = new String[0];
            WaterColors.clearOverrides();
            same(c, before, "with no overrides again");
            // Another mod's entries leave every registered biome alone.
            ModConfig.water.colorOverrides = new String[] {"somemod:*=0x123456,0x654321"};
            WaterColors.override("othermod:*", 0x111111, 0x222222);
            same(c, before, "with only other mods' overrides");
        } finally {
            ModConfig.water.colorOverrides = saved;
            WaterColors.clearOverrides();
        }
        same(c, snapshot(), "after the test");
        settings(c);
    }

    /** The settings screen's model lists it on the Water page as a client biome list, with English text. */
    @SuppressWarnings("deprecation")
    private static void settings(Check c) {
        SettingsModel.Entry found = null;
        for (SettingsModel.Page page : SettingsModel.pages()) {
            if (UpdateAquaticBackport.MOD_ID.equals(page.modid)) {
                for (SettingsModel.Group g : page.groups) {
                    for (SettingsModel.Entry e : g.all()) {
                        if ("colorOverrides".equals(e.name) && (g.path.equals("water") || g.path.endsWith(".water"))) {
                            found = e;
                        }
                    }
                }
            }
        }
        if (!c.ok(found != null, "settings screen: water.colorOverrides listed")) {
            return;
        }
        c.eq(SettingsModel.Side.CLIENT, found.side, "settings screen: a client setting");
        c.eq(Setting.Kind.BIOME, found.listKind, "settings screen: a biome list");
        String label = net.minecraft.util.text.translation.I18n.translateToLocal(found.langKey());
        c.eq("Water Color Overrides", label, "settings screen: English label");
        String tip = net.minecraft.util.text.translation.I18n.translateToLocal(found.langKey() + ".tooltip");
        c.ok(tip.startsWith("Water and underwater fog colors of your own"), "settings screen: English tooltip: " + tip);
        c.eq(null, found.check(new String[] {"biomesoplenty:*=0x3F76E4"}), "settings screen: takes a modid:* entry");
    }

    // ---------------------------------------------------------------------------------------- config

    private static void config(Check c) {
        ModConfig.water.colorOverrides = new String[] {
                "minecraft:plains=0x112233,0x445566",
                "minecraft:swampland=#0A0B0C",              // water only: the swamp's own fog stays
                "somemod:*=0xAABBCC,0x0D0E0F",
                "somemod:bayou=0x4C6559,0x232317",          // its own entry wins over somemod:*
                "missingmod:lagoon=0x000001",               // a mod that is not installed: kept, harmless
        };
        c.eq(0x112233, Biomes.PLAINS.getWaterColorMultiplier(), "config: plains water through the event");
        c.eq(0x445566, WaterColors.fog(Biomes.PLAINS), "config: plains fog");
        c.eq(0x0A0B0C, Biomes.SWAMPLAND.getWaterColorMultiplier(), "config: swamp water, #RRGGBB");
        c.eq(0x232317, WaterColors.fog(Biomes.SWAMPLAND), "config: swamp keeps 1.14's swamp fog");
        c.eq(0x617B64, Biomes.MUTATED_SWAMPLAND.getWaterColorMultiplier(), "config: swamp hills keep 1.14's table");
        c.eq(DEF, Biomes.OCEAN.getWaterColorMultiplier(), "config: ocean untouched");

        Biome plain = fake("somemod", "plain", 0xFFFFFF);
        Biome tinted = fake("somemod", "marsh", 0x62AF84);
        Biome bayou = fake("somemod", "bayou", 0x62AF84);
        c.eq(0xAABBCC, plain.getWaterColorMultiplier(), "modid:* water for an untinted biome");
        c.eq(0xAABBCC, tinted.getWaterColorMultiplier(), "modid:* water ahead of the derived color");
        c.eq(0x0D0E0F, WaterColors.fog(tinted), "modid:* fog");
        c.eq(0x4C6559, bayou.getWaterColorMultiplier(), "a biome's own entry wins over modid:*");
        c.eq(0x232317, WaterColors.fog(bayou), "a biome's own fog wins over modid:*");
        Biome other = fake("othermod", "bayou", 0x62AF84);
        int derived = (0x62 * 0x3F / 255) << 16 | (0xAF * 0x76 / 255) << 8 | (0x84 * 0xE4 / 255);
        c.eq(derived, other.getWaterColorMultiplier(), "another mod's biome keeps the derived color");
        c.eq(FOG, WaterColors.fog(other), "another mod's biome keeps the default fog");

        c.eq(WaterColors.water(Biomes.PLAINS, 0xFFFFFF), Biomes.PLAINS.getWaterColorMultiplier(),
                "plains: the event and WaterColors.water agree");
    }

    // ---------------------------------------------------------------------------------------- code

    private static void code(Check c) {
        WaterColors.override("minecraft:plains", 0x778899, -1);
        c.eq(0x778899, Biomes.PLAINS.getWaterColorMultiplier(), "code: override wins over config");
        c.eq(0x445566, WaterColors.fog(Biomes.PLAINS), "code: a fog left out falls through to the config's");
        WaterColors.override(Biomes.PLAINS, -1, 0x010101);
        c.eq(0x010101, WaterColors.fog(Biomes.PLAINS), "code: by Biome, fog only");
        c.eq(0x112233, Biomes.PLAINS.getWaterColorMultiplier(), "code: a new override replaces the old; its -1 water falls to the config's");
        WaterColors.override("SomeMod:*", 0x00FF00, -1);
        c.eq(0x00FF00, fake("somemod", "plain", 0xFFFFFF).getWaterColorMultiplier(), "code: modid:*, any case");
        c.eq(0x4C6559, fake("somemod", "bayou", 0xFFFFFF).getWaterColorMultiplier(),
                "code: a biome's own config entry still wins over the mod's code entry");
        WaterColors.override(Biomes.DEEP_OCEAN, 0x334455, 0x000033);
        c.eq(0x334455, Biomes.DEEP_OCEAN.getWaterColorMultiplier(), "code: a biome with no config entry");
        WaterColors.override(Biomes.DEEP_OCEAN, -1, -1);
        c.eq(DEF, Biomes.DEEP_OCEAN.getWaterColorMultiplier(), "code: -1, -1 takes the override back");

        for (Object[] bad : new Object[][] {{"plains", 0x111111, -1}, {"minecraft:plains", 0x1000000, -1},
                {"minecraft:plains", -2, -1}, {"a:b:c", 0, -1}, {null, 0, -1}}) {
            boolean threw = false;
            try {
                WaterColors.override((String) bad[0], (Integer) bad[1], (Integer) bad[2]);
            } catch (IllegalArgumentException e) {
                threw = true;
            }
            c.ok(threw, "code: rejects " + bad[0] + " " + Integer.toHexString((Integer) bad[1]));
        }
        WaterColors.clearOverrides();
        c.eq(0x112233, Biomes.PLAINS.getWaterColorMultiplier(), "code: clearOverrides leaves the config's");
        c.eq(0x445566, WaterColors.fog(Biomes.PLAINS), "code: clearOverrides leaves the config's fog");
    }

    // ---------------------------------------------------------------------------------------- bad entries

    @SuppressWarnings("unchecked")
    private static void bad(Check c) {
        String[] bad = {"minecraft:plains", "minecraft:plains=", "minecraft:plains=zzz", "minecraft:plains=0x1234567",
                "plains=0x123456", "minecraft:no_such_biome=0x123456", "minecraft:plains=1,2,3", "=0x123456",
                "Minecraft:Ocean = 0x00FFFF , 0x001122"};
        for (int i = 0; i < bad.length - 1; i++) {
            Map<String, int[]> into = new HashMap<String, int[]>();
            String problem = WaterColors.parse(bad[i], into);
            c.ok(problem != null && into.isEmpty(), "bad entry \"" + bad[i] + "\" refused: " + problem);
        }
        Map<String, int[]> into = new HashMap<String, int[]>();
        c.eq(null, WaterColors.parse(bad[bad.length - 1], into), "spaces and case are fine");
        c.ok(into.containsKey("minecraft:ocean") && into.get("minecraft:ocean")[0] == 0x00FFFF, "read as minecraft:ocean");

        Set<String> logged = ReflectionHelper.getPrivateValue(WaterColors.class, null, "LOGGED");
        int loggedBefore = logged.size();
        String[] list = new String[bad.length + 1];
        System.arraycopy(bad, 0, list, 0, bad.length);
        list[bad.length] = "minecraft:river=0x0F0F0F";
        ModConfig.water.colorOverrides = list;
        c.eq(0x0F0F0F, Biomes.RIVER.getWaterColorMultiplier(), "a good entry after bad ones applies");
        c.eq(0x00FFFF, Biomes.OCEAN.getWaterColorMultiplier(), "the spaced entry applies");
        c.eq(DEF, Biomes.PLAINS.getWaterColorMultiplier(), "bad entries are skipped: plains keeps its own color");
        c.eq(bad.length - 1, logged.size() - loggedBefore, "each bad entry logged");
        ModConfig.water.colorOverrides = list.clone(); // as Forge's config sync does: a new array, same entries
        c.eq(0x0F0F0F, Biomes.RIVER.getWaterColorMultiplier(), "the list read again");
        c.eq(bad.length - 1, logged.size() - loggedBefore, "and each bad entry logged only once");
    }

    // ---------------------------------------------------------------------------------------- Biomes O' Plenty

    private static final boolean BOP_LOADED = net.minecraftforge.fml.common.Loader.isModLoaded("biomesoplenty");

    /** BoP's table: only with BoP loaded, ahead of the derived color, behind every override. */
    private static void bop(Check c) throws Exception {
        Class<?> cls = Class.forName("com.exiledradio.updateaquaticbackport.water.BopWaterColors");
        java.lang.reflect.Field f = cls.getDeclaredField("TABLE");
        f.setAccessible(true);
        Object[][] table = (Object[][]) f.get(null);
        Map<String, int[]> rows = new HashMap<String, int[]>();
        for (Object[] r : table) {
            rows.put((String) r[0], new int[] {(Integer) r[1], (Integer) r[2]});
        }
        c.ok(rows.size() >= 40, "BoP table: " + rows.size() + " biomes");
        c.ok(java.util.Arrays.equals(new int[] {0x62AF84, 0x0C211C}, rows.get("bayou")), "BoP table: bayou is modern BoP's");
        c.ok(java.util.Arrays.equals(new int[] {0x43D5EE, 0x041F33}, rows.get("tropical_island")), "BoP table: tropical island is modern tropics'");
        c.ok(java.util.Arrays.equals(new int[] {DEF, FOG}, rows.get("lavender_fields")), "BoP table: lavender fields is modern lavender field's");

        if (!BOP_LOADED) {
            // Without BoP the table is not asked: a biome under its name keeps the derived color.
            c.eq(null, WaterColors.bopDefault("bayou"), "no BoP: no table");
            Biome fakeBayou = fake("biomesoplenty", "bayou", 0x62AF84);
            int derived = (0x62 * 0x3F / 255) << 16 | (0xAF * 0x76 / 255) << 8 | (0x84 * 0xE4 / 255);
            c.eq(derived, fakeBayou.getWaterColorMultiplier(), "no BoP: biomesoplenty:bayou keeps the derived color");
            c.eq(FOG, WaterColors.fog(fakeBayou), "no BoP: and the default fog");
            return;
        }

        int found = 0;
        for (Map.Entry<String, int[]> e : rows.entrySet()) {
            Biome b = ForgeRegistries.BIOMES.getValue(new ResourceLocation("biomesoplenty", e.getKey()));
            if (!c.ok(b != null, "BoP: biomesoplenty:" + e.getKey() + " registered")) {
                continue;
            }
            found++;
            if (b.getWaterColorMultiplier() != e.getValue()[0] || WaterColors.fog(b) != e.getValue()[1]) {
                c.ok(false, "BoP: " + e.getKey() + " has " + Integer.toHexString(b.getWaterColorMultiplier()) + ","
                        + Integer.toHexString(WaterColors.fog(b)));
            }
        }
        c.eq(rows.size(), found, "BoP: every table biome registered");
        Biome bayou = ForgeRegistries.BIOMES.getValue(new ResourceLocation("biomesoplenty:bayou"));
        c.eq(0x62AF84, bayou.getWaterColorMultiplier(), "BoP: bayou water through the event");
        c.eq(0x0C211C, WaterColors.fog(bayou), "BoP: bayou fog");
        c.eq(0x43D5EE, ForgeRegistries.BIOMES.getValue(new ResourceLocation("biomesoplenty:tropical_island")).getWaterColorMultiplier(),
                "BoP: tropical island water");
        c.ok(ForgeRegistries.BIOMES.containsKey(new ResourceLocation("biomesoplenty:fen")) && WaterColors.bopDefault("fen") == null,
                "BoP: fen (no modern counterpart) is not in the table");
        c.ok(java.util.Arrays.equals(new int[] {0x62AF84, 0x0C211C}, WaterColors.bopDefault("bayou")), "BoP: bopDefault(bayou)");

        ModConfig.water.colorOverrides = new String[] {"biomesoplenty:bayou=0x4C6559"};
        c.eq(0x4C6559, bayou.getWaterColorMultiplier(), "BoP: a config override beats the table");
        c.eq(0x0C211C, WaterColors.fog(bayou), "BoP: a fog left out falls to the table's");
        ModConfig.water.colorOverrides = new String[] {"biomesoplenty:*=0x101010,0x202020"};
        c.eq(0x101010, bayou.getWaterColorMultiplier(), "BoP: modid:* beats the table");
        c.eq(0x202020, WaterColors.fog(bayou), "BoP: modid:* fog beats the table");
        ModConfig.water.colorOverrides = new String[0];
        WaterColors.override("biomesoplenty:bayou", 0x303030, -1);
        c.eq(0x303030, bayou.getWaterColorMultiplier(), "BoP: a code override beats the table");
        WaterColors.clearOverrides();
        c.eq(0x62AF84, bayou.getWaterColorMultiplier(), "BoP: the table again with no overrides");
    }

    // ---------------------------------------------------------------------------------------- helpers

    private static Map<Biome, int[]> snapshot() {
        Map<Biome, int[]> m = new IdentityHashMap<Biome, int[]>();
        for (Biome b : ForgeRegistries.BIOMES) {
            m.put(b, new int[] {b.getWaterColorMultiplier(), WaterColors.fog(b)});
        }
        return m;
    }

    private static void same(Check c, Map<Biome, int[]> before, String when) {
        int differ = 0;
        StringBuilder which = new StringBuilder();
        for (Map.Entry<Biome, int[]> e : before.entrySet()) {
            Biome b = e.getKey();
            if (b.getWaterColorMultiplier() != e.getValue()[0] || WaterColors.fog(b) != e.getValue()[1]) {
                differ++;
                which.append(' ').append(b.getRegistryName());
            }
        }
        c.ok(differ == 0 && before.size() >= 60, when + ": all " + before.size() + " biomes' colors unchanged" + which);
    }

    private static Biome fake(String mod, String path, int waterColor) {
        Biome b = new Biome(new Biome.BiomeProperties("selftest " + mod + ":" + path).setWaterColor(waterColor)) {
        };
        b.setRegistryName(new ResourceLocation(mod, path));
        return b;
    }
}
