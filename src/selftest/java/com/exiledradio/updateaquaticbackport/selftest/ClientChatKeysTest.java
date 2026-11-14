package com.exiledradio.updateaquaticbackport.selftest;

import com.exiledradio.backportcore.presentation.client.ChatSuggestions;
import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.io.FileUtils;
import org.lwjgl.input.Keyboard;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * The chat box with command suggestions on, driven by real key events, for {@code gradlew runClient
 * -Pselftest=clientkeys}: each key goes into LWJGL's own keyboard queue, so it takes the game's whole path (Forge's
 * keyboard events, the suggestion engine, {@code GuiChat.keyTyped}, the key binds that open the chat). For about two
 * minutes it types commands and chat, recalls them with Up, accepts suggestions with Tab, moves the list with Up and
 * Down, closes it with Esc and sends with Enter, and checks that every command reached the server (the world time it
 * sets) and every message came back, and that the chat closed each time. Logs {@code CHATKEYS ...} lines and
 * {@code CLIENT SELFTEST DONE pass=N fail=M}, then closes.
 */
@SideOnly(Side.CLIENT)
public final class ClientChatKeysTest {

    private static final int ROUNDS = 60;

    private int ticks;
    private int pass;
    private int fail;
    private boolean launched;
    private boolean done;
    private int wait;
    private final Deque<Runnable> script = new ArrayDeque<Runnable>();
    private final List<String> chat = new ArrayList<String>();

    private static Field readBuffer;

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new ClientChatKeysTest());
        UpdateAquaticBackport.LOGGER.info("CLIENT SELFTEST chatkeys registered");
    }

    private void ok(boolean condition, String what) {
        if (condition) {
            this.pass++;
            UpdateAquaticBackport.LOGGER.info("CHATKEYS ok {}", what);
        } else {
            this.fail++;
            UpdateAquaticBackport.LOGGER.error("CLIENT SELFTEST FAIL {}", what);
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        this.chat.add(event.getMessage().getUnformattedText());
    }

    /** Puts key presses into LWJGL's keyboard queue, as the window would. */
    private static void keys(int[]... events) {
        try {
            if (readBuffer == null) {
                readBuffer = Keyboard.class.getDeclaredField("readBuffer");
                readBuffer.setAccessible(true);
            }
            ByteBuffer buf = (ByteBuffer) readBuffer.get(null);
            buf.compact();
            for (int[] e : events) {
                buf.putInt(e[0]);
                buf.put((byte) 1);
                buf.putInt(e[1]);
                buf.putLong(System.nanoTime());
                buf.put((byte) 0);
            }
            buf.flip();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int[] key(int code, int character) {
        return new int[] {code, character};
    }

    private static int[][] text(String s) {
        int[][] out = new int[s.length()][];
        for (int i = 0; i < s.length(); i++) {
            out[i] = key(0, s.charAt(i));
        }
        return out;
    }

    private void then(Runnable r) {
        this.script.add(r);
    }

    private void pause(int ticks) {
        this.script.add(() -> this.wait = ticks);
    }

    private void press(int[]... events) {
        this.script.add(() -> keys(events));
    }

    private static long time(Minecraft mc) {
        return mc.getIntegratedServer().getWorld(0).getWorldTime();
    }

    private void expectTime(Minecraft mc, long t, String how) {
        then(() -> ok(time(mc) == t, how + ": the server's time is " + t + " (" + time(mc) + ")"));
    }

    private void expectChat(String message, int times, String how) {
        then(() -> {
            int n = 0;
            for (String line : this.chat) {
                if (line.endsWith("> " + message)) {
                    n++;
                }
            }
            ok(n == times, how + ": \"" + message + "\" came back " + n + " times, want " + times);
        });
    }

    private void expectClosed(Minecraft mc, String how) {
        then(() -> ok(mc.currentScreen == null, how + ": the chat closed (" + mc.currentScreen + ")"));
    }

    private void build(Minecraft mc) {
        int[] slash = key(Keyboard.KEY_SLASH, '/');
        int[] t = key(Keyboard.KEY_T, 't');
        int[] enter = key(Keyboard.KEY_RETURN, '\r');
        int[] up = key(Keyboard.KEY_UP, 0);
        int[] down = key(Keyboard.KEY_DOWN, 0);
        int[] tab = key(Keyboard.KEY_TAB, '\t');
        int[] esc = key(Keyboard.KEY_ESCAPE, 27);
        long last = -1;
        long prev = -1;
        String lastHello = null;
        for (int r = 0; r < ROUNDS; r++) {
            long when = 1000 + 37L * r;
            String hello = "hello " + r;
            String round = "round " + r;
            switch (r % 6) {
                case 0:
                    // Typed out, with the list open, sent with Enter.
                    press(slash);
                    pause(3);
                    press(text("time set " + when));
                    pause(20);
                    press(enter);
                    pause(10);
                    expectTime(mc, when, round + " typed command");
                    expectClosed(mc, round);
                    prev = last;
                    last = when;
                    break;
                case 1:
                    // Chat.
                    press(t);
                    pause(3);
                    press(text(hello));
                    pause(3);
                    press(enter);
                    pause(10);
                    expectChat(hello, 1, round + " chat");
                    expectClosed(mc, round);
                    lastHello = hello;
                    break;
                case 2: {
                    // Up recalls the last message; Enter sends it again.
                    press(t);
                    pause(3);
                    press(up);
                    pause(25);
                    press(enter);
                    pause(10);
                    String again = lastHello;
                    expectChat(again, 2, round + " Up recalls the message");
                    expectClosed(mc, round);
                    break;
                }
                case 3:
                    // Tab accepts "set" from the list, then the rest is typed.
                    press(slash);
                    pause(3);
                    press(text("time se"));
                    pause(25);
                    press(tab);
                    pause(2);
                    press(text(" " + when));
                    pause(20);
                    press(enter);
                    pause(10);
                    expectTime(mc, when, round + " Tab then typed");
                    expectClosed(mc, round);
                    prev = last;
                    last = when;
                    break;
                case 4:
                    // The list shown, moved with Down and Up, closed with Esc; the rest typed; Enter still sends.
                    press(slash);
                    pause(3);
                    press(text("time "));
                    pause(25);
                    then(() -> ok(ChatSuggestions.INSTANCE.shownForTest().contains("set"), round + ": the list shows: "
                            + ChatSuggestions.INSTANCE.shownForTest()));
                    press(down);
                    press(up);
                    press(esc);
                    pause(2);
                    then(() -> ok(mc.currentScreen instanceof GuiChat && ChatSuggestions.INSTANCE.shownForTest().isEmpty(),
                            round + ": Esc closed the list, not the chat"));
                    press(text("set " + when));
                    pause(20);
                    press(enter);
                    pause(10);
                    expectTime(mc, when, round + " after Down, Up and Esc");
                    expectClosed(mc, round);
                    prev = last;
                    last = when;
                    break;
                default: {
                    // Up twice: the command before the last one, then Enter.
                    long recalled = prev;
                    then(() -> mc.getIntegratedServer().getWorld(0).setWorldTime(0));
                    press(t);
                    pause(3);
                    press(up);
                    pause(2);
                    press(up);
                    pause(25);
                    press(enter);
                    pause(10);
                    expectTime(mc, recalled, round + " Up twice recalls the command");
                    expectClosed(mc, round);
                    break;
                }
            }
        }
        then(() -> {
            UpdateAquaticBackport.LOGGER.info("CHATKEYS requests sent {}", ChatSuggestions.sent);
            finish(mc);
        });
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        // START: before the screen (or the key binds) read the keyboard this tick.
        if (event.phase != TickEvent.Phase.START || this.done) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (!this.launched) {
                if (!(mc.currentScreen instanceof GuiMainMenu) || ++this.ticks < 100) {
                    return;
                }
                mc.gameSettings.pauseOnLostFocus = false;
                mc.gameSettings.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
                FileUtils.deleteDirectory(new File(mc.gameDir, "saves/uachatkeys"));
                WorldSettings settings = new WorldSettings(1L, GameType.CREATIVE, false, false, WorldType.FLAT);
                settings.enableCommands();
                mc.launchIntegratedServer("uachatkeys", "uachatkeys", settings);
                this.launched = true;
                this.wait = 0;
                return;
            }
            if (mc.player == null || mc.world == null || mc.getIntegratedServer() == null) {
                return;
            }
            if (this.script.isEmpty() && this.ticks >= 100) {
                IntegratedServer server = mc.getIntegratedServer();
                server.getCommandManager().executeCommand(server, "gamerule doDaylightCycle false");
                this.ticks = -1;
                this.wait = 60;
                build(mc);
                return;
            }
            if (this.wait > 0) {
                this.wait--;
                return;
            }
            // Runs steps until one waits.
            while (!this.script.isEmpty() && this.wait == 0 && !this.done) {
                this.script.poll().run();
            }
        } catch (Throwable t) {
            UpdateAquaticBackport.LOGGER.error("CLIENT SELFTEST threw", t);
            this.fail++;
            finish(mc);
        }
    }

    private void finish(Minecraft mc) {
        this.done = true;
        UpdateAquaticBackport.LOGGER.info("CLIENT SELFTEST DONE pass={} fail={}", this.pass, this.fail);
        mc.shutdown();
    }
}
