package dev.lumen.mods;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import dev.lumen.core.Category;
import dev.lumen.core.HudModule;
import dev.lumen.core.Setting;
import dev.lumen.stats.StatsService;
import dev.lumen.stats.StatsService.Entry;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import dev.lumen.util.Util;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lobby overlay for Bed Wars, Duels and SkyWars (it follows the game you are in). Bed Wars: stars, FKDR, win/loss, bed ratio and winstreak of everyone in your game, Urchin cheater and
 * sniper tags, who is nicked (and who they are when they kept their own skin), and a warning for dangerous lobbies.
 * Besides the players in the tab list it shows your party under their real names, anyone who says your name in chat
 * for a while, and whoever you look up with /nstats. In a game a player stays listed until their final death.
 */
public class StatsOverlay extends HudModule {
    private static final int LEFT = 180, ROW = 10;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Set<String> NICK_SKINS = new HashSet<String>();

    private final Setting.Mode show = mode("Show", "Always", "Always", "Tab Held", "Before Game Only");
    private final Setting.Mode sortBy = mode("Sort By", "Threat", "Threat", "Stars", "FKDR", "WLR", "BBLR", "Winstreak", "Finals", "Monthly FKDR", "Name");
    private final Setting.Bool onlyBedwars = bool("Only In Games", true);
    private final Setting.Bool inDuels = bool("Show In Duels", true), inSkywars = bool("Show In SkyWars", true);
    private final Setting.Bool denick = bool("Denick By Skin", true);
    private final Setting.Bool warn = bool("Threat Warnings", true);
    private final Setting.Num warnFkdr = num("Warn At FKDR", 5, 1, 30, 0.5);
    private final Setting.Num maxRows = num("Max Rows", 16, 4, 24, 1);
    private final Setting.Bool keep = bool("Keep Until Final Death", true);
    private final Setting.Bool showParty = bool("Show Party", true);
    private final Setting.Bool groupTeams = bool("Group Teams", true);
    private final Setting.Bool tabStats = bool("Stats In Tab List", false);
    private final Setting.Bool showMentions = bool("Show Mentions", true);
    private final Setting.Bool chatClick = bool("Shift Click Chat Names", true);
    @SubscribeEvent
    public void onChatClick(net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre e) {
        if (!(e.gui instanceof net.minecraft.client.gui.GuiChat) || org.lwjgl.input.Mouse.getEventButton() != 0 || !org.lwjgl.input.Mouse.getEventButtonState()
                || !net.minecraft.client.gui.GuiScreen.isShiftKeyDown() || !chatClickOn()) return;
        try {
            String name = ((dev.lumen.util.ChatAccess) mc.ingameGUI.getChatGUI()).lumen$nameAt(org.lwjgl.input.Mouse.getX(), org.lwjgl.input.Mouse.getY());
            if (name == null) return;
            net.minecraftforge.client.ClientCommandHandler.instance.executeCommand(mc.thePlayer, "/ns " + name);
            e.setCanceled(true);
        } catch (Throwable ignored) {}
    }

    /** Shift + left click on a name in chat looks that player up, the same as /ns. */
    public static boolean chatClickOn() { StatsOverlay o = instance; return o != null && o.isEnabled() && o.chatClick.on() && dev.lumen.util.Util.onHypixel(); }
    private final Setting.Num mentionTime = num("Mention Time (s)", 60, 10, 300, 10);
    private final Setting.Bool cFkdr = bool("Column: FKDR", true), cWlr = bool("Column: WLR", true), cBblr = bool("Column: BBLR", true),
            cWs = bool("Column: Winstreak", true), cMfkdr = bool("Column: Monthly FKDR", true), cMbblr = bool("Column: Monthly BBLR", false),
            cFinals = bool("Column: Finals", true), cBeds = bool("Column: Beds Broken", false), cWins = bool("Column: Wins", false), cFpl = bool("Column: Finals / Level", true);
    private final Setting.Bool dWlr = bool("Duels: WLR", true), dKdr = bool("Duels: KDR", true), dWs = bool("Duels: Winstreak", true), dBest = bool("Duels: Best WS", true),
            dWins = bool("Duels: Wins", true), dLosses = bool("Duels: Losses", false), dKills = bool("Duels: Kills", false);
    private final Setting.Bool sKdr = bool("SkyWars: KDR", true), sWlr = bool("SkyWars: WLR", true), sWins = bool("SkyWars: Wins", true), sKills = bool("SkyWars: Kills", true),
            sDeaths = bool("SkyWars: Deaths", false), sLosses = bool("SkyWars: Losses", false);
    private final Setting.Bool background = bool("Background", true);
    private final Setting.Col accent = col("Accent Color", 0xFF4C8DFF);

    private static final class Row { Entry e; String name; int color; final List<String> marks = new ArrayList<String>(3); boolean named, teamStart; }
    /** A player of this game, remembered while the server takes them off the tab list between deaths. */
    private static final class Seen { UUID id; String name, skin; int color; }
    private final Map<UUID, Seen> roster = new LinkedHashMap<UUID, Seen>();
    private final Set<String> finalDead = new HashSet<String>();
    /** Lower-case name to the name as written, for the party, the looked-up players and (with an expiry) mentions. */
    private final Map<String, String> party = new LinkedHashMap<String, String>(), pins = new LinkedHashMap<String, String>(), mentionNames = new LinkedHashMap<String, String>();
    private final Map<String, Long> mentionUntil = new LinkedHashMap<String, Long>();
    private int steady, pending;
    private boolean toldMonthly;
    private static StatsOverlay instance;
    private volatile List<Row> rows = new ArrayList<Row>();
    private final Set<UUID> warned = new HashSet<UUID>();
    private boolean bedwars, pregame, noSource;
    private int other;
    private int ticks;

    public StatsOverlay() { super("Stats Overlay", "Bed Wars: stats and tags of the players in your game.", Category.HYPIXEL, START, 4, CENTER, -50); instance = this; }

    private static final String[] LABELS = {"FKDR", "WLR", "BBLR", "WS", "MFKDR", "MBBLR", "FINALS", "BEDS", "WINS", "F/LVL"};
    private static final int[] WIDTHS = {28, 28, 28, 24, 32, 32, 36, 32, 32, 30};
    private static final String[] D_LABELS = {"WLR", "KDR", "WS", "BEST", "WINS", "LOSSES", "KILLS"}, S_LABELS = {"KDR", "WLR", "WINS", "KILLS", "DEATHS", "LOSSES"};
    private static final int[] D_WIDTHS = {28, 28, 24, 28, 34, 36, 34}, S_WIDTHS = {28, 28, 32, 34, 36, 36};
    /** Which game the list is for: 0 Bed Wars, 1 Duels, 2 SkyWars. */
    private volatile int game;
    private Setting.Bool[] columns() {
        return game == 1 ? new Setting.Bool[]{dWlr, dKdr, dWs, dBest, dWins, dLosses, dKills} : game == 2 ? new Setting.Bool[]{sKdr, sWlr, sWins, sKills, sDeaths, sLosses}
                : new Setting.Bool[]{cFkdr, cWlr, cBblr, cWs, cMfkdr, cMbblr, cFinals, cBeds, cWins, cFpl};
    }
    private String[] labels() { return game == 1 ? D_LABELS : game == 2 ? S_LABELS : LABELS; }
    private int[] widths() { return game == 1 ? D_WIDTHS : game == 2 ? S_WIDTHS : WIDTHS; }

    protected boolean hasLumenStyle() { return false; }
    public float width() { float w = LEFT; Setting.Bool[] c = columns(); int[] ws = widths(); for (int i = 0; i < c.length; i++) if (c[i].on()) w += ws[i]; return w + 6; }
    public float height() { return 18 + Math.max(1, rows.size()) * ROW + (noSource ? 11 : 3); }

    @SubscribeEvent
    public void onWorld(WorldEvent.Load e) { warned.clear(); rows = new ArrayList<Row>(); roster.clear(); finalDead.clear(); }

    private static final String RANK = "(?:\\[[^\\]]+\\] )?";
    private static final Pattern JOINED = Pattern.compile("^" + RANK + "(\\w{1,16}) joined the party\\.$"), JOINED_THEIRS = Pattern.compile("^You have joined " + RANK + "(\\w{1,16})'s party!$"),
            GONE = Pattern.compile("^" + RANK + "(\\w{1,16}) (?:has left the party|has been removed from the party|was removed from the party).*$"),
            KICKED = Pattern.compile("^Kicked " + RANK + "(\\w{1,16}) because.*$"), ELIMINATED = Pattern.compile("^TEAM ELIMINATED > (\\w+) Team has been eliminated!?$");

    /** The player names in a piece of text such as "[MVP+] Alice ● [VIP] Bob ●". */
    private static List<String> names(String s) {
        List<String> out = new ArrayList<String>();
        for (String t : s.replaceAll("\\[[^\\]]*\\]", " ").split("[\\s,]+")) if (NAME.matcher(t).matches()) out.add(t);
        return out;
    }

    private void partyAdd(String name) { if (mc.thePlayer == null || !name.equalsIgnoreCase(mc.thePlayer.getName())) party.put(name.toLowerCase(), name); }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e.type == 2 || !Util.onHypixel() || mc.thePlayer == null) return;
        String msg = Util.strip(e.message.getUnformattedText()).trim();
        String me = mc.thePlayer.getName();
        // the /pl list, whose lines look like chat but come from the server
        if (msg.startsWith("Party Members (")) { party.clear(); return; }
        for (String head : new String[]{"Party Leader: ", "Party Moderators: ", "Party Members: ", "You'll be partying with: "}) {
            if (msg.startsWith(head)) { for (String n : names(msg.substring(head.length()))) partyAdd(n); return; }
        }
        int colon = msg.indexOf(": ");
        if (colon > 0 && !msg.startsWith(" ")) { // something a player typed
            String head = msg.substring(0, colon), body = msg.substring(colon + 2);
            List<String> who = names(head.replace("Party >", " ").replace("From ", " "));
            if (who.isEmpty()) return;
            String sender = who.get(who.size() - 1);
            if (sender.equalsIgnoreCase(me)) return;
            if (head.startsWith("Party >")) partyAdd(sender);
            boolean named = Pattern.compile("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(me) + "(?![A-Za-z0-9_])").matcher(body).find();
            if (named || head.startsWith("From ")) {
                mentionNames.put(sender.toLowerCase(), sender);
                mentionUntil.put(sender.toLowerCase(), System.currentTimeMillis() + (long) (mentionTime.f() * 1000));
            }
            return;
        }
        if (msg.endsWith("FINAL KILL!")) {
            int sp = msg.indexOf(' ');
            if (sp > 0 && NAME.matcher(msg.substring(0, sp)).matches()) finalDead.add(msg.substring(0, sp).toLowerCase());
            return;
        }
        Matcher m;
        if ((m = ELIMINATED.matcher(msg)).matches()) {
            int t = java.util.Arrays.asList(dev.lumen.util.Bw.NAMES).indexOf(m.group(1));
            if (t >= 0) {
                int c = 0xFF000000 | mc.fontRendererObj.getColorCode(dev.lumen.util.Bw.CODES.charAt(t));
                for (Seen s : roster.values()) if (s.color == c) finalDead.add(s.name.toLowerCase());
            }
        } else if ((m = JOINED.matcher(msg)).matches()) partyAdd(m.group(1));
        else if ((m = JOINED_THEIRS.matcher(msg)).matches()) { party.clear(); partyAdd(m.group(1)); }
        else if ((m = GONE.matcher(msg)).matches() || (m = KICKED.matcher(msg)).matches()) party.remove(m.group(1).toLowerCase());
        else if (msg.startsWith("You left the party") || msg.startsWith("The party was disbanded") || msg.contains("has disbanded the party")
                || msg.startsWith("You have been kicked from the party") || msg.startsWith("You are not currently in a party") || msg.startsWith("You are not in a party")) party.clear();
    }

    /** Stats of a player in the tab list for other features, with the keys set here; null when there is nothing to ask with. */
    public static Entry lookup(UUID id, String name) {
        StatsOverlay o = instance;
        if (o == null || id == null || id.version() != 4) return null;
        return StatsService.get(id, name, null, dev.lumen.core.Client.hypixelKey.value, dev.lumen.core.Client.urchinKey.value);
    }

    /** /nstats: look players up by name and keep them on the overlay. */
    public static final class Command extends net.minecraft.command.CommandBase {
        public String getCommandName() { return "nstats"; }
        public List<String> getCommandAliases() { return java.util.Arrays.asList("ns"); }
        public String getCommandUsage(net.minecraft.command.ICommandSender s) { return "/ns <player...> | detail <player> | remove <player> | c"; }
        public int getRequiredPermissionLevel() { return 0; }
        public boolean canCommandSenderUseCommand(net.minecraft.command.ICommandSender s) { return true; }
        public void processCommand(net.minecraft.command.ICommandSender s, String[] a) {
            StatsOverlay o = instance;
            String say;
            if (o != null && a.length >= 1 && (a[0].equalsIgnoreCase("detail") || a[0].equalsIgnoreCase("d"))) { // works with the overlay off too
                if (a.length == 2 && NAME.matcher(a[1]).matches()) { dev.lumen.gui.StatsScreen.openLater(a[1], dev.lumen.core.Client.hypixelKey.value, dev.lumen.core.Client.urchinKey.value); return; }
                say = "\u00a77/ns detail <player>";
            }
            else if (o == null || !o.isEnabled()) say = "\u00a7cTurn Stats Overlay on first (Right Shift > Hypixel).";
            else if (a.length == 0) say = "\u00a77" + getCommandUsage(s) + (o.pins.isEmpty() ? "" : "  \u00a78|\u00a77  shown: \u00a7f" + o.pins.values());
            else if (a[0].equalsIgnoreCase("clear") || a[0].equalsIgnoreCase("c")) { o.pins.clear(); say = "\u00a77Looked-up players cleared."; }
            else if (a[0].equalsIgnoreCase("nick")) {
                dev.lumen.core.Setting.Text n = dev.lumen.core.Client.hypixelNick;
                if (a.length == 2 && (a[1].equalsIgnoreCase("off") || a[1].equalsIgnoreCase("clear"))) n.value = "";
                else if (a.length == 2 && NAME.matcher(a[1]).matches()) n.value = a[1];
                if (a.length == 2) dev.lumen.core.Config.save();
                String now = dev.lumen.util.NickWatch.nick();
                say = now.isEmpty() ? "\u00a77No nick set. \u00a78/ns nick <name>" : "\u00a77Your nick: \u00a7f" + now + " \u00a78(/ns nick off)";
            }
            else if (a[0].equalsIgnoreCase("hidetag")) {
                dev.lumen.core.Setting.Text h = dev.lumen.core.Client.hideCheatTag;
                if (a.length == 2 && a[1].equalsIgnoreCase("clear")) h.value = "";
                else for (int i = 1; i < a.length; i++) if (NAME.matcher(a[i]).matches() && !dev.lumen.core.Client.hidesCheatTag(a[i]) && (h.value + ", " + a[i]).length() <= h.max) h.value = h.value.trim().isEmpty() ? a[i] : h.value.trim() + ", " + a[i];
                if (a.length > 1) { StatsService.clear(); dev.lumen.core.Config.save(); }
                say = h.value.trim().isEmpty() ? "\u00a77Cheater tags are shown for everyone. \u00a78/ns hidetag <player>" : "\u00a77Cheater tags hidden on this PC for: \u00a7f" + h.value + " \u00a78(/ns hidetag clear)";
            }
            else if (a[0].equalsIgnoreCase("remove") && a.length > 1) { for (int i = 1; i < a.length; i++) o.pins.remove(a[i].toLowerCase()); say = "\u00a77Removed."; }
            else {
                List<String> added = new ArrayList<String>();
                for (String n : a) if (NAME.matcher(n).matches() && o.pins.size() < 12) { o.pins.put(n.toLowerCase(), n); added.add(n); }
                say = added.isEmpty() ? "\u00a7cThat is not a player name." : "\u00a77Showing \u00a7f" + added + "\u00a77 on the overlay and the tab list. \u00a78/ns c\u00a77 removes them.";
            }
            s.addChatMessage(new ChatComponentText(dev.lumen.core.Ko.ui("\u00a78[\u00a7bNoctua\u00a78] " + say)));
        }
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !isEnabled() || mc.thePlayer == null || mc.theWorld == null || mc.getNetHandler() == null) return;
        if (++ticks % 10 != 0) return;
        if (!toldMonthly && !StatsService.monthlyProblem.isEmpty() && (cMfkdr.on() || cMbblr.on())) {
            toldMonthly = true;
            mc.thePlayer.addChatMessage(new ChatComponentText(dev.lumen.core.Ko.ui("\u00a78[\u00a7bNoctua\u00a78] \u00a77Monthly FKDR is unavailable: \u00a7f" + StatsService.monthlyProblem)));
        }
        boolean hypixel = Util.onHypixel();
        if (hypixel) {
            readSidebar();
            // The sidebar is rebuilt now and then and reads as empty for a moment. A change only counts once it has been
            // seen twice in a row, so the overlay does not blink off and on.
            int now = (bedwars ? 1 : 0) | (pregame ? 2 : 0) | other << 2;
            if (now != steady) {
                if (now == pending) steady = now; else pending = now;
                bedwars = (steady & 1) != 0; pregame = (steady & 2) != 0; other = steady >> 2;
            } else pending = now;
        } else { bedwars = false; pregame = false; other = 0; steady = pending = 0; }
        game = bedwars ? 0 : other;
        final List<Row> out = new ArrayList<Row>();
        boolean none = false;
        if (hypixel && (bedwars || other != 0 || !onlyBedwars.on())) {
            boolean playing = keep.on() && bedwars && !pregame;
            if (!playing) roster.clear();
            List<Seen> seen = new ArrayList<Seen>();
            for (NetworkPlayerInfo info : new ArrayList<NetworkPlayerInfo>(mc.getNetHandler().getPlayerInfoMap())) {
                GameProfile gp = info.getGameProfile();
                if (gp == null || gp.getId() == null || gp.getName() == null || !NAME.matcher(gp.getName()).matches()) continue;
                int v = gp.getId().version();
                if (v != 4 && v != 1) continue; // the lobby's NPCs
                Seen s = playing ? roster.get(gp.getId()) : null;
                if (s == null) { s = new Seen(); s.id = gp.getId(); if (playing && roster.size() < 40) roster.put(s.id, s); }
                s.name = gp.getName();
                int tc = teamColor(info);
                if (!(playing && s.color != 0 && tc == 0xFFFFFFFF)) s.color = tc; // a dead player loses the colour in the tab list for a while; keep their team's
                s.skin = denick.on() && v == 1 ? skinOwner(gp) : null;
                seen.add(s);
            }
            for (Seen s : playing ? new ArrayList<Seen>(roster.values()) : seen) {
                if (playing && finalDead.contains(s.name.toLowerCase())) continue;
                if (out.size() >= 40) break;
                Row r = new Row();
                r.name = s.name; r.color = s.color;
                r.e = StatsService.get(s.id, s.name, s.skin, dev.lumen.core.Client.hypixelKey.value, dev.lumen.core.Client.urchinKey.value);
                if (r.e.state == StatsService.NO_SOURCE) none = true;
                out.add(r);
                if (warn.on() && bedwars && pregame) warn(r);
            }
        }
        Collections.sort(out, new Comparator<Row>() { public int compare(Row a, Row b) {
            if (sortBy.is("Name")) return a.name.compareToIgnoreCase(b.name);
            int c = Double.compare(key(b.e), key(a.e)); // highest first; players without that number yet go last
            return c != 0 ? c : a.name.compareToIgnoreCase(b.name);
        } });
        while (out.size() > maxRows.i()) out.remove(out.size() - 1);
        if (groupTeams.on() && !pregame && (bedwars || other != 0)) group(out); // before the game the tab colours are ranks, not teams
        // the players you asked for, on top: looked up, then mentions, then your party
        List<Row> top = new ArrayList<Row>();
        extras(pins, "PIN", out, top);
        if (hypixel) {
            long now = System.currentTimeMillis();
            for (Iterator<Map.Entry<String, Long>> it = mentionUntil.entrySet().iterator(); it.hasNext(); ) { Map.Entry<String, Long> m = it.next(); if (m.getValue() < now) { mentionNames.remove(m.getKey()); it.remove(); } }
            if (showMentions.on()) extras(mentionNames, "MENTION", out, top);
            if (showParty.on()) extras(party, "PARTY", out, top);
        }
        for (Row r : top) if (r.e.state == StatsService.NO_SOURCE) none = true;
        top.addAll(out);
        noSource = none;
        rows = top;
    }

    /**
     * In a team game, puts team-mates next to each other. The teams come in the order of their strongest player (the
     * list is already sorted), and inside a team the order stays as it was.
     */
    private static void group(List<Row> out) {
        Map<Integer, List<Row>> teams = new LinkedHashMap<Integer, List<Row>>();
        boolean shared = false;
        for (Row r : out) {
            List<Row> t = teams.get(r.color);
            if (t == null) teams.put(r.color, t = new ArrayList<Row>()); else shared = true;
            t.add(r);
        }
        if (!shared || teams.size() < 2) return; // solos, or a lobby where nobody has a team yet
        out.clear();
        for (List<Row> t : teams.values()) { if (!out.isEmpty()) t.get(0).teamStart = true; out.addAll(t); }
    }

    /** Marks the listed players who are already on the overlay and adds the others by name. */
    private static boolean expired(Long until) { return until != null && until < System.currentTimeMillis(); }

    /** The stats of a player added with /ns. */
    Entry pinEntry(String name) { return StatsService.byName(name, dev.lumen.core.Client.hypixelKey.value, dev.lumen.core.Client.urchinKey.value); }

    private void extras(Map<String, String> names, String mark, List<Row> lobby, List<Row> top) {
        for (String name : new ArrayList<String>(names.values())) {
            Entry e = StatsService.byName(name, dev.lumen.core.Client.hypixelKey.value, dev.lumen.core.Client.urchinKey.value);
            Row found = null;
            for (Row r : lobby) if (r.name.equalsIgnoreCase(name) || r.e.id.equals(e.id) || name.equalsIgnoreCase(r.e.realName)) found = r;
            for (Row r : top) if (r.name.equalsIgnoreCase(name)) found = r;
            if (found != null) { if (!found.marks.contains(mark)) found.marks.add(mark); continue; }
            Row r = new Row();
            r.name = e.state == StatsService.PENDING || e.state == StatsService.FAILED ? name : e.name;
            r.color = 0xFFFFFFFF; r.e = e; r.marks.add(mark); r.named = true;
            top.add(r);
        }
    }

    /** The number the list is ordered by. */
    private double key(Entry e) {
        if (game != 0) { // the other games have their own numbers; anything that has no match there sorts by threat
            if (e.state != StatsService.OK) return e.threat(game);
            if (sortBy.is("WLR")) return game == 1 ? e.dWlr() : e.sWlr();
            if (sortBy.is("Winstreak") && game == 1) return e.dWs;
            if (sortBy.is("Stars") && game == 2) return e.sLevel;
            return e.threat(game);
        }
        if (sortBy.is("Threat")) return e.threat();
        if (sortBy.is("Monthly FKDR")) return e.mfkdr;
        if (e.state != StatsService.OK) return -1;
        if (sortBy.is("Stars")) return e.star;
        if (sortBy.is("FKDR")) return e.fkdr;
        if (sortBy.is("WLR")) return e.wlr;
        if (sortBy.is("BBLR")) return e.bblr;
        if (sortBy.is("Winstreak")) return e.winstreak;
        return e.finals;
    }

    private void readSidebar() {
        bedwars = false; pregame = false;
        try {
            Scoreboard sb = mc.theWorld.getScoreboard();
            ScoreObjective o = sb.getObjectiveInDisplaySlot(1);
            if (o == null) return;
            String title = Util.strip(o.getDisplayName()).toUpperCase();
            bedwars = title.contains("BED WARS");
            other = title.contains("DUELS") && inDuels.on() ? 1 : title.contains("SKYWARS") && inSkywars.on() ? 2 : 0;
            for (Score s : sb.getSortedScores(o)) {
                String line = Util.strip(ScorePlayerTeam.formatPlayerName(sb.getPlayersTeam(s.getPlayerName()), s.getPlayerName()));
                if (line.contains("Waiting") || line.contains("Starting in")) pregame = true;
            }
        } catch (Throwable ignored) {}
    }

    private void warn(Row r) {
        Entry e = r.e;
        if (e.state == StatsService.PENDING || e.id.equals(mc.thePlayer.getUniqueID()) || warned.contains(e.id)) return;
        String why = null;
        if (StatsService.dangerous(e.tag)) why = "§c" + e.tag.replace('_', ' ') + (e.tagReason.isEmpty() ? "" : " §7(" + e.tagReason + ")");
        else if (e.state == StatsService.OK && e.fkdr >= warnFkdr.f()) why = "§e" + e.star + " stars§7, FKDR §c" + String.format("%.2f", e.fkdr);
        else if (e.state == StatsService.NICKED) why = "§dnicked";
        if (why == null) { if (e.state == StatsService.OK) warned.add(e.id); return; }
        warned.add(e.id);
        String who = r.name + (e.realName != null ? " §7(" + e.realName + ")" : "");
        mc.thePlayer.addChatMessage(new ChatComponentText(dev.lumen.core.Ko.ui("§8[§bNoctua§8] §cThreat: §f" + who + " §8- " + why)));
        mc.thePlayer.playSound("note.pling", 0.7f, 1.6f);
    }

    private int teamColor(NetworkPlayerInfo info) {
        try {
            ScorePlayerTeam t = info.getPlayerTeam();
            String p = t == null ? "" : t.getColorPrefix();
            for (int i = p.length() - 2; i >= 0; i--) {
                if (p.charAt(i) != '§') continue;
                int idx = "0123456789abcdef".indexOf(Character.toLowerCase(p.charAt(i + 1)));
                if (idx >= 0) return 0xFF000000 | mc.fontRendererObj.getColorCode(p.charAt(i + 1));
            }
        } catch (Throwable ignored) {}
        return 0xFFFFFFFF;
    }

    /** The account a skin belongs to. Hypixel's stock nick skins are nobody's. */
    private static String skinOwner(GameProfile gp) {
        try {
            for (Property p : gp.getProperties().get("textures")) {
                String json = new String(javax.xml.bind.DatatypeConverter.parseBase64Binary(p.getValue()), "UTF-8");
                JsonObject root = new JsonParser().parse(json).getAsJsonObject();
                String url = root.getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
                String hash = url.substring(url.lastIndexOf('/') + 1);
                if (nickSkins().contains(hash)) return null;
                String owner = root.get("profileName").getAsString();
                return NAME.matcher(owner).matches() ? owner : null;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Set<String> nickSkins() {
        if (NICK_SKINS.isEmpty()) {
            try {
                BufferedReader in = new BufferedReader(new InputStreamReader(StatsOverlay.class.getResourceAsStream("/assets/lumen/nick_skins.txt"), "UTF-8"));
                for (String l; (l = in.readLine()) != null; ) if (!l.trim().isEmpty()) NICK_SKINS.add(l.trim());
                in.close();
            } catch (Throwable ignored) {}
            NICK_SKINS.add("-");
        }
        return NICK_SKINS;
    }

    protected boolean showing(boolean editing) {
        if (editing) return true;
        if (rows.isEmpty()) return false;
        if (tabStats.on() && bedwars) return false; // the tab list shows them instead
        if (show.is("Tab Held")) return mc.gameSettings.keyBindPlayerList.isKeyDown();
        if (show.is("Before Game Only")) return pregame || !bedwars;
        return true;
    }

    // ---- the stats inside the tab list ----

    /**
     * Draws the tab list with a column for stars, FKDR and winstreak beside every name (and the server's own number,
     * such as health, at the end). Returns false when it is not our turn, and the game draws its usual list.
     */
    public static boolean drawTab(int width, net.minecraft.scoreboard.Scoreboard sb, net.minecraft.scoreboard.ScoreObjective objective,
                                  net.minecraft.util.IChatComponent header, net.minecraft.util.IChatComponent footer) {
        StatsOverlay o = instance;
        if (o == null || !o.isEnabled() || !o.tabStats.on() || !o.bedwars || mc.thePlayer == null || mc.getNetHandler() == null) return false;
        List<NetworkPlayerInfo> list = new ArrayList<NetworkPlayerInfo>(mc.getNetHandler().getPlayerInfoMap());
        if (list.isEmpty() || list.size() > 24) return false; // a lobby full of people keeps the game's own columns
        java.util.Collections.sort(list, new java.util.Comparator<NetworkPlayerInfo>() { public int compare(NetworkPlayerInfo a, NetworkPlayerInfo b) {
            boolean sa = a.getGameType() == net.minecraft.world.WorldSettings.GameType.SPECTATOR, sb2 = b.getGameType() == net.minecraft.world.WorldSettings.GameType.SPECTATOR;
            if (sa != sb2) return sa ? 1 : -1;
            String ta = a.getPlayerTeam() == null ? "" : a.getPlayerTeam().getRegisteredName(), tb = b.getPlayerTeam() == null ? "" : b.getPlayerTeam().getRegisteredName();
            int c = ta.compareTo(tb);
            return c != 0 ? c : a.getGameProfile().getName().compareTo(b.getGameProfile().getName());
        } });
        net.minecraft.client.gui.FontRenderer f = mc.fontRendererObj;
        // players added with /ns, and (with "Show Mentions") players named in chat, who are not in this lobby
        // get a row of their own under the list
        List<Entry> pinned = new ArrayList<Entry>();
        List<String> pinnedName = new ArrayList<String>();
        List<String> pinnedMark = new ArrayList<String>();
        Map<String, String> wanted = new java.util.LinkedHashMap<String, String>();
        for (String name : new ArrayList<String>(o.pins.values())) wanted.put(name.toLowerCase(java.util.Locale.ROOT), name);
        int asked = wanted.size();
        if (o.showMentions.on()) for (String name : new ArrayList<String>(o.mentionNames.values())) if (!expired(o.mentionUntil.get(name.toLowerCase())) && !wanted.containsKey(name.toLowerCase(java.util.Locale.ROOT))) wanted.put(name.toLowerCase(java.util.Locale.ROOT), name);
        int at = 0;
        for (String name : wanted.values()) {
            String mark = at++ < asked ? " [/ns]" : " [@]";
            Entry pe = o.pinEntry(name);
            boolean here = false;
            for (NetworkPlayerInfo info : list) {
                GameProfile gp = info.getGameProfile();
                if (name.equalsIgnoreCase(gp.getName()) || (gp.getId() != null && gp.getId().equals(pe.id))) here = true;
            }
            if (!here) { pinned.add(pe); pinnedMark.add(mark); pinnedName.add(pe.state == StatsService.PENDING || pe.state == StatsService.FAILED || pe.name == null || pe.name.isEmpty() ? name : pe.name); }
        }
        int listed = list.size(), n = listed + pinned.size();
        // the same columns, in the same order, as the panel's "Column: ..." switches
        Setting.Bool[] all = {o.cFkdr, o.cWlr, o.cBblr, o.cWs, o.cMfkdr, o.cMbblr, o.cFinals, o.cBeds, o.cWins, o.cFpl};
        int k = 0;
        for (Setting.Bool b : all) if (b.on()) k++;
        int[] col = new int[k], colW = new int[k];
        for (int i = 0, j = 0; i < all.length; i++) if (all[i].on()) { col[j] = i; colW[j] = f.getStringWidth(LABELS[i]); j++; }
        String[] star = new String[n], name = new String[n], hp = new String[n], tag = new String[n];
        String[][] cell = new String[n][k];
        int[][] cellC = new int[n][k];
        int[] starC = new int[n], tagC = new int[n];
        int starW = f.getStringWidth("Stars"), nameW = f.getStringWidth("Name"), hpW = objective == null ? 0 : f.getStringWidth("HP");
        for (int i = 0; i < n; i++) {
            NetworkPlayerInfo info = i < listed ? list.get(i) : null;
            GameProfile gp = info == null ? null : info.getGameProfile();
            name[i] = info == null ? pinnedName.get(i - listed) : info.getDisplayName() != null ? info.getDisplayName().getFormattedText() : net.minecraft.scoreboard.ScorePlayerTeam.formatPlayerName(info.getPlayerTeam(), gp.getName());
            Entry e = info == null ? pinned.get(i - listed) : gp.getId() == null ? null : lookup(gp.getId(), gp.getName());
            boolean nick = info == null ? e.state == StatsService.NICKED : gp.getId() != null && (gp.getId().version() == 1 || (e != null && e.state == StatsService.NICKED));
            star[i] = "-"; starC[i] = 0xFF8089A0; tag[i] = "";
            boolean ok = !nick && e != null && e.state == StatsService.OK;
            if (nick) { star[i] = "[NICK]"; starC[i] = 0xFFB07BFF; }
            else if (ok) { star[i] = "[" + e.star + "\u272b]"; starC[i] = starColor(e.star); }
            for (int j = 0; j < k; j++) {
                cell[i][j] = e == null || nick ? "-" : bedwarsCell(e, col[j], ok, e.state == StatsService.PENDING ? "..." : "-", 0xFF8089A0);
                cellC[i][j] = e == null || nick ? 0xFF8089A0 : cellColor;
                colW[j] = Math.max(colW[j], f.getStringWidth(cell[i][j]));
            }
            if (e != null && !e.tag.isEmpty()) { tag[i] = " [" + tagLabel(e.tag) + "]"; tagC[i] = tagColor(e.tag); }
            if (info == null) { tag[i] = pinnedMark.get(i - listed) + tag[i]; if (tagC[i] == 0) tagC[i] = pinnedMark.get(i - listed).equals(" [@]") ? 0xFFFFAA00 : 0xFF55FFFF; }
            if (objective != null) hp[i] = info == null ? "" : String.valueOf(sb.getValueFromObjective(gp.getName(), objective).getScorePoints());
            starW = Math.max(starW, f.getStringWidth(star[i])); nameW = Math.max(nameW, f.getStringWidth(name[i]) + f.getStringWidth(tag[i]));
            if (objective != null) hpW = Math.max(hpW, f.getStringWidth(hp[i]));
        }
        List<String> top = header == null ? new ArrayList<String>() : f.listFormattedStringToWidth(header.getFormattedText(), width - 50);
        List<String> bottom = footer == null ? new ArrayList<String>() : f.listFormattedStringToWidth(footer.getFormattedText(), width - 50);
        int gap = 8, w = 3 + starW + 4 + 9 + nameW + (objective == null ? 0 : gap + hpW) + 3;
        for (int j = 0; j < k; j++) w += gap + colW[j];
        for (String s : top) w = Math.max(w, f.getStringWidth(s) + 6);
        for (String s : bottom) w = Math.max(w, f.getStringWidth(s) + 6);
        int x0 = width / 2 - w / 2, y = 10, h = top.size() * 9 + 10 + n * 9 + (bottom.isEmpty() ? 0 : 1 + bottom.size() * 9) + 2;
        if (dev.lumen.Hooks.tabBlur()) dev.lumen.util.R.blur(x0 - 1, y - 1, w + 2, h, dev.lumen.Hooks.tabBlurStrength());
        net.minecraft.client.gui.Gui.drawRect(x0 - 1, y - 1, x0 + w + 1, y - 1 + h, 0x80000000);
        for (String s : top) { f.drawStringWithShadow(s, width / 2 - f.getStringWidth(s) / 2, y, 0xFFFFFFFF); y += 9; }
        int xs = x0 + 3 + starW, xn = xs + 4;
        int[] colX = new int[k]; // right edge of each column
        int edge = xn + 9 + nameW;
        for (int j = 0; j < k; j++) { edge += gap + colW[j]; colX[j] = edge; }
        int xh = edge + gap + hpW;
        f.drawStringWithShadow("Stars", xs - f.getStringWidth("Stars"), y, 0xFFFFFFFF); f.drawStringWithShadow("Name", xn + 9, y, 0xFFFFFFFF);
        for (int j = 0; j < k; j++) f.drawStringWithShadow(LABELS[col[j]], colX[j] - f.getStringWidth(LABELS[col[j]]), y, 0xFFFFFFFF);
        if (objective != null) f.drawStringWithShadow("HP", xh - f.getStringWidth("HP"), y, 0xFFFFFFFF);
        y += 10;
        for (int i = 0; i < n; i++) {
            NetworkPlayerInfo info = i < listed ? list.get(i) : null;
            net.minecraft.client.gui.Gui.drawRect(x0, y, x0 + w, y + 8, info == null ? 0x2055FFFF : 0x20FFFFFF);
            GlStateManager.color(1f, 1f, 1f, 1f); GlStateManager.enableAlpha(); GlStateManager.enableBlend();
            f.drawStringWithShadow(star[i], xs - f.getStringWidth(star[i]), y, starC[i]);
            mc.getTextureManager().bindTexture(info == null ? net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkinLegacy() : info.getLocationSkin());
            GlStateManager.color(1f, 1f, 1f, 1f);
            net.minecraft.client.gui.Gui.drawScaledCustomSizeModalRect(xn, y, 8f, 8f, 8, 8, 8, 8, 64f, 64f);
            net.minecraft.client.gui.Gui.drawScaledCustomSizeModalRect(xn, y, 40f, 8f, 8, 8, 8, 8, 64f, 64f);
            f.drawStringWithShadow(name[i], xn + 9, y, info != null && info.getGameType() == net.minecraft.world.WorldSettings.GameType.SPECTATOR ? 0x90FFFFFF : 0xFFFFFFFF);
            if (!tag[i].isEmpty()) f.drawStringWithShadow(tag[i], xn + 9 + f.getStringWidth(name[i]), y, tagC[i]);
            for (int j = 0; j < k; j++) f.drawStringWithShadow(cell[i][j], colX[j] - f.getStringWidth(cell[i][j]), y, cellC[i][j]);
            if (objective != null) f.drawStringWithShadow(hp[i], xh - f.getStringWidth(hp[i]), y, 0xFF55FF55);
            y += 9;
        }
        if (!bottom.isEmpty()) { y += 1; for (String s : bottom) { f.drawStringWithShadow(s, width / 2 - f.getStringWidth(s) / 2, y, 0xFFFFFFFF); y += 9; } }
        GlStateManager.color(1f, 1f, 1f, 1f);
        return true;
    }

    private static final int[] PRESTIGE = {0xFFAAAAAA, 0xFFFFFFFF, 0xFFFFAA00, 0xFF55FFFF, 0xFF00AA00, 0xFF00AAAA, 0xFFAA0000, 0xFFFF55FF, 0xFF5555FF, 0xFFAA00AA};
    private static int starColor(int star) { return star >= 1000 ? 0xFFFFE066 : PRESTIGE[Math.max(0, star / 100)]; }
    private static int ratioColor(double v, double scale) {
        v /= scale;
        return v < 1 ? 0xFFAAB2C5 : v < 2 ? 0xFFFFFFFF : v < 4 ? 0xFFFFD75E : v < 7 ? 0xFFFF9F43 : v < 10 ? 0xFFFF5A5A : 0xFFD46BFF;
    }
    private static void right(String s, float x, float y, int color) { Fnt.draw(s, x - Fnt.width(s, 7), y, 7, color); }

    private static String tagLabel(String tag) {
        String t = tag.toLowerCase();
        return t.contains("sniper") ? "SNIPER" : t.contains("cheater") ? "CHEAT" : t.equals("caution") ? "CAUTION" : t.equals("account") ? "ACCOUNT" : "INFO";
    }
    private static int tagColor(String tag) {
        String t = tag.toLowerCase();
        return t.contains("blatant") || t.contains("confirmed") || t.equals("sniper") ? 0xFFE5484D : t.contains("sniper") || t.contains("cheater") ? 0xFFF08A3C : t.equals("caution") ? 0xFFD9A21B : 0xFF5B6B8C;
    }

    public void draw(boolean editing) {
        List<Row> list = rows;
        if (editing && list.isEmpty()) list = sample();
        if (!showing(editing) || list.isEmpty()) return;
        float h = 18 + list.size() * ROW + (noSource ? 11 : 3), W = width();
        int ac = accent.get();
        if (background.on()) {
            R.roundRect(0, 0, W, h, 6, 0x78000000);
            R.gradient(4, 1, W - 8, 9, 0x14FFFFFF, 0x00FFFFFF);
        }
        int head = 0xFF8891A5, dim = 0xFF6F778A;
        Fnt.draw("TAG", 7, 4, 6, head);
        Fnt.draw(game == 1 ? "" : game == 2 ? "LVL" : "STAR", 40, 4, 6, head);
        Fnt.draw("PLAYER", 66, 4, 6, head);
        Setting.Bool[] cols = columns();
        String[] LABELS = labels(); int[] WIDTHS = widths();
        float[] cx = new float[cols.length];
        float x = LEFT;
        for (int i = 0; i < cols.length; i++) {
            if (!cols[i].on()) continue;
            x += WIDTHS[i]; cx[i] = x;
            Fnt.draw(LABELS[i], x - Fnt.width(LABELS[i], 6), 4, 6, head);
        }
        R.rect(6, 14, W - 12, 1, R.alpha(ac, 0.75f));

        float y = 17;
        for (Row r : list) {
            Entry e = r.e;
            if (r.teamStart) R.rect(6, y - 0.3f, W - 12, 0.5f, 0x38FFFFFF); // a faint line where the next team begins
            boolean nick = !r.named && e.id.version() != 4 || e.state == StatsService.NICKED;
            // every tag they have: one is written out, several stand side by side as initials
            List<String> chips = new ArrayList<String>(4); List<Integer> tints = new ArrayList<Integer>(4);
            String[] all = e.tags.length > 0 ? e.tags : e.tag.isEmpty() ? new String[0] : new String[]{e.tag};
            for (int pass = 0; pass < 2; pass++) { // snipers and cheaters first, the harmless notes last
                for (String t : all) {
                    if (StatsService.dangerous(t) != (pass == 0)) continue;
                    String l = tagLabel(t);
                    if (!chips.contains(l)) { chips.add(l); tints.add(tagColor(t)); }
                }
                if (pass == 0) {
                    if (nick) { chips.add("NICK"); tints.add(0xFF8E5BD9); }
                    for (String mk : r.marks) { chips.add(mk); tints.add("PIN".equals(mk) ? 0xFF3D7BE0 : "PARTY".equals(mk) ? 0xFF2FA36B : 0xFFC9457F); }
                }
            }
            // the chips sit on the middle of the row's capitals, and their letters on the middle of the chip
            if (chips.size() == 1) {
                R.roundRect(5, y + 1.25f, 31, 8, 4, tints.get(0));
                Fnt.centerB(chips.get(0), 20.5f, y + 2.8f, 5, 0xFFFFFFFF);
            } else if (chips.size() > 1) {
                int n = Math.min(chips.size(), 5);
                float cw = Math.min(8, (31 - (n - 1)) / (float) n), cx0 = 5;
                for (int k = 0; k < n; k++) {
                    R.roundRect(cx0, y + 1.25f, cw, 8, Math.min(4, cw / 2f), tints.get(k));
                    Fnt.centerB(chips.get(k).substring(0, 1), cx0 + cw / 2f, y + 2.8f, 5, 0xFFFFFFFF);
                    cx0 += cw + 1;
                }
            }
            String name = r.name + (e.realName != null ? " (" + e.realName + ")" : "");
            Fnt.draw(Fnt.fit(name, 7, 108), 66, y + 0.6f, 7, r.color);
            boolean ok = e.state == StatsService.OK;
            if (ok && game == 0) right(String.valueOf(e.star), 58, y + 0.6f, starColor(e.star));
            if (ok && game == 2) right(String.valueOf(e.sLevel), 58, y + 0.6f, starColor(e.sLevel * 20));
            String wait = e.state == StatsService.PENDING ? "..." : "-";
            for (int i = 0; i < cols.length; i++) {
                if (!cols[i].on()) continue;
                String v = wait; int c = dim;
                if (game == 1) {
                    if (ok) switch (i) {
                        case 0: v = String.format("%.2f", e.dWlr()); c = ratioColor(e.dWlr(), 0.5); break;
                        case 1: v = String.format("%.2f", e.dKdr()); c = ratioColor(e.dKdr(), 1); break;
                        case 2: v = e.dWs < 0 ? "?" : String.valueOf(e.dWs); c = e.dWs >= 10 ? 0xFFFF5A5A : e.dWs >= 4 ? 0xFFFFD75E : 0xFFAAB2C5; break;
                        case 3: v = e.dBestWs < 0 ? "?" : String.valueOf(e.dBestWs); c = e.dBestWs >= 30 ? 0xFFFF5A5A : e.dBestWs >= 10 ? 0xFFFFD75E : 0xFFAAB2C5; break;
                        case 4: v = count(e.dWins); c = e.dWins >= 5000 ? 0xFFFF5A5A : e.dWins >= 1000 ? 0xFFFFD75E : 0xFFDDE3F0; break;
                        case 5: v = count(e.dLosses); c = 0xFFDDE3F0; break;
                        default: v = count(e.dKills); c = 0xFFDDE3F0;
                    }
                } else if (game == 2) {
                    if (ok) switch (i) {
                        case 0: v = String.format("%.2f", e.sKdr()); c = ratioColor(e.sKdr(), 1); break;
                        case 1: v = String.format("%.2f", e.sWlr()); c = ratioColor(e.sWlr(), 0.12); break;
                        case 2: v = count(e.sWins); c = 0xFFDDE3F0; break;
                        case 3: v = count(e.sKills); c = 0xFFDDE3F0; break;
                        case 4: v = count(e.sDeaths); c = 0xFFDDE3F0; break;
                        default: v = count(e.sLosses); c = 0xFFDDE3F0;
                    }
                } else { v = bedwarsCell(e, i, ok, wait, dim); c = cellColor; }
                right(v, cx[i], y + 0.6f, c);
            }
            y += ROW;
        }
        if (noSource) Fnt.draw("No stats source: set a Hypixel API key in Settings or on the title screen.", 7, y + 2, 6, 0xFFFFB454);
    }

    /** Colour of the cell bedwarsCell() has just worked out. */
    private static int cellColor;

    /** One Bed Wars column of one player, the same for the panel and for the tab list. */
    private static String bedwarsCell(Entry e, int i, boolean ok, String wait, int dim) {
        String v = wait; int c = dim;
        if (i == 4 || i == 5) { // Urchin's, with or without Hypixel's
            double m = i == 4 ? e.mfkdr : e.mbblr;
            if (m >= 0) { v = String.format("%.2f", m); c = ratioColor(m, i == 4 ? 1 : 0.7); } else if (ok) v = "-";
        } else if (ok) {
            switch (i) {
                case 0: v = String.format("%.2f", e.fkdr); c = ratioColor(e.fkdr, 1); break;
                case 1: v = String.format("%.2f", e.wlr); c = ratioColor(e.wlr, 0.5); break;
                case 2: v = String.format("%.2f", e.bblr); c = ratioColor(e.bblr, 0.7); break;
                case 3: v = e.winstreak < 0 ? "?" : (e.winstreakGuess ? "~" : "") + e.winstreak; c = e.winstreak >= 10 ? 0xFFFF5A5A : e.winstreak >= 4 ? 0xFFFFD75E : 0xFFAAB2C5; break;
                case 6: v = count(e.finals); c = 0xFFDDE3F0; break;
                case 7: v = count(e.beds); c = 0xFFDDE3F0; break;
                case 8: v = count(e.wins); c = 0xFFDDE3F0; break;
                default: double f = e.finals / (double) Math.max(1, e.star); v = String.format("%.1f", f); c = ratioColor(f, 5);
            }
        }
        cellColor = c;
        return v;
    }

    private static String count(int n) { return n >= 100000 ? String.format("%.0fk", n / 1000.0) : n >= 10000 ? String.format("%.1fk", n / 1000.0) : String.valueOf(n); }

    private List<Row> sample() {
        List<Row> out = new ArrayList<Row>();
        Object[][] d = {{"Technoblade", 0xFFFF5555, 1247, 14.82, 9.1, 6.4, 37, "sniper"}, {"xNestorio", 0xFF5555FF, 612, 6.31, 3.2, 2.9, 8, ""},
                {"Noctua_User", 0xFF55FF55, 284, 2.47, 1.3, 1.6, 2, ""}, {"Steve", 0xFFFFFF55, 37, 0.62, 0.4, 0.5, 0, ""}};
        for (Object[] o : d) {
            Row r = new Row(); r.name = (String) o[0]; r.color = (Integer) o[1];
            Entry e = StatsService.sample(r.name, (Integer) o[2], (Double) o[3], (Double) o[4], (Double) o[5], (Integer) o[6], (String) o[7]);
            r.e = e; out.add(r);
        }
        return out;
    }
}
