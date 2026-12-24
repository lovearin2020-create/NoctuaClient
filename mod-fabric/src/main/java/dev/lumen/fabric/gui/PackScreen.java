package dev.lumen.fabric.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.lumen.fabric.compat.Compat;
import dev.lumen.fabric.core.Client;
import dev.lumen.fabric.core.Config;
import dev.lumen.fabric.core.Ko;
import dev.lumen.fabric.util.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The client's own resource pack screen: the library on the left, the packs in use on the right, and presets (named
 * sets of packs) along the top. Packs are dragged between the lists and onto presets; every change is kept in the
 * chosen preset at once, and the game reloads its resources a single time, on Done.
 */
public class PackScreen extends Screen {
    private static final int W = 580, H = 330, ROW = 28, STEP = 31;
    private static final int TEXT = 0xFFEEF1F7, MUTED = 0xFF8B93A7, PANEL = 0xFF151923, ROWBG = 0xFF1C2230, LINE = 0xFF262D3D, CTL = 0xFF262D3D, WARN = 0xFFF0A35E, RED = 0xFFFF9DB0;
    private static final float MAX_FIT = 1.6f;
    private static final Identifier UNKNOWN = Identifier.withDefaultNamespace("textures/misc/unknown_pack.png");

    /** A named set of packs, the one that wins first. */
    public static final class Preset {
        public String name;
        public final List<String> packs = new ArrayList<>();
        Preset(String n) { name = n; }
        Preset copy() { Preset p = new Preset(name); p.packs.addAll(packs); return p; }
    }

    private final Screen parent;
    private final Map<String, Pack> all = new LinkedHashMap<>();
    private final Map<String, Identifier> icons = new HashMap<>();
    private List<Preset> presets = new ArrayList<>();
    private int sel;
    /** What the game is using right now, first = on top. */
    private final List<String> applied = new ArrayList<>();
    private final List<Object[]> undo = new ArrayList<>();
    private String search = "", draft = "", note = "";
    /** 0 nothing, 1 the search box, 2 the preset's name. */
    private int focus;
    private float libScroll, actScroll, chipScroll;
    private String dragId;
    private boolean dragFromAct, dragOn;
    private float dragSX, dragSY, dragOX, dragOY;
    private int px, py;
    private long scanned;
    private String[] listing = new String[0];

    public PackScreen(Screen parent) { super(Component.literal("Resource Packs")); this.parent = parent; }

    // ---------------------------------------------------------------- data

    private static File file() { return new File(Config.dir(), "packs.json"); }
    /** The packs this screen moves about: not the game's own, and not ones pinned to their place (a server's). */
    private static boolean ours(Pack p) { return !p.isRequired() && !p.isFixedPosition(); }

    @Override
    protected void init() {
        px = (width - W) / 2; py = (height - H) / 2;
        Compat.textInput(this, true);
        if (!presets.isEmpty()) return; // only a resize
        scan(true);
        PackRepository repo = minecraft.getResourcePackRepository();
        List<Pack> on = new ArrayList<>(repo.getSelectedPacks());
        Collections.reverse(on);
        for (Pack p : on) if (ours(p) && all.containsKey(p.getId())) applied.add(p.getId());
        load();
    }

    private String[] folder() {
        try {
            String[] names = minecraft.getResourcePackDirectory().toFile().list();
            if (names == null) return new String[0];
            Arrays.sort(names);
            return names;
        } catch (Throwable t) { return new String[0]; }
    }

    /** Reads the pack folder again, so a pack dropped into it shows up without leaving the screen. */
    private void scan(boolean force) {
        scanned = System.currentTimeMillis();
        try {
            String[] now = folder();
            if (!force && Arrays.equals(now, listing)) return;
            listing = now;
            PackRepository repo = minecraft.getResourcePackRepository();
            repo.reload();
            all.clear();
            for (Pack p : repo.getAvailablePacks()) if (ours(p)) all.put(p.getId(), p);
        } catch (Throwable ignored) {}
    }

    private String title(String id) {
        Pack p = all.get(id);
        String t = null;
        try { if (p != null) t = p.getTitle().getString(); } catch (Throwable ignored) {}
        if (t == null || t.isEmpty()) t = id.startsWith("file/") ? id.substring(5) : id;
        return t.toLowerCase().endsWith(".zip") ? t.substring(0, t.length() - 4) : t;
    }
    private boolean bad(String id) {
        try { return !all.get(id).getCompatibility().isCompatible(); } catch (Throwable t) { return false; }
    }
    private String sub(String id) {
        try { return all.get(id).getDescription().getString().replaceAll("\u00a7.", "").replace('\n', ' ').replace('\r', ' ').trim(); } catch (Throwable t) { return ""; }
    }

    private void load() {
        presets = new ArrayList<>();
        sel = 0;
        try {
            File f = file();
            if (f.isFile()) {
                JsonObject o = JsonParser.parseString(Files.readString(f.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement pe : o.getAsJsonArray("presets")) {
                    JsonObject po = pe.getAsJsonObject();
                    Preset p = new Preset(po.get("name").getAsString());
                    for (JsonElement n : po.getAsJsonArray("packs")) if (!p.packs.contains(n.getAsString())) p.packs.add(n.getAsString());
                    presets.add(p);
                }
                sel = Math.max(0, Math.min(presets.size() - 1, o.get("selected").getAsInt()));
            }
        } catch (Throwable t) { presets = new ArrayList<>(); }
        if (presets.isEmpty()) {
            Preset mine = new Preset(Ko.of("My Packs"));
            mine.packs.addAll(applied);
            presets.add(mine);
            if (!applied.isEmpty()) presets.add(new Preset(Ko.of("Vanilla")));
            sel = 0;
            save();
            return;
        }
        // the packs were changed somewhere else since: keep what the game uses as a preset of its own
        if (!shown(presets.get(sel)).equals(applied)) {
            int same = -1;
            for (int i = 0; i < presets.size(); i++) if (shown(presets.get(i)).equals(applied)) { same = i; break; }
            if (same < 0) {
                Preset cur = new Preset(unique(Ko.of("Current")));
                cur.packs.addAll(applied);
                presets.add(cur);
                same = presets.size() - 1;
            }
            sel = same;
            save();
        }
    }

    private void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("selected", sel);
            JsonArray arr = new JsonArray();
            for (Preset p : presets) {
                JsonObject po = new JsonObject();
                po.addProperty("name", p.name);
                JsonArray names = new JsonArray();
                for (String n : p.packs) names.add(n);
                po.add("packs", names);
                arr.add(po);
            }
            o.add("presets", arr);
            Files.writeString(file().toPath(), o.toString(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {}
    }

    private Preset cur() { return presets.get(sel); }
    /** The packs of a preset that are really in the folder. */
    private List<String> shown(Preset p) {
        List<String> out = new ArrayList<>();
        for (String n : p.packs) if (all.containsKey(n)) out.add(n);
        return out;
    }
    private List<String> library() {
        List<String> out = new ArrayList<>();
        String q = search.trim().toLowerCase();
        for (String n : all.keySet()) if (!cur().packs.contains(n) && (q.isEmpty() || title(n).toLowerCase().contains(q))) out.add(n);
        return out;
    }
    private String unique(String base) {
        String n = base;
        for (int i = 2; taken(n); i++) n = base + " " + i;
        return n;
    }
    private boolean taken(String n) { for (Preset p : presets) if (p.name.equalsIgnoreCase(n)) return true; return false; }

    /** Call before every change, so Undo can step back over it. */
    private void mark() {
        List<Preset> copy = new ArrayList<>();
        for (Preset p : presets) copy.add(p.copy());
        undo.add(new Object[]{copy, sel});
        if (undo.size() > 60) undo.remove(0);
    }
    @SuppressWarnings("unchecked")
    private void undo() {
        if (undo.isEmpty()) return;
        Object[] u = undo.remove(undo.size() - 1);
        presets = (List<Preset>) u[0]; sel = (Integer) u[1];
        focus = 0;
        note = Ko.of("Undone.");
        save();
    }
    private void say(String en, Object... args) { try { note = String.format(Ko.of(en), args); } catch (Throwable t) { note = ""; } }

    private void add(Preset p, String id, int index) {
        mark();
        boolean had = p.packs.remove(id);
        List<String> vis = shown(p);
        int at = index >= vis.size() ? p.packs.size() : p.packs.indexOf(vis.get(index));
        p.packs.add(Math.max(0, at), id);
        if (p == cur() && had) say("Moved %s to position %d", title(id), index + 1); else say("Added %s to %s", title(id), p.name);
        save();
    }
    private void remove(String id) {
        mark();
        cur().packs.remove(id);
        say("Removed %s from %s", title(id), cur().name);
        save();
    }
    private void commitName() {
        if (focus != 2) return;
        focus = 0;
        String n = draft.trim();
        if (n.isEmpty() || n.equals(cur().name)) return;
        mark();
        cur().name = n;
        say("Renamed to %s", n);
        save();
    }

    private void done() {
        commitName();
        List<String> want = shown(cur());
        save();
        if (!want.equals(applied)) {
            PackRepository repo = minecraft.getResourcePackRepository();
            List<String> ids = new ArrayList<>(), tops = new ArrayList<>();
            for (Pack p : repo.getSelectedPacks()) {
                if (ours(p)) continue;
                (p.isFixedPosition() && p.getDefaultPosition() == Pack.Position.TOP ? tops : ids).add(p.getId());
            }
            for (int i = want.size() - 1; i >= 0; i--) ids.add(want.get(i));
            ids.addAll(tops);
            repo.setSelected(ids);
            minecraft.options.updateResourcePacks(repo);
        }
        minecraft.gui.setScreen(parent);
    }

    @Override public void removed() { Compat.textInput(this, false); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {}

    // ---------------------------------------------------------------- layout

    private float fit() { return Math.min(MAX_FIT * Client.menuSize.f() / 100f, Math.min((width - 12) / (float) W, (height - 12) / (float) H)); }
    private float tx(double mx) { return (float) ((mx - width / 2.0) / fit() + width / 2.0); }
    private float ty(double my) { return (float) ((my - height / 2.0) / fit() + height / 2.0); }
    private float ix() { return px + 16; }
    private float iw() { return W - 32; }
    private float colW() { return (iw() - 8) / 2f; }
    private float libX() { return ix(); }
    private float actX() { return ix() + colW() + 8; }
    private float top() { return py + 76; }
    private float ph() { return H - 116; }
    private float listTop() { return top() + 34; }
    private float listH() { return ph() - 42; }
    private float rowW() { return colW() - 16; }
    private float chipsX() { return ix() + Draw.uiWidth("PRESETS", 6) + 8; }
    private float chipsW() { return px + W - 16 - chipsX(); }
    private float chipY() { return py + 49; }
    private float chipW(Preset p) { return 8 + Draw.uiWidth(p.name, 8, true) + 6 + 14 + 5; }
    private float newW() { return 16 + Draw.uiWidth("+ New preset", 8); }
    private float chipsTotal() { float w = 0; for (Preset p : presets) w += chipW(p) + 5; return w + newW(); }
    private float[] searchBox() { return new float[]{px + W - 16 - 130, py + 15, 130, 20}; }
    private float dupW() { return 14 + Draw.uiWidth("Duplicate", 7); }
    private float delW() { return 14 + Draw.uiWidth("Delete", 7); }
    private float folderW() { return 18 + Draw.uiWidth("Open Pack Folder", 8); }
    private float undoW() { return 18 + Draw.uiWidth("Undo", 8); }
    private float footY() { return py + H - 31; }

    /** The preset under the pointer in the row of presets, or -1; presets.size() is the "new" button. */
    private int chipAt(float mx, float my) {
        if (!Draw.in(mx, my, chipsX(), chipY(), chipsW(), 20)) return -1;
        float x = chipsX() - chipScroll;
        for (int i = 0; i < presets.size(); i++) {
            float w = chipW(presets.get(i));
            if (mx >= x && mx < x + w) return i;
            x += w + 5;
        }
        return mx >= x && mx < x + newW() ? presets.size() : -1;
    }
    private boolean overAct(float mx, float my) { return Draw.in(mx, my, actX(), top(), colW(), ph()); }
    private boolean overLib(float mx, float my) { return Draw.in(mx, my, libX(), top(), colW(), ph()); }
    /** Where a pack dropped at this height lands among the packs in use (the dragged one left out). */
    private int dropIndex(float my) {
        List<String> act = shown(cur());
        int index = 0;
        for (int i = 0; i < act.size(); i++) {
            if (act.get(i).equals(dragId)) continue;
            float mid = listTop() - actScroll + i * STEP + ROW / 2f;
            if (my > mid) index++;
        }
        return index;
    }
    private static String fitB(String t, float size, float maxW) {
        t = Ko.ui(t);
        if (Draw.uiWidth(t, size, true) <= maxW) return t;
        while (t.length() > 1 && Draw.uiWidth(t + "...", size, true) > maxW) t = t.substring(0, t.length() - 1);
        return t + "...";
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int rawX, int rawY, float partial) {
        Draw.begin(g);
        Draw.ui = true; // the client's own screens keep the client's font
        if (minecraft.level == null) Backdrop.draw(width, height, rawX, rawY);
        Draw.uiScale = fit();
        Draw.square = Client.corners.is("Square");
        float mx = tx(rawX), my = ty(rawY);
        Draw.rect(0, 0, width, height, minecraft.level == null ? 0x55000000 : 0x70060910);
        float f = fit();
        g.pose().pushMatrix();
        g.pose().translate(width / 2f, height / 2f);
        g.pose().scale(f, f);
        g.pose().translate(-width / 2f, -height / 2f);

        if (dragId == null && System.currentTimeMillis() - scanned > 2000) scan(false);
        if (dragId != null && !dragOn && Math.hypot(mx - dragSX, my - dragSY) > 3) dragOn = true;
        boolean dragging = dragId != null && dragOn;
        boolean hotAct = dragging && overAct(mx, my), hotLib = dragging && dragFromAct && overLib(mx, my);
        int hotChip = dragging ? chipAt(mx, my) : -1;
        if (hotChip >= presets.size()) hotChip = -1;

        Draw.roundBorder(px, py, W, H, 10, 0xF50B0D12, 0x18FFFFFF);
        Draw.uiB("Resource Packs", ix(), py + 15, 13, TEXT);
        Draw.ui("Drag a pack to the right to use it, or onto a preset to add it there. Higher in the list wins.", ix(), py + 33, 6, MUTED);
        float[] s = searchBox();
        Draw.roundBorder(s[0], s[1], s[2], s[3], 5, PANEL, focus == 1 ? Draw.ACCENT : LINE);
        boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
        if (search.isEmpty() && focus != 1) Draw.ui("Search library", s[0] + 8, s[1] + 7.5f, 7, MUTED);
        else {
            String q = Draw.fit(search, 7, s[2] - 18);
            Draw.ui(q, s[0] + 8, s[1] + 7.5f, 7, TEXT);
            if (focus == 1 && caret) Draw.rect(s[0] + 9 + Draw.uiWidth(q, 7), s[1] + 5, 0.8f, 10, TEXT);
        }

        // presets
        Draw.ui("PRESETS", ix(), chipY() + 8, 6, MUTED);
        chipScroll = Math.max(0, Math.min(chipScroll, chipsTotal() - chipsW()));
        Draw.scissor(chipsX(), chipY() - 1, chipsW(), 22);
        float x = chipsX() - chipScroll;
        int hover = dragging ? -1 : chipAt(mx, my);
        for (int i = 0; i < presets.size(); i++) {
            Preset p = presets.get(i);
            float w = chipW(p);
            boolean on = i == sel, hot = i == hotChip;
            Draw.roundBorder(x, chipY(), w, 20, 5, on ? Draw.ACCENT : hot ? 0xFF18213A : hover == i ? ROWBG : PANEL, hot ? 0xFF9DC0FF : on ? Draw.ACCENT : LINE);
            Draw.uiB(p.name, x + 8, chipY() + 7, 8, on ? 0xFF0B0D12 : TEXT);
            float bx = x + w - 19;
            Draw.roundRect(bx, chipY() + 4, 14, 12, 3.5f, on ? 0xFF0B0D12 : CTL);
            Draw.uiCenterB(String.valueOf(shown(p).size()), bx + 7, chipY() + 7.5f, 6, on ? 0xFF9DC0FF : 0xFFB8C0D4);
            x += w + 5;
        }
        Draw.roundOutline(x, chipY(), newW(), 20, 5, hover == presets.size() ? MUTED : 0xFF3A4359);
        Draw.ui("+ New preset", x + 8, chipY() + 7, 8, hover == presets.size() ? TEXT : 0xFFA9B1C6);
        Draw.endScissor();

        // library
        List<String> lib = library();
        float lx = libX(), ax = actX(), ty = top(), cw = colW(), rw = rowW();
        Draw.roundBorder(lx, ty, cw, ph(), 8, hotLib ? 0xFF1E1820 : PANEL, hotLib ? RED : LINE);
        Draw.uiB("Library", lx + 10, ty + 13, 9, TEXT);
        String hint = hotLib ? Ko.of("Drop to remove") : String.format(Ko.of("%d packs, drag to use"), lib.size());
        Draw.ui(hint, lx + cw - 10 - Draw.uiWidth(hint, 6), ty + 15, 6, hotLib ? RED : MUTED);
        libScroll = Math.max(0, Math.min(libScroll, lib.size() * STEP - 3 - listH()));
        boolean live = !dragging && my >= listTop() && my < listTop() + listH();
        Draw.scissor(lx, listTop(), cw, listH());
        for (int i = 0; i < lib.size(); i++) {
            float ry = listTop() - libScroll + i * STEP;
            if (ry + ROW < listTop() || ry > listTop() + listH()) continue;
            row(lib.get(i), lx + 8, ry, rw, 0, "+", mx, my, dragging && lib.get(i).equals(dragId), live);
        }
        Draw.endScissor();
        if (lib.isEmpty()) Draw.uiCenter(search.trim().isEmpty() ? "Every pack is in use." : "No pack matches the search.", lx + cw / 2f, listTop() + listH() / 2f - 3, 7, MUTED);

        // in use
        Preset cur = cur();
        List<String> act = shown(cur);
        Draw.roundBorder(ax, ty, cw, ph(), 8, hotAct ? 0xFF161D2E : PANEL, hotAct ? Draw.ACCENT : 0xFF2F4E8C);
        float bw = delW(), dw = dupW(), bx = ax + cw - 8 - bw, dx = bx - 4 - dw;
        boolean one = presets.size() < 2;
        boolean hDel = !one && Draw.in(mx, my, bx, ty + 7, bw, 18), hDup = Draw.in(mx, my, dx, ty + 7, dw, 18);
        Draw.roundOutline(dx, ty + 7, dw, 18, 5, hDup ? MUTED : LINE);
        Draw.uiCenter("Duplicate", dx + dw / 2f, ty + 13.5f, 7, TEXT);
        Draw.roundOutline(bx, ty + 7, bw, 18, 5, hDel ? RED : LINE);
        Draw.uiCenter("Delete", bx + bw / 2f, ty + 13.5f, 7, one ? Draw.alpha(RED, 0.4f) : RED);
        float nameMax = dx - 8 - (ax + 10);
        if (focus == 2) {
            Draw.roundBorder(ax + 7, ty + 6, nameMax, 20, 5, 0xFF0F131B, Draw.ACCENT);
            String d = fitB(draft, 9, nameMax - 14);
            Draw.uiB(d, ax + 13, ty + 13, 9, TEXT);
            if (caret) Draw.rect(ax + 14 + Draw.uiWidth(d, 9, true), ty + 10, 0.8f, 12, TEXT);
        } else {
            boolean hn = Draw.in(mx, my, ax + 7, ty + 6, nameMax, 20);
            if (hn && !dragging) Draw.roundRect(ax + 7, ty + 6, nameMax, 20, 5, ROWBG);
            String saved = Ko.of("Saved automatically");
            String n = fitB(cur.name, 9, nameMax - 26 - Draw.uiWidth(saved, 6));
            Draw.uiB(n, ax + 13, ty + 13, 9, TEXT);
            float ex = ax + 13 + Draw.uiWidth(n, 9, true) + 5;
            pencil(ex, ty + 12, hn ? TEXT : MUTED);
            Draw.ui(saved, ex + 12, ty + 15, 6, MUTED);
        }
        float content = act.size() * STEP + ROW + 3 + 26;
        actScroll = Math.max(0, Math.min(actScroll, content - listH()));
        Draw.scissor(ax, listTop(), cw, listH());
        int index = hotAct ? dropIndex(my) : -1;
        List<String> rest = new ArrayList<>(act);
        if (dragging) rest.remove(dragId);
        float lineY = -1;
        for (int i = 0; i < act.size(); i++) {
            float ry = listTop() - actScroll + i * STEP;
            String id = act.get(i);
            if (index >= 0 && index < rest.size() && rest.get(index).equals(id)) lineY = ry - 2.5f;
            row(id, ax + 8, ry, rw, i + 1, "-", mx, my, dragging && id.equals(dragId), live);
        }
        float dy = listTop() - actScroll + act.size() * STEP;
        if (index >= 0 && index >= rest.size()) lineY = dy - 2.5f;
        Draw.roundOutline(ax + 8, dy, rw, ROW, 5, LINE);
        Draw.roundRect(ax + 14, dy + 13, 7, 6, 1.5f, 0xFF5A6480);
        Draw.roundOutline(ax + 15, dy + 9, 5, 7, 2, 0xFF5A6480);
        Draw.roundRect(ax + 8 + 34, dy + 4, 20, 20, 4, CTL);
        Draw.uiCenterB("Mc", ax + 8 + 44, dy + 11.5f, 7, 0xFFB8C0D4);
        Draw.uiB("Default", ax + 8 + 60, dy + 7, 8, TEXT);
        Draw.ui("The game's own textures, always last", ax + 8 + 60, dy + 17.5f, 6, MUTED);
        float zy = dy + STEP, zh = Math.max(23, listTop() + listH() - zy);
        Draw.roundOutline(ax + 8, zy, rw, zh, 5, hotAct ? Draw.ACCENT : 0xFF3A4359);
        Draw.uiCenter(hotAct ? "Release to place it at the blue line" : "Drag a pack here", ax + 8 + rw / 2f, zy + zh / 2f - 2.5f, 7, hotAct ? 0xFF9DC0FF : MUTED);
        if (lineY >= 0) Draw.roundRect(ax + 8, lineY, rw, 2, 1, Draw.ACCENT);
        Draw.endScissor();

        // footer
        float fy = footY(), fw = folderW(), uw = undoW(), doneW = 70;
        boolean hf = Draw.in(mx, my, ix(), fy, fw, 20), hu = !undo.isEmpty() && Draw.in(mx, my, ix() + fw + 5, fy, uw, 20), hd = Draw.in(mx, my, px + W - 16 - doneW, fy, doneW, 20);
        Draw.roundBorder(ix(), fy, fw, 20, 5, hf ? ROWBG : PANEL, LINE);
        Draw.uiCenter("Open Pack Folder", ix() + fw / 2f, fy + 7, 8, TEXT);
        Draw.roundBorder(ix() + fw + 5, fy, uw, 20, 5, hu ? ROWBG : PANEL, LINE);
        Draw.uiCenter("Undo", ix() + fw + 5 + uw / 2f, fy + 7, 8, undo.isEmpty() ? Draw.alpha(TEXT, 0.35f) : TEXT);
        String msg = !note.isEmpty() ? note : act.equals(applied) ? Ko.of("Nothing to reload: these packs are already in use.")
                : String.format(Ko.of("%d packs, the game reloads once when you press Done"), act.size());
        float msgX = ix() + fw + uw + 14;
        Draw.ui(Draw.fit(msg, 7, px + W - 16 - doneW - 8 - msgX), msgX, fy + 7.5f, 7, MUTED);
        Draw.roundRect(px + W - 16 - doneW, fy, doneW, 20, 5, hd ? Draw.mix(Draw.ACCENT, 0xFFFFFFFF, 0.15f) : Draw.ACCENT);
        Draw.uiCenterB("Done", px + W - 16 - doneW / 2f, fy + 7, 8, 0xFF0B0D12);

        // the pack in hand
        if (dragging) {
            float gx = mx - dragOX, gy = my - dragOY;
            Draw.roundRect(gx + 1, gy + 3, rw, ROW, 5, 0x66000000);
            row(dragId, gx, gy, rw, 0, null, -999, -999, false, false);
            Draw.roundOutline(gx, gy, rw, ROW, 5, Draw.ACCENT);
        }
        g.pose().popMatrix();
    }

    private void row(String id, float x, float y, float w, int number, String button, float mx, float my, boolean dim, boolean live) {
        float alpha = dim ? 0.3f : 1f;
        boolean hover = live && Draw.in(mx, my, x, y, w, ROW);
        Draw.roundRect(x, y, w, ROW, 5, Draw.alpha(hover ? 0xFF232B3D : ROWBG, alpha));
        for (int i = 0; i < 6; i++) Draw.rect(x + 6.2f + (i % 2) * 3.5f, y + 8.2f + (i / 2) * 5, 1.6f, 1.6f, Draw.alpha(0xFF5A6480, alpha));
        float cx = x + 16;
        if (number > 0) { Draw.uiCenterB(String.valueOf(number), cx + 5, y + 11, 7, Draw.alpha(0xFF7FAAFF, alpha)); cx += 13; }
        icon(id, cx, y + 4, 20);
        if (dim) Draw.rect(cx, y + 4, 20, 20, 0xB3151923);
        float tx = cx + 26, tw = x + w - (button == null ? 6 : 30) - tx;
        Draw.uiB(fitB(title(id), 8, tw), tx, y + 7, 8, Draw.alpha(TEXT, alpha));
        boolean bad = bad(id);
        String s = bad ? Ko.of("Made for another game version") : sub(id);
        if (!s.isEmpty()) Draw.ui(Draw.fit(s, 6, tw), tx, y + 17.5f, 6, Draw.alpha(bad ? WARN : MUTED, alpha));
        if (button == null) return;
        boolean hb = hover && mx >= x + w - 24;
        Draw.roundRect(x + w - 24, y + 4, 20, 20, 5, Draw.alpha(hb ? 0xFF3A4359 : CTL, alpha));
        Draw.rect(x + w - 18, y + 13.5f, 8, 1, Draw.alpha(TEXT, alpha));
        if ("+".equals(button)) Draw.rect(x + w - 14.5f, y + 10, 1, 8, Draw.alpha(TEXT, alpha));
    }

    private void icon(String id, float x, float y, float size) {
        Identifier tex = icons.get(id);
        if (tex == null) {
            tex = UNKNOWN;
            try {
                NativeImage img = Compat.packIcon(all.get(id));
                if (img != null) {
                    Identifier made = Identifier.fromNamespaceAndPath("lumen", "packicon/" + Integer.toHexString(id.hashCode()) + "_" + icons.size());
                    minecraft.getTextureManager().register(made, new DynamicTexture(() -> "Noctua pack icon", img));
                    tex = made;
                }
            } catch (Throwable ignored) {}
            icons.put(id, tex);
        }
        try {
            GuiGraphicsExtractor g = Draw.g();
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(size / 64f, size / 64f);
            g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0f, 0f, 64, 64, 64, 64);
            g.pose().popMatrix();
        } catch (Throwable ignored) {}
    }

    private void pencil(float x, float y, int color) {
        for (int i = 0; i < 5; i++) Draw.rect(x + i * 1.1f, y + 5.4f - i * 1.1f, 2f, 2f, color);
        Draw.rect(x - 0.4f, y + 6.6f, 1.2f, 1.2f, color);
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        if (e.button() != 0) return true;
        float mx = tx(e.x()), my = ty(e.y());
        float[] s = searchBox();
        float ax = actX(), lx = libX(), ty = top(), cw = colW(), rw = rowW();
        float bw = delW(), dw = dupW(), bx = ax + cw - 8 - bw, dx = bx - 4 - dw;
        boolean onName = Draw.in(mx, my, ax + 7, ty + 6, dx - 8 - (ax + 10), 20);
        if (focus == 2 && !onName) commitName();
        if (Draw.in(mx, my, s[0], s[1], s[2], s[3])) { focus = 1; return true; }
        if (focus == 1) focus = 0;
        int chip = chipAt(mx, my);
        if (chip >= 0) {
            note = "";
            if (chip < presets.size()) { if (chip != sel) { sel = chip; actScroll = libScroll = 0; save(); } return true; }
            mark();
            presets.add(new Preset(unique(Ko.of("New preset"))));
            sel = presets.size() - 1;
            chipScroll = 99999;
            save();
            focus = 2; draft = cur().name;
            say("New preset: type a name, then drag packs in.");
            return true;
        }
        if (onName) { if (focus != 2) { focus = 2; draft = cur().name; } return true; }
        if (Draw.in(mx, my, dx, ty + 7, dw, 18)) {
            mark();
            Preset c = cur().copy();
            String from = c.name;
            c.name = unique(String.format(Ko.of("%s copy"), from));
            presets.add(c);
            sel = presets.size() - 1;
            chipScroll = 99999;
            save();
            focus = 2; draft = c.name;
            say("Copied %s: type a name for the copy.", from);
            return true;
        }
        if (Draw.in(mx, my, bx, ty + 7, bw, 18)) {
            if (presets.size() < 2) return true;
            mark();
            String gone = cur().name;
            presets.remove(sel);
            sel = Math.max(0, Math.min(sel, presets.size() - 1));
            actScroll = 0;
            save();
            say("Deleted %s. Undo brings it back.", gone);
            return true;
        }
        float fy = footY(), fw = folderW(), uw = undoW();
        if (Draw.in(mx, my, ix(), fy, fw, 20)) { try { Compat.openFile(minecraft.getResourcePackDirectory().toFile()); } catch (Throwable ignored) {} return true; }
        if (Draw.in(mx, my, ix() + fw + 5, fy, uw, 20)) { undo(); return true; }
        if (Draw.in(mx, my, px + W - 86, fy, 70, 20)) { done(); return true; }
        if (my < listTop() || my >= listTop() + listH()) return true;
        if (Draw.in(mx, my, lx + 8, listTop(), rw, listH())) {
            List<String> lib = library();
            int i = (int) Math.floor((my - listTop() + libScroll) / STEP);
            if (i < 0 || i >= lib.size() || my - listTop() + libScroll - i * STEP > ROW) return true;
            if (mx >= lx + 8 + rw - 24) { add(cur(), lib.get(i), 0); return true; }
            grab(lib.get(i), false, mx, my, lx + 8, listTop() - libScroll + i * STEP);
        } else if (Draw.in(mx, my, ax + 8, listTop(), rw, listH())) {
            List<String> act = shown(cur());
            int i = (int) Math.floor((my - listTop() + actScroll) / STEP);
            if (i < 0 || i >= act.size() || my - listTop() + actScroll - i * STEP > ROW) return true;
            if (mx >= ax + 8 + rw - 24) { remove(act.get(i)); return true; }
            grab(act.get(i), true, mx, my, ax + 8, listTop() - actScroll + i * STEP);
        }
        return true;
    }

    private void grab(String id, boolean fromAct, float mx, float my, float rx, float ry) {
        dragId = id; dragFromAct = fromAct; dragOn = false;
        dragSX = mx; dragSY = my; dragOX = mx - rx; dragOY = my - ry;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (dragId == null) return true;
        String id = dragId;
        boolean was = dragOn, fromAct = dragFromAct;
        dragId = null; dragOn = false;
        if (!was) return true;
        float mx = tx(e.x()), my = ty(e.y());
        int chip = chipAt(mx, my);
        if (chip >= 0 && chip < presets.size()) {
            if (chip == sel && fromAct && shown(cur()).indexOf(id) == 0) return true;
            add(presets.get(chip), id, 0);
        } else if (overAct(mx, my)) {
            dragId = id; int index = dropIndex(my); dragId = null;
            if (fromAct && shown(cur()).indexOf(id) == index) return true;
            add(cur(), id, index);
        } else if (fromAct && overLib(mx, my)) remove(id);
        return true;
    }

    @Override
    public boolean mouseScrolled(double rawX, double rawY, double sx, double sy) {
        if (sy == 0) return true;
        float mx = tx(rawX), my = ty(rawY);
        float step = sy > 0 ? -STEP : STEP;
        if (overLib(mx, my)) libScroll += step;
        else if (overAct(mx, my)) actScroll += step;
        else if (my >= chipY() - 4 && my < chipY() + 24) chipScroll += step * 2;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int key = e.key();
        boolean ctrl = (e.modifiers() & InputConstants.MOD_CONTROL) != 0;
        if (key == InputConstants.KEY_ESCAPE) {
            if (dragId != null) { dragId = null; dragOn = false; return true; }
            if (focus != 0) { focus = 0; return true; }
            done();
            return true;
        }
        if (key == InputConstants.KEY_Z && ctrl && focus != 2) { undo(); return true; }
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) { if (focus == 2) commitName(); else focus = 0; return true; }
        if (key == InputConstants.KEY_BACKSPACE) {
            if (focus == 2) { if (!draft.isEmpty()) draft = draft.substring(0, draft.length() - 1); }
            else if (!search.isEmpty()) { search = search.substring(0, search.length() - 1); focus = 1; libScroll = 0; }
            return true;
        }
        if (key == InputConstants.KEY_V && ctrl) type(minecraft.keyboardHandler.getClipboard().replaceAll("[\\p{Cntrl}\u00A7]", ""));
        return true;
    }

    private void type(String c) {
        if (focus == 2) { String v = draft + c; draft = v.length() > 24 ? v.substring(0, 24) : v; return; }
        String v = search + c;
        search = v.length() > 24 ? v.substring(0, 24) : v;
        focus = 1; libScroll = 0;
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (!e.isAllowedChatCharacter()) return false;
        type(e.codepointAsString());
        return true;
    }
}
