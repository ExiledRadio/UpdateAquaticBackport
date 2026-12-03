package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;
import com.exiledradio.updateaquaticbackport.mechanics.BannerMarkers;
import com.exiledradio.updateaquaticbackport.mechanics.PacketBannerMarkers;
import com.exiledradio.updateaquaticbackport.mechanics.client.BannerMarkersClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.util.List;

/**
 * {@code runClient -Pselftest=clientbanner}: banner markers on a real client. In a flat world, four banners (two
 * named) are marked on a map, which the player holds and which hangs in an item frame; screenshots
 * ({@code eclipse/screenshots/ua_banner_*.png}) show the colored icons and names. Checks that the client got the
 * markers and drew them into its map's decorations. Logs {@code CLIENT SELFTEST DONE pass=N fail=M}, then closes.
 */
@SideOnly(Side.CLIENT)
public final class ClientBannerMapTest {

    private int ticks;
    private int pass;
    private int fail;
    private int step = -1;
    private int wait;
    private boolean done;
    private String mapName;

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new ClientBannerMapTest());
        UpdateAquaticBackport.LOGGER.info("CLIENT SELFTEST banner registered");
    }

    private void ok(boolean condition, String what) {
        if (condition) {
            this.pass++;
            UpdateAquaticBackport.LOGGER.info("BANNER ok {}", what);
        } else {
            this.fail++;
            UpdateAquaticBackport.LOGGER.error("CLIENT SELFTEST FAIL {}", what);
        }
    }

    private static void shot(Minecraft mc, String name) {
        net.minecraft.util.ScreenShotHelper.saveScreenshot(mc.gameDir, name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        UpdateAquaticBackport.LOGGER.info("BANNER screenshot {}", name);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || this.done) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (this.step < 0) {
                if (!(mc.currentScreen instanceof GuiMainMenu) || ++this.ticks < 100) {
                    return;
                }
                mc.gameSettings.pauseOnLostFocus = false;
                mc.gameSettings.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
                FileUtils.deleteDirectory(new File(mc.gameDir, "saves/uabanner"));
                WorldSettings settings = new WorldSettings(1L, GameType.CREATIVE, false, false, WorldType.FLAT);
                settings.enableCommands();
                mc.launchIntegratedServer("uabanner", "uabanner", settings);
                this.step = 0;
                return;
            }
            if (mc.player == null || mc.world == null || mc.getIntegratedServer() == null) {
                return;
            }
            if (this.wait > 0) {
                this.wait--;
                return;
            }
            run(mc);
        } catch (Throwable t) {
            UpdateAquaticBackport.LOGGER.error("CLIENT SELFTEST threw", t);
            this.fail++;
            finish(mc);
        }
    }

    private static EntityPlayerMP serverPlayer(Minecraft mc) {
        IntegratedServer server = mc.getIntegratedServer();
        return server.getPlayerList().getPlayerByUUID(mc.player.getUniqueID());
    }

    private static void look(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        final EntityPlayerMP p = serverPlayer(mc);
        mc.getIntegratedServer().addScheduledTask(() -> p.connection.setPlayerLocation(x, y, z, yaw, pitch));
    }

    private static void banner(WorldServer w, BlockPos pos, EnumDyeColor color, String name) {
        w.setBlockState(pos, Blocks.STANDING_BANNER.getDefaultState());
        ItemStack stack = ItemBanner.makeBanner(color, null);
        if (name != null) {
            stack.setStackDisplayName(name);
        }
        ((TileEntityBanner) w.getTileEntity(pos)).setItemValues(stack, false);
    }

    private void run(Minecraft mc) {
        switch (this.step++) {
            case 0:
                this.wait = 60;
                return;
            case 1: {
                mc.gameSettings.hideGUI = false;
                final IntegratedServer server = mc.getIntegratedServer();
                final EntityPlayerMP p = serverPlayer(mc);
                server.addScheduledTask(() -> {
                    WorldServer w = server.getWorld(0);
                    w.setWorldTime(6000);
                    w.getGameRules().setOrCreateGameRule("doDaylightCycle", "false");
                    ItemStack map = ItemMap.setupNewMap(w, 0, 0, (byte) 0, true, false);
                    MapData data = Items.FILLED_MAP.getMapData(map, w);
                    this.mapName = data.mapName;
                    banner(w, new BlockPos(-20, 4, -20), EnumDyeColor.RED, "Base");
                    banner(w, new BlockPos(20, 4, -10), EnumDyeColor.BLUE, null);
                    banner(w, new BlockPos(-10, 4, 25), EnumDyeColor.YELLOW, "Mine entrance");
                    banner(w, new BlockPos(30, 4, 30), EnumDyeColor.BLACK, null);
                    BannerMarkers.toggle(w, map, new BlockPos(-20, 4, -20));
                    BannerMarkers.toggle(w, map, new BlockPos(20, 4, -10));
                    BannerMarkers.toggle(w, map, new BlockPos(-10, 4, 25));
                    BannerMarkers.toggle(w, map, new BlockPos(30, 4, 30));
                    p.setHeldItem(EnumHand.MAIN_HAND, map);
                    p.setHeldItem(EnumHand.OFF_HAND, ItemStack.EMPTY);
                    w.setBlockState(new BlockPos(0, 4, 6), Blocks.STONE.getDefaultState());
                    w.setBlockState(new BlockPos(0, 5, 6), Blocks.STONE.getDefaultState());
                    EntityItemFrame frame = new EntityItemFrame(w, new BlockPos(0, 5, 5), EnumFacing.NORTH);
                    frame.setDisplayedItem(map.copy());
                    w.spawnEntity(frame);
                });
                look(mc, 0.5, 4.0, 0.5, 0.0F, 30.0F);
                this.wait = 100;
                return;
            }
            case 2: {
                List<PacketBannerMarkers.Shown> markers = BannerMarkersClient.markers(this.mapName);
                ok(markers != null && markers.size() == 4, "the client has the map's 4 markers: " + (markers == null ? null : markers.size()));
                MapData data = (MapData) mc.world.loadData(MapData.class, this.mapName);
                int drawn = 0;
                if (data != null) {
                    for (MapDecoration d : data.mapDecorations.values()) {
                        if (d instanceof BannerMarkersClient.BannerDecoration) {
                            drawn++;
                        }
                    }
                }
                ok(drawn == 4, "the client's map has 4 banner decorations: " + drawn);
                ok(playerListOrder().equals("Alice,bob,Carl"), "the player list sorts names ignoring case: " + playerListOrder());
                shot(mc, "ua_banner_held_map");
                look(mc, 0.5, 4.0, 2.6, 0.0F, 15.0F);
                this.wait = 40;
                return;
            }
            case 3:
                shot(mc, "ua_banner_frame_map");
                finish(mc);
                return;
            default:
                finish(mc);
        }
    }

    @SuppressWarnings("unchecked")
    private static String playerListOrder() {
        try {
            for (java.lang.reflect.Field f : net.minecraft.client.gui.GuiPlayerTabOverlay.class.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && com.google.common.collect.Ordering.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    com.google.common.collect.Ordering<net.minecraft.client.network.NetworkPlayerInfo> order =
                            (com.google.common.collect.Ordering<net.minecraft.client.network.NetworkPlayerInfo>) f.get(null);
                    java.util.List<net.minecraft.client.network.NetworkPlayerInfo> infos = new java.util.ArrayList<>();
                    // By reflection: naming the constructor makes javac resolve NetworkPlayerInfo's other constructor,
                    // whose SPacketPlayerListItem.AddPlayerData class file in forgeBin carries parameter annotations
                    // this JDK 8 javac rejects ("bad RuntimeInvisibleParameterAnnotations attribute").
                    java.lang.reflect.Constructor<net.minecraft.client.network.NetworkPlayerInfo> make =
                            net.minecraft.client.network.NetworkPlayerInfo.class.getConstructor(com.mojang.authlib.GameProfile.class);
                    for (String name : new String[] {"bob", "Carl", "Alice"}) {
                        infos.add(make.newInstance(new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name)));
                    }
                    StringBuilder out = new StringBuilder();
                    for (net.minecraft.client.network.NetworkPlayerInfo i : order.sortedCopy(infos)) {
                        out.append(out.length() > 0 ? "," : "").append(i.getGameProfile().getName());
                    }
                    return out.toString();
                }
            }
        } catch (ReflectiveOperationException e) {
            return e.toString();
        }
        return "no ordering";
    }

    private void finish(Minecraft mc) {
        this.done = true;
        UpdateAquaticBackport.LOGGER.info("CLIENT SELFTEST DONE pass={} fail={}", this.pass, this.fail);
        mc.shutdown();
    }
}
