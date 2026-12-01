package dev.lumen.stats;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One player's Hypixel numbers for the detail window: Bed Wars, SkyWars, UHC and Duels, each split by mode. */
public final class Profile {
    public static final int GOOD = 0, BAD = 1, RATIO = 2, PLAIN = 3;
    public static final class Tile { public final String label, value; public final int kind; Tile(String l, String v, int k) { label = l; value = v; kind = k; } }
    public static final class Mode {
        public final String name;
        public final List<Tile> tiles = new ArrayList<Tile>();
        /** Shown in place of the numbers while they are fetched, or when there are none. */
        public volatile String message;
        Mode(String n) { name = n; }
    }
    public static final class Game {
        public final String title;
        public String level = "", note = "";
        public int levelColor = 0xFFFFFFFF;
        /** 0..1 towards the next level, or -1 when the game has no such bar. */
        public float progress = -1f;
        public String progressText = "";
        public final List<Mode> modes = new ArrayList<Mode>();
        Game(String t) { title = t; }
    }

    public String name = "", uuid = "", rank = "";
    public int rankColor = 0xFFAAAAAA;
    public double networkLevel;
    public final List<Game> games = new ArrayList<Game>();

    private static JsonObject obj(JsonObject o, String k) { JsonElement e = o == null ? null : o.get(k); return e != null && e.isJsonObject() ? e.getAsJsonObject() : null; }
    private static double num(JsonObject o, String k) { try { return o.get(k).getAsDouble(); } catch (Throwable t) { return 0; } }
    private static String str(JsonObject o, String k) { try { return o.get(k).getAsString(); } catch (Throwable t) { return ""; } }
    private static String n(double v) { return String.format(Locale.US, "%,d", (long) v); }
    private static String ratio(double a, double b) { return String.format(Locale.US, "%.2f", a / Math.max(1, b)); }
    private static String big(double v) { return v >= 1e6 ? String.format(Locale.US, "%.2fM", v / 1e6) : n(v); }

    private static void trio(Mode m, String a, double x, String b, double y, String r) {
        m.tiles.add(new Tile(a, n(x), GOOD)); m.tiles.add(new Tile(b, n(y), BAD)); m.tiles.add(new Tile(r, ratio(x, y), RATIO));
    }

    public static Profile of(JsonObject player, String uuid, String name) {
        Profile p = new Profile();
        p.uuid = uuid;
        String shown = str(player, "displayname");
        p.name = shown.isEmpty() ? name : shown;
        rank(p, player);
        p.networkLevel = Math.max(1, Math.sqrt(2 * num(player, "networkExp") + 30625) / 50 - 2.5);
        JsonObject stats = obj(player, "stats"), ach = obj(player, "achievements");
        p.games.add(bedwars(obj(stats, "Bedwars"), ach));
        p.games.add(skywars(obj(stats, "SkyWars")));
        p.games.add(uhc(obj(stats, "UHC")));
        p.games.add(duels(obj(stats, "Duels")));
        return p;
    }

    private static void rank(Profile p, JsonObject o) {
        String special = str(o, "rank"), monthly = str(o, "monthlyPackageRank"), pkg = str(o, "newPackageRank");
        if (pkg.isEmpty()) pkg = str(o, "packageRank");
        if (special.equals("YOUTUBER")) { p.rank = "[YOUTUBE]"; p.rankColor = 0xFFFF5555; }
        else if (!special.isEmpty() && !special.equals("NORMAL")) { p.rank = "[" + special.replace('_', ' ') + "]"; p.rankColor = 0xFFFF5555; }
        else if (monthly.equals("SUPERSTAR")) { p.rank = "[MVP++]"; p.rankColor = 0xFFFFAA00; }
        else if (pkg.equals("MVP_PLUS")) { p.rank = "[MVP+]"; p.rankColor = 0xFF55FFFF; }
        else if (pkg.equals("MVP")) { p.rank = "[MVP]"; p.rankColor = 0xFF55FFFF; }
        else if (pkg.equals("VIP_PLUS")) { p.rank = "[VIP+]"; p.rankColor = 0xFF55FF55; }
        else if (pkg.equals("VIP")) { p.rank = "[VIP]"; p.rankColor = 0xFF55FF55; }
    }

    /** Colour of a Bed Wars star count, by prestige (every 100 levels). */
    public static int starColor(int star) {
        int[] c = {0xFFAAAAAA, 0xFFFFFFFF, 0xFFFFAA00, 0xFF55FFFF, 0xFF00AA00, 0xFF00AAAA, 0xFFAA0000, 0xFFFF55FF, 0xFF5555FF, 0xFFAA00AA};
        return star >= 1000 ? 0xFFFFD84D : c[Math.max(0, Math.min(9, star / 100))];
    }

    private static Game bedwars(JsonObject bw, JsonObject ach) {
        Game g = new Game("Bed Wars");
        int star = (int) num(ach, "bedwars_level");
        g.level = star + " Stars"; g.levelColor = starColor(star);
        // Each prestige is 487,000 experience: the first four levels cost 500, 1000, 2000 and 3500, the other 96 cost 5000.
        double xp = num(bw, "Experience") % 487000;
        int[] first = {500, 1000, 2000, 3500};
        double need = 5000;
        for (int f : first) { if (xp < f) { need = f; break; } xp -= f; need = 5000; }
        if (need == 5000) xp %= 5000;
        g.progress = (float) (xp / need); g.progressText = n(xp) + " / " + n(need) + " XP";
        int ws = bw != null && bw.has("winstreak") ? (int) num(bw, "winstreak") : -1;
        g.note = (ws >= 0 ? "Winstreak " + n(ws) + "   " : "") + "Tokens " + big(num(bw, "coins"));
        String[][] modes = {{"Overall", ""}, {"Solo", "eight_one_"}, {"Doubles", "eight_two_"}, {"3v3v3v3", "four_three_"}, {"4v4v4v4", "four_four_"}, {"4v4", "two_four_"}};
        for (String[] md : modes) {
            Mode m = new Mode(md[0]); String k = md[1];
            trio(m, "Wins", num(bw, k + "wins_bedwars"), "Losses", num(bw, k + "losses_bedwars"), "WLR");
            trio(m, "Final Kills", num(bw, k + "final_kills_bedwars"), "Final Deaths", num(bw, k + "final_deaths_bedwars"), "FKDR");
            trio(m, "Kills", num(bw, k + "kills_bedwars"), "Deaths", num(bw, k + "deaths_bedwars"), "KDR");
            trio(m, "Beds Broken", num(bw, k + "beds_broken_bedwars"), "Beds Lost", num(bw, k + "beds_lost_bedwars"), "BBLR");
            g.modes.add(m);
        }
        Mode monthly = new Mode("Monthly");
        monthly.message = "Loading...";
        g.modes.add(monthly);
        return g;
    }

    /** Fills Bed Wars' Monthly mode with what changed over the last month, or with the reason there is nothing to show. */
    public void monthly(JsonObject d, String problem) {
        List<Mode> modes = games.get(0).modes;
        Mode m = modes.get(modes.size() - 1);
        if (d == null) { m.message = problem; return; }
        Mode f = new Mode("Monthly");
        trio(f, "Wins", num(d, "wins_bedwars"), "Losses", num(d, "losses_bedwars"), "WLR");
        trio(f, "Final Kills", num(d, "final_kills_bedwars"), "Final Deaths", num(d, "final_deaths_bedwars"), "FKDR");
        trio(f, "Kills", num(d, "kills_bedwars"), "Deaths", num(d, "deaths_bedwars"), "KDR");
        trio(f, "Beds Broken", num(d, "beds_broken_bedwars"), "Beds Lost", num(d, "beds_lost_bedwars"), "BBLR");
        f.tiles.add(new Tile("Games Played", n(num(d, "wins_bedwars") + num(d, "losses_bedwars")), PLAIN));
        f.tiles.add(new Tile("Stars Gained", String.format(Locale.US, "%.2f", num(d, "Experience") / 4870.0), PLAIN));
        f.tiles.add(new Tile("Finals / Game", ratio(num(d, "final_kills_bedwars"), num(d, "wins_bedwars") + num(d, "losses_bedwars")), RATIO));
        m.tiles.addAll(f.tiles);
        m.message = null;
    }

    private static Game skywars(JsonObject sw) {
        Game g = new Game("SkyWars");
        String lvl = str(sw, "levelFormatted").replaceAll("§.", "").replaceAll("[^0-9]", "");
        g.level = "Level " + (lvl.isEmpty() ? "0" : lvl); g.levelColor = 0xFF55FFFF;
        g.note = "Coins " + big(num(sw, "coins")) + "   Souls " + n(num(sw, "souls")) + "   Heads " + n(num(sw, "heads"));
        String[][] modes = {{"Overall", ""}, {"Solo", "_solo"}, {"Solo Normal", "_solo_normal"}, {"Solo Insane", "_solo_insane"}, {"Doubles", "_team"}, {"Doubles Normal", "_team_normal"}, {"Doubles Insane", "_team_insane"}, {"Mega", "_mega"}};
        for (String[] md : modes) {
            Mode m = new Mode(md[0]); String k = md[1];
            trio(m, "Wins", num(sw, "wins" + k), "Losses", num(sw, "losses" + k), "WLR");
            trio(m, "Kills", num(sw, "kills" + k), "Deaths", num(sw, "deaths" + k), "KDR");
            if (k.isEmpty()) {
                m.tiles.add(new Tile("Assists", n(num(sw, "assists")), PLAIN));
                m.tiles.add(new Tile("Games", n(num(sw, "games_played_skywars")), PLAIN));
                double shot = num(sw, "arrows_shot");
                m.tiles.add(new Tile("Bow Accuracy", shot > 0 ? String.format(Locale.US, "%.1f%%", 100 * num(sw, "arrows_hit") / shot) : "-", PLAIN));
            }
            g.modes.add(m);
        }
        return g;
    }

    private static Game uhc(JsonObject u) {
        Game g = new Game("UHC");
        double score = num(u, "score");
        int[] at = {0, 10, 60, 210, 460, 960, 1710, 2710, 5210, 10210, 13210, 16210, 19210, 22210, 25210};
        int star = 1;
        for (int i = 0; i < at.length; i++) if (score >= at[i]) star = i + 1;
        g.level = star + " Stars"; g.levelColor = 0xFFFFD84D;
        if (star < at.length) { g.progress = (float) ((score - at[star - 1]) / (at[star] - at[star - 1])); g.progressText = n(score) + " / " + n(at[star]) + " Score"; }
        else g.progressText = n(score) + " Score";
        g.note = "Coins " + big(num(u, "coins"));
        String[][] modes = {{"Teams", ""}, {"Solo", "_solo"}, {"Red vs Blue", "_red_vs_blue"}, {"No Diamonds", "_no_diamonds"}, {"Brawl", "_brawl"}, {"Solo Brawl", "_solo_brawl"}, {"Duo Brawl", "_duo_brawl"}, {"Vanilla Doubles", "_vanilla_doubles"}};
        double tw = 0, tk = 0, td = 0, th = 0;
        List<Mode> list = new ArrayList<Mode>();
        for (String[] md : modes) {
            String k = md[1];
            double w = num(u, "wins" + k), ki = num(u, "kills" + k), d = num(u, "deaths" + k), h = num(u, "heads_eaten" + k);
            tw += w; tk += ki; td += d; th += h;
            list.add(uhcMode(md[0], w, ki, d, h));
        }
        g.modes.add(uhcMode("Overall", tw, tk, td, th));
        g.modes.addAll(list);
        return g;
    }

    private static Mode uhcMode(String name, double w, double k, double d, double h) {
        Mode m = new Mode(name);
        trio(m, "Kills", k, "Deaths", d, "KDR");
        m.tiles.add(new Tile("Wins", n(w), GOOD));
        m.tiles.add(new Tile("Heads Eaten", n(h), PLAIN));
        m.tiles.add(new Tile("Kills / Win", ratio(k, w), RATIO));
        return m;
    }

    private static Game duels(JsonObject d) {
        Game g = new Game("Duels");
        double wins = num(d, "wins");
        String[] titles = {"Rookie", "Iron", "Gold", "Diamond", "Master", "Legend", "Grandmaster", "Godlike", "Celestial", "Divine", "Ascended"};
        int[] need = {100, 200, 500, 1000, 2000, 4000, 10000, 20000, 50000, 100000, 200000};
        int[] cols = {0xFFAAAAAA, 0xFFFFFFFF, 0xFFFFAA00, 0xFF00AAAA, 0xFF00AA00, 0xFFAA0000, 0xFFFFFF55, 0xFFAA00AA, 0xFF55FFFF, 0xFFFF55FF, 0xFFFF5555};
        int t = -1;
        for (int i = 0; i < need.length; i++) if (wins >= need[i]) t = i;
        g.level = t < 0 ? "No Title" : titles[t]; g.levelColor = t < 0 ? 0xFFAAAAAA : cols[t];
        if (t + 1 < need.length) { double from = t < 0 ? 0 : need[t]; g.progress = (float) ((wins - from) / (need[t + 1] - from)); g.progressText = n(wins) + " / " + n(need[t + 1]) + " Wins"; }
        g.note = "Tokens " + big(num(d, "coins"));
        String[][] modes = {{"Overall", "", ""}, {"UHC", "uhc_duel_", "uhc"}, {"SkyWars", "sw_duel_", "sw"}, {"Classic", "classic_duel_", "classic"}, {"Bridge", "bridge_duel_", "bridge"}, {"Sumo", "sumo_duel_", "sumo"},
                {"OP", "op_duel_", "op"}, {"Combo", "combo_duel_", "combo"}, {"Bow", "bow_duel_", "bow"}, {"Boxing", "boxing_duel_", "boxing"}, {"NoDebuff", "potion_duel_", "no_debuff"}, {"Blitz", "blitz_duel_", "blitz"}, {"Mega Walls", "mw_duel_", "mega_walls"}};
        for (String[] md : modes) {
            Mode m = new Mode(md[0]); String k = md[1];
            trio(m, "Wins", num(d, k + "wins"), "Losses", num(d, k + "losses"), "WLR");
            double kills = md[0].equals("Bridge") ? num(d, k + "bridge_kills") : num(d, k + "kills"), deaths = md[0].equals("Bridge") ? num(d, k + "bridge_deaths") : num(d, k + "deaths");
            trio(m, "Kills", kills, "Deaths", deaths, "KDR");
            String cur = k.isEmpty() ? "current_winstreak" : "current_winstreak_mode_" + md[1].substring(0, md[1].length() - 1);
            String best = k.isEmpty() ? "best_overall_winstreak" : "best_winstreak_mode_" + md[1].substring(0, md[1].length() - 1);
            m.tiles.add(new Tile("Winstreak", d != null && d.has(cur) ? n(num(d, cur)) : "-", PLAIN));
            m.tiles.add(new Tile("Best Winstreak", d != null && d.has(best) ? n(num(d, best)) : "-", PLAIN));
            m.tiles.add(new Tile("Games", n(num(d, k + "wins") + num(d, k + "losses")), PLAIN));
            g.modes.add(m);
        }
        return g;
    }
}
