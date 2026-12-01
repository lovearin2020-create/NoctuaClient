package dev.lumen.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.lumen.core.Category;
import dev.lumen.core.Config;
import dev.lumen.core.Module;
import dev.lumen.core.Setting;
import dev.lumen.util.R;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Named places shown as floating labels with their distance: the middle of the map (0, 0) and any you add yourself
 * with the New Waypoint key (M) or /nwp; the Waypoint List key (N) shows, hides, edits and removes them. Both keys are
 * set in the menu's Settings tab. A waypoint is a fixed spot you chose; it never follows players or anything else in the world.
 */
public class Waypoints extends Module {
    public static Waypoints INSTANCE;
    public static final class Point { public String name; public double x, y, z; public int color; public boolean hidden; }

    public static final int[] COLORS = {0xFF4C8DFF, 0xFF4ADE80, 0xFFFF7AC8, 0xFFFFA24D, 0xFFB48CFF, 0xFF4DE1E1};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Setting.Bool middle = bool("Middle (0, 0)", true);
    private final Setting.Bool distance = bool("Show Distance", true);
    private final Setting.Num size = num("Size", 1, 0.5, 2, 0.1);
    private final Setting.Num hide = num("Hide Within (blocks)", 6, 0, 30, 1);
    private Map<String, List<Point>> all;

    public Waypoints() { super("Waypoints", "Floating labels for the map middle (0, 0) and your own places. M adds one, N lists them (keys are set in Settings).", Category.VISUAL); INSTANCE = this; }

    private static File file() { return new File(Config.dir(), "waypoints.json"); }

    private Map<String, List<Point>> all() {
        if (all != null) return all;
        all = new HashMap<String, List<Point>>();
        File f = file();
        if (f.isFile()) {
            try {
                Reader r = new InputStreamReader(new FileInputStream(f), "UTF-8");
                try {
                    Map<String, List<Point>> m = GSON.fromJson(r, new TypeToken<Map<String, List<Point>>>() {}.getType());
                    if (m != null) all.putAll(m);
                } finally { r.close(); }
            } catch (Throwable t) { System.err.println("[Noctua] Could not read waypoints: " + t); }
        }
        return all;
    }

    public void save() {
        try {
            Writer w = new OutputStreamWriter(new FileOutputStream(file()), "UTF-8");
            try { GSON.toJson(all(), w); } finally { w.close(); }
        } catch (Throwable t) { System.err.println("[Noctua] Could not save waypoints: " + t); }
    }

    /** Waypoints are kept per server, so one server's places do not show up on another. */
    private static String place() {
        ServerData d = mc.getCurrentServerData();
        return d == null || d.serverIP == null ? "singleplayer" : d.serverIP.toLowerCase();
    }

    public List<Point> here() {
        List<Point> l = all().get(place());
        if (l == null) { l = new ArrayList<Point>(); all().put(place(), l); }
        return l;
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent e) {
        if (mc.theWorld == null || mc.thePlayer == null) return;
        RenderManager rm = mc.getRenderManager();
        if (middle.on()) label("Middle", 0.5, rm.viewerPosY + mc.thePlayer.getEyeHeight(), 0.5, 0xFFFFC83D, rm);
        List<Point> l = all().get(place());
        if (l != null) for (int i = 0; i < l.size(); i++) { Point p = l.get(i); if (!p.hidden) label(p.name, p.x, p.y + 1.2, p.z, p.color, rm); }
    }

    private void label(String name, double x, double y, double z, int color, RenderManager rm) {
        double dx = x - rm.viewerPosX, dy = y - rm.viewerPosY, dz = z - rm.viewerPosZ;
        double flat = Math.sqrt(dx * dx + dz * dz), d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (flat < hide.value) return;
        // far labels are drawn 40 blocks out along the same line of sight, so they never fall outside the view range
        double k = d > 40 ? 40 / d : 1;
        float s = (float) Math.max(0.02, 0.0042 * d * k * size.value);
        String text = distance.on() ? name + " §7" + (int) flat + "m" : name;
        FontRenderer fr = mc.fontRendererObj;
        int w = fr.getStringWidth(text) / 2;
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) (dx * k), (float) (dy * k), (float) (dz * k));
        GL11.glNormal3f(0, 1, 0);
        GlStateManager.rotate(-rm.playerViewY, 0, 1, 0);
        GlStateManager.rotate(rm.playerViewX, 1, 0, 0);
        GlStateManager.scale(-s, -s, s);
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        R.rect(-w - 3, -2, w * 2 + 6, 12, 0x90000000);
        R.rect(-w - 3, 10, w * 2 + 6, 1, color);
        GlStateManager.enableBlend();
        fr.drawString(text, -w, 0, 0xFFFFFFFF);
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.popMatrix();
    }

    private static void say(String s) { if (mc.thePlayer != null) mc.thePlayer.addChatMessage(new ChatComponentText("§8[§bNoctua§8] §f" + s)); }

    public static final class Command extends CommandBase {
        public String getCommandName() { return "nwp"; }
        public List<String> getCommandAliases() { return Arrays.asList("noctuawp"); }
        public String getCommandUsage(ICommandSender s) { return "/nwp add <name> [x y z] | remove <name> | list | clear"; }
        public int getRequiredPermissionLevel() { return 0; }
        public boolean canCommandSenderUseCommand(ICommandSender s) { return true; }

        public void processCommand(ICommandSender sender, String[] a) {
            Waypoints w = INSTANCE;
            if (w == null || mc.thePlayer == null) return;
            String sub = a.length == 0 ? "" : a[0].toLowerCase();
            List<Point> l = w.here();
            if (sub.equals("add") && (a.length == 2 || a.length == 5)) {
                Point p = new Point();
                p.name = a[1];
                try {
                    if (a.length == 5) { p.x = Double.parseDouble(a[2]) + 0.5; p.y = Double.parseDouble(a[3]); p.z = Double.parseDouble(a[4]) + 0.5; }
                    else { p.x = mc.thePlayer.posX; p.y = mc.thePlayer.posY; p.z = mc.thePlayer.posZ; }
                } catch (NumberFormatException ex) { say("Usage: " + getCommandUsage(sender)); return; }
                for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).name.equalsIgnoreCase(p.name)) l.remove(i);
                p.color = COLORS[l.size() % COLORS.length];
                l.add(p);
                w.save();
                say("Waypoint §b" + p.name + "§f set at " + (int) Math.floor(p.x) + ", " + (int) Math.floor(p.y) + ", " + (int) Math.floor(p.z) + "." + (w.isEnabled() ? "" : " §7(Turn the Waypoints module on to see it.)"));
            } else if (sub.equals("remove") && a.length == 2) {
                boolean hit = false;
                for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).name.equalsIgnoreCase(a[1])) { l.remove(i); hit = true; }
                if (hit) w.save();
                say(hit ? "Waypoint §b" + a[1] + "§f removed." : "No waypoint called §b" + a[1] + "§f here.");
            } else if (sub.equals("list")) {
                if (l.isEmpty()) { say("No waypoints on this server yet. Add one with /nwp add <name>."); return; }
                for (Point p : l) say("§b" + p.name + "§f: " + (int) Math.floor(p.x) + ", " + (int) Math.floor(p.y) + ", " + (int) Math.floor(p.z));
            } else if (sub.equals("clear")) {
                int n = l.size();
                l.clear();
                w.save();
                say("Removed " + n + " waypoint(s) on this server.");
            } else say("Usage: " + getCommandUsage(sender));
        }

        public List<String> addTabCompletionOptions(ICommandSender s, String[] a, BlockPos pos) {
            if (a.length == 1) return getListOfStringsMatchingLastWord(a, "add", "remove", "list", "clear");
            if (a.length == 2 && a[0].equalsIgnoreCase("remove") && INSTANCE != null) {
                List<String> names = new ArrayList<String>();
                for (Point p : INSTANCE.here()) names.add(p.name);
                return getListOfStringsMatchingLastWord(a, names);
            }
            return null;
        }
    }
}
