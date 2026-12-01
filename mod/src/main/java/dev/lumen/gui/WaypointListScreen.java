package dev.lumen.gui;

import dev.lumen.mods.Waypoints;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.List;

/** The waypoints of this server: show or hide, change, remove, or add another. */
public class WaypointListScreen extends GuiScreen {
    private static final int W = 300, H = 212, ROW = 26, VISIBLE = 6;
    private int scroll;

    private float x0() { return width / 2f - W / 2f; }
    private float y0() { return height / 2f - H / 2f; }

    public void drawScreen(int mx, int my, float pt) {
        Fnt.transform(1f, 0, 0);
        float x = x0(), y = y0();
        List<Waypoints.Point> l = Waypoints.INSTANCE.here();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, l.size() - VISIBLE)));
        R.roundRect(x, y, W, H, 8, 0xF2141720);
        R.roundOutline(x, y, W, H, 8, 1f, 0x18FFFFFF);
        Fnt.drawB("Waypoints", x + 12, y + 11, 12, 0xFFF2F4F8);
        boolean hn = R.in(mx, my, x + W - 76, y + 8, 64, 18);
        R.roundRect(x + W - 76, y + 8, 64, 18, 5, hn ? R.mix(R.ACCENT, 0xFFFFFFFF, 0.15f) : R.ACCENT);
        Fnt.center("New", x + W - 44, y + 12.5f, 8, 0xFFFFFFFF);
        if (l.isEmpty()) Fnt.center("No waypoints on this server yet.", x + W / 2f, y + H / 2f, 9, 0xFF9AA3B5);
        for (int i = scroll; i < l.size() && i < scroll + VISIBLE; i++) {
            Waypoints.Point p = l.get(i);
            float ry = y + 34 + (i - scroll) * (ROW + 3);
            R.roundRect(x + 10, ry, W - 20, ROW, 6, 0xFF1B1F2A);
            R.circle(x + 23, ry + ROW / 2f, 5, p.hidden ? R.alpha(p.color, 0.3f) : p.color);
            double d = mc.thePlayer == null ? 0 : Math.sqrt(Math.pow(p.x - mc.thePlayer.posX, 2) + Math.pow(p.z - mc.thePlayer.posZ, 2));
            Fnt.drawB(Fnt.fit(p.name, 9, 108), x + 34, ry + 4, 9, p.hidden ? 0xFF7C8496 : 0xFFFFFFFF);
            Fnt.draw((int) Math.floor(p.x) + ", " + (int) Math.floor(p.y) + ", " + (int) Math.floor(p.z) + "   " + (int) d + "m", x + 34, ry + 15, 6, 0xFF9AA3B5);
            String[] b = {p.hidden ? "Show" : "Hide", "Edit", "Delete"};
            for (int k = 0; k < 3; k++) {
                float bx = x + W - 16 - (3 - k) * 44, bw = 40;
                boolean h = R.in(mx, my, bx, ry + 5, bw, 16);
                R.roundRect(bx, ry + 5, bw, 16, 4, k == 2 ? (h ? 0xFF7A2F36 : 0xFF4A2228) : h ? 0xFF3A4152 : 0xFF262B36);
                Fnt.center(b[k], bx + bw / 2f, ry + 9, 7, 0xFFFFFFFF);
            }
        }
        if (l.size() > VISIBLE) Fnt.center((scroll + 1) + " - " + Math.min(l.size(), scroll + VISIBLE) + " / " + l.size(), x + W / 2f, y + H - 9, 6, 0xFF7C8496);
        R.reset();
    }

    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int w = Mouse.getEventDWheel();
        if (w != 0) scroll += w < 0 ? 1 : -1;
    }

    protected void mouseClicked(int mx, int my, int b) throws IOException {
        if (b != 0) return;
        float x = x0(), y = y0();
        if (!R.in(mx, my, x, y, W, H)) { mc.displayGuiScreen(null); return; }
        if (R.in(mx, my, x + W - 76, y + 8, 64, 18)) { mc.displayGuiScreen(new WaypointScreen(null)); return; }
        Waypoints w = Waypoints.INSTANCE;
        List<Waypoints.Point> l = w.here();
        for (int i = scroll; i < l.size() && i < scroll + VISIBLE; i++) {
            float ry = y + 34 + (i - scroll) * (ROW + 3);
            for (int k = 0; k < 3; k++) {
                if (!R.in(mx, my, x + W - 16 - (3 - k) * 44, ry + 5, 40, 16)) continue;
                Waypoints.Point p = l.get(i);
                if (k == 0) { p.hidden = !p.hidden; w.save(); }
                else if (k == 1) mc.displayGuiScreen(new WaypointScreen(p));
                else { l.remove(i); w.save(); }
                return;
            }
        }
    }

    public boolean doesGuiPauseGame() { return false; }
}
