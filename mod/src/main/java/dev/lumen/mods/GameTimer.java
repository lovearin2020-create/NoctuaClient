package dev.lumen.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.lumen.core.Client;
import dev.lumen.core.Config;
import dev.lumen.core.HudModule;
import dev.lumen.core.Setting;
import dev.lumen.util.Bw;
import dev.lumen.util.R;
import dev.lumen.util.Util;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ChatComponentText;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bed Wars: how long a game took, from the start line to the result title. It can say so in chat when the game
 * ends, show a running clock, or both, and it remembers the last and the fastest time for every mode.
 */
public class GameTimer extends HudModule {
    public static GameTimer INSTANCE;

    /** What is kept for one mode. Times are in milliseconds; best is the fastest win, 0 before the first one. */
    public static final class Record { public long last, best; public boolean lastWon; public int games; }

    private final Setting.Mode output = mode("Show", "Chat At End", "Chat At End", "Display", "Both");
    private final Setting.Bool showRecord = bool("Record On Display", true);
    private final Setting.Bool background = bool("Background", true);
    private final Setting.Col color = col("Text Color", 0xFFFFFFFF);

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private Map<String, Record> records;
    private boolean running;
    private long startMs, shownMs, shownUntil;
    private String mode = "", seenMode = "";
    private int ticks;

    public GameTimer() { super("Game Timer", "Bed Wars: how long the game took, with a record for every mode.", dev.lumen.core.Category.HYPIXEL, START, 4, CENTER, -40); INSTANCE = this; }

    // ---- records ----

    private static File file() { return new File(Config.dir(), "gametimer.json"); }

    private Map<String, Record> records() {
        if (records != null) return records;
        records = new LinkedHashMap<String, Record>();
        File f = file();
        if (f.isFile()) {
            try {
                Reader r = new InputStreamReader(new FileInputStream(f), "UTF-8");
                Map<String, Record> read = GSON.fromJson(r, new TypeToken<LinkedHashMap<String, Record>>() {}.getType());
                r.close();
                if (read != null) for (Map.Entry<String, Record> e : read.entrySet()) if (e.getValue() != null) records.put(e.getKey(), e.getValue());
            } catch (Throwable ignored) {}
        }
        return records;
    }

    private void save() {
        try {
            Writer w = new OutputStreamWriter(new FileOutputStream(file()), "UTF-8");
            GSON.toJson(records(), w);
            w.close();
        } catch (Throwable ignored) {}
    }

    /** 754000 -> "12:34"; an hour or more -> "1:02:03". */
    public static String clock(long ms) {
        long s = Math.max(0, ms) / 1000;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }

    /** The mode from team sizes: how many colours there are and how many players the fullest one has. */
    public static String modeFor(int teams, int largest) {
        return largest <= 1 ? "Solo" : largest == 2 ? "Doubles" : largest == 3 ? "3v3v3v3" : teams <= 2 ? "4v4" : "4v4v4v4";
    }

    private String guessMode() {
        int[] count = new int[Bw.CODES.length()];
        int teams = 0, largest = 0;
        if (mc.getNetHandler() != null) for (NetworkPlayerInfo info : new ArrayList<NetworkPlayerInfo>(mc.getNetHandler().getPlayerInfoMap())) {
            int i = Bw.CODES.indexOf(Bw.colour(info.getPlayerTeam()));
            if (i < 0) continue;
            if (count[i]++ == 0) teams++;
            largest = Math.max(largest, count[i]);
        }
        return teams == 0 ? "" : modeFor(teams, largest);
    }

    // ---- the game ----

    @SubscribeEvent
    public void onWorld(WorldEvent.Load e) { running = false; seenMode = ""; shownUntil = 0; }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || running || mc.theWorld == null || ++ticks % 20 != 0 || !Util.onHypixel()) return;
        // The waiting lobby names the mode on its sidebar; that is more exact than counting teams.
        for (String l : Bw.sidebar()) if (l.startsWith("Mode: ") && l.length() > 6) seenMode = l.substring(6).trim();
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e.type == 2 || !Util.onHypixel()) return;
        String msg = Util.strip(e.message.getUnformattedText());
        if (Bw.playerChat(msg) || !msg.contains(Bw.START)) return;
        running = true;
        startMs = System.currentTimeMillis();
        shownUntil = 0;
        mode = !seenMode.isEmpty() ? seenMode : guessMode();
        if (mode.isEmpty()) mode = "Game";
    }

    /** Called for every title the server shows; the result title ends the game. */
    public void onTitle(String title) {
        if (!running || title == null || !Util.onHypixel()) return;
        String t = Util.strip(title).trim();
        boolean won = t.equals("VICTORY!");
        if (!won && !t.equals("GAME OVER!") && !t.equals("DEFEAT!") && !t.equals("GAME END")) return;
        finish(System.currentTimeMillis() - startMs, won);
    }

    /** Ends the game: updates the mode's record and reports it. Returns the chat line (also when it is not shown). */
    public String finish(long took, boolean won) {
        running = false;
        shownMs = took;
        shownUntil = System.currentTimeMillis() + 20000;
        String key = "Bed Wars " + mode;
        Record r = records().get(key);
        if (r == null) { r = new Record(); records().put(key, r); }
        long before = r.best;
        boolean fresh = won && (before == 0 || took < before);
        r.last = took; r.lastWon = won; r.games++;
        if (fresh) r.best = took;
        save();
        boolean ko = Client.language.index == 1;
        String line = "\u00a78[\u00a7bNoctua\u00a78] \u00a7f" + key + " \u00a78- " + (won ? "\u00a7a" + (ko ? "\uc2b9\ub9ac" : "Victory") : "\u00a7c" + (ko ? "\ud328\ubc30" : "Defeat"))
                + " \u00a77" + (ko ? "\uac8c\uc784 \uc2dc\uac04 " : "in ") + "\u00a7f" + clock(took) + " \u00a78(" + took / 1000 + (ko ? "\ucd08" : "s") + ")"
                + (fresh ? " \u00a7e" + (ko ? "\uc2e0\uae30\ub85d!" : "New record!") + (before > 0 ? " \u00a78(" + (ko ? "\uc774\uc804 " : "was ") + clock(before) + ")" : "")
                         : r.best > 0 ? " \u00a78| \u00a77" + (ko ? "\ucd5c\uace0 \uae30\ub85d " : "Record ") + "\u00a7f" + clock(r.best) : "");
        if (!output.is("Display") && mc.thePlayer != null) mc.thePlayer.addChatMessage(new ChatComponentText(line));
        return line;
    }

    /** One chat line per mode: the last game and the fastest win. */
    public List<String> report() {
        boolean ko = Client.language.index == 1;
        List<String> out = new ArrayList<String>();
        for (Map.Entry<String, Record> e : records().entrySet()) {
            Record r = e.getValue();
            out.add("\u00a7f" + e.getKey() + " \u00a78| \u00a77" + (ko ? "\ucd5c\uadfc " : "Last ") + (r.lastWon ? "\u00a7a" : "\u00a7c") + clock(r.last)
                    + " \u00a78| \u00a77" + (ko ? "\ucd5c\uace0 \uae30\ub85d " : "Record ") + "\u00a7f" + (r.best > 0 ? clock(r.best) : "-")
                    + " \u00a78| \u00a77" + r.games + (ko ? "\ud310" : r.games == 1 ? " game" : " games"));
        }
        return out;
    }

    /** /ntimer: the records; /ntimer reset: forget them. */
    public static final class Command extends net.minecraft.command.CommandBase {
        public String getCommandName() { return "ntimer"; }
        public List<String> getCommandAliases() { return java.util.Arrays.asList("nt"); }
        public String getCommandUsage(net.minecraft.command.ICommandSender s) { return "/ntimer | reset"; }
        public int getRequiredPermissionLevel() { return 0; }
        public boolean canCommandSenderUseCommand(net.minecraft.command.ICommandSender s) { return true; }
        public void processCommand(net.minecraft.command.ICommandSender s, String[] a) {
            GameTimer g = INSTANCE;
            if (g == null) return;
            String tag = "\u00a78[\u00a7bNoctua\u00a78] ";
            if (a.length == 1 && a[0].equalsIgnoreCase("reset")) {
                g.records().clear(); g.save();
                s.addChatMessage(new ChatComponentText(dev.lumen.core.Ko.ui(tag + "\u00a77Game Timer records cleared.")));
                return;
            }
            List<String> lines = g.report();
            if (lines.isEmpty()) { s.addChatMessage(new ChatComponentText(dev.lumen.core.Ko.ui(tag + "\u00a77No finished game yet. Records appear after a Bed Wars game ends."))); return; }
            for (String l : lines) s.addChatMessage(new ChatComponentText(tag + l));
        }
    }

    // ---- the display ----

    private boolean frozen() { return !running && System.currentTimeMillis() < shownUntil; }
    private long best() { Record r = records().get("Bed Wars " + mode); return r == null ? 0 : r.best; }
    private boolean second(boolean editing) { return showRecord.on() && (editing || best() > 0); }

    protected boolean showing(boolean editing) { return editing || (!output.is("Chat At End") && (running || frozen())); }

    public float width() { return 62; }
    public float height() { return showRecord.on() ? 25 : 14; }

    public void draw(boolean editing) {
        boolean live = running || frozen();
        if (!live && !editing) return;
        boolean two = second(editing);
        float h = two ? 25 : 14;
        if (background.on()) box(0, 0, width(), h);
        long ms = running ? System.currentTimeMillis() - startMs : frozen() ? shownMs : 754000;
        String s = clock(ms);
        R.mcText(s, (width() - mc.fontRendererObj.getStringWidth(s)) / 2f, 3, frozen() ? 0xFF4ADE80 : color.get(), true);
        if (two) {
            String b = "\u00a77" + (Client.language.index == 1 ? "\uae30\ub85d " : "PB ") + "\u00a7f" + clock(live && best() > 0 ? best() : 612000);
            R.mcText(b, (width() - mc.fontRendererObj.getStringWidth(b)) / 2f, 14, 0xFFFFFFFF, true);
        }
    }
}
