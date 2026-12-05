package dev.lumen.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.lumen.online.Online;
import dev.lumen.online.Rank;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.List;

/**
 * Staff only: look a player up and, for ADMIN and OWNER, give Rubies, ranks and staff roles. The server checks
 * the role on every action; this screen only decides which buttons are shown.
 */
public class StaffScreen extends GuiScreen {
    private static final int W = 440, H = 262, LIST_W = 150;
    private static final int TEXT = 0xFFF2F4F8, MUTED = 0xFF8891A5, GREEN = 0xFF2FBF71, RED = 0xFFE5484D, RUBY = 0xFFFF3B55;

    private static final class Row { String uuid, name, rank, perm, earth, staff; int rubies; }

    private final GuiScreen back;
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

    public StaffScreen(GuiScreen back) { this.back = back; }

    public void initGui() { Keyboard.enableRepeatEvents(true); if (rows.isEmpty() && !busy) search(); }
    public void onGuiClosed() { Keyboard.enableRepeatEvents(false); }
    public boolean doesGuiPauseGame() { return false; }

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
        for (int i = 0; i < ranks.length; i++) { b.add(new Object[]{ranks[i], labels[i], x, y, ws[i], i == 4 ? RED : R.ACCENT}); x += ws[i] + 4; }
        y += 34;
        if (!"owner".equals(picked.staff) && !picked.name.equalsIgnoreCase(mc.getSession().getUsername())) {
            x = 0;
            b.add(new Object[]{"helper", "HELPER", x, y, 50f, R.ACCENT}); x += 54;
            if (Online.isStaff("owner")) { b.add(new Object[]{"admin", "ADMIN", x, y, 46f, R.ACCENT}); x += 50; }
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
        Fnt.draw(label, x, y, 6, MUTED);
        R.roundRect(x, y + 8, w, 15, 4, Theme.card);
        if (on) R.roundOutline(x, y + 8, w, 15, 4, 1f, R.ACCENT);
        R.mcText(value + (on && System.currentTimeMillis() / 500 % 2 == 0 ? "_" : ""), x + 5, y + 11.5f, TEXT, false);
    }

    public void drawScreen(int mx, int my, float pt) {
        drawRect(0, 0, width, height, 0x90000000);
        float x = x0(), y = y0();
        R.roundRect(x, y, W, H, 8, Theme.bg);
        R.roundOutline(x, y, W, H, 8, 1f, 0x1EFFFFFF);
        Fnt.drawB("Staff", x + 14, y + 11, 13, TEXT);
        R.mcText(Rank.tag("", Online.staff), x + 14 + Fnt.widthB("Staff", 13) + 8, y + 14, 0xFFFFFFFF, true);
        if (busy) Fnt.draw("...", x + W - 26, y + 13, 9, MUTED);

        // left: search and the players found
        field("PLAYER", query, focus == 0, x + 14, y + 32, LIST_W - 44);
        boolean sh = R.in(mx, my, x + 14 + LIST_W - 40, y + 40, 40, 15);
        R.roundRect(x + 14 + LIST_W - 40, y + 40, 40, 15, 4, sh ? 0xFF6AA0FF : R.ACCENT);
        Fnt.track("FIND", x + 14 + LIST_W - 20, y + 44.6f, 6, Fnt.BOLD, 0.8f, TEXT);
        float ly = y + 62, lh = H - 62 - 12;
        List<Row> list = rows;
        float max = Math.max(0, list.size() * 19 - lh);
        scroll = Math.max(0, Math.min(max, scroll));
        R.scissor(x + 14, ly, LIST_W, lh);
        for (int i = 0; i < list.size(); i++) {
            Row r = list.get(i);
            float ry = ly + i * 19 - scroll;
            if (ry + 17 < ly || ry > ly + lh) continue;
            boolean on = picked != null && picked.uuid.equals(r.uuid), hov = R.in(mx, my, x + 14, ry, LIST_W, 17) && my >= ly && my < ly + lh;
            R.roundRect(x + 14, ry, LIST_W, 17, 4, on ? R.alpha(R.ACCENT, 0.45f) : hov ? Theme.ctlHover : Theme.card);
            R.mcText(Rank.plain(r.name), x + 19, ry + 4.5f, TEXT, false);
            String tag = Rank.tag(r.rank, r.staff);
            if (!tag.isEmpty()) R.mcText(tag, x + 14 + LIST_W - 5 - mc.fontRendererObj.getStringWidth(tag), ry + 4.5f, 0xFFFFFFFF, false);
        }
        R.endScissor();
        if (list.isEmpty() && !busy) Fnt.draw("Nobody found.", x + 16, ly + 4, 7, MUTED);

        // right: the picked player
        float px = x + 14 + LIST_W + 14, pw = W - LIST_W - 42;
        R.rect(px - 7, y + 34, 1, H - 46, 0x16FFFFFF);
        Row p = picked;
        if (p == null) { Fnt.draw("Pick a player on the left.", px, y + 40, 8, MUTED); }
        else {
            R.mcText(Rank.plain(p.name), px, y + 36, TEXT, true);
            String tag = Rank.tag(p.rank, ""), st = Rank.tag("", p.staff);
            float tx = px + mc.fontRendererObj.getStringWidth(p.name) + 6;
            if (!st.isEmpty()) { R.mcText(st, tx, y + 36, 0xFFFFFFFF, true); tx += mc.fontRendererObj.getStringWidth(st) + 4; }
            if (!tag.isEmpty()) R.mcText(tag, tx, y + 36, 0xFFFFFFFF, true);
            StorePage.gem(px, y + 51, 8, RUBY);
            Fnt.drawB(java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(p.rubies), px + 12, y + 50, 9, TEXT);
            String kept = p.perm.isEmpty() ? "" : p.perm.toUpperCase();
            String earth = p.earth.isEmpty() ? "" : (kept.isEmpty() ? "" : "  +  ") + "EARTH ~" + (p.earth.length() >= 10 ? p.earth.substring(0, 10) : p.earth);
            R.mcText(kept + earth, px + 70, y + 51, 0xFF7C8496, false);
            Fnt.draw(p.uuid, px, y + 64, 6, 0xFF596074);
            if (!admin()) Fnt.draw("Giving Rubies, ranks and roles is for ADMIN and OWNER.", px, y + 84, 7, MUTED);
            else {
                float by = y + 34;
                field("RUBIES (- TAKES)", amount, focus == 1, px, by + 44, 60);
                field("NOTE", reason, focus == 2, px + 66, by + 44, 124);
                Fnt.draw("RANK", px, by + 76, 6, MUTED);
                Fnt.draw("STAFF ROLE", px, by + 110, 6, MUTED);
                for (Object[] b : buttons()) {
                    String id = (String) b[0];
                    float bx = px + (Float) b[2], bw = (Float) b[4], bh = 15;
                    float byy = by + (Float) b[3];
                    boolean hov = R.in(mx, my, bx, byy, bw, bh), arm = armed(id);
                    int col = (Integer) b[5];
                    R.roundRect(bx, byy, bw, bh, 4, arm ? 0xFFE0A050 : hov ? col : R.alpha(col, 0.45f));
                    Fnt.track(arm ? "SURE?" : (String) b[1], bx + bw / 2f, byy + 4.6f, 6, Fnt.BOLD, 0.6f, TEXT);
                }
                Fnt.draw("RECENT", px, y + 178, 6, MUTED);
                List<String> lg = ledger;
                for (int i = 0; i < lg.size(); i++) R.mcText(Rank.plain(mc.fontRendererObj.trimStringToWidth(lg.get(i), (int) pw)), px, y + 188 + i * 9, 0xFF7C8496, false);
            }
        }
        String n = note;
        if (!n.isEmpty()) Fnt.draw(n, x + W - 14 - Fnt.width(n, 8), y + 14, 8, noteGood ? GREEN : 0xFFFFB86B);
    }

    protected void mouseClicked(int mx, int my, int button) {
        float x = x0(), y = y0();
        if (!R.in(mx, my, x, y, W, H)) { mc.displayGuiScreen(back); return; }
        if (R.in(mx, my, x + 14, y + 40, LIST_W - 44, 15)) { focus = 0; return; }
        if (R.in(mx, my, x + 14 + LIST_W - 40, y + 40, 40, 15)) { search(); return; }
        float ly = y + 62, lh = H - 62 - 12;
        List<Row> list = rows;
        if (my >= ly && my < ly + lh) for (int i = 0; i < list.size(); i++) {
            if (R.in(mx, my, x + 14, ly + i * 19 - scroll, LIST_W, 17)) { picked = list.get(i); armed = ""; note = ""; ledger = new ArrayList<String>(); loadLedger(); return; }
        }
        if (picked == null || !admin()) return;
        float px = x + 14 + LIST_W + 14, by = y + 34;
        if (R.in(mx, my, px, by + 52, 60, 15)) { focus = 1; return; }
        if (R.in(mx, my, px + 66, by + 52, 124, 15)) { focus = 2; return; }
        for (Object[] b : buttons()) {
            String id = (String) b[0];
            float bx = px + (Float) b[2], byy = by + (Float) b[3];
            if (R.in(mx, my, bx, byy, (Float) b[4], 15)) { press(id); return; }
        }
    }

    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d != 0) scroll -= Math.signum(d) * 38;
    }

    protected void keyTyped(char c, int key) {
        if (key == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(back); return; }
        if (key == Keyboard.KEY_TAB) { focus = admin() && picked != null ? (focus + 1) % 3 : 0; return; }
        if (key == Keyboard.KEY_RETURN) { if (focus == 0) search(); else if (admin()) press("give"); return; }
        String v = focus == 0 ? query : focus == 1 ? amount : reason;
        if (key == Keyboard.KEY_BACK) { if (!v.isEmpty()) v = v.substring(0, v.length() - 1); }
        else if (focus == 1) { if ((c >= '0' && c <= '9' && v.length() < 7) || (c == '-' && v.isEmpty())) v += c; }
        else if (ChatAllowedCharacters.isAllowedCharacter(c) && c != '§' && v.length() < (focus == 0 ? 16 : 40)) v += c;
        if (focus == 0) query = v; else if (focus == 1) amount = v; else reason = v;
        armed = "";
    }

    /** /nstaff: opens this screen, for staff only. */
    public static final class Command extends net.minecraft.command.CommandBase {
        public String getCommandName() { return "nstaff"; }
        public String getCommandUsage(net.minecraft.command.ICommandSender s) { return "/nstaff"; }
        public int getRequiredPermissionLevel() { return 0; }
        public boolean canCommandSenderUseCommand(net.minecraft.command.ICommandSender s) { return true; }
        public void processCommand(net.minecraft.command.ICommandSender s, String[] a) {
            if (!Online.isStaff("helper")) { s.addChatMessage(new net.minecraft.util.ChatComponentText(dev.lumen.core.Ko.ui("\u00a78[\u00a7bNoctua\u00a78] \u00a77Only staff can do this."))); return; }
            // the chat screen closes itself after a command, so open on the next tick
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Object() {
                @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
                public void tick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent e) {
                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(this);
                    net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(new StaffScreen(null));
                }
            });
        }
    }

    /** /nvanish: the OWNER shows a lower rank to everyone else; the powers stay. */
    public static final class Vanish extends net.minecraft.command.CommandBase {
        private static final java.util.List<String> AS = java.util.Arrays.asList("admin", "helper", "earth", "sun", "moon", "none", "off");
        public String getCommandName() { return "nvanish"; }
        public String getCommandUsage(net.minecraft.command.ICommandSender s) { return "/nvanish <admin|helper|earth|sun|moon|none|off>"; }
        public int getRequiredPermissionLevel() { return 0; }
        public boolean canCommandSenderUseCommand(net.minecraft.command.ICommandSender s) { return true; }
        public java.util.List<String> addTabCompletionOptions(net.minecraft.command.ICommandSender s, String[] a, net.minecraft.util.BlockPos pos) {
            return a.length == 1 ? getListOfStringsMatchingLastWord(a, AS) : null;
        }
        private static void say(net.minecraft.command.ICommandSender s, String line) { s.addChatMessage(new net.minecraft.util.ChatComponentText(dev.lumen.core.Ko.ui("\u00a78[\u00a7bNoctua\u00a78] " + line))); }
        public void processCommand(net.minecraft.command.ICommandSender s, String[] a) {
            if (!Online.isStaff("owner")) { say(s, "\u00a77Only the OWNER can do this."); return; }
            if (a.length != 1 || !AS.contains(a[0].toLowerCase())) {
                String tag = Rank.tag(Online.shownRank(), Online.shownStaff());
                s.addChatMessage(new net.minecraft.util.ChatComponentText(dev.lumen.core.Ko.ui("\u00a78[\u00a7bNoctua\u00a78] \u00a77Others see you as: ") + (tag.isEmpty() ? dev.lumen.core.Ko.ui("\u00a77no rank") : tag)));
                say(s, "\u00a77/nvanish admin, helper, earth, sun, moon, none - or off to show OWNER again");
                return;
            }
            final String before = Online.vanish, want = a[0].toLowerCase();
            Online.setVanish(want);
            // the answer comes back off the game thread: say how it went once it is in
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Object() {
                int waited;
                @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
                public void tick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent e) {
                    if (e.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END || (++waited < 200 && (waited < 4 || Online.busy))) return;
                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(this);
                    net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
                    if (mc.thePlayer == null) return;
                    boolean ok = Online.vanish.equals("off".equals(want) ? "" : want);
                    String tag = Rank.tag(Online.shownRank(), Online.shownStaff());
                    if (ok) mc.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText(dev.lumen.core.Ko.ui("\u00a78[\u00a7bNoctua\u00a78] \u00a77Others see you as: ") + (tag.isEmpty() ? dev.lumen.core.Ko.ui("\u00a77no rank") : tag)));
                    else say(mc.thePlayer, "\u00a7c" + (Online.notice.isEmpty() ? "That was not accepted." : Online.notice));
                }
            });
        }
    }
}
