package dev.lumen.perf;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Keeps a line of text the game has already drawn a few times as one ready-made drawing, instead of sending every
 * letter to the graphics card again each frame. The game's own code draws the line the first time, so the result is
 * the same picture; only the way it is replayed changes.
 */
public final class TextCache {
    public static final class Entry {
        Entry next;
        boolean shadow, unicode;
        float r, g, b, a;
        Object sheet;
        int list, seen, sheetId, endTex;
        long used;
        public float advance;
        boolean retex, recolor;
        float er, eg, eb, ea;
    }

    private static final Map<String, Entry> MAP = new HashMap<String, Entry>();
    private static final Map<String, Integer> WIDTHS = new HashMap<String, Integer>(), WIDTHS_UNI = new HashMap<String, Integer>();
    private static final FloatBuffer COLOR = BufferUtils.createFloatBuffer(16);
    private static final int COMPILE_AFTER = 3, MAX = 6000;
    private static int count;
    private static long lastSweep;
    private static Entry compiling;
    private static float saveX, saveY;
    public static int hits, misses, compiled;
    private static boolean evenScale = true;

    private TextCache() {}

    public static void scale(int factor) {
        boolean even = factor > 0 && factor % 2 == 0;
        if (even != evenScale) { evenScale = even; clear(); }
    }

    private static boolean cacheable(String s, char mark) {
        int n = s.length();
        if (n < 3 || n > 512) return false;
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c == mark || dev.lumen.online.Rank.reserved(c)) return false;
            if (c == '§' && i + 1 < n) { char k = s.charAt(i + 1); if (k == 'k' || k == 'K') return false; }
        }
        return true;
    }

    private static boolean plain(String s) {
        for (int i = 0, n = s.length(); i < n; i++) { char c = s.charAt(i); if (c != '§' && (c < 32 || c > 126)) return false; }
        return true;
    }

    /** The entry for this line in this colour, or null when the line is not worth keeping (yet). */
    public static Entry find(String s, boolean shadow, boolean unicode, Object sheet, float r, float g, float b, float a, char mark) {
        if (s == null || compiling != null) return null;
        Entry head = MAP.get(s), e = head;
        while (e != null) {
            if (e.shadow == shadow && e.unicode == unicode && e.sheet == sheet && e.r == r && e.g == g && e.b == b && e.a == a) break;
            e = e.next;
        }
        long now = System.currentTimeMillis();
        if (e == null) {
            if (head == null && !cacheable(s, mark)) return null;
            // Letters from the big (Korean, symbols) sheets are half-size pictures: at an odd GUI scale their dots fall
            // exactly between screen pixels, and only the game's own arithmetic reproduces which side each one lands on.
            if (!evenScale && (unicode || !plain(s))) return null;
            if (now - lastSweep > 1500) { sweep(now); head = MAP.get(s); }
            e = new Entry();
            e.shadow = shadow; e.unicode = unicode; e.sheet = sheet; e.r = r; e.g = g; e.b = b; e.a = a;
            e.next = head;
            MAP.put(s, e);
            count++;
        }
        e.used = now;
        if (e.list != 0) { hits++; return e; }
        misses++;
        return ++e.seen >= COMPILE_AFTER ? e : null;
    }

    public static boolean ready(Entry e) { return e.list != 0; }

    /** Starts recording; the game's own drawing code runs next and lands in the recording. */
    public static boolean begin(Entry e, String s, int sheetId, float x, float y) {
        if (GL11.glGetInteger(GL11.GL_LIST_INDEX) != 0) return false;
        int id = GL11.glGenLists(1);
        if (id == 0) return false;
        e.list = id;
        e.sheetId = sheetId;
        e.retex = e.unicode || !plain(s);
        e.recolor = s.indexOf('§') >= 0;
        GlStateManager.bindTexture(sheetId);
        saveX = x; saveY = y;
        compiling = e;
        GL11.glNewList(id, GL11.GL_COMPILE);
        return true;
    }

    public static boolean recording() { return compiling != null; }

    /** A recording still open when a new frame starts was cut short (an error, or another mod stepping in): close it. */
    public static boolean rescue() {
        Entry e = compiling;
        if (e == null) return false;
        compiling = null;
        try { GL11.glEndList(); GL11.glDeleteLists(e.list, 1); } catch (Throwable ignored) {}
        e.list = 0; e.seen = Integer.MIN_VALUE;
        return true;
    }
    public static float saveX() { return saveX; }
    public static float saveY() { return saveY; }

    /** Ends the recording and plays it once, so the frame it was made in looks like any other. */
    public static Entry end(float advance) {
        Entry e = compiling;
        compiling = null;
        GL11.glEndList();
        e.advance = advance;
        compiled++;
        GlStateManager.pushMatrix();
        GlStateManager.translate(saveX, saveY, 0f);
        GL11.glCallList(e.list);
        GlStateManager.popMatrix();
        // The recording has left the game's own bookkeeping where the game would have left it; note it for replays.
        e.endTex = e.retex ? GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D) : e.sheetId;
        if (e.recolor) {
            COLOR.clear();
            GL11.glGetFloat(GL11.GL_CURRENT_COLOR, COLOR);
            e.er = COLOR.get(0); e.eg = COLOR.get(1); e.eb = COLOR.get(2); e.ea = COLOR.get(3);
        }
        return e;
    }

    public static void draw(Entry e, float x, float y) {
        GlStateManager.bindTexture(e.sheetId);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0f);
        GL11.glCallList(e.list);
        GlStateManager.popMatrix();
        if (e.endTex != e.sheetId) GlStateManager.bindTexture(e.endTex);
        if (e.recolor) { GlStateManager.resetColor(); GlStateManager.color(e.er, e.eg, e.eb, e.ea); }
    }

    private static void sweep(long now) {
        lastSweep = now;
        boolean hard = count > MAX;
        for (Iterator<Map.Entry<String, Entry>> it = MAP.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Entry> me = it.next();
            Entry keep = null;
            for (Entry e = me.getValue(), n; e != null; e = n) {
                n = e.next;
                long idle = now - e.used;
                if (idle > (e.list != 0 ? 8000 : 2500) || (hard && e.list == 0)) {
                    if (e.list != 0) GL11.glDeleteLists(e.list, 1);
                    count--;
                } else { e.next = keep; keep = e; }
            }
            if (keep == null) it.remove(); else me.setValue(keep);
        }
        if (WIDTHS.size() > 8000) WIDTHS.clear();
        if (WIDTHS_UNI.size() > 8000) WIDTHS_UNI.clear();
    }

    /** Everything is thrown away: the letters' pictures or widths have changed. */
    public static void clear() {
        WIDTHS.clear(); WIDTHS_UNI.clear();
        if (compiling != null) return;
        try {
            for (Entry head : MAP.values()) for (Entry e = head; e != null; e = e.next) if (e.list != 0) GL11.glDeleteLists(e.list, 1);
        } catch (Throwable ignored) {}
        MAP.clear();
        count = 0;
    }

    public static Integer width(String s, boolean unicode) { return (unicode ? WIDTHS_UNI : WIDTHS).get(s); }
    public static void width(String s, boolean unicode, int w) { if (s.length() <= 256) (unicode ? WIDTHS_UNI : WIDTHS).put(s, w); }
    public static int size() { return count; }
}
