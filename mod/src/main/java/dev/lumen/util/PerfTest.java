package dev.lumen.util;

import dev.lumen.Lumen;
import dev.lumen.core.Category;
import dev.lumen.core.HudModule;
import dev.lumen.core.Ko;
import dev.lumen.core.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * /nperf: measures, on your own machine, what Noctua costs in frames. Four runs of a few seconds each, standing
 * in the same spot: as you play; with Noctua's HUD not drawn; with names left undecorated; with every Noctua module off. It also times each HUD
 * element. The result is said in chat and copied, so it can be pasted when asking why the frame rate is what it is.
 */
public class PerfTest {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final long RUN_MS = 4000, SETTLE_MS = 700;
    /** True while the HUD is left out on purpose. */
    public static boolean skipHud;
    /** True while name colours, rank tags and Nick Hider are left out on purpose. */
    public static boolean skipText;
    /** True while cosmetics are left out on purpose. */
    public static boolean skipWorld;
    /** True during the first run: HUD elements are timed one by one. */
    public static boolean timing;
    private static final Map<String, long[]> spent = new LinkedHashMap<String, long[]>();

    private static int phase = -1; // -1 idle; 0 normal, 1 no HUD, 2 no name decoration, 3 modules off
    private static long phaseStart, frames;
    private static final double[] fps = new double[4];
    private static final List<Module> turnedOff = new ArrayList<Module>();

    /** Around one HUD element's drawing, during the timed run. */
    public static void spent(String name, long nanos) {
        long[] v = spent.get(name);
        if (v == null) spent.put(name, v = new long[2]);
        v[0] += nanos; v[1]++;
    }

    private static void say(String s) { if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new ChatComponentText("§8[§bNoctua§8] §f" + s)); }

    public static void start() {
        if (phase >= 0) { say(Ko.of("A measurement is already running.")); return; }
        if (mc.thePlayer == null) return;
        spent.clear();
        say(Ko.of("Measuring for about 20 seconds. Stand still, keep looking the same way, and leave chat closed."));
        begin(0);
    }

    private static void begin(int p) {
        phase = p; phaseStart = System.currentTimeMillis(); frames = 0;
        skipHud = p == 1; timing = p == 0; skipText = p >= 2; skipWorld = p == 3;
        if (p == 3) {
            for (Module m : Lumen.modules.all) {
                if (!m.isEnabled() || m.category == Category.PERFORMANCE) continue; // those make frames; turning them off would hide the point
                try { m.setEnabled(false); turnedOff.add(m); } catch (Throwable ignored) {}
            }
        }
    }

    private static void restore() {
        for (Module m : turnedOff) try { m.setEnabled(true); } catch (Throwable ignored) {}
        turnedOff.clear();
        skipHud = false; skipText = false; skipWorld = false; timing = false; phase = -1;
    }

    @SubscribeEvent
    public void onFrame(TickEvent.RenderTickEvent e) {
        if (phase < 0 || e.phase != TickEvent.Phase.END) return;
        long now = System.currentTimeMillis(), in = now - phaseStart;
        if (mc.thePlayer == null) { restore(); return; } // left the world: put everything back
        if (in < SETTLE_MS) return;
        frames++;
        if (in < SETTLE_MS + RUN_MS) return;
        fps[phase] = frames * 1000.0 / (in - SETTLE_MS);
        if (phase < 3) { begin(phase + 1); return; }
        restore();
        report();
    }

    private static String ms(double fpsValue) { return String.format("%.2f", 1000.0 / Math.max(1, fpsValue)); }

    private static void report() {
        StringBuilder copy = new StringBuilder("Noctua " + Lumen.VERSION + " /nperf\n");
        String[] names = {Ko.of("As you play"), Ko.of("Without Noctua's HUD"), Ko.of("Without name colours and rank tags"), Ko.of("All Noctua modules off")};
        String[] plain = {"As you play", "Without Noctua's HUD", "Without name colours and rank tags", "All Noctua modules off"};
        for (int i = 0; i < 4; i++) {
            say("§7" + names[i] + ": §e" + Math.round(fps[i]) + " FPS §8(" + ms(fps[i]) + " ms)");
            copy.append(plain[i]).append(": ").append(Math.round(fps[i])).append(" FPS (").append(ms(fps[i])).append(" ms)\n");
        }
        double hud = 1000.0 / Math.max(1, fps[0]) - 1000.0 / Math.max(1, fps[1]), all = 1000.0 / Math.max(1, fps[0]) - 1000.0 / Math.max(1, fps[3]);
        say("§7" + Ko.of("HUD cost") + ": §f" + String.format("%.2f", hud) + " ms§7, " + Ko.of("all modules") + ": §f" + String.format("%.2f", all) + " ms");
        copy.append("HUD cost ").append(String.format("%.2f", hud)).append(" ms, all modules ").append(String.format("%.2f", all)).append(" ms per frame\n");
        List<Map.Entry<String, long[]>> list = new ArrayList<Map.Entry<String, long[]>>(spent.entrySet());
        Collections.sort(list, new Comparator<Map.Entry<String, long[]>>() { public int compare(Map.Entry<String, long[]> a, Map.Entry<String, long[]> b) { return Double.compare(per(b.getValue()), per(a.getValue())); } });
        copy.append("HUD elements (ms per frame, the part the processor spends):\n");
        int shown = 0;
        for (Map.Entry<String, long[]> en : list) {
            String line = en.getKey() + " " + String.format("%.3f", per(en.getValue()));
            copy.append("  ").append(line).append('\n');
            if (shown++ < 5) say("§8- §7" + line + " ms");
        }
        copy.append("Limit ").append(mc.gameSettings.limitFramerate).append(", vsync ").append(mc.gameSettings.enableVsync)
                .append(", render distance ").append(mc.gameSettings.renderDistanceChunks).append(", fancy ").append(mc.gameSettings.fancyGraphics)
                .append(", window ").append(mc.displayWidth).append('x').append(mc.displayHeight).append(", gui scale ").append(new net.minecraft.client.gui.ScaledResolution(mc).getScaleFactor()).append('\n');
        copy.append("OptiFine ").append(net.minecraftforge.fml.client.FMLClientHandler.instance().hasOptifine()).append(", Java ").append(System.getProperty("java.version"))
                .append(", memory ").append(Runtime.getRuntime().maxMemory() / 1048576).append(" MB\n");
        try { copy.append("GPU ").append(org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER)).append('\n'); } catch (Throwable ignored) {}
        StringBuilder mods = new StringBuilder();
        for (ModContainer m : Loader.instance().getActiveModList()) {
            String id = m.getModId();
            if (id.equals("mcp") || id.equals("FML") || id.equals("Forge")) continue;
            mods.append(mods.length() == 0 ? "" : ", ").append(m.getName()).append(' ').append(m.getVersion());
        }
        copy.append("Mods: ").append(mods).append('\n');
        StringBuilder on = new StringBuilder();
        for (Module m : Lumen.modules.all) if (m.isEnabled()) on.append(on.length() == 0 ? "" : ", ").append(m.name);
        copy.append("Noctua modules on: ").append(on).append('\n');
        // a file first: the clipboard is not there in every setup (it was not under OneClient's Java 25)
        boolean filed = false, copied = false;
        try {
            java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(new java.io.File(mc.mcDataDir, "noctua-perf.txt")), "UTF-8");
            try { w.write(copy.toString()); } finally { w.close(); }
            filed = true;
        } catch (Throwable ignored) {}
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(copy.toString()), null);
            copied = true;
        } catch (Throwable ignored) {}
        System.out.println(copy);
        if (copied) say("\u00a7a" + Ko.of("The full result is copied. Paste it where you report it."));
        else if (filed) say("\u00a7a" + Ko.of("The full result is in noctua-perf.txt in the game folder. Send that file."));
        else say(Ko.of("Could not copy; the full result is in the game log."));
    }
    private static double per(long[] v) { return v[1] == 0 ? 0 : v[0] / 1e6 / v[1]; }

    public static final class Command extends net.minecraft.command.CommandBase {
        public String getCommandName() { return "nperf"; }
        public String getCommandUsage(net.minecraft.command.ICommandSender s) { return "/nperf"; }
        public int getRequiredPermissionLevel() { return 0; }
        public boolean canCommandSenderUseCommand(net.minecraft.command.ICommandSender s) { return true; }
        public void processCommand(net.minecraft.command.ICommandSender s, String[] a) { start(); }
    }
}
