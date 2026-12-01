package dev.lumen.fabric.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.lumen.fabric.core.*;
import dev.lumen.fabric.core.Module;

import net.minecraft.client.input.KeyEvent;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;

import java.io.File;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Named places shown as floating labels with their distance: the middle of the map (0, 0) and any you add yourself
 * with the New Waypoint key (M); the Waypoint List key (N) shows, hides, edits and removes them. Both keys are set in
 * the menu's Settings tab. A waypoint is a fixed spot you chose; it never follows players or anything else.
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
        all = new HashMap<>();
        File f = file();
        if (f.isFile()) {
            try (Reader r = Files.newBufferedReader(f.toPath(), StandardCharsets.UTF_8)) {
                Map<String, List<Point>> m = GSON.fromJson(r, new TypeToken<Map<String, List<Point>>>() {}.getType());
                if (m != null) all.putAll(m);
            } catch (Throwable t) { System.err.println("[Noctua] Could not read waypoints: " + t); }
        }
        return all;
    }

    public void save() {
        try (Writer w = Files.newBufferedWriter(file().toPath(), StandardCharsets.UTF_8)) { GSON.toJson(all(), w); }
        catch (Throwable t) { System.err.println("[Noctua] Could not save waypoints: " + t); }
    }

    /** Waypoints are kept per server, so one server's places do not show up on another. */
    private static String place() {
        try { var s = mc.getCurrentServer(); if (s != null && s.ip != null) return s.ip.toLowerCase(); } catch (Throwable ignored) {}
        return "singleplayer";
    }

    public List<Point> here() { return all().computeIfAbsent(place(), k -> new ArrayList<>()); }

    @Override
    public boolean onKey(KeyEvent e, int action) {
        if (action != 1 || mc.gui.screen() != null || mc.player == null) return false;
        if (Client.keyWaypointNew.is(e.key())) { mc.gui.setScreen(new dev.lumen.fabric.gui.WaypointScreen(null)); return true; }
        if (Client.keyWaypointList.is(e.key())) { mc.gui.setScreen(new dev.lumen.fabric.gui.WaypointListScreen()); return true; }
        return false;
    }

    @Override
    public void onFrame(float pt) {
        if (mc.level == null || mc.player == null) return;
        Vec3 eye = mc.player.getEyePosition(pt);
        if (middle.on()) label(Ko.ui("Middle"), new Vec3(0.5, eye.y, 0.5), 0xFFFFC83D, eye);
        List<Point> l = all().get(place());
        if (l != null) for (Point p : l) if (!p.hidden) label(p.name, new Vec3(p.x, p.y + 1.2, p.z), p.color, eye);
    }

    private void label(String name, Vec3 at, int color, Vec3 eye) {
        Vec3 d = at.subtract(eye);
        double flat = Math.sqrt(d.x * d.x + d.z * d.z), dist = d.length();
        if (flat < hide.value) return;
        // far labels are drawn 40 blocks out along the same line of sight, so they never fall outside the view range
        double shown = Math.min(dist, 40);
        Vec3 pos = dist > 40 ? eye.add(d.scale(40 / dist)) : at;
        String text = distance.on() ? name + " " + (int) flat + "m" : name;
        float s = (float) Math.max(0.5, 0.11 * shown * size.value);
        Gizmos.billboardText(text, pos, TextGizmo.Style.forColorAndCentered(color).withScale(s)).setAlwaysOnTop();
    }
}
