package dev.lumen.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lumen.core.Client;
import dev.lumen.core.Config;
import dev.lumen.core.Ko;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The client's own resource pack screen: the library on the left, the packs in use on the right, and presets (named
 * sets of packs) along the top. Packs are dragged between the lists and onto presets; every change is kept in the
 * chosen preset at once, and the game reloads its resources a single time, on Done.
 */
public class PackScreen extends GuiScreen {
    private static final int W = 580, H = 330, ROW = 28, STEP = 31;
    private static final int TEXT = 0xFFEEF1F7, MUTED = 0xFF8B93A7, PANEL = 0xFF151923, ROWBG = 0xFF1C2230, LINE = 0xFF262D3D, CTL = 0xFF262D3D, WARN = 0xFFF0A35E, RED = 0xFFFF9DB0;
    private static final float MAX_FIT = 1.6f;

    /** A named set of packs, the one that wins first. */
    public static final class Preset {
        public String name;
        public final List<String> packs = new ArrayList<String>();
        Preset(String n) { name = n; }
        Preset copy() { Preset p = new Preset(name); p.packs.addAll(packs); return p; }
    }

    private final GuiScreen parent;
    private final Map<String, ResourcePackRepository.Entry> all = new LinkedHashMap<String, ResourcePackRepository.Entry>();
    private final Map<String, String> subs = new LinkedHashMap<String, String>();
    private List<Preset> presets = new ArrayList<Preset>();
    private int sel;
    /** What the game is using right now, first = on top. */
    private final List<String> applied = new ArrayList<String>();
    private final List<Object[]> undo = new ArrayList<Object[]>();
    private String search = "", draft = "", note = "";
    /** 0 nothing, 1 the search box, 2 the preset's name. */
    private int focus;
    private float libScroll, actScroll, chipScroll;
    private String dragId;
    private boolean dragFromAct, dragOn;
    private float dragSX, dragSY, dragOX, dragOY;
    private int px, py;

    public PackScreen(GuiScreen parent) { this.parent = parent; }

    // ---------------------------------------------------------------- data

    private static File file() { return new File(Config.dir(), "packs.json"); }

    public void initGui() {
        px = (width - W) / 2; py = (height - H) / 2;
        Keyboard.enableRepeatEvents(true);
        if (!presets.isEmpty()) return; // only a resize
        ResourcePackRepository repo = mc.getResourcePackRepository();
        scan();
        List<ResourcePackRepository.Entry> on = new ArrayList<ResourcePackRepository.Entry>(repo.getRepositoryEntries());
        Collections.reverse(on);
        for (ResourcePackRepository.Entry e : on) if (all.containsKey(e.getResourcePackName())) applied.add(e.getResourcePackName());
        load();
    }

    private long scanned;
    /** Reads the pack folder again, so a pack dropped into it shows up without leaving the screen. */
    private void scan() {
        scanned = System.currentTimeMillis();
        try {
            ResourcePackRepository repo = mc.getResourcePackRepository();
            repo.updateRepositoryEntriesAll();
            Map<String, ResourcePackRepository.Entry> now = new LinkedHashMap<String, ResourcePackRepository.Entry>();
            for (ResourcePackRepository.Entry e : repo.getRepositoryEntriesAll()) now.put(e.getResourcePackName(), e);
            if (now.keySet().equals(all.keySet())) return;
            all.clear(); all.putAll(now);
            for (ResourcePackRepository.Entry e : now.values()) if (!subs.containsKey(e.getResourcePackName())) subs.put(e.getResourcePackName(), sub(e));
        } catch (Throwable ignored) {}
    }

    /** Swaps the game's own resource pack screen for this one. */
    public static final class Opener {
        @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
        public void onOpen(net.minecraftforge.client.event.GuiOpenEvent e) {
            if (e.gui == null || e.gui.getClass() != net.minecraft.client.gui.GuiScreenResourcePacks.class || !Client.packScreen.value) return;
            e.gui = new PackScreen(net.minecraft.client.Minecraft.getMinecraft().currentScreen);
        }
    }

    private String sub(ResourcePackRepository.Entry e) {
        if (e.func_183027_f() != 1) return "\u0001";
        String d = "";
        try { d = EnumChatFormatting.getTextWithoutFormattingCodes(e.getTexturePackDescription()); } catch (Throwable ignored) {}
        if (d == null) d = "";
        d = d.replace('\n', ' ').replace('\r', ' ').trim();
        if (!d.isEmpty()) return d;
        File f = new File(mc.getResourcePackRepository().getDirResourcepacks(), e.getResourcePackName());
        return f.isFile() ? String.format("%.1f MB", f.length() / 1048576f) : "";
    }

    private void load() {
        presets = new ArrayList<Preset>();
        sel = 0;
        try {
            File f = file();
            if (f.isFile()) {
                JsonObject o = new JsonParser().parse(new String(Files.readAllBytes(f.toPath()), Charset.forName("UTF-8"))).getAsJsonObject();
                for (JsonElement pe : o.getAsJsonArray("presets")) {
                    JsonObject po = pe.getAsJsonObject();
                    Preset p = new Preset(po.get("name").getAsString());
                    for (JsonElement n : po.getAsJsonArray("packs")) if (!p.packs.contains(n.getAsString())) p.packs.add(n.getAsString());
                    presets.add(p);
                }
                sel = Math.max(0, Math.min(presets.size() - 1, o.get("selected").getAsInt()));
            }
        } catch (Throwable t) { presets = new ArrayList<Preset>(); }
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
                for (String n : p.packs) names.add(new com.google.gson.JsonPrimitive(n));
                po.add("packs", names);
                arr.add(po);
            }
            o.add("presets", arr);
            Files.write(file().toPath(), o.toString().getBytes(Charset.forName("UTF-8")));
        } catch (Throwable ignored) {}
    }

    private Preset cur() { return presets.get(sel); }
    /** The packs of a preset that are really in the folder. */
    private List<String> shown(Preset p) {
        List<String> out = new ArrayList<String>();
        for (String n : p.packs) if (all.containsKey(n)) out.add(n);
        return out;
    }
    private List<String> library() {
        List<String> out = new ArrayList<String>();
        String q = search.trim().toLowerCase();
        for (String n : all.keySet()) if (!cur().packs.contains(n) && (q.isEmpty() || n.toLowerCase().contains(q))) out.add(n);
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
        List<Preset> copy = new ArrayList<Preset>();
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
    private static String pretty(String file) { return file.toLowerCase().endsWith(".zip") ? file.substring(0, file.length() - 4) : file; }
    private void say(String en, Object... args) { try { note = String.format(Ko.of(en), args); } catch (Throwable t) { note = ""; } }

    private void add(Preset p, String id, int index) {
        mark();
        boolean had = p.packs.remove(id);
        List<String> vis = shown(p);
        int at = index >= vis.size() ? p.packs.size() : p.packs.indexOf(vis.get(index));
        p.packs.add(Math.max(0, at), id);
        if (p == cur() && had) say("Moved %s to position %d", pretty(id), index + 1); else say("Added %s to %s", pretty(id), p.name);
        save();
    }
    private void remove(String id) {
        mark();
        cur().packs.remove(id);
        say("Removed %s from %s", pretty(id), cur().name);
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
    private void rename() { commitName(); focus = 2; draft = cur().name; }

    private void done() {
        commitName();
        List<String> want = shown(cur());
        save();
        if (!want.equals(applied)) {
            List<ResourcePackRepository.Entry> list = new ArrayList<ResourcePackRepository.Entry>();
            for (String n : want) list.add(all.get(n));
            Collections.reverse(list);
            mc.getResourcePackRepository().setRepositories(list);
            mc.gameSettings.resourcePacks.clear();
            mc.gameSettings.incompatibleResourcePacks.clear();
            for (ResourcePackRepository.Entry e : list) {
                mc.gameSettings.resourcePacks.add(e.getResourcePackName());
                if (e.func_183027_f() != 1) mc.gameSettings.incompatibleResourcePacks.add(e.getResourcePackName());
            }
            mc.gameSettings.saveOptions();
            mc.refreshResources();
        }
        mc.displayGuiScreen(parent);
    }

    public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }
    public boolean doesGuiPauseGame() { return false; }

    // ---------------------------------------------------------------- layout

    private float fit() { return Math.min(MAX_FIT * Client.menuSize.f() / 100f, Math.min((width - 12) / (float) W, (height - 12) / (float) H)); }
    private float tx(float mx) { return (mx - width / 2f) / fit() + width / 2f; }
    private float ty(float my) { return (my - height / 2f) / fit() + height / 2f; }
    private void clip(float x, float y, float w, float h) {
        float f = fit(), cx = width / 2f, cy = height / 2f;
        R.scissor((x - cx) * f + cx, (y - cy) * f + cy, w * f, h * f);
    }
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
    private float chipsX() { return ix() + Fnt.width("PRESETS", 6) + 8; }
    private float chipsW() { return px + W - 16 - chipsX(); }
    private float chipY() { return py + 49; }
    private float chipW(Preset p) { return 8 + Fnt.widthB(p.name, 8) + 6 + 14 + 5; }
    private float newW() { return 16 + Fnt.width("+ New preset", 8); }
    private float chipsTotal() { float w = 0; for (Preset p : presets) w += chipW(p) + 5; return w + newW(); }
    private float[] search() { return new float[]{px + W - 16 - 130, py + 15, 130, 20}; }
    private float dupW() { return 14 + Fnt.width("Duplicate", 7); }
    private float delW() { return 14 + Fnt.width("Delete", 7); }
    private float folderW() { return 18 + Fnt.width("Open Pack Folder", 8); }
    private float undoW() { return 18 + Fnt.width("Undo", 8); }
    private float footY() { return py + H - 31; }

    /** The preset under the pointer in the row of presets, or -1; presets.size() is the "new" button. */
    private int chipAt(float mx, float my) {
        if (!R.in(mx, my, chipsX(), chipY(), chipsW(), 20)) return -1;
        float x = chipsX() - chipScroll;
        for (int i = 0; i < presets.size(); i++) {
            float w = chipW(presets.get(i));
            if (mx >= x && mx < x + w) return i;
            x += w + 5;
        }
        return mx >= x && mx < x + newW() ? presets.size() : -1;
    }
    private boolean overAct(float mx, float my) { return R.in(mx, my, actX(), top(), colW(), ph()); }
    private boolean overLib(float mx, float my) { return R.in(mx, my, libX(), top(), colW(), ph()); }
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

    // ---------------------------------------------------------------- drawing

    public void drawScreen(int rawX, int rawY, float pt) {
        R.square = Client.corners.is("Square");
        try { draw(tx(rawX), ty(rawY)); } finally { R.square = false; }
    }

    private void draw(float mx, float my) {
        if (mc.theWorld == null) { Fnt.transform(1f, 0, 0); Backdrop.draw(width, height, (int) mx, (int) my); }
        Fnt.transform(fit(), width / 2f, height / 2f);
        R.rect(0, 0, width, height, mc.theWorld == null ? 0x55000000 : 0x70060910);
        GlStateManager.pushMatrix();
        GlStateManager.translate(width / 2f, height / 2f, 0);
        GlStateManager.scale(fit(), fit(), 1);
        GlStateManager.translate(-width / 2f, -height / 2f, 0);

        if (dragId == null && System.currentTimeMillis() - scanned > 2000) scan();
        if (dragId != null && !dragOn && Math.hypot(mx - dragSX, my - dragSY) > 3) dragOn = true;
        boolean dragging = dragId != null && dragOn;
        boolean hotAct = dragging && overAct(mx, my), hotLib = dragging && dragFromAct && overLib(mx, my);
        int hotChip = dragging ? chipAt(mx, my) : -1;
        if (hotChip >= presets.size()) hotChip = -1;

        R.roundRect(px, py, W, H, 10, 0xF50B0D12);
        R.roundOutline(px, py, W, H, 10, 1f, 0x18FFFFFF);
        Fnt.drawB("Resource Packs", ix(), py + 14, 13, TEXT);
        Fnt.draw("Drag a pack to the right to use it, or onto a preset to add it there. Higher in the list wins.", ix(), py + 32, 6, MUTED);
        float[] s = search();
        R.roundRect(s[0], s[1], s[2], s[3], 5, PANEL);
        R.roundOutline(s[0], s[1], s[2], s[3], 5, 1f, focus == 1 ? R.ACCENT : LINE);
        boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
        if (search.isEmpty() && focus != 1) Fnt.draw("Search library", s[0] + 8, s[1] + 6.5f, 7, MUTED);
        else {
            String q = Fnt.fit(search, 7, s[2] - 18);
            Fnt.draw(q, s[0] + 8, s[1] + 6.5f, 7, TEXT);
            if (focus == 1 && caret) R.rect(s[0] + 9 + Fnt.width(q, 7), s[1] + 5, 0.8f, 10, TEXT);
        }

        // presets
        Fnt.draw("PRESETS", ix(), chipY() + 7, 6, MUTED);
        chipScroll = Math.max(0, Math.min(chipScroll, chipsTotal() - chipsW()));
        clip(chipsX(), chipY() - 1, chipsW(), 22);
        float x = chipsX() - chipScroll;
        int hover = dragging ? -1 : chipAt(mx, my);
        for (int i = 0; i < presets.size(); i++) {
            Preset p = presets.get(i);
            float w = chipW(p);
            boolean on = i == sel, hot = i == hotChip;
            R.roundRect(x, chipY(), w, 20, 5, on ? R.ACCENT : hot ? 0xFF18213A : hover == i ? ROWBG : PANEL);
            R.roundOutline(x, chipY(), w, 20, 5, 1f, hot ? 0xFF9DC0FF : on ? R.ACCENT : LINE);
            Fnt.drawB(p.name, x + 8, chipY() + 6, 8, on ? 0xFF0B0D12 : TEXT);
            float bx = x + w - 19;
            R.roundRect(bx, chipY() + 4, 14, 12, 3.5f, on ? 0xFF0B0D12 : CTL);
            Fnt.centerB(String.valueOf(shown(p).size()), bx + 7, chipY() + 6.5f, 6, on ? 0xFF9DC0FF : 0xFFB8C0D4);
            x += w + 5;
        }
        R.roundOutline(x, chipY(), newW(), 20, 5, 1f, hover == presets.size() ? MUTED : 0xFF3A4359);
        Fnt.draw("+ New preset", x + 8, chipY() + 6, 8, hover == presets.size() ? TEXT : 0xFFA9B1C6);
        R.endScissor();

        // library
        List<String> lib = library();
        float lx = libX(), ax = actX(), ty = top(), cw = colW(), rw = rowW();
        R.roundRect(lx, ty, cw, ph(), 8, hotLib ? 0xFF1E1820 : PANEL);
        R.roundOutline(lx, ty, cw, ph(), 8, 1f, hotLib ? RED : LINE);
        Fnt.drawB("Library", lx + 10, ty + 12, 9, TEXT);
        String hint = hotLib ? Ko.of("Drop to remove") : String.format(Ko.of("%d packs, drag to use"), lib.size());
        Fnt.draw(hint, lx + cw - 10 - Fnt.width(hint, 6), ty + 14, 6, hotLib ? RED : MUTED);
        libScroll = Math.max(0, Math.min(libScroll, lib.size() * STEP - 3 - listH()));
        clip(lx, listTop(), cw, listH());
        for (int i = 0; i < lib.size(); i++) {
            float ry = listTop() - libScroll + i * STEP;
            if (ry + ROW < listTop() || ry > listTop() + listH()) continue;
            row(lib.get(i), lx + 8, ry, rw, 0, "+", mx, my, dragging && lib.get(i).equals(dragId) ? 0.3f : 1f, !dragging && my >= listTop() && my < listTop() + listH());
        }
        R.endScissor();
        if (lib.isEmpty()) Fnt.center(search.trim().isEmpty() ? "Every pack is in use." : "No pack matches the search.", lx + cw / 2f, listTop() + listH() / 2f - 4, 7, MUTED);

        // in use
        Preset cur = cur();
        List<String> act = shown(cur);
        R.roundRect(ax, ty, cw, ph(), 8, hotAct ? 0xFF161D2E : PANEL);
        R.roundOutline(ax, ty, cw, ph(), 8, 1f, hotAct ? R.ACCENT : 0xFF2F4E8C);
        float bw = delW(), dw = dupW(), bx = ax + cw - 8 - bw, dx = bx - 4 - dw;
        boolean one = presets.size() < 2;
        boolean hDel = !one && R.in(mx, my, bx, ty + 7, bw, 18), hDup = R.in(mx, my, dx, ty + 7, dw, 18);
        R.roundOutline(dx, ty + 7, dw, 18, 5, 1f, hDup ? MUTED : LINE);
        Fnt.center("Duplicate", dx + dw / 2f, ty + 12.5f, 7, TEXT);
        R.roundOutline(bx, ty + 7, bw, 18, 5, 1f, hDel ? RED : LINE);
        Fnt.center("Delete", bx + bw / 2f, ty + 12.5f, 7, one ? R.alpha(RED, 0.4f) : RED);
        float nameMax = dx - 8 - (ax + 10);
        if (focus == 2) {
            R.roundRect(ax + 7, ty + 6, nameMax, 20, 5, 0xFF0F131B);
            R.roundOutline(ax + 7, ty + 6, nameMax, 20, 5, 1f, R.ACCENT);
            String d = fitB(draft, 9, nameMax - 14);
            Fnt.drawB(d, ax + 13, ty + 12, 9, TEXT);
            if (caret) R.rect(ax + 14 + Fnt.widthB(d, 9), ty + 10, 0.8f, 12, TEXT);
        } else {
            boolean hn = R.in(mx, my, ax + 7, ty + 6, nameMax, 20);
            if (hn && !dragging) R.roundRect(ax + 7, ty + 6, nameMax, 20, 5, ROWBG);
            String saved = Ko.of("Saved automatically");
            String n = fitB(cur.name, 9, nameMax - 26 - Fnt.width(saved, 6));
            Fnt.drawB(n, ax + 13, ty + 12, 9, TEXT);
            float ex = ax + 13 + Fnt.widthB(n, 9) + 5;
            pencil(ex, ty + 12, hn ? TEXT : MUTED);
            Fnt.draw(saved, ex + 12, ty + 14, 6, MUTED);
        }
        float content = act.size() * STEP + ROW + 3 + 26;
        actScroll = Math.max(0, Math.min(actScroll, content - listH()));
        clip(ax, listTop(), cw, listH());
        int index = hotAct ? dropIndex(my) : -1;
        List<String> rest = new ArrayList<String>(act);
        if (dragging) rest.remove(dragId);
        float lineY = -1;
        for (int i = 0; i < act.size(); i++) {
            float ry = listTop() - actScroll + i * STEP;
            String id = act.get(i);
            if (index >= 0 && index < rest.size() && rest.get(index).equals(id)) lineY = ry - 2.5f;
            row(id, ax + 8, ry, rw, i + 1, "-", mx, my, dragging && id.equals(dragId) ? 0.3f : 1f, !dragging && my >= listTop() && my < listTop() + listH());
        }
        float dy = listTop() - actScroll + act.size() * STEP;
        if (index >= 0 && index >= rest.size()) lineY = dy - 2.5f;
        R.roundOutline(ax + 8, dy, rw, ROW, 5, 1f, LINE);
        lock(ax + 14, dy + 9);
        R.roundRect(ax + 8 + 34, dy + 4, 20, 20, 4, CTL);
        Fnt.centerB("Mc", ax + 8 + 44, dy + 10.5f, 7, 0xFFB8C0D4);
        Fnt.drawB("Default", ax + 8 + 60, dy + 6, 8, TEXT);
        Fnt.draw("The game's own textures, always last", ax + 8 + 60, dy + 16.5f, 6, MUTED);
        float zy = dy + STEP, zh = Math.max(23, listTop() + listH() - zy);
        R.roundOutline(ax + 8, zy, rw, zh, 5, 1f, hotAct ? R.ACCENT : 0xFF3A4359);
        Fnt.center(hotAct ? "Release to place it at the blue line" : "Drag a pack here", ax + 8 + rw / 2f, zy + zh / 2f - 3.5f, 7, hotAct ? 0xFF9DC0FF : MUTED);
        if (lineY >= 0) R.roundRect(ax + 8, lineY, rw, 2, 1, R.ACCENT);
        R.endScissor();

        // footer
        float fy = footY(), fw = folderW(), uw = undoW(), doneW = 70;
        boolean hf = R.in(mx, my, ix(), fy, fw, 20), hu = !undo.isEmpty() && R.in(mx, my, ix() + fw + 5, fy, uw, 20), hd = R.in(mx, my, px + W - 16 - doneW, fy, doneW, 20);
        R.roundRect(ix(), fy, fw, 20, 5, hf ? ROWBG : PANEL);
        R.roundOutline(ix(), fy, fw, 20, 5, 1f, LINE);
        Fnt.center("Open Pack Folder", ix() + fw / 2f, fy + 6, 8, TEXT);
        R.roundRect(ix() + fw + 5, fy, uw, 20, 5, hu ? ROWBG : PANEL);
        R.roundOutline(ix() + fw + 5, fy, uw, 20, 5, 1f, LINE);
        Fnt.center("Undo", ix() + fw + 5 + uw / 2f, fy + 6, 8, undo.isEmpty() ? R.alpha(TEXT, 0.35f) : TEXT);
        String msg = !note.isEmpty() ? note : act.equals(applied) ? Ko.of("Nothing to reload: these packs are already in use.")
                : String.format(Ko.of("%d packs, the game reloads once when you press Done"), act.size());
        float msgX = ix() + fw + uw + 14;
        Fnt.draw(Fnt.fit(msg, 7, px + W - 16 - doneW - 8 - msgX), msgX, fy + 6.5f, 7, MUTED);
        R.roundRect(px + W - 16 - doneW, fy, doneW, 20, 5, hd ? R.mix(R.ACCENT, 0xFFFFFFFF, 0.15f) : R.ACCENT);
        Fnt.centerB("Done", px + W - 16 - doneW / 2f, fy + 6, 8, 0xFF0B0D12);

        // the pack in hand
        if (dragging) {
            float gx = mx - dragOX, gy = my - dragOY;
            R.roundRect(gx + 1, gy + 3, rw, ROW, 5, 0x66000000);
            row(dragId, gx, gy, rw, 0, null, -999, -999, 1f, false);
            R.roundOutline(gx, gy, rw, ROW, 5, 1f, R.ACCENT);
        }
        GlStateManager.popMatrix();
        R.reset();
    }

    private void row(String id, float x, float y, float w, int number, String button, float mx, float my, float alpha, boolean live) {
        boolean hover = live && R.in(mx, my, x, y, w, ROW);
        R.roundRect(x, y, w, ROW, 5, R.alpha(hover ? 0xFF232B3D : ROWBG, alpha));
        for (int i = 0; i < 6; i++) R.circle(x + 7 + (i % 2) * 3.5f, y + 9 + (i / 2) * 5, 0.8f, R.alpha(0xFF5A6480, alpha));
        float cx = x + 16;
        if (number > 0) { Fnt.centerB(String.valueOf(number), cx + 5, y + 10, 7, R.alpha(0xFF7FAAFF, alpha)); cx += 13; }
        icon(all.get(id), cx, y + 4, 20, alpha);
        float tx = cx + 26, tw = x + w - (button == null ? 6 : 30) - tx;
        Fnt.drawB(fitB(pretty(id), 8, tw), tx, y + 6, 8, R.alpha(TEXT, alpha));
        String s = subs.get(id);
        boolean bad = "\u0001".equals(s);
        if (s != null && !s.isEmpty()) Fnt.draw(Fnt.fit(bad ? Ko.of("Made for another game version") : s, 6, tw), tx, y + 16.5f, 6, R.alpha(bad ? WARN : MUTED, alpha));
        if (button == null) return;
        boolean hb = hover && mx >= x + w - 24;
        R.roundRect(x + w - 24, y + 4, 20, 20, 5, R.alpha(hb ? 0xFF3A4359 : CTL, alpha));
        R.rect(x + w - 18, y + 13.5f, 8, 1, R.alpha(TEXT, alpha));
        if ("+".equals(button)) R.rect(x + w - 14.5f, y + 10, 1, 8, R.alpha(TEXT, alpha));
    }

    private void icon(ResourcePackRepository.Entry e, float x, float y, float size, float alpha) {
        if (e == null) return;
        try {
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.color(1, 1, 1, alpha);
            e.bindTexturePackIcon(mc.getTextureManager());
            Tessellator t = Tessellator.getInstance();
            WorldRenderer w = t.getWorldRenderer();
            w.begin(7, DefaultVertexFormats.POSITION_TEX);
            w.pos(x, y + size, 0).tex(0, 1).endVertex();
            w.pos(x + size, y + size, 0).tex(1, 1).endVertex();
            w.pos(x + size, y, 0).tex(1, 0).endVertex();
            w.pos(x, y, 0).tex(0, 0).endVertex();
            t.draw();
            GlStateManager.color(1, 1, 1, 1);
        } catch (Throwable ignored) {}
    }

    private static String fitB(String t, int size, float maxW) {
        t = Ko.ui(t);
        if (Fnt.widthB(t, size) <= maxW) return t;
        while (t.length() > 1 && Fnt.widthB(t + "...", size) > maxW) t = t.substring(0, t.length() - 1);
        return t + "...";
    }
    private void pencil(float x, float y, int color) {
        R.poly(color, x, y + 7, x, y + 5.2f, x + 4.6f, y + 0.6f, x + 6.4f, y + 2.4f, x + 1.8f, y + 7);
    }
    private void lock(float x, float y) {
        R.roundRect(x, y + 4, 7, 6, 1.5f, 0xFF5A6480);
        R.roundOutline(x + 1.5f, y, 4, 7, 2, 1f, 0xFF5A6480);
    }

    // ---------------------------------------------------------------- input

    protected void mouseClicked(int rawX, int rawY, int button) throws IOException {
        if (button != 0) return;
        float mx = tx(rawX), my = ty(rawY);
        float[] s = search();
        float ax = actX(), lx = libX(), ty = top(), cw = colW(), rw = rowW();
        float bw = delW(), dw = dupW(), bx = ax + cw - 8 - bw, dx = bx - 4 - dw;
        boolean onName = R.in(mx, my, ax + 7, ty + 6, dx - 8 - (ax + 10), 20);
        if (focus == 2 && !onName) commitName();
        if (R.in(mx, my, s[0], s[1], s[2], s[3])) { focus = 1; return; }
        if (focus == 1) focus = 0;
        int chip = chipAt(mx, my);
        if (chip >= 0) {
            note = "";
            if (chip < presets.size()) { if (chip != sel) { sel = chip; actScroll = libScroll = 0; save(); } return; }
            mark();
            presets.add(new Preset(unique(Ko.of("New preset"))));
            sel = presets.size() - 1;
            chipScroll = 99999;
            save();
            focus = 2; draft = cur().name;
            say("New preset: type a name, then drag packs in.");
            return;
        }
        if (onName) { if (focus != 2) rename(); return; }
        if (R.in(mx, my, dx, ty + 7, dw, 18)) {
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
            return;
        }
        if (R.in(mx, my, bx, ty + 7, bw, 18)) {
            if (presets.size() < 2) return;
            mark();
            String gone = cur().name;
            presets.remove(sel);
            sel = Math.max(0, Math.min(sel, presets.size() - 1));
            actScroll = 0;
            save();
            say("Deleted %s. Undo brings it back.", gone);
            return;
        }
        float fy = footY(), fw = folderW(), uw = undoW();
        if (R.in(mx, my, ix(), fy, fw, 20)) { openFolder(); return; }
        if (R.in(mx, my, ix() + fw + 5, fy, uw, 20)) { undo(); return; }
        if (R.in(mx, my, px + W - 86, fy, 70, 20)) { done(); return; }
        if (my < listTop() || my >= listTop() + listH()) return;
        if (R.in(mx, my, lx + 8, listTop(), rw, listH())) {
            List<String> lib = library();
            int i = (int) Math.floor((my - listTop() + libScroll) / STEP);
            if (i < 0 || i >= lib.size() || my - listTop() + libScroll - i * STEP > ROW) return;
            if (mx >= lx + 8 + rw - 24) { add(cur(), lib.get(i), 0); return; }
            grab(lib.get(i), false, mx, my, lx + 8, listTop() - libScroll + i * STEP);
        } else if (R.in(mx, my, ax + 8, listTop(), rw, listH())) {
            List<String> act = shown(cur());
            int i = (int) Math.floor((my - listTop() + actScroll) / STEP);
            if (i < 0 || i >= act.size() || my - listTop() + actScroll - i * STEP > ROW) return;
            if (mx >= ax + 8 + rw - 24) { remove(act.get(i)); return; }
            grab(act.get(i), true, mx, my, ax + 8, listTop() - actScroll + i * STEP);
        }
    }

    private void grab(String id, boolean fromAct, float mx, float my, float rx, float ry) {
        dragId = id; dragFromAct = fromAct; dragOn = false;
        dragSX = mx; dragSY = my; dragOX = mx - rx; dragOY = my - ry;
    }

    protected void mouseReleased(int rawX, int rawY, int state) {
        if (dragId == null) return;
        String id = dragId;
        boolean was = dragOn, fromAct = dragFromAct;
        dragId = null; dragOn = false;
        if (!was) return;
        float mx = tx(rawX), my = ty(rawY);
        int chip = chipAt(mx, my);
        if (chip >= 0 && chip < presets.size()) {
            if (chip == sel && fromAct && shown(cur()).indexOf(id) == 0) return;
            add(presets.get(chip), id, 0);
        } else if (overAct(mx, my)) {
            dragId = id; int index = dropIndex(my); dragId = null;
            if (fromAct && shown(cur()).indexOf(id) == index) return;
            add(cur(), id, index);
        } else if (fromAct && overLib(mx, my)) remove(id);
    }

    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d == 0) return;
        float mx = tx(Mouse.getEventX() * width / (float) mc.displayWidth), my = ty(height - Mouse.getEventY() * height / (float) mc.displayHeight - 1);
        float step = d > 0 ? -STEP : STEP;
        if (overLib(mx, my)) libScroll += step;
        else if (overAct(mx, my)) actScroll += step;
        else if (my >= chipY() - 4 && my < chipY() + 24) chipScroll += step * 2;
    }

    protected void keyTyped(char c, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            if (dragId != null) { dragId = null; dragOn = false; return; }
            if (focus != 0) { focus = 0; return; }
            done();
            return;
        }
        if (key == Keyboard.KEY_Z && isCtrlKeyDown() && focus != 2) { undo(); return; }
        if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) { if (focus == 2) commitName(); else focus = 0; return; }
        if (focus == 2) { draft = edit(draft, c, key, 24); return; }
        String before = search;
        search = edit(search, c, key, 24);
        if (!search.equals(before)) { focus = 1; libScroll = 0; }
    }

    private String edit(String s, char c, int key, int max) {
        if (key == Keyboard.KEY_BACK) return s.isEmpty() ? s : s.substring(0, s.length() - 1);
        if (isKeyComboCtrlV(key)) { String v = s + ChatAllowedCharacters.filterAllowedCharacters(getClipboardString()); return v.length() > max ? v.substring(0, max) : v; }
        if (isCtrlKeyDown()) return s;
        return ChatAllowedCharacters.isAllowedCharacter(c) && s.length() < max ? s + c : s;
    }

    private void openFolder() {
        File dir = mc.getResourcePackRepository().getDirResourcepacks();
        String path = dir.getAbsolutePath();
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("mac")) { Runtime.getRuntime().exec(new String[]{"/usr/bin/open", path}); return; }
            if (os.contains("win")) { Runtime.getRuntime().exec(new String[]{"explorer.exe", path}); return; }
            Runtime.getRuntime().exec(new String[]{"xdg-open", path});
        } catch (Throwable t) {
            try { org.lwjgl.Sys.openURL("file://" + path); } catch (Throwable ignored) {}
        }
    }
}
