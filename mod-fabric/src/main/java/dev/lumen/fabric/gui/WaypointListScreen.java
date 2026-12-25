package dev.lumen.fabric.gui;

import dev.lumen.fabric.mods.Waypoints;
import dev.lumen.fabric.util.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The waypoints of this server: show or hide, change, remove, or add another. */
public class WaypointListScreen extends dev.lumen.fabric.compat.BaseScreen {
    private static final int W = 300, H = 212, ROW = 26, VISIBLE = 6;
    private int scroll;

    public WaypointListScreen() { super(Component.literal("Waypoints")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override protected void background(GuiGraphicsExtractor g, int mx, int my, float partial) {}

    private float x0() { return width / 2f - W / 2f; }
    private float y0() { return height / 2f - H / 2f; }

    @Override protected void draw(GuiGraphicsExtractor g, int mx, int my, float partial) {
        Draw.begin(g);
        Draw.ui = true; // the client's own screens keep the client's font
        float x = x0(), y = y0();
        List<Waypoints.Point> l = Waypoints.INSTANCE.here();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, l.size() - VISIBLE)));
        Draw.roundRect(x, y, W, H, 8, 0xF2141720);
        Draw.uiB("Waypoints", x + 12, y + 11, 12, 0xFFF2F4F8);
        boolean hn = Draw.in(mx, my, x + W - 76, y + 8, 64, 18);
        Draw.roundRect(x + W - 76, y + 8, 64, 18, 5, hn ? Draw.mix(Draw.ACCENT, 0xFFFFFFFF, 0.15f) : Draw.ACCENT);
        Draw.uiCenter("New", x + W - 44, y + 13.5f, 8, 0xFFFFFFFF);
        if (l.isEmpty()) Draw.uiCenter("No waypoints on this server yet.", x + W / 2f, y + H / 2f, 9, 0xFF9AA3B5);
        for (int i = scroll; i < l.size() && i < scroll + VISIBLE; i++) {
            Waypoints.Point p = l.get(i);
            float ry = y + 34 + (i - scroll) * (ROW + 3);
            Draw.roundRect(x + 10, ry, W - 20, ROW, 6, 0xFF1B1F2A);
            Draw.roundRect(x + 18, ry + ROW / 2f - 5, 10, 10, 5, p.hidden ? Draw.alpha(p.color, 0.3f) : p.color);
            double d = minecraft.player == null ? 0 : Math.sqrt(Math.pow(p.x - minecraft.player.getX(), 2) + Math.pow(p.z - minecraft.player.getZ(), 2));
            Draw.uiB(Draw.fit(p.name, 9, 108), x + 34, ry + 5, 9, p.hidden ? 0xFF7C8496 : 0xFFFFFFFF);
            Draw.ui((int) Math.floor(p.x) + ", " + (int) Math.floor(p.y) + ", " + (int) Math.floor(p.z) + "   " + (int) d + "m", x + 34, ry + 16, 6, 0xFF9AA3B5);
            String[] b = {p.hidden ? "Show" : "Hide", "Edit", "Delete"};
            for (int k = 0; k < 3; k++) {
                float bx = x + W - 16 - (3 - k) * 44, bw = 40;
                boolean h = Draw.in(mx, my, bx, ry + 5, bw, 16);
                Draw.roundRect(bx, ry + 5, bw, 16, 4, k == 2 ? (h ? 0xFF7A2F36 : 0xFF4A2228) : h ? 0xFF3A4152 : 0xFF262B36);
                Draw.uiCenter(b[k], bx + bw / 2f, ry + 10, 7, 0xFFFFFFFF);
            }
        }
        if (l.size() > VISIBLE) Draw.uiCenter((scroll + 1) + " - " + Math.min(l.size(), scroll + VISIBLE) + " / " + l.size(), x + W / 2f, y + H - 9, 6, 0xFF7C8496);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy != 0) scroll += sy < 0 ? 1 : -1;
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        float x = x0(), y = y0();
        if (!Draw.in(e.x(), e.y(), x, y, W, H)) { minecraft.gui.setScreen(null); return true; }
        if (Draw.in(e.x(), e.y(), x + W - 76, y + 8, 64, 18)) { minecraft.gui.setScreen(new WaypointScreen(null)); return true; }
        Waypoints w = Waypoints.INSTANCE;
        List<Waypoints.Point> l = w.here();
        for (int i = scroll; i < l.size() && i < scroll + VISIBLE; i++) {
            float ry = y + 34 + (i - scroll) * (ROW + 3);
            for (int k = 0; k < 3; k++) {
                if (!Draw.in(e.x(), e.y(), x + W - 16 - (3 - k) * 44, ry + 5, 40, 16)) continue;
                Waypoints.Point p = l.get(i);
                if (k == 0) { p.hidden = !p.hidden; w.save(); }
                else if (k == 1) minecraft.gui.setScreen(new WaypointScreen(p));
                else { l.remove(i); w.save(); }
                return true;
            }
        }
        return true;
    }
}
