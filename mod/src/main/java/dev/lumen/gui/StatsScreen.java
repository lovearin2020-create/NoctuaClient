package dev.lumen.gui;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import dev.lumen.stats.Profile;
import dev.lumen.stats.StatsService;
import dev.lumen.util.Fnt;
import dev.lumen.util.R;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/** /ns detail <player>: one player's Bed Wars, SkyWars, UHC and Duels numbers, by mode. */
public class StatsScreen extends GuiScreen {
    private static final int W = 430, H = 262, SIDE = 112;
    private static StatsScreen waiting;
    private static boolean listening;

    private final String asked;
    private volatile Profile profile;
    private volatile String problem;
    private volatile ResourceLocation skin;
    private int game, mode;
    private final long openedAt = System.currentTimeMillis();

    /** What was loaded for a name, kept a few minutes: opening the same player again asks nobody. */
    private static final class Kept { Profile profile; String id, name; long until; }
    private static final java.util.Map<String, Kept> KEPT = new java.util.concurrent.ConcurrentHashMap<String, Kept>();

    public StatsScreen(String name, final String hypixelKey, final String urchinKey) {
        asked = name;
        final String key = name.toLowerCase(java.util.Locale.ROOT);
        final Kept had = KEPT.get(key);
        if (had != null && System.currentTimeMillis() < had.until) {
            profile = had.profile;
            StatsService.run(new Runnable() { public void run() { loadSkin(had.id, had.name); } });
            return;
        }
        StatsService.run(new Runnable() { public void run() {
            try {
                String[] who = new String[2];
                JsonObject player;
                try { player = StatsService.playerByName(asked, hypixelKey, who); }
                catch (Throwable busy) { // "too many requests": one more try after a moment
                    if (!String.valueOf(busy.getMessage()).contains("429")) throw busy;
                    Thread.sleep(1600);
                    player = StatsService.playerByName(asked, hypixelKey, who);
                }
                if (player == null) { problem = "This player has never joined Hypixel."; return; }
                Profile p = Profile.of(player, who[0], who[1]);
                profile = p;
                loadSkin(who[0], who[1]);
                long keep = 5 * 60000L;
                if (urchinKey == null || urchinKey.trim().isEmpty()) { p.monthly(null, "Monthly needs an Urchin API key (Settings or the title screen)."); keep = 0; }
                else {
                    try {
                        JsonObject d;
                        try { d = StatsService.monthlyDelta(who[0], urchinKey); }
                        catch (Throwable busy) {
                            if (!String.valueOf(busy.getMessage()).contains("429")) throw busy;
                            Thread.sleep(1600);
                            d = StatsService.monthlyDelta(who[0], urchinKey);
                        }
                        p.monthly(d, "Urchin has no record of this player from a month ago.");
                    } catch (Throwable t) { p.monthly(null, "Monthly is unavailable: " + t.getMessage()); keep = 30000L; } // soon worth another try
                }
                if (keep > 0) {
                    Kept k = new Kept(); k.profile = p; k.id = who[0]; k.name = who[1]; k.until = System.currentTimeMillis() + keep;
                    if (KEPT.size() > 64) KEPT.clear();
                    KEPT.put(key, k);
                }
            } catch (Throwable t) {
                problem = StatsService.isNotFound(t) ? "There is no player with that name."
                        : StatsService.isNoSource(t) ? "No stats source: set a Hypixel API key in Settings or on the title screen."
                        : "Could not load the stats (" + t.getMessage() + ").";
            }
        } });
    }

    /** A chat command closes whatever screen is open once it has run, so the window is opened on the next tick. */
    public static void openLater(String name, String hypixelKey, String urchinKey) {
        if (!listening) { listening = true; MinecraftForge.EVENT_BUS.register(new Object() {
            @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
                if (e.phase != TickEvent.Phase.END || waiting == null) return;
                StatsScreen s = waiting; waiting = null;
                Minecraft.getMinecraft().displayGuiScreen(s);
            }
        }); }
        waiting = new StatsScreen(name, hypixelKey, urchinKey);
    }

    private void loadSkin(String id, String name) {
        try {
            UUID u = new UUID(Long.parseUnsignedLong(id.substring(0, 16), 16), Long.parseUnsignedLong(id.substring(16), 16));
            final GameProfile gp = Minecraft.getMinecraft().getSessionService().fillProfileProperties(new GameProfile(u, name), false);
            Minecraft.getMinecraft().addScheduledTask(new Runnable() { public void run() {
                try {
                    Minecraft.getMinecraft().getSkinManager().loadProfileTextures(gp, new SkinManager.SkinAvailableCallback() {
                        public void skinAvailable(MinecraftProfileTexture.Type type, ResourceLocation loc, MinecraftProfileTexture tex) { if (type == MinecraftProfileTexture.Type.SKIN) skin = loc; }
                    }, false);
                } catch (Throwable ignored) {}
            } });
        } catch (Throwable ignored) {}
    }

    private float x0() { return width / 2f - W / 2f; }
    private float y0() { return height / 2f - H / 2f; }

    /** One part of the skin drawn flat, with its outer layer on top. */
    private static void part(float x, float y, float w, float h, int u, int v, int tw, int th, int ou, int ov) {
        Gui.drawScaledCustomSizeModalRect((int) x, (int) y, u, v, tw, th, (int) w, (int) h, 64, 64);
        Gui.drawScaledCustomSizeModalRect((int) x, (int) y, ou, ov, tw, th, (int) w, (int) h, 64, 64);
    }

    private void doll(float x, float y, int s) {
        mc.getTextureManager().bindTexture(skin != null ? skin : DefaultPlayerSkin.getDefaultSkinLegacy());
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        part(x + 4 * s, y, 8 * s, 8 * s, 8, 8, 8, 8, 40, 8);                 // head
        part(x + 4 * s, y + 8 * s, 8 * s, 12 * s, 20, 20, 8, 12, 20, 36);     // body
        part(x, y + 8 * s, 4 * s, 12 * s, 44, 20, 4, 12, 44, 36);             // right arm
        part(x + 12 * s, y + 8 * s, 4 * s, 12 * s, 36, 52, 4, 12, 52, 52);    // left arm
        part(x + 4 * s, y + 20 * s, 4 * s, 12 * s, 4, 20, 4, 12, 4, 36);      // right leg
        part(x + 8 * s, y + 20 * s, 4 * s, 12 * s, 20, 52, 4, 12, 4, 52);     // left leg
        R.reset();
    }

    private float[][] chips(List<Profile.Mode> modes, float x, float y, float maxW) {
        float[][] out = new float[modes.size()][4];
        float cx = x, cy = y;
        for (int i = 0; i < modes.size(); i++) {
            float w = Fnt.width(modes.get(i).name, 8) + 14;
            if (cx + w > x + maxW) { cx = x; cy += 19; }
            out[i][0] = cx; out[i][1] = cy; out[i][2] = w; out[i][3] = 16;
            cx += w + 4;
        }
        return out;
    }

    public void drawScreen(int mx, int my, float pt) {
        Fnt.transform(1f, 0, 0);
        float x = x0(), y = y0();
        R.roundRect(x, y, W, H, 9, 0xF2141720);
        R.roundOutline(x, y, W, H, 9, 1f, 0x18FFFFFF);
        R.roundRect(x + 6, y + 6, SIDE, H - 12, 7, 0xFF1B1F2A);
        Profile p = profile;

        // left: who it is, and the four games
        doll(x + 6 + SIDE / 2f - 24, y + 16, 3);
        String nm = p != null ? p.name : asked;
        Fnt.centerB(Fnt.fit(nm, 10, SIDE - 10), x + 6 + SIDE / 2f, y + 118, 10, p != null ? p.rankColor : 0xFFFFFFFF);
        if (p != null) Fnt.center((p.rank.isEmpty() ? "" : p.rank + "  ") + "Level " + (int) p.networkLevel, x + 6 + SIDE / 2f, y + 131, 7, 0xFF9AA3B5);
        String[] titles = {"Bed Wars", "SkyWars", "UHC", "Duels"};
        for (int i = 0; i < 4; i++) {
            float ty = y + 148 + i * 23;
            boolean h = R.in(mx, my, x + 12, ty, SIDE - 12, 20);
            R.roundRect(x + 12, ty, SIDE - 12, 20, 5, i == game ? R.ACCENT : h ? 0xFF303644 : 0xFF242936);
            Fnt.center(titles[i], x + 6 + SIDE / 2f, ty + 5.5f, 9, 0xFFFFFFFF);
        }

        float rx = x + SIDE + 14, rw = W - SIDE - 22;
        boolean hx = R.in(mx, my, x + W - 22, y + 8, 14, 14);
        Fnt.center("x", x + W - 15, y + 9, 10, hx ? 0xFFFFFFFF : 0xFF7C8496);
        if (p == null) {
            String msg = problem != null ? problem : "Loading" + "...".substring(0, 1 + (int) ((System.currentTimeMillis() - openedAt) / 350 % 3));
            Fnt.center(msg, rx + rw / 2f, y + H / 2f - 5, 9, problem != null ? 0xFFFF7A7A : 0xFF9AA3B5);
            R.reset();
            return;
        }
        Profile.Game g = p.games.get(game);
        if (mode >= g.modes.size()) mode = 0;

        // header: level and the way to the next one
        R.roundRect(rx, y + 8, rw - 20, 40, 6, 0xFF1B1F2A);
        Fnt.drawB(g.title, rx + 9, y + 13, 11, 0xFFF2F4F8);
        float lw = Fnt.widthB(g.level, 11);
        Fnt.drawB(g.level, rx + rw - 29 - lw, y + 13, 11, g.levelColor);
        if (g.progress >= 0) {
            float bw = rw - 38;
            R.roundRect(rx + 9, y + 30, bw, 4, 2, 0x30FFFFFF);
            R.roundRect(rx + 9, y + 30, Math.max(4, bw * Math.min(1f, g.progress)), 4, 2, g.levelColor);
            Fnt.draw(g.progressText, rx + 9, y + 37, 6, 0xFF9AA3B5);
            Fnt.draw(g.note, rx + rw - 29 - Fnt.width(g.note, 6), y + 37, 6, 0xFF9AA3B5);
        } else Fnt.draw(g.progressText.isEmpty() ? g.note : g.progressText + "   " + g.note, rx + 9, y + 32, 7, 0xFF9AA3B5);

        // modes
        float[][] cs = chips(g.modes, rx, y + 54, rw);
        for (int i = 0; i < cs.length; i++) {
            boolean h = R.in(mx, my, cs[i][0], cs[i][1], cs[i][2], cs[i][3]);
            R.roundRect(cs[i][0], cs[i][1], cs[i][2], cs[i][3], 5, i == mode ? R.ACCENT : h ? 0xFF303644 : 0xFF242936);
            Fnt.center(g.modes.get(i).name, cs[i][0] + cs[i][2] / 2f, cs[i][1] + 4f, 8, 0xFFFFFFFF);
        }
        float top = cs.length == 0 ? y + 54 : cs[cs.length - 1][1] + 22;

        // the numbers, three to a row
        List<Profile.Tile> tiles = g.modes.get(mode).tiles;
        String note = g.modes.get(mode).message;
        if (note != null) Fnt.center(note, rx + rw / 2f, top + 50, 8, note.startsWith("Loading") ? 0xFF9AA3B5 : 0xFFFFB86B);
        int rows = (tiles.size() + 2) / 3;
        float gap = 5, tw = (rw - gap * 2) / 3f, th = Math.min(40, (y + H - 10 - top - gap * (rows - 1)) / Math.max(1, rows));
        for (int i = 0; i < tiles.size(); i++) {
            Profile.Tile t = tiles.get(i);
            float tx = rx + (i % 3) * (tw + gap), ty = top + (i / 3) * (th + gap);
            int c = t.kind == Profile.GOOD ? 0xFF4ADE80 : t.kind == Profile.BAD ? 0xFFFF6B6B : t.kind == Profile.RATIO ? 0xFFFFC83D : 0xFFE6E9F0;
            R.roundRect(tx, ty, tw, th, 6, 0xFF1B1F2A);
            R.roundRect(tx, ty, 2.5f, th, 1.25f, R.alpha(c, 0.75f));
            if (th < 34) { // five rows: a tighter tile
                Fnt.center(t.label, tx + tw / 2f, ty + th / 2f - 11.5f, 6, 0xFF9AA3B5);
                Fnt.centerB(t.value, tx + tw / 2f, ty + th / 2f - 3.5f, 11, c);
            } else {
                Fnt.center(t.label, tx + tw / 2f, ty + th / 2f - 13, 7, 0xFF9AA3B5);
                Fnt.centerB(t.value, tx + tw / 2f, ty + th / 2f - 3, 13, c);
            }
        }
        R.reset();
    }

    protected void mouseClicked(int mx, int my, int b) throws IOException {
        if (b != 0) return;
        float x = x0(), y = y0();
        if (R.in(mx, my, x + W - 22, y + 8, 14, 14) || !R.in(mx, my, x, y, W, H)) { mc.displayGuiScreen(null); return; }
        for (int i = 0; i < 4; i++) if (R.in(mx, my, x + 12, y + 148 + i * 23, SIDE - 12, 20)) { game = i; mode = 0; return; }
        Profile p = profile;
        if (p == null) return;
        float[][] cs = chips(p.games.get(game).modes, x + SIDE + 14, y + 54, W - SIDE - 22);
        for (int i = 0; i < cs.length; i++) if (R.in(mx, my, cs[i][0], cs[i][1], cs[i][2], cs[i][3])) { mode = i; return; }
    }

    public boolean doesGuiPauseGame() { return false; }
}
