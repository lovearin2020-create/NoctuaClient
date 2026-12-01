package dev.lumen.gui;

import dev.lumen.mods.Waypoints;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.List;

/** Make a waypoint (where you stand, unless you type other numbers) or change one. */
public class WaypointScreen extends GuiScreen {
    private static final int W = 230, H = 176;
    private final Waypoints.Point editing;
    private final String[] field = new String[4]; // name, x, y, z
    private int focus, color;
    private String error = "";

    public WaypointScreen(Waypoints.Point edit) {
        editing = edit;
        net.minecraft.client.Minecraft m = net.minecraft.client.Minecraft.getMinecraft();
        List<Waypoints.Point> l = Waypoints.INSTANCE.here();
        if (edit != null) {
            field[0] = edit.name; field[1] = String.valueOf((int) Math.floor(edit.x)); field[2] = String.valueOf((int) Math.floor(edit.y)); field[3] = String.valueOf((int) Math.floor(edit.z));
            color = edit.color;
        } else {
            field[0] = "Waypoint " + (l.size() + 1);
            field[1] = String.valueOf((int) Math.floor(m.thePlayer.posX)); field[2] = String.valueOf((int) Math.floor(m.thePlayer.posY)); field[3] = String.valueOf((int) Math.floor(m.thePlayer.posZ));
            color = Waypoints.COLORS[l.size() % Waypoints.COLORS.length];
        }
    }

    public void initGui() { Keyboard.enableRepeatEvents(true); }
    public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }

    private float x0() { return width / 2f - W / 2f; }
    private float y0() { return height / 2f - H / 2f; }
    /** x, y, w of the four boxes. */
    private float[] box(int i) {
        float x = x0(), y = y0();
        if (i == 0) return new float[]{x + 12, y + 44, W - 24};
        float w = (W - 24 - 12) / 3f;
        return new float[]{x + 12 + (i - 1) * (w + 6), y + 84, w};
    }

    public void drawScreen(int mx, int my, float pt) {
        Fnt.transform(1f, 0, 0);
        float x = x0(), y = y0();
        R.roundRect(x, y, W, H, 8, 0xF2141720);
        R.roundOutline(x, y, W, H, 8, 1f, 0x18FFFFFF);
        Fnt.drawB(editing == null ? "New Waypoint" : "Edit Waypoint", x + 12, y + 11, 12, 0xFFF2F4F8);
        String[] labels = {"Name", "X", "Y", "Z"};
        boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
        for (int i = 0; i < 4; i++) {
            float[] b = box(i);
            Fnt.draw(labels[i], b[0] + 1, b[1] - 11, 7, 0xFF9AA3B5);
            R.roundRect(b[0], b[1], b[2], 20, 5, 0xFF222630);
            if (i == focus) R.roundOutline(b[0], b[1], b[2], 20, 5, 1f, R.ACCENT);
            String s = Fnt.fit(field[i], 9, b[2] - 14);
            Fnt.draw(s, b[0] + 7, b[1] + 5.5f, 9, 0xFFFFFFFF);
            if (i == focus && caret) R.rect(b[0] + 8 + Fnt.width(s, 9), b[1] + 5, 0.8f, 10, 0xFFFFFFFF);
        }
        Fnt.draw("Color", x + 13, y + 113, 7, 0xFF9AA3B5);
        for (int i = 0; i < Waypoints.COLORS.length; i++) {
            float cx = x + 20 + i * 22, cy = y + 132;
            if (Waypoints.COLORS[i] == color) R.circle(cx, cy, 9, 0xFFFFFFFF);
            R.circle(cx, cy, 7, Waypoints.COLORS[i]);
        }
        if (!error.isEmpty()) Fnt.draw(error, x + 12 + 6 * 22 + 6, y + 128, 7, 0xFFFF7A7A);
        float by = y + H - 30, bw = (W - 30) / 2f;
        boolean h1 = R.in(mx, my, x + 12, by, bw, 20), h2 = R.in(mx, my, x + 18 + bw, by, bw, 20);
        R.roundRect(x + 12, by, bw, 20, 5, h1 ? 0xFF3A4152 : 0xFF262B36);
        Fnt.center("Cancel", x + 12 + bw / 2f, by + 5.5f, 9, 0xFFFFFFFF);
        R.roundRect(x + 18 + bw, by, bw, 20, 5, h2 ? R.mix(R.ACCENT, 0xFFFFFFFF, 0.15f) : R.ACCENT);
        Fnt.center(editing == null ? "Create" : "Save", x + 18 + bw + bw / 2f, by + 5.5f, 9, 0xFFFFFFFF);
        R.reset();
    }

    private void done() {
        String name = field[0].trim();
        if (name.isEmpty()) { error = "Give it a name."; focus = 0; return; }
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) {
            try { v[i] = Integer.parseInt(field[i + 1].trim()); } catch (NumberFormatException e) { error = "Whole numbers only."; focus = i + 1; return; }
        }
        Waypoints w = Waypoints.INSTANCE;
        List<Waypoints.Point> l = w.here();
        Waypoints.Point p = editing != null ? editing : new Waypoints.Point();
        p.name = name; p.x = v[0] + 0.5; p.y = v[1]; p.z = v[2] + 0.5; p.color = color;
        if (editing == null) l.add(p);
        w.save();
        mc.displayGuiScreen(editing == null ? null : new WaypointListScreen());
    }

    protected void keyTyped(char c, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(editing == null ? null : new WaypointListScreen()); return; }
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) { done(); return; }
        if (key == Keyboard.KEY_TAB) { focus = (focus + (isShiftKeyDown() ? 3 : 1)) % 4; return; }
        error = "";
        if (key == Keyboard.KEY_BACK) { if (!field[focus].isEmpty()) field[focus] = field[focus].substring(0, field[focus].length() - 1); return; }
        if (isKeyComboCtrlV(key)) { for (char p : getClipboardString().toCharArray()) type(p); return; }
        type(c);
    }

    private void type(char c) {
        if (focus == 0) { if (ChatAllowedCharacters.isAllowedCharacter(c) && field[0].length() < 24) field[0] += c; }
        else if ((c >= '0' && c <= '9' || (c == '-' && field[focus].isEmpty())) && field[focus].length() < 9) field[focus] += c;
    }

    protected void mouseClicked(int mx, int my, int b) throws IOException {
        if (b != 0) return;
        float x = x0(), y = y0();
        for (int i = 0; i < 4; i++) { float[] f = box(i); if (R.in(mx, my, f[0], f[1], f[2], 20)) { focus = i; return; } }
        for (int i = 0; i < Waypoints.COLORS.length; i++) if (R.in(mx, my, x + 20 + i * 22 - 9, y + 132 - 9, 18, 18)) { color = Waypoints.COLORS[i]; return; }
        float by = y + H - 30, bw = (W - 30) / 2f;
        if (R.in(mx, my, x + 12, by, bw, 20)) mc.displayGuiScreen(editing == null ? null : new WaypointListScreen());
        else if (R.in(mx, my, x + 18 + bw, by, bw, 20)) done();
    }

    public boolean doesGuiPauseGame() { return false; }
}
