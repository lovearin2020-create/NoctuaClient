package dev.lumen.mods;

import dev.lumen.core.Category;
import dev.lumen.core.Ko;
import dev.lumen.core.Module;
import dev.lumen.core.Setting;
import dev.lumen.util.Bw;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import dev.lumen.util.Util;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Bed Wars: while a teammate is dead and on their way back, what the generator makes is not shared with them.
 * This says so while you are standing at your generator, counts down to their return, and says when it is over.
 * It only reads the kill messages in chat and the team colours the server already shows.
 */
public class SplitTracker extends Module {
    private static final Pattern NAME = Pattern.compile("\\w{1,16}");
    private static final String[][] SOUNDS = { // setting, the alert, its pitch, the all-clear, its pitch
            {"Villager", "mob.villager.no", "1.0", "mob.villager.yes", "1.0"},
            {"Anvil", "random.anvil_land", "1.3", "random.orb", "1.0"},
            {"Ding", "random.successful_hit", "0.7", "random.successful_hit", "1.3"},
            {"Orb", "random.orb", "0.6", "random.orb", "1.4"}};

    private final Setting.Mode alert = mode("Alert", "Title", "Title", "Banner", "Sound Only");
    private final Setting.Mode sound = mode("Sound", "Villager", "Villager", "Anvil", "Ding", "Orb", "Off");
    private final Setting.Bool onlyNear = bool("Only Near Your Generator", true);
    private final Setting.Num range = num("Generator Range (blocks)", 15, 4, 30, 1);
    private final Setting.Bool allClear = bool("Say When They Are Back", true);
    private final Setting.Num respawn = num("Respawn Time (seconds)", 5, 1, 10, 0.5);
    private final Setting.Col color = col("Text Color", 0xFFFF5A5A);

    /** Teammates on their way back, and when each of them returns. */
    private final Map<String, Long> away = new LinkedHashMap<String, Long>();
    /** Where the game put you when it started: your base, with your generator next to it. */
    private double[] base;
    private long shownSince, clearAt, ownBackAt, baseAt;
    /** Everyone seen on your team this game: a dead teammate may be moved off the team until they are back. */
    private final java.util.Set<String> mates = new java.util.HashSet<String>();
    private boolean shown, near;

    public SplitTracker() { super("Split Tracker", "Bed Wars: says not to take resources while a teammate is respawning.", Category.HYPIXEL); }

    private void reset(boolean game) { away.clear(); shown = false; clearAt = 0; ownBackAt = 0; if (game) { base = null; baseAt = 0; mates.clear(); } }
    /** Whether the sidebar is the one of a running game (it lists the teams), not of the waiting lobby. */
    private boolean running;
    private static final Pattern TEAM_LINE = Pattern.compile("^[A-Z] (Red|Blue|Green|Yellow|Aqua|White|Pink|Gray):.*");
    private static boolean teamsListed() { for (String l : Bw.sidebar()) if (TEAM_LINE.matcher(l).matches()) return true; return false; }

    @SubscribeEvent
    public void onWorld(WorldEvent.Load e) { reset(false); } // the base is forgotten when the sidebar stops being a game's, not here

    /** Who a kill message says died, or null when the line is not one. A final kill counts too: see {@link #isFinal}. */
    public static String victim(String msg) {
        if (msg == null || msg.startsWith(" ") || Bw.playerChat(msg) || msg.startsWith("BED DESTRUCTION")) return null;
        String body = isFinal(msg) ? msg.substring(0, msg.length() - 11).trim() : msg;
        if (!body.endsWith(".")) return null;
        if (body.contains(" joined") || body.contains(" quit") || body.contains("connected") || body.contains(" purchased ") || body.contains(" has ")) return null;
        int sp = body.indexOf(' ');
        if (sp <= 0) return null;
        String who = body.substring(0, sp);
        return NAME.matcher(who).matches() ? who : null;
    }
    public static boolean isFinal(String msg) { return msg != null && msg.endsWith("FINAL KILL!"); }

    private static ScorePlayerTeam teamOf(String name) {
        if (mc.theWorld == null || name == null || name.isEmpty()) return null;
        Scoreboard sb = mc.theWorld.getScoreboard();
        return sb == null ? null : sb.getPlayersTeam(name);
    }
    private static ScorePlayerTeam myTeam() {
        ScorePlayerTeam t = teamOf(mc.thePlayer.getName());
        return t != null ? t : teamOf(dev.lumen.util.NickWatch.nick());
    }
    private static boolean me(String name) { return name.equalsIgnoreCase(mc.thePlayer.getName()) || name.equalsIgnoreCase(dev.lumen.util.NickWatch.nick()); }

    /** The colour the name is written in on this line, from the colour code in front of it. */
    private static char colourOn(String formatted, String name) {
        int at = formatted.indexOf(name);
        for (int i = at - 2; i >= 0; i--) {
            if (formatted.charAt(i) != '§') continue;
            char c = Character.toLowerCase(formatted.charAt(i + 1));
            if (Bw.CODES.indexOf(c) >= 0) return c;
            if (c == 'r' || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')) return 0;
        }
        return 0;
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e.type == 2 || mc.thePlayer == null || !Util.onHypixel() || !Bw.inBedWars()) return;
        String msg = Util.strip(e.message.getUnformattedText()).trim();
        if (msg.contains(Bw.START)) { reset(true); baseAt = System.currentTimeMillis() + 3000; return; } // the move to your base comes with this line, not before it
        if (msg.equals("You have respawned!")) { baseAt = System.currentTimeMillis() + 500; ownBackAt = 0; return; } // you always come back at your own base
        String who = victim(msg);
        if (who == null) return;
        long back = System.currentTimeMillis() + (long) (respawn.value * 1000);
        if (me(who)) { if (!isFinal(msg)) ownBackAt = back; return; }
        ScorePlayerTeam mine = myTeam(), theirs = teamOf(who);
        boolean mate = mates.contains(who.toLowerCase())
                || mine != null && theirs != null && (mine == theirs || mine.getRegisteredName().equals(theirs.getRegisteredName()))
                || mine != null && Bw.colour(mine) != 0 && Bw.colour(mine) == colourOn(e.message.getFormattedText(), who);
        if (!mate) return;
        if (isFinal(msg)) { away.remove(who); return; } // not coming back: nobody to share with
        away.put(who, back);
    }

    private boolean atGenerator() {
        if (!onlyNear.on() || baseAt > 0) return true;
        double r = range.value;
        // only ever your own base: resources lying about would also be true of every other team's generator
        if (base != null) return mc.thePlayer.getDistanceSq(base[0], base[1], base[2]) <= r * r;
        return false;
    }

    private void play(boolean warning) {
        for (String[] s : SOUNDS) if (sound.is(s[0])) mc.thePlayer.playSound(warning ? s[1] : s[3], 1f, Float.parseFloat(warning ? s[2] : s[4]));
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (mc.thePlayer == null || mc.theWorld == null) { reset(false); return; }
        long now = System.currentTimeMillis();
        if (mc.thePlayer.ticksExisted % 10 == 0) {
            boolean now2 = Bw.inBedWars() && teamsListed();
            if (now2 && !running && base == null && baseAt == 0) baseAt = now + 3000; // the game began without its opening line being seen
            if (!now2 && running) { base = null; baseAt = 0; mates.clear(); away.clear(); }
            running = now2;
        }
        if (baseAt > 0 && now >= baseAt) { baseAt = 0; base = new double[]{mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ}; }
        if (mc.thePlayer.ticksExisted % 20 == 0) {
            ScorePlayerTeam mine = myTeam();
            if (mine != null && baseAt == 0 && Bw.colour(mine) != 0) for (String n : mine.getMembershipCollection()) if (!me(n)) mates.add(n.toLowerCase());
        }
        for (Iterator<Map.Entry<String, Long>> i = away.entrySet().iterator(); i.hasNext(); ) if (i.next().getValue() <= now) i.remove();
        boolean alive = now >= ownBackAt; // dead yourself: you are not picking anything up
        near = !away.isEmpty() && alive && atGenerator();
        if (near && !shown) { shown = true; shownSince = now; play(true); }
        if (away.isEmpty() && shown) {
            shown = false;
            if (allClear.on() && alive && atGenerator()) { clearAt = now; play(false); }
        }
    }

    private String detail(long now) {
        long latest = 0; String one = "";
        for (Map.Entry<String, Long> a : away.entrySet()) if (a.getValue() > latest) { latest = a.getValue(); one = a.getKey(); }
        int secs = (int) Math.max(1, Math.ceil((latest - now) / 1000.0));
        return away.size() == 1 ? one + " " + Ko.of("is back in") + " " + secs + Ko.of("s")
                : away.size() + " " + Ko.of("teammates are respawning") + " (" + secs + Ko.of("s") + ")";
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post e) {
        if (e.type != RenderGameOverlayEvent.ElementType.TEXT || mc.thePlayer == null || alert.is("Sound Only")) return;
        long now = System.currentTimeMillis();
        boolean warning = near && !away.isEmpty(), clear = !warning && clearAt > 0 && now - clearAt < 1600;
        if (!warning && !clear) return;
        float cx = e.resolution.getScaledWidth() / 2f;
        long age = warning ? now - shownSince : now - clearAt;
        float a = age < 150 ? age / 150f : clear && age > 1200 ? Math.max(0f, (1600 - age) / 400f) : 1f;
        String head = Ko.of(warning ? "DON'T TAKE RESOURCES" : "OK TO TAKE RESOURCES"), sub = warning ? detail(now) : "";
        int tint = warning ? color.get() : 0xFF4ADE80;
        if (alert.is("Banner")) {
            String line = sub.isEmpty() ? head : head + "  -  " + sub;
            float w = Fnt.widthB(line, 8) + 16, y = 26;
            R.roundRect(cx - w / 2f, y, w, 15, 5, R.alpha(0xFF101218, 0.78f * a));
            R.roundRect(cx - w / 2f, y, 2.5f, 15, 1.2f, R.alpha(tint, a));
            Fnt.centerB(line, cx + 1, y + 4, 8, R.alpha(0xFFFFFFFF, a));
        } else {
            float y = e.resolution.getScaledHeight() * 0.20f;
            float pulse = warning ? 0.78f + 0.22f * (float) Math.abs(Math.sin(age / 200.0)) : 1f;
            Fnt.centerB(head, cx + 0.6f, y + 0.6f, 16, R.alpha(0xFF000000, 0.55f * a));
            Fnt.centerB(head, cx, y, 16, R.alpha(tint, a * pulse));
            if (!sub.isEmpty()) {
                Fnt.center(sub, cx + 0.5f, y + 18.5f, 9, R.alpha(0xFF000000, 0.5f * a));
                Fnt.center(sub, cx, y + 18, 9, R.alpha(0xFFFFFFFF, 0.9f * a));
            }
        }
        R.reset();
    }
}
