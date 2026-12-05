package dev.lumen.fabric.online;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.player.AbstractClientPlayer;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Rubies, the cosmetics store, Lumen+ and what other Lumen players are wearing.
 * All network calls run on one background thread; the game thread only reads the fields below.
 */
public final class Online {
    public enum Status { SIGNED_OUT, SIGNING_IN, READY, FAILED }

    public static final class Item {
        public final String id, slot, name;
        public final int price;
        /** 0 common, 1 rare, 2 epic, 3 legendary. */
        public final int rarity;
        /** The set this piece is sold in ("" for a piece sold alone): buying one piece of a set buys all of it. */
        public String set = "";
        Item(String id, String slot, String name, int price, int rarity) { this.id = id; this.slot = slot; this.name = name; this.price = price; this.rarity = rarity; }
        public boolean animated() { return dev.lumen.fabric.cosmetics.CapeAnim.is(id); }
    }

    /** How many pieces the item's set has (0 for a piece sold alone). */
    public static int setSize(Item it) { if (it.set.isEmpty()) return 0; int n = 0; for (Item i : items) if (i.set.equals(it.set)) n++; return n; }
    public static final String[] RARITY = {"Common", "Rare", "Epic", "Legendary"};
    public static final int[] RARITY_RGB = {0xFF9AA3B5, 0xFF4C8DFF, 0xFFA66BFF, 0xFFF5C542};
    private static final Minecraft mc = Minecraft.getInstance();
    private static final ExecutorService worker = Executors.newSingleThreadExecutor(new ThreadFactory() {
        public Thread newThread(Runnable r) { Thread t = new Thread(r, "Noctua-Online"); t.setDaemon(true); return t; }
    });
    private static final long STALE_MS = 90000, RETRY_MS = 60000;

    public static volatile Status status = Status.SIGNED_OUT;
    /** Why signing in failed, or the result of the last action; shown in the store. */
    public static volatile String notice = "";
    public static volatile boolean busy;

    // ---- own account
    private static volatile String token;
    public static volatile int rubies, dailyRubies = 100;
    public static volatile boolean plus, dailyAvailable;
    public static volatile String plusUntil = "", contact = "", plusPriceText = "";
    public static volatile char nameColor;
    /** /nvanish: what the OWNER shows to others instead of OWNER ("admin", "helper", "earth", "sun", "moon", "none"); "" shows the real rank. */
    public static volatile String vanish = "";
    /** Your rank in effect ("moon", "sun", "earth" or ""), the one kept for good, and your staff role ("" for none). */
    public static volatile String rank = "", permRank = "", staff = "", earthUntil = "", nameStyle = "", rankEventUntil = "";
    /** Per cent off in the store. */
    public static volatile int discount;
    /** True while ranks can be bought with Rubies. */
    public static volatile boolean rankEvent;
    /** Per rank ("moon", "sun", "earth", and for prices "earth_month", "earth_year"): daily Rubies, discount, price in won, price in Rubies, and what it costs you. */
    public static volatile Map<String, Integer> rankDaily = Collections.emptyMap(), rankDiscount = Collections.emptyMap(), rankKrw = Collections.emptyMap(),
            rankRubies = Collections.emptyMap(), rankCost = Collections.emptyMap();

    public static boolean hasRank() { return !rank.isEmpty(); }
    public static boolean isStaff(String atLeast) { return Rank.staffIndex(staff) >= Rank.staffIndex(atLeast) && Rank.staffIndex(atLeast) >= 0; }
    /** What an item costs you, with your rank's discount. */
    public static int price(Item it) { return it.price * (100 - Math.max(0, Math.min(90, discount))) / 100; }
    public static volatile List<Item> items = Collections.emptyList();
    public static volatile Set<String> owned = Collections.emptySet();
    public static volatile Map<String, String> equipped = Collections.emptyMap();
    /** {rubies, price in won} */
    public static volatile List<int[]> packages = Collections.emptyList();

    // ---- everyone else
    private static final Map<UUID, Outfit> outfits = new ConcurrentHashMap<UUID, Outfit>();
    /** Player name -> colour code, for Lumen+ members currently known. Replaced as a whole, never edited in place. */
    private static volatile Map<String, Deco> nameColors = Collections.emptyMap();
    private static final class Deco {
        final char color; final String style, tag;
        Deco(char color, String style, String rank, String staff) { this.color = color; this.style = style == null ? "" : style; this.tag = Rank.tag(rank, staff); }
    }
    /** Store preview: slot -> item shown on your own player instead of what is equipped (item "" = nothing). */
    public static final Map<String, String> preview = new ConcurrentHashMap<String, String>();
    public static volatile boolean previewing;

    private static long lastSignIn, lastRefresh;
    private static int ticks;
    private static volatile boolean fetching;

    private Online() {}

    // ------------------------------------------------------------------ what the renderers ask

    /** Item worn by this player in a slot, or null. */
    public static String wear(Object p, String slot) {
        if (!(p instanceof AbstractClientPlayer player)) return null;
        if (p == mc.player) {
            if (previewing) {
                String pv = preview.get(slot);
                if (pv != null) return pv.isEmpty() ? null : pv;
            }
            return status == Status.READY ? equipped.get(slot) : null;
        }
        Outfit o = outfits.get(player.getUUID());
        return o == null ? null : o.get(slot);
    }

    /** A reserved character that is drawn as the Lumen mark; it is put in front of Lumen users' names. */
    public static final char MARK = '\uE0F1';

    /** True while there is any name to mark or colour (so text that cannot contain one is left alone cheaply). */
    public static boolean marking() { return !nameColors.isEmpty(); }

    /**
     * Marks the names of Lumen users with the Lumen icon and colours those of Lumen+ members, wherever text is
     * drawn, keeping whatever formatting was active around the name.
     */
    public static String colorize(String s) {
        Map<String, Deco> map = nameColors;
        if (map.isEmpty() || s == null || s.length() < 3 || s.indexOf(MARK) >= 0 || s.indexOf(Rank.OPEN) >= 0) return s;
        boolean icon = dev.lumen.fabric.core.Client.nameIcon.on(), tags = dev.lumen.fabric.core.Client.rankTags.on();
        for (Map.Entry<String, Deco> e : map.entrySet()) {
            String name = e.getKey();
            int at = s.indexOf(name);
            if (at < 0) continue;
            Deco d = e.getValue();
            StringBuilder out = new StringBuilder(s.length() + 24);
            int from = 0;
            while (at >= 0) {
                int end = at + name.length();
                boolean whole = (at == 0 || !word(s.charAt(at - 1)) || (at >= 2 && s.charAt(at - 2) == '\u00a7')) && (end == s.length() || !word(s.charAt(end)));
                if (whole) {
                    String back = formatAt(s, at);
                    if (tags && !d.tag.isEmpty()) {
                        // like a server rank: in front of everything that belongs to the name, [EARTH] [MVP+] Name
                        int put = tagSpot(s, from, at);
                        out.append(s, from, put).append(d.tag).append(formatAt(s, put)).append(' ').append(s, put, at);
                    } else out.append(s, from, at);
                    if (icon) out.append(MARK);
                    // a colour code right in front of the name is the server's own (a team colour): it stays
                    boolean served = at >= 2 && s.charAt(at - 2) == '\u00a7';
                    String styled = served || d.style.isEmpty() ? null : Rank.styled(d.style, name);
                    if (styled != null) out.append(styled).append(back);
                    else if (d.color != 0 && !served) out.append('\u00a7').append(d.color).append(name).append(back);
                    else out.append(name);
                    from = end;
                }
                at = s.indexOf(name, end);
            }
            if (from > 0) s = out.append(s, from, s.length()).toString();
        }
        return s;
    }

    /**
     * Where a rank tag goes for the name at {@code at}: before the colour codes that lead into the name, and before a
     * server rank ("[MVP+] ") or a one-letter team mark ("R ") if one stands directly in front of it. Never before {@code from}.
     */
    private static int tagSpot(String s, int from, int at) {
        int p = codesBefore(s, from, at);
        if (p - 1 > from && s.charAt(p - 1) == ' ') {
            int q = codesBefore(s, from, p - 1);
            if (q - 1 >= from && s.charAt(q - 1) == ']') {
                // back to the bracket that opens it, a short way only
                for (int i = q - 2; i >= from && i >= q - 28; i--) {
                    char c = s.charAt(i);
                    if (c == ']') break;
                    if (c == '[') return codesBefore(s, from, i);
                }
            } else if (q - 1 >= from && Character.isUpperCase(s.charAt(q - 1)) && (q - 1 == from || !word(s.charAt(q - 2)) || (q - 3 >= from && s.charAt(q - 3) == '\u00a7'))) {
                int r = codesBefore(s, from, q - 1);
                if (r == from || s.charAt(r - 1) != '\u00a7') return r;
            }
        }
        return p;
    }

    /** Steps back over the formatting codes that end at {@code at}. */
    private static int codesBefore(String s, int from, int at) {
        while (at - 2 >= from && s.charAt(at - 2) == '\u00a7') at -= 2;
        return at;
    }

    private static boolean word(char c) { return c == '_' || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'); }

    /** The colour and style codes in effect just before position {@code at}, so they can be put back after a coloured name. */
    private static String formatAt(String s, int at) {
        String color = "§r", style = "";
        for (int i = 0; i + 1 < at; i++) {
            if (s.charAt(i) != '§') continue;
            char c = Character.toLowerCase(s.charAt(i + 1));
            if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')) { color = "§" + c; style = ""; }
            else if (c == 'r') { color = "§r"; style = ""; }
            else if (c >= 'k' && c <= 'o') style += "§" + c;
            i++;
        }
        return color + style;
    }

    // ------------------------------------------------------------------ actions (store buttons)

    public static void signIn() {
        if (status == Status.SIGNING_IN) return;
        status = Status.SIGNING_IN;
        notice = "";
        lastSignIn = System.currentTimeMillis();
        worker.execute(new Runnable() {
            public void run() {
                try {
                    User s = mc.getUser();
                    String access = s == null ? null : s.getAccessToken();
                    boolean skipJoin = Boolean.getBoolean("lumen.api.skipJoin"); // local test backend only; the real one always asks Mojang
                    if (!skipJoin && (access == null || access.length() < 20)) { fail("Sign in with a Minecraft account to use the store."); return; }
                    // The same handshake as joining a server: Mojang records "this account is joining <id>", the backend then asks Mojang.
                    // The access token goes to Mojang only.
                    byte[] rnd = new byte[20];
                    new SecureRandom().nextBytes(rnd);
                    StringBuilder id = new StringBuilder();
                    for (byte b : rnd) id.append(String.format("%02x", b));
                    if (!skipJoin) mc.services().sessionService().joinServer(s.getProfileId(), access, id.toString());
                    JsonObject a = new JsonObject();
                    a.addProperty("p_username", s.getName());
                    a.addProperty("p_server_id", id.toString());
                    JsonObject r = Api.rpc("lumen_login", a).getAsJsonObject();
                    token = r.get("token").getAsString();
                    apply(r.getAsJsonObject("state"));
                    status = Status.READY;
                } catch (Api.Refused e) {
                    fail(message(e.getMessage()));
                } catch (Throwable t) {
                    fail("Could not reach the Noctua servers.");
                }
            }
        });
    }

    private static void fail(String why) { token = null; notice = why; status = Status.FAILED; }

    public static void refresh() { call("lumen_state", new JsonObject(), null); }
    public static void buy(String item) { JsonObject a = new JsonObject(); a.addProperty("p_item", item); call("lumen_buy", a, "Purchased!"); }
    public static void equip(String slot, String item) {
        JsonObject a = new JsonObject();
        a.addProperty("p_slot", slot);
        if (item == null) a.add("p_item", com.google.gson.JsonNull.INSTANCE); else a.addProperty("p_item", item);
        call("lumen_equip", a, null);
    }
    /** The staff role others see on you: your own, unless you are the OWNER showing less. */
    public static String shownStaff() { return vanish.isEmpty() ? staff : vanish.equals("admin") || vanish.equals("helper") ? vanish : ""; }
    /** The rank others see on you. */
    public static String shownRank() { return vanish.equals("moon") || vanish.equals("sun") || vanish.equals("earth") ? vanish : vanish.equals("none") ? "" : rank; }
    /** OWNER only: show a lower rank to everyone ("admin", "helper", "earth", "sun", "moon", "none"), or "off" for the real one. */
    public static void setVanish(String as) { JsonObject a = new JsonObject(); a.addProperty("p_as", as); call("lumen_set_vanish", a, "off".equals(as) ? "You show your real rank again." : "The rank others see on you has changed."); }
    /** "moon", "sun", "earth_month" or "earth_year", paid in Rubies while the event runs. */
    public static void buyRank(String what) { JsonObject a = new JsonObject(); a.addProperty("p_what", what); call("lumen_buy_rank", a, "Rank unlocked!"); }
    /** A name gradient ("g1".."g8", or "c" and RRGGBB colours), or null for the plain colour. */
    public static void setNameStyle(String style) {
        JsonObject a = new JsonObject();
        if (style == null) a.add("p_style", com.google.gson.JsonNull.INSTANCE); else a.addProperty("p_style", style);
        call("lumen_set_name_style", a, null);
    }

    /** What a staff action came back with: the answer, or why it was refused. Called off the game thread. */
    public interface Reply { void done(JsonElement answer, String problem); }

    /** A staff function; the session token is added here. */
    public static void staff(final String fn, final JsonObject args, final Reply reply) {
        if (status != Status.READY || token == null) { reply.done(null, "Not signed in."); return; }
        args.addProperty("p_token", token);
        worker.execute(new Runnable() {
            public void run() {
                try { reply.done(Api.rpc(fn, args), null); }
                catch (Api.Refused e) { reply.done(null, message(e.getMessage())); }
                catch (Throwable t) { reply.done(null, "Could not reach the Noctua servers."); }
            }
        });
    }

    public static void claimDaily() { call("lumen_daily", new JsonObject(), "Daily Rubies claimed!"); }
    public static void setColor(char c) {
        JsonObject a = new JsonObject();
        if (c == 0) a.add("p_color", com.google.gson.JsonNull.INSTANCE); else a.addProperty("p_color", String.valueOf(c));
        call("lumen_set_color", a, null);
    }

    private static void call(final String fn, final JsonObject args, final String done) {
        if (status != Status.READY || token == null) return;
        busy = true;
        lastRefresh = System.currentTimeMillis();
        args.addProperty("p_token", token);
        worker.execute(new Runnable() {
            public void run() {
                try {
                    apply(Api.rpc(fn, args).getAsJsonObject());
                    if (done != null) notice = done; else if (!fn.equals("lumen_state")) notice = "";
                } catch (Api.Refused e) {
                    if ("LUMEN_AUTH".equals(e.getMessage())) { status = Status.SIGNED_OUT; token = null; signIn(); }
                    else notice = message(e.getMessage());
                } catch (Throwable t) {
                    notice = "Could not reach the Noctua servers.";
                } finally {
                    busy = false;
                }
            }
        });
    }

    private static String message(String code) {
        if ("LUMEN_NOT_ENOUGH".equals(code)) return "Not enough Rubies.";
        if ("LUMEN_ALREADY_OWNED".equals(code)) return "You already own this.";
        if ("LUMEN_NOT_OWNED".equals(code)) return "You do not own this.";
        if ("LUMEN_DAILY_UNAVAILABLE".equals(code)) return "Daily Rubies are not available right now.";
        if ("LUMEN_PLUS_REQUIRED".equals(code)) return "This needs a rank.";
        if ("LUMEN_RANK_REQUIRED".equals(code)) return "Your rank does not allow this.";
        if ("LUMEN_NOT_FOR_SALE".equals(code)) return "Ranks cannot be bought with Rubies right now.";
        if ("LUMEN_NOT_STAFF".equals(code)) return "Only staff can do this.";
        if ("LUMEN_NOT_ALLOWED".equals(code)) return "Your role does not allow this.";
        if ("LUMEN_NO_PLAYER".equals(code)) return "No Noctua player with that name.";
        if ("LUMEN_BAD_REQUEST".equals(code)) return "That was not accepted.";
        if ("LUMEN_NOT_VERIFIED".equals(code)) return "Mojang could not confirm your account. Restart the game and try again.";
        if ("LUMEN_SLOW_DOWN".equals(code)) return "Too many attempts. Try again in a few minutes.";
        if ("LUMEN_NO_ITEM".equals(code)) return "That item is no longer sold.";
        return "The Noctua servers answered: " + code;
    }

    private static String str(JsonObject o, String k) { JsonElement e = o.get(k); return e == null || e.isJsonNull() ? "" : e.getAsString(); }

    private static void apply(JsonObject st) {
        rubies = st.get("rubies").getAsInt();
        plus = st.get("plus").getAsBoolean();
        plusUntil = str(st, "plus_until");
        String c = str(st, "name_color");
        nameColor = c.isEmpty() ? 0 : c.charAt(0);
        dailyAvailable = st.get("daily_available").getAsBoolean();
        try { dailyRubies = st.get("daily_rubies").getAsInt(); } catch (Throwable ignored) {}
        contact = str(st, "contact");
        plusPriceText = str(st, "plus_price_text");
        // a server from before ranks: Noctua+ counts as MOON
        rank = st.has("rank") ? str(st, "rank") : plus ? "moon" : "";
        permRank = str(st, "perm_rank");
        staff = str(st, "staff");
        vanish = "owner".equals(staff) ? str(st, "vanish") : "";
        earthUntil = str(st, "earth_until");
        nameStyle = str(st, "name_style");
        rankEventUntil = str(st, "rank_event_until");
        rankEvent = st.has("rank_event") && !st.get("rank_event").isJsonNull() && st.get("rank_event").getAsBoolean();
        try { discount = st.has("discount") ? st.get("discount").getAsInt() : 0; } catch (Throwable t) { discount = 0; }
        rankDaily = ints(st, "rank_daily"); rankDiscount = ints(st, "rank_discount"); rankKrw = ints(st, "rank_prices_krw");
        rankRubies = ints(st, "rank_prices_rubies"); rankCost = ints(st, "rank_cost");
        List<Item> its = new ArrayList<Item>();
        for (JsonElement e : st.getAsJsonArray("items")) {
            JsonObject o = e.getAsJsonObject();
            int price = o.get("price").getAsInt();
            // servers from before rarity existed: go by the price, as the server itself does
            int rar = java.util.Arrays.asList("common", "rare", "epic", "legendary").indexOf(str(o, "rarity"));
            if (rar < 0) rar = price >= 5000 ? 3 : price >= 900 ? 2 : price >= 300 ? 1 : 0;
            String slot = o.get("slot").getAsString();
            if (!java.util.Arrays.asList("cape", "wings", "hat", "shield").contains(slot)) continue; // 1.8.9-only extras
            Item it = new Item(o.get("id").getAsString(), slot, o.get("name").getAsString(), price, rar);
            try { if (o.has("set") && !o.get("set").isJsonNull()) it.set = o.get("set").getAsString(); } catch (Throwable ignored) {}
            its.add(it);
        }
        items = its;
        Set<String> own = new HashSet<String>();
        for (JsonElement e : st.getAsJsonArray("owned")) own.add(e.getAsString());
        owned = own;
        Map<String, String> eq = new HashMap<String, String>();
        for (Map.Entry<String, JsonElement> e : st.getAsJsonObject("equipped").entrySet()) eq.put(e.getKey(), e.getValue().getAsString());
        equipped = eq;
        List<int[]> pk = new ArrayList<int[]>();
        try {
            for (JsonElement e : st.getAsJsonArray("ruby_packages")) {
                JsonObject o = e.getAsJsonObject();
                pk.add(new int[]{o.get("rubies").getAsInt(), o.get("krw").getAsInt()});
            }
        } catch (Throwable ignored) {}
        packages = pk;
        rebuildColors();
    }

    private static Map<String, Integer> ints(JsonObject st, String key) {
        Map<String, Integer> m = new HashMap<String, Integer>();
        try { for (Map.Entry<String, JsonElement> e : st.getAsJsonObject(key).entrySet()) m.put(e.getKey(), e.getValue().getAsInt()); } catch (Throwable ignored) {}
        return m;
    }

    private static void rebuildColors() {
        Map<String, Deco> m = new HashMap<String, Deco>();
        // Everyone the backend knows is a Noctua user and gets the mark; colour 0 and no style mean a plain name.
        for (EntityPlayerName n : known.values()) if (n.name != null && n.name.length() >= 3) m.put(n.name, new Deco(n.color, n.style, n.rank, n.staff));
        if (status == Status.READY && mc.getUser() != null) m.put(mc.getUser().getName(), new Deco(hasRank() ? nameColor : (char) 0, hasRank() ? nameStyle : "", shownRank(), shownStaff()));
        nameColors = m;
    }

    private static final class EntityPlayerName {
        final String name, style, rank, staff; final char color;
        EntityPlayerName(String name, char color, String style, String rank, String staff) { this.name = name; this.color = color; this.style = style; this.rank = rank; this.staff = staff; }
    }
    private static final Map<UUID, EntityPlayerName> known = new ConcurrentHashMap<UUID, EntityPlayerName>();

    // ------------------------------------------------------------------ background upkeep

    /** Called once per client tick. */
    public static void tick() {
        if (++ticks % 40 != 0) return;
        long now = System.currentTimeMillis();
        if (status == Status.SIGNED_OUT || (status == Status.FAILED && now - lastSignIn > RETRY_MS * 5 && token == null && hasAccount())) {
            if (hasAccount() || Boolean.getBoolean("lumen.api.skipJoin")) signIn(); else if (status == Status.SIGNED_OUT) fail("Sign in with a Minecraft account to use the store.");
        }
        if (status == Status.READY && now - lastRefresh > 300000) refresh(); // picks up Rubies the admin granted meanwhile
        if (mc.level == null || fetching) return;
        final List<UUID> ask = new ArrayList<UUID>();
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p == mc.player) continue;
            UUID id = p.getUUID();
            if (id == null || id.version() != 4) continue; // NPCs and offline players have no account to look up
            Outfit o = outfits.get(id);
            if (o == null || now - o.fetched > STALE_MS) ask.add(id);
            if (ask.size() >= 150) break;
        }
        if (ask.isEmpty()) return;
        fetching = true;
        worker.execute(new Runnable() {
            public void run() {
                try {
                    JsonObject a = new JsonObject();
                    JsonArray arr = new JsonArray();
                    for (UUID id : ask) arr.add(new com.google.gson.JsonPrimitive(id.toString()));
                    a.add("p_uuids", arr);
                    JsonObject r = Api.rpc("lumen_players", a).getAsJsonObject();
                    long t = System.currentTimeMillis();
                    for (UUID id : ask) {
                        Outfit o = new Outfit();
                        o.fetched = t;
                        JsonElement pe = r.get(id.toString());
                        if (pe != null && pe.isJsonObject()) {
                            JsonObject po = pe.getAsJsonObject();
                            for (Map.Entry<String, JsonElement> en : po.getAsJsonObject("e").entrySet()) o.set(en.getKey(), en.getValue().getAsString());
                            String c = str(po, "c");
                            o.color = c.isEmpty() ? 0 : c.charAt(0);
                            known.put(id, new EntityPlayerName(str(po, "n"), o.color, str(po, "s"), po.has("r") ? str(po, "r") : (po.has("p") && po.get("p").getAsBoolean() ? "moon" : ""), str(po, "t")));
                        } else known.remove(id);
                        outfits.put(id, o);
                    }
                    if (outfits.size() > 2000) { outfits.clear(); known.clear(); }
                    rebuildColors();
                } catch (Throwable t) {
                    // Offline or backend down: mark them as checked so this is retried at the normal pace, not every two seconds.
                    long tm = System.currentTimeMillis();
                    for (UUID id : ask) if (!outfits.containsKey(id)) { Outfit o = new Outfit(); o.fetched = tm; outfits.put(id, o); }
                } finally {
                    fetching = false;
                }
            }
        });
    }

    private static boolean hasAccount() {
        User s = mc.getUser();
        return s != null && s.getAccessToken() != null && s.getAccessToken().length() >= 20;
    }
}
