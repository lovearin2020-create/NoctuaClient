package dev.lumen.fabric.online;

import java.util.ArrayList;
import java.util.List;

/**
 * Ranks and staff roles, and how their tags and name colours are drawn.
 *
 * A tag such as [EARTH] is ordinary text between two reserved characters; the font renderer colours every
 * letter that follows the opening one by where it sits and by the time, until the closing one. That way a
 * tag is as wide as its letters and works wherever a name is drawn.
 */
public final class Rank {
    private Rank() {}

    public static final String[] IDS = {"moon", "sun", "earth"};
    public static final String[] STAFF = {"helper", "admin", "owner"};

    /** Opens a coloured stretch; the next character says which colouring. Both are drawn as nothing. */
    public static final char OPEN = '';
    /** Closes it. */
    public static final char CLOSE = '';
    private static final char FIRST = '', CUSTOM = '', LAST = '';

    /** True for the reserved characters above: they take no room and are never cached. */
    public static boolean reserved(char c) { return c == OPEN || c == CLOSE || (c >= FIRST && c <= LAST); }

    // which colouring: 0-2 the rank tags, 3-5 the staff tags, 6-13 the eight name gradients
    private static final int[][] STOPS = {
            {0x5A5A62, 0xFFFFFF},                       // MOON: dark to white and back
            {0xFF8A1F, 0xFF3B30, 0xFFD60A},             // SUN: orange, red, yellow
            {0x34C759, 0x2F6BFF, 0x5AC8FA},             // EARTH: green, blue, sky
            {0xFFFFFF},                                 // HELPER
            {0xFF4545},                                 // ADMIN
            {0xB46BFF},                                 // OWNER
            {0xFF5F6D, 0xFFC371}, {0x36D1DC, 0x5B86E5}, {0xA18CD1, 0xFBC2EB}, {0x11998E, 0x38EF7D},
            {0xF7971E, 0xFFD200}, {0xEE0979, 0xFF6A00}, {0x00C6FF, 0x0072FF}, {0xF857A6, 0xFF5858}};
    public static final int NAME_GRADIENTS = 8;
    /** The colours EARTH picks its own gradient from. */
    public static final int[] PALETTE = {0xFF4545, 0xFF8A1F, 0xFFD60A, 0x34C759, 0x38EF7D, 0x5AC8FA, 0x2F6BFF, 0x7B61FF, 0xB46BFF, 0xFF6AD5, 0xFFFFFF, 0x9AA3B5};

    private static final List<int[]> custom = new ArrayList<int[]>();
    private static final List<String> customKey = new ArrayList<String>();

    public static int rankIndex(String rank) { for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(rank)) return i; return -1; }
    public static int staffIndex(String staff) { for (int i = 0; i < STAFF.length; i++) if (STAFF[i].equals(staff)) return i; return -1; }

    /** The text as it is: nothing is added to the names in it (for lists that show ranks themselves). */
    public static String plain(String text) { return text + OPEN + (char) FIRST + CLOSE; }

    private static String wrap(char which, String text) { return "" + OPEN + which + text + CLOSE; }

    /** "[EARTH]" ready to draw, for a rank or a staff role; "" for neither. A staff role wins over a rank. */
    public static String tag(String rank, String staff) {
        int s = staffIndex(staff);
        if (s >= 0) return wrap((char) (FIRST + 3 + s), "[" + STAFF[s].toUpperCase() + "]");
        int r = rankIndex(rank);
        return r < 0 ? "" : wrap((char) (FIRST + r), "[" + IDS[r].toUpperCase() + "]");
    }

    /** The name in the gradient its owner chose ("g1".."g8", or "c" and two or three RRGGBB), or null for a style that is not one. */
    public static String styled(String style, String name) {
        if (style == null || style.length() < 2) return null;
        if (style.charAt(0) == 'g') {
            int n = style.charAt(1) - '1';
            return style.length() == 2 && n >= 0 && n < NAME_GRADIENTS ? wrap((char) (FIRST + 6 + n), name) : null;
        }
        if (style.charAt(0) != 'c' || (style.length() != 13 && style.length() != 19)) return null;
        int at;
        synchronized (custom) {
            at = customKey.indexOf(style);
            if (at < 0) {
                int[] stops = new int[(style.length() - 1) / 6];
                try { for (int i = 0; i < stops.length; i++) stops[i] = Integer.parseInt(style.substring(1 + i * 6, 7 + i * 6), 16); }
                catch (NumberFormatException e) { return null; }
                if (custom.size() >= LAST - CUSTOM) { custom.clear(); customKey.clear(); }
                custom.add(stops); customKey.add(style);
                at = custom.size() - 1;
            }
        }
        return wrap((char) (CUSTOM + at), name);
    }

    public static String customStyle(int[] colours, int count) {
        StringBuilder b = new StringBuilder("c");
        for (int i = 0; i < count; i++) b.append(String.format("%06x", colours[i] & 0xFFFFFF));
        return b.toString();
    }

    private static int[] stops(char which) {
        if (which >= CUSTOM) { synchronized (custom) { int i = which - CUSTOM; return i < custom.size() ? custom.get(i) : STOPS[3]; } }
        int i = which - FIRST;
        return i >= 0 && i < STOPS.length ? STOPS[i] : STOPS[3];
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    /** The colour of the letter {@code x} pixels into a coloured stretch, at this moment. */
    public static int colour(char which, float x, long now) {
        int[] s = stops(which);
        if (s.length == 1) return s[0];
        // the colours go round in a ring and slide through the text; MOON breathes as a whole instead
        float turn = which == FIRST ? (now % 2600L) / 2600f + x * 0.012f : (now % 3200L) / 3200f - x * 0.022f;
        turn -= (float) Math.floor(turn);
        if (which == FIRST) {
            float t = 0.5f - 0.5f * (float) Math.cos(turn * Math.PI * 2);
            return mix(s[0], s[1], t);
        }
        float p = turn * s.length;
        int i = (int) p % s.length;
        float t = p - (int) p;
        t = t * t * (3f - 2f * t);
        return mix(s[i], s[(i + 1) % s.length], t);
    }

    /**
     * A text colour that stands for "letter {@code index} of colouring {@code which}": the game keeps it with the
     * letter, and it is turned into a real colour each time the letter is drawn, so the colours keep moving even in
     * text the game laid out once (chat lines).
     */
    public static int encode(char which, int index) { return 0x40000 | ((which - FIRST) & 0x3FF) << 8 | (index & 0xFF); }
    public static int decode(int value, long now) { return colour((char) (FIRST + (value >> 8 & 0x3FF)), (value & 0xFF) * 6f, now); }

    /** For menus: the colour {@code x} pixels along name gradient {@code preset} (0-7), or along a gradient of the given colours. */
    public static int preset(int preset, float x, long now) { return colour((char) (FIRST + 6 + preset), x, now); }
    public static int along(int[] stops, int count, float x, long now) {
        float turn = (now % 3200L) / 3200f - x * 0.022f;
        turn -= (float) Math.floor(turn);
        float p = turn * count;
        int i = (int) p % count;
        float t = p - (int) p;
        t = t * t * (3f - 2f * t);
        return mix(stops[i], stops[(i + 1) % count], t);
    }

    /** A fixed colour that stands for a rank or role in menus. */
    public static int accent(String rank, String staff) {
        int s = staffIndex(staff);
        if (s >= 0) return 0xFF000000 | STOPS[3 + s][0];
        int r = rankIndex(rank);
        return r < 0 ? 0xFF8891A5 : 0xFF000000 | STOPS[r][r == 0 ? 1 : 0];
    }
}
