package dev.lumen.fabric.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import dev.lumen.fabric.online.Online;
import dev.lumen.fabric.online.Rank;
import dev.lumen.fabric.util.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Staff only: look a player up and, for ADMIN and OWNER, give Rubies, ranks and staff roles. The server checks
 * the role on every action; this screen only decides which buttons are shown.
 */
public class StaffScreen extends dev.lumen.fabric.compat.BaseScreen {
    private static final int W = 440, H = 262, LIST_W = 150;
    private static final int TEXT = 0xFFF2F4F8, MUTED = 0xFF8891A5, GREEN = 0xFF2FBF71, RED = 0xFFE5484D, RUBY = 0xFFFF3B55;

    private static final class Row { String uuid, name, rank, perm, earth, staff; int rubies; }

    private final Screen back;
    private volatile List<Row> rows = new ArrayList<Row>();
    private volatile Row picked;
    private volatile List<String> ledger = new ArrayList<String>();
    private volatile String note = "";
    private volatile boolean noteGood, busy;
    private String query = "", amount = "100", reason = "";
    /** 0 the search box, 1 the amount, 2 the note. */
    private int focus = 0;
    private String armed = "";
    private long armedAt;
    private float scroll;

    public StaffScreen(Screen back) { super(Component.literal("Staff")); this.back = back; }

    @Override protected void init() { dev.lumen.fabric.compat.Compat.textInput(this, true); if (rows.isEmpty() && !busy) search(); }
    @Override public void removed() { dev.lumen.fabric.compat.Compat.textInput(this, false); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override protected void background(GuiGraphicsExtractor g, int mx, int my, float partial) {}

    private float x0() { return width / 2f - W / 2f; }
    private float y0() { return height / 2f - H / 2f; }
    private boolean admin() { return Online.isStaff("admin"); }

    private static String s(JsonObject o, String k) { JsonElement e = o.get(k); return e == null || e.isJsonNull() ? "" : e.getAsString(); }

    private void search() {
        busy = true;
        JsonObject a = new JsonObject();
        a.addProperty("p_query", query.trim());
        final String keep = picked == null ? null : picked.uuid;
        Online.staff("lumen_staff_find", a, new Online.Reply() {
            public void done(JsonElement answer, String problem) {
                busy = false;
                if (problem != null) { note = problem; noteGood = false; return; }
                List<Row> out = new ArrayList<Row>();
                Row again = null;
                for (JsonElement e : answer.getAsJsonArray()) {
                    JsonObject o = e.getAsJsonObject();
                    Row r = new Row();
                    r.uuid = s(o, "uuid"); r.name = s(o, "name"); r.rank = s(o, "rank"); r.perm = s(o, "perm_rank"); r.earth = s(o, "earth_until"); r.staff = s(o, "staff");
                    try { r.rubies = o.get("rubies").getAsInt(); } catch (Throwable ignored) {}
                    out.add(r);
                    if (r.uuid.equals(keep)) again = r;
                }
                rows = out;
                picked = again != null ? again : out.size() == 1 ? out.get(0) : null;
                if (picked != null) loadLedger();
            }
        });
    }

    private void loadLedger() {
        if (!admin() || picked == null) { ledger = new ArrayList<String>(); return; }
        JsonObject a = new JsonObject();
        a.addProperty("p_player", picked.uuid);
        Online.staff("lumen_staff_ledger", a, new Online.Reply() {
            public void done(JsonElement answer, String problem) {
                List<String> out = new ArrayList<String>();
                if (problem == null) for (JsonElement e : (JsonArray) answer) {
                    JsonObject o = e.getAsJsonObject();
                    String at = s(o, "at"), ref = s(o, "ref"), actor = s(o, "actor");
                    int delta = o.get("delta").getAsInt();
                    out.add((at.length() >= 16 ? at.substring(5, 16).replace('T', ' ') : at) + "  " + s(o, "reason") + (ref.isEmpty() ? "" : " " + ref)
                            + (delta == 0 ? "" : (delta > 0 ? "  +" : "  ") + delta) + (actor.isEmpty() || actor.length() > 16 ? "" : "  by " + actor));
                    if (out.size() >= 7) break;
                }
                ledger = out;
            }
        });
    }

    /** Runs a staff action on the picked player, then reads the list again so the screen shows what the server now holds. */
    private void act(String fn, JsonObject a, final String done) {
        if (picked == null || busy) return;
        busy = true;
        a.addProperty("p_player", picked.uuid);
        Online.staff(fn, a, new Online.Reply() {
            public void done(JsonElement answer, String problem) {
                busy = false;
                note = problem != null ? problem : done; noteGood = problem == null;
                if (problem == null) search();
            }
        });
    }

    /** True on the second click of the same button within a few seconds; the first only arms it. */
    private boolean confirm(String id) {
        long now = System.currentTimeMillis();
        if (armed.equals(id) && now - armedAt < 4000) { armed = ""; return true; }
        armed = id; armedAt = now;
        return false;
    }
    private boolean armed(String id) { return armed.equals(id) && System.currentTimeMillis() - armedAt < 4000; }

    // the buttons of the right-hand panel: id, label, x, y, w (relative to the panel), colour
    private List<Object[]> buttons() {
        List<Object[]> b = new ArrayList<Object[]>();
        if (picked == null || !admin()) return b;
        float y = 52;
        b.add(new Object[]{"give", "GIVE", 196f, y, 52f, GREEN});
        y += 34;
        String[] ranks = {"moon", "sun", "earth30", "earth365", "norank"};
        String[] labels = {"MOON", "SUN", "EARTH +30D", "EARTH +1Y", "REMOVE"};
        float[] ws = {36, 30, 58, 54, 40};
        float x = 0;
        for (int i = 0; i < ranks.length; i++) { b.add(new Object[]{ranks[i], labels[i], x, y, ws[i], i == 4 ? RED : Draw.ACCENT}); x += ws[i] + 4; }
        y += 34;
        if (!"owner".equals(picked.staff) && !picked.name.equalsIgnoreCase(minecraft.getUser().getName())) {
            x = 0;
            b.add(new Object[]{"helper", "HELPER", x, y, 50f, Draw.ACCENT}); x += 54;
            if (Online.isStaff("owner")) { b.add(new Object[]{"admin", "ADMIN", x, y, 46f, Draw.ACCENT}); x += 50; }
            if (!picked.staff.isEmpty() && (Online.isStaff("owner") || !"admin".equals(picked.staff))) b.add(new Object[]{"nostaff", "REMOVE", x, y, 48f, RED});
        }
        return b;
    }

    private void press(String id) {
        JsonObject a = new JsonObject();
        if (id.equals("give")) {
            int n;
            try { n = Integer.parseInt(amount.trim()); } catch (NumberFormatException e) { note = "Type a number of Rubies."; noteGood = false; return; }
            if (n == 0) return;
            if (!confirm(id)) return;
            a.addProperty("p_amount", n);
            a.addProperty("p_note", reason.trim());
            act("lumen_staff_rubies", a, (n > 0 ? "Gave " : "Took ") + Math.abs(n) + " Rubies.");
        } else if (id.equals("helper") || id.equals("admin") || id.equals("nostaff")) {
            if (!confirm(id)) return;
            a.addProperty("p_role", id.equals("nostaff") ? "none" : id);
            act("lumen_staff_role", a, id.equals("nostaff") ? "Staff role removed." : "Role set.");
        } else {
            if (!confirm(id)) return;
            a.addProperty("p_rank", id.startsWith("earth") ? "earth" : id.equals("norank") ? "none" : id);
            if (id.startsWith("earth")) a.addProperty("p_days", Integer.parseInt(id.substring(5))); else a.add("p_days", com.google.gson.JsonNull.INSTANCE);
            act("lumen_staff_rank", a, id.equals("norank") ? "Ranks removed." : "Rank given.");
        }
    }

    private void field(String label, String value, boolean on, float x, float y, float w) {
        Draw.ui(label, x, y, 6, MUTED);
        Draw.roundRect(x, y + 8, w, 15, 4, Theme.card);
        if (on) Draw.roundOutline(x, y + 8, w, 15, 4, Draw.ACCENT);
        Draw.text(value + (on && System.currentTimeMillis() / 500 % 2 == 0 ? "_" : ""), x + 5, y + 11.5f, TEXT, false);
    }

    @Override protected void draw(GuiGraphicsExtractor g, int mx, int my, float partial) {
        Draw.begin(g);
        Draw.ui = true; // the client's own screens keep the client's font
        Draw.rect(0, 0, width, height, 0x90000000);
        float x = x0(), y = y0();
        Draw.roundRect(x, y, W, H, 8, Theme.bg);
        Draw.roundOutline(x, y, W, H, 8, 0x1EFFFFFF);
        Draw.uiB("Staff", x + 14, y + 11, 13, TEXT);
        Draw.text(Rank.tag("", Online.staff), x + 14 + Draw.uiWidth("Staff", 13, true) + 8, y + 14, 0xFFFFFFFF, true);
        if (busy) Draw.ui("...", x + W - 26, y + 13, 9, MUTED);

        // left: search and the players found
        field("PLAYER", query, focus == 0, x + 14, y + 32, LIST_W - 44);
        boolean sh = Draw.in(mx, my, x + 14 + LIST_W - 40, y + 40, 40, 15);
        Draw.roundRect(x + 14 + LIST_W - 40, y + 40, 40, 15, 4, sh ? 0xFF6AA0FF : Draw.ACCENT);
        Draw.track("FIND", x + 14 + LIST_W - 20, y + 45.2f, 6, 0.8f, TEXT);
        float ly = y + 62, lh = H - 62 - 12;
        List<Row> list = rows;
        float max = Math.max(0, list.size() * 19 - lh);
        scroll = Math.max(0, Math.min(max, scroll));
        Draw.scissor(x + 14, ly, LIST_W, lh);
        for (int i = 0; i < list.size(); i++) {
            Row r = list.get(i);
            float ry = ly + i * 19 - scroll;
            if (ry + 17 < ly || ry > ly + lh) continue;
            boolean on = picked != null && picked.uuid.equals(r.uuid), hov = Draw.in(mx, my, x + 14, ry, LIST_W, 17) && my >= ly && my < ly + lh;
            Draw.roundRect(x + 14, ry, LIST_W, 17, 4, on ? Draw.alpha(Draw.ACCENT, 0.45f) : hov ? Theme.ctlHover : Theme.card);
            Draw.text(Rank.plain(r.name), x + 19, ry + 4.5f, TEXT, false);
            String tag = Rank.tag(r.rank, r.staff);
            if (!tag.isEmpty()) Draw.text(tag, x + 14 + LIST_W - 5 - minecraft.font.width(tag), ry + 4.5f, 0xFFFFFFFF, false);
        }
        Draw.endScissor();
        if (list.isEmpty() && !busy) Draw.ui("Nobody found.", x + 16, ly + 4, 7, MUTED);

        // right: the picked player
        float px = x + 14 + LIST_W + 14, pw = W - LIST_W - 42;
        Draw.rect(px - 7, y + 34, 1, H - 46, 0x16FFFFFF);
        Row p = picked;
        if (p == null) { Draw.ui("Pick a player on the left.", px, y + 40, 8, MUTED); }
        else {
            Draw.text(Rank.plain(p.name), px, y + 36, TEXT, true);
            String tag = Rank.tag(p.rank, ""), st = Rank.tag("", p.staff);
            float tx = px + minecraft.font.width(p.name) + 6;
            if (!st.isEmpty()) { Draw.text(st, tx, y + 36, 0xFFFFFFFF, true); tx += minecraft.font.width(st) + 4; }
            if (!tag.isEmpty()) Draw.text(tag, tx, y + 36, 0xFFFFFFFF, true);
            StorePage.gem(px, y + 51, 8, RUBY);
            Draw.uiB(java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(p.rubies), px + 12, y + 50, 9, TEXT);
            String kept = p.perm.isEmpty() ? "" : p.perm.toUpperCase();
            String earth = p.earth.isEmpty() ? "" : (kept.isEmpty() ? "" : "  +  ") + "EARTH ~" + (p.earth.length() >= 10 ? p.earth.substring(0, 10) : p.earth);
            Draw.text(kept + earth, px + 70, y + 51, 0xFF7C8496, false);
            Draw.ui(p.uuid, px, y + 64, 6, 0xFF596074);
            if (!admin()) Draw.ui("Giving Rubies, ranks and roles is for ADMIN and OWNER.", px, y + 84, 7, MUTED);
            else {
                float by = y + 34;
                field("RUBIES (- TAKES)", amount, focus == 1, px, by + 44, 60);
                field("NOTE", reason, focus == 2, px + 66, by + 44, 124);
                Draw.ui("RANK", px, by + 76, 6, MUTED);
                Draw.ui("STAFF ROLE", px, by + 110, 6, MUTED);
                for (Object[] b : buttons()) {
                    String id = (String) b[0];
                    float bx = px + (Float) b[2], bw = (Float) b[4], bh = 15;
                    float byy = by + (Float) b[3];
                    boolean hov = Draw.in(mx, my, bx, byy, bw, bh), arm = armed(id);
                    int col = (Integer) b[5];
                    Draw.roundRect(bx, byy, bw, bh, 4, arm ? 0xFFE0A050 : hov ? col : Draw.alpha(col, 0.45f));
                    Draw.track(arm ? "SURE?" : (String) b[1], bx + bw / 2f, byy + 5.2f, 6, 0.6f, TEXT);
                }
                Draw.ui("RECENT", px, y + 178, 6, MUTED);
                List<String> lg = ledger;
                for (int i = 0; i < lg.size(); i++) Draw.text(Rank.plain(minecraft.font.plainSubstrByWidth(lg.get(i), (int) pw)), px, y + 188 + i * 9, 0xFF7C8496, false);
            }
        }
        String n = note;
        if (!n.isEmpty()) Draw.ui(n, x + W - 14 - Draw.uiWidth(n, 8), y + 14, 8, noteGood ? GREEN : 0xFFFFB86B);
    }

    private void close() { minecraft.gui.setScreen(back); }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        double mx = e.x(), my = e.y();
        float x = x0(), y = y0();
        if (!Draw.in(mx, my, x, y, W, H)) { close(); return true; }
        if (Draw.in(mx, my, x + 14, y + 40, LIST_W - 44, 15)) { focus = 0; return true; }
        if (Draw.in(mx, my, x + 14 + LIST_W - 40, y + 40, 40, 15)) { search(); return true; }
        float ly = y + 62, lh = H - 62 - 12;
        List<Row> list = rows;
        if (my >= ly && my < ly + lh) for (int i = 0; i < list.size(); i++) {
            if (Draw.in(mx, my, x + 14, ly + i * 19 - scroll, LIST_W, 17)) { picked = list.get(i); armed = ""; note = ""; ledger = new ArrayList<String>(); loadLedger(); return true; }
        }
        if (picked == null || !admin()) return true;
        float px = x + 14 + LIST_W + 14, by = y + 34;
        if (Draw.in(mx, my, px, by + 52, 60, 15)) { focus = 1; return true; }
        if (Draw.in(mx, my, px + 66, by + 52, 124, 15)) { focus = 2; return true; }
        for (Object[] b : buttons()) {
            String id = (String) b[0];
            float bx = px + (Float) b[2], byy = by + (Float) b[3];
            if (Draw.in(mx, my, bx, byy, (Float) b[4], 15)) { press(id); return true; }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) { scroll -= (float) Math.signum(sy) * 38; return true; }

    private String value() { return focus == 0 ? query : focus == 1 ? amount : reason; }
    private void value(String v) { if (focus == 0) query = v; else if (focus == 1) amount = v; else reason = v; armed = ""; }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int key = e.key();
        if (key == InputConstants.KEY_ESCAPE) { close(); return true; }
        if (key == InputConstants.KEY_TAB) { focus = admin() && picked != null ? (focus + 1) % 3 : 0; return true; }
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) { if (focus == 0) search(); else if (admin()) press("give"); return true; }
        if (key == InputConstants.KEY_BACKSPACE) { String v = value(); if (!v.isEmpty()) value(v.substring(0, v.length() - 1)); return true; }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (!e.isAllowedChatCharacter()) return false;
        String c = e.codepointAsString(), v = value();
        if (c.length() != 1 || c.charAt(0) == '\u00a7') return true;
        char ch = c.charAt(0);
        if (focus == 1) { if ((ch >= '0' && ch <= '9' && v.length() < 7) || (ch == '-' && v.isEmpty())) value(v + ch); }
        else if (v.length() < (focus == 0 ? 16 : 40)) value(v + ch);
        return true;
    }

    private static void say(String line) {
        net.minecraft.client.Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal("\u00a78[\u00a7bNoctua\u00a78] " + line));
    }

    /** The commands typed in chat that are ours: /nstaff opens this screen, /nvanish lets the OWNER show a lower rank. True when the command was one of them. */
    public static boolean command(String command) {
        final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        String[] a = command.trim().split("\\s+");
        if (a[0].equalsIgnoreCase("nstaff")) {
            if (!Online.isStaff("helper")) { say("\u00a77" + dev.lumen.fabric.core.Ko.ui("Only staff can do this.")); return true; }
            // the chat screen closes itself after a command, so open once it has
            mc.execute(() -> mc.execute(() -> mc.gui.setScreen(new StaffScreen(null))));
            return true;
        }
        if (!a[0].equalsIgnoreCase("nvanish")) return false;
        if (!Online.isStaff("owner")) { say("\u00a77" + dev.lumen.fabric.core.Ko.ui("Only the OWNER can do this.")); return true; }
        final java.util.List<String> as = java.util.Arrays.asList("admin", "helper", "earth", "sun", "moon", "none", "off");
        if (a.length != 2 || !as.contains(a[1].toLowerCase())) {
            String tag = Rank.tag(Online.shownRank(), Online.shownStaff());
            say("\u00a77" + dev.lumen.fabric.core.Ko.ui("Others see you as: ") + (tag.isEmpty() ? dev.lumen.fabric.core.Ko.ui("no rank") : tag));
            say("\u00a77" + dev.lumen.fabric.core.Ko.ui("/nvanish admin, helper, earth, sun, moon, none - or off to show OWNER again"));
            return true;
        }
        final String want = a[1].toLowerCase();
        Online.setVanish(want);
        // the answer comes back off the game thread: say how it went once it is in
        new Thread(() -> {
            try { Thread.sleep(250); for (int i = 0; i < 100 && Online.busy; i++) Thread.sleep(100); } catch (InterruptedException ignored) {}
            mc.execute(() -> {
                boolean ok = Online.vanish.equals("off".equals(want) ? "" : want);
                String tag = Rank.tag(Online.shownRank(), Online.shownStaff());
                if (ok) say("\u00a77" + dev.lumen.fabric.core.Ko.ui("Others see you as: ") + (tag.isEmpty() ? dev.lumen.fabric.core.Ko.ui("no rank") : tag));
                else say("\u00a7c" + dev.lumen.fabric.core.Ko.ui(Online.notice.isEmpty() ? "That was not accepted." : Online.notice));
            });
        }, "Noctua-Vanish").start();
        return true;
    }
}
