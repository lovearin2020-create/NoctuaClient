package dev.lumen.fabric.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.lumen.fabric.mods.Waypoints;
import dev.lumen.fabric.util.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Make a waypoint (where you stand, unless you type other numbers) or change one. */
public class WaypointScreen extends dev.lumen.fabric.compat.BaseScreen {
    private static final int W = 230, H = 176;
    private final Waypoints.Point editing;
    private final String[] field = new String[4]; // name, x, y, z
    private int focus, color;
    private String error = "";

    public WaypointScreen(Waypoints.Point edit) {
        super(Component.literal("Waypoint"));
        editing = edit;
        var m = net.minecraft.client.Minecraft.getInstance();
        List<Waypoints.Point> l = Waypoints.INSTANCE.here();
        if (edit != null) {
            field[0] = edit.name; field[1] = String.valueOf((int) Math.floor(edit.x)); field[2] = String.valueOf((int) Math.floor(edit.y)); field[3] = String.valueOf((int) Math.floor(edit.z));
            color = edit.color;
        } else {
            field[0] = "Waypoint " + (l.size() + 1);
            field[1] = String.valueOf(m.player.getBlockX()); field[2] = String.valueOf(m.player.getBlockY()); field[3] = String.valueOf(m.player.getBlockZ());
            color = Waypoints.COLORS[l.size() % Waypoints.COLORS.length];
        }
    }

    @Override protected void init() { dev.lumen.fabric.compat.Compat.textInput(this, true); }
    @Override public void removed() { dev.lumen.fabric.compat.Compat.textInput(this, false); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override protected void background(GuiGraphicsExtractor g, int mx, int my, float partial) {}

    private float x0() { return width / 2f - W / 2f; }
    private float y0() { return height / 2f - H / 2f; }
    /** x, y, w of the four boxes. */
    private float[] box(int i) {
        float x = x0(), y = y0();
        if (i == 0) return new float[]{x + 12, y + 44, W - 24};
        float w = (W - 24 - 12) / 3f;
        return new float[]{x + 12 + (i - 1) * (w + 6), y + 84, w};
    }

    private void back() { minecraft.gui.setScreen(editing == null ? null : new WaypointListScreen()); }

    @Override protected void draw(GuiGraphicsExtractor g, int mx, int my, float partial) {
        Draw.begin(g);
        Draw.ui = true; // the client's own screens keep the client's font
        float x = x0(), y = y0();
        Draw.roundRect(x, y, W, H, 8, 0xF2141720);
        Draw.uiB(editing == null ? "New Waypoint" : "Edit Waypoint", x + 12, y + 11, 12, 0xFFF2F4F8);
        String[] labels = {"Name", "X", "Y", "Z"};
        boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
        for (int i = 0; i < 4; i++) {
            float[] b = box(i);
            Draw.ui(labels[i], b[0] + 1, b[1] - 10, 7, 0xFF9AA3B5);
            Draw.roundBorder(b[0], b[1], b[2], 20, 5, 0xFF222630, i == focus ? Draw.ACCENT : 0xFF222630);
            String s = Draw.fit(field[i], 9, b[2] - 14);
            Draw.ui(s, b[0] + 7, b[1] + 6.6f, 9, 0xFFFFFFFF);
            if (i == focus && caret) Draw.rect(b[0] + 8 + Draw.uiWidth(s, 9), b[1] + 5, 0.8f, 10, 0xFFFFFFFF);
        }
        Draw.ui("Color", x + 13, y + 114, 7, 0xFF9AA3B5);
        for (int i = 0; i < Waypoints.COLORS.length; i++) {
            float cx = x + 20 + i * 22, cy = y + 132;
            if (Waypoints.COLORS[i] == color) Draw.roundRect(cx - 9, cy - 9, 18, 18, 9, 0xFFFFFFFF);
            Draw.roundRect(cx - 7, cy - 7, 14, 14, 7, Waypoints.COLORS[i]);
        }
        if (!error.isEmpty()) Draw.ui(error, x + 12 + 6 * 22 + 6, y + 129, 7, 0xFFFF7A7A);
        float by = y + H - 30, bw = (W - 30) / 2f;
        boolean h1 = Draw.in(mx, my, x + 12, by, bw, 20), h2 = Draw.in(mx, my, x + 18 + bw, by, bw, 20);
        Draw.roundRect(x + 12, by, bw, 20, 5, h1 ? 0xFF3A4152 : 0xFF262B36);
        Draw.uiCenter("Cancel", x + 12 + bw / 2f, by + 6.6f, 9, 0xFFFFFFFF);
        Draw.roundRect(x + 18 + bw, by, bw, 20, 5, h2 ? Draw.mix(Draw.ACCENT, 0xFFFFFFFF, 0.15f) : Draw.ACCENT);
        Draw.uiCenter(editing == null ? "Create" : "Save", x + 18 + bw + bw / 2f, by + 6.6f, 9, 0xFFFFFFFF);
    }

    private void done() {
        String name = field[0].trim();
        if (name.isEmpty()) { error = "Give it a name."; focus = 0; return; }
        double[] v = new double[3];
        for (int i = 0; i < 3; i++) {
            try { v[i] = Integer.parseInt(field[i + 1].trim()); } catch (NumberFormatException e) { error = "Whole numbers only."; focus = i + 1; return; }
        }
        Waypoints w = Waypoints.INSTANCE;
        Waypoints.Point p = editing != null ? editing : new Waypoints.Point();
        p.name = name; p.x = v[0] + 0.5; p.y = v[1]; p.z = v[2] + 0.5; p.color = color;
        if (editing == null) w.here().add(p);
        w.save();
        back();
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int key = e.key();
        if (key == InputConstants.KEY_ESCAPE) { back(); return true; }
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) { done(); return true; }
        if (key == InputConstants.KEY_TAB) { focus = (focus + ((e.modifiers() & InputConstants.MOD_SHIFT) != 0 ? 3 : 1)) % 4; return true; }
        error = "";
        if (key == InputConstants.KEY_BACKSPACE) { if (!field[focus].isEmpty()) field[focus] = field[focus].substring(0, field[focus].length() - 1); return true; }
        if (key == InputConstants.KEY_V && (e.modifiers() & InputConstants.MOD_CONTROL) != 0) {
            for (char c : minecraft.keyboardHandler.getClipboard().replaceAll("[\\p{Cntrl}§]", "").toCharArray()) type(String.valueOf(c));
        }
        return true;
    }

    private void type(String c) {
        if (focus == 0) { if (field[0].length() + c.length() <= 24) field[0] += c; }
        else if (c.length() == 1 && (Character.isDigit(c.charAt(0)) || (c.charAt(0) == '-' && field[focus].isEmpty())) && field[focus].length() < 9) field[focus] += c;
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (!e.isAllowedChatCharacter()) return false;
        error = "";
        type(e.codepointAsString());
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        float x = x0(), y = y0();
        for (int i = 0; i < 4; i++) { float[] f = box(i); if (Draw.in(e.x(), e.y(), f[0], f[1], f[2], 20)) { focus = i; return true; } }
        for (int i = 0; i < Waypoints.COLORS.length; i++) if (Draw.in(e.x(), e.y(), x + 20 + i * 22 - 9, y + 132 - 9, 18, 18)) { color = Waypoints.COLORS[i]; return true; }
        float by = y + H - 30, bw = (W - 30) / 2f;
        if (Draw.in(e.x(), e.y(), x + 12, by, bw, 20)) back();
        else if (Draw.in(e.x(), e.y(), x + 18 + bw, by, bw, 20)) done();
        return true;
    }
}
