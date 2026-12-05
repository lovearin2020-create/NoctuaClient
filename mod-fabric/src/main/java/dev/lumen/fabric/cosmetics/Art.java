package dev.lumen.fabric.cosmetics;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The shapes of the newer wings, hats and shields, as plain numbers: every game version draws them from here, so they
 * look the same everywhere. Wings are flat pieces in the plane of the wing (model pixels, x outwards from the back,
 * y downwards); hats are boxes around the head (head top at y = -8, the face towards -z); shields are pixel art.
 */
public final class Art {
    private Art() {}

    // ------------------------------------------------------------------ wings

    /** One flat four-cornered piece. Pieces with a lift are drawn twice, that far in front of and behind the wing, so both faces show them. */
    public static final class Q {
        public final float[] p = new float[8];
        public final int[] c = new int[4];
        public float z, lift;
    }

    public static boolean wings(String id) { return "wings_butterfly".equals(id) || "wings_phoenix".equals(id) || "wings_void".equals(id); }
    /** Whether the wing is see-through (drawn after everything behind it). */
    public static boolean sheer(String id) { return "wings_butterfly".equals(id); }

    /** How far the wing is swung open, and how much it is rolled, in degrees. */
    public static float[] flap(String id, float age, WingMotion m) {
        if ("wings_butterfly".equals(id)) { float f = (float) Math.sin(m.time(age, 2.6f) * 0.085f); return new float[]{38f + f * m.size(24f, 34f), -4f}; }
        if ("wings_void".equals(id)) { float f = (float) Math.sin(m.time(age, 2.2f) * 0.10f); return new float[]{30f + f * m.size(8f, 24f), -4f - f * 2f}; }
        float f = (float) Math.sin(m.time(age, 2.2f) * 0.12f);
        return new float[]{30f + f * m.size(10f, 26f), -6f - f * 3f};
    }

    private static final float K = 0.15f; // the wings were drawn on a sheet 150 wide; this brings them to model pixels
    private static List<Q> butterfly, phoenix, voidWing;
    private static float[][] voidStars;

    private static int argb(int rgb, float a) { return Math.round(Math.max(0, Math.min(1, a)) * 255f) << 24 | (rgb & 0xFFFFFF); }
    private static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t), g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t), bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    private static Q quad(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3, float z, float lift) {
        Q q = new Q();
        q.p[0] = x0 * K; q.p[1] = y0 * K; q.p[2] = x1 * K; q.p[3] = y1 * K; q.p[4] = x2 * K; q.p[5] = y2 * K; q.p[6] = x3 * K; q.p[7] = y3 * K;
        q.c[0] = c0; q.c[1] = c1; q.c[2] = c2; q.c[3] = c3; q.z = z; q.lift = lift;
        return q;
    }
    private static void line(List<Q> out, float x0, float y0, float x1, float y1, float half, int c, float z, float lift) {
        float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float nx = -dy / len * half, ny = dx / len * half;
        out.add(quad(x0 - nx, y0 - ny, c, x1 - nx, y1 - ny, c, x1 + nx, y1 + ny, c, x0 + nx, y0 + ny, c, z, lift));
    }
    private static void dot(List<Q> out, float x, float y, float r, int c, float z, float lift) {
        out.add(quad(x, y - r, c, x + r, y, c, x, y + r, c, x - r, y, c, z, lift));
    }
    private static void cubic(List<float[]> pts, float[] a, float[] b, float[] c, float[] d, int n) {
        for (int i = 1; i <= n; i++) {
            float t = i / (float) n, u = 1 - t;
            pts.add(new float[]{u * u * u * a[0] + 3 * u * u * t * b[0] + 3 * u * t * t * c[0] + t * t * t * d[0], u * u * u * a[1] + 3 * u * u * t * b[1] + 3 * u * t * t * c[1] + t * t * t * d[1]});
        }
    }
    private static void curve(List<float[]> pts, float[] a, float[] b, float[] c, int n) {
        for (int i = 1; i <= n; i++) {
            float t = i / (float) n, u = 1 - t;
            pts.add(new float[]{u * u * a[0] + 2 * u * t * b[0] + t * t * c[0], u * u * a[1] + 2 * u * t * b[1] + t * t * c[1]});
        }
    }
    private interface Tint { int at(float x, float y); }
    /** Fills an outline with pieces that all meet at one point of it. */
    private static void fan(List<Q> out, float cx, float cy, List<float[]> rim, Tint tint, float z) {
        int c = tint.at(cx, cy);
        for (int i = 0; i + 1 < rim.size(); i += 2) {
            float[] a = rim.get(i), b = rim.get(i + 1), d = rim.get(Math.min(i + 2, rim.size() - 1));
            out.add(quad(cx, cy, c, a[0], a[1], tint.at(a[0], a[1]), b[0], b[1], tint.at(b[0], b[1]), d[0], d[1], tint.at(d[0], d[1]), z, 0));
        }
    }
    private static boolean inside(List<float[]> poly, float x, float y) {
        boolean in = false;
        for (int i = 0, j = poly.size() - 1; i < poly.size(); j = i++) {
            float[] a = poly.get(i), b = poly.get(j);
            if ((a[1] > y) != (b[1] > y) && x < (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0]) in = !in;
        }
        return in;
    }

    private static List<Q> butterfly() {
        List<Q> out = new ArrayList<Q>();
        final Tint tint = new Tint() { public int at(float x, float y) {
            float d = (float) Math.sqrt(x * x + y * y) / 160f;
            return argb(d < 0.6f ? mix(0x6FF0FF, 0x8F7BFF, d / 0.6f) : mix(0x8F7BFF, 0xFF7BD5, (d - 0.6f) / 0.4f), 0.74f);
        } };
        int edge = argb(0x1B1740, 0.95f), vein = argb(0x1B1740, 0.5f), white = argb(0xFFFFFF, 0.9f);
        List<float[]> up = new ArrayList<float[]>(); up.add(new float[]{0, -6});
        cubic(up, new float[]{0, -6}, new float[]{30, -100}, new float[]{150, -120}, new float[]{150, -46}, 12);
        cubic(up, new float[]{150, -46}, new float[]{150, 6}, new float[]{60, 22}, new float[]{0, 8}, 12);
        List<float[]> low = new ArrayList<float[]>(); low.add(new float[]{0, 10});
        cubic(low, new float[]{0, 10}, new float[]{60, 22}, new float[]{118, 60}, new float[]{86, 104}, 10);
        cubic(low, new float[]{86, 104}, new float[]{52, 138}, new float[]{10, 70}, new float[]{0, 30}, 10);
        fan(out, 0, 1, up, tint, 0f); fan(out, 0, 20, low, tint, 0.02f);
        for (List<float[]> rim : new List[]{up, low}) for (int i = 0; i + 1 < rim.size(); i++) line(out, rim.get(i)[0], rim.get(i)[1], rim.get(i + 1)[0], rim.get(i + 1)[1], 2.4f, edge, 0.01f, 0.03f);
        float[][] veins = {{2, 0, 140, -62}, {2, 2, 146, -36}, {2, 2, 96, -98}, {2, 14, 84, 96}, {2, 18, 52, 104}, {2, 12, 100, 62}};
        for (float[] v : veins) line(out, v[0], v[1], v[2], v[3], 0.9f, vein, 0.01f, 0.03f);
        float[][] dots = {{128, -70, 5}, {138, -40, 4}, {112, -88, 4}, {76, 100, 4}, {90, 82, 3}};
        for (float[] d : dots) dot(out, d[0], d[1], d[2], white, 0.01f, 0.05f);
        return out;
    }

    /** A feathered wing like the angel's (flight feathers, then two rows of coverts over their roots), in fire colours. */
    private static List<Q> phoenix() {
        List<Q> out = new ArrayList<Q>();
        float[][] arm = {{0f, 0f}, {4.5f, -5.5f}, {10f, -8.5f}, {16f, -8.5f}, {21f, -6f}};
        float[][] rows = {{11, 9.5f, 19f, 0.30f, 0f}, {10, 5.5f, 9.5f, 0.42f, 0.5f}, {9, 3f, 4.5f, 0.62f, 1f}};
        int n0 = 0;
        for (float[] row : rows) {
            int n = (int) row[0];
            // the long feathers burn from red at the root to gold at the tip; the coverts over them are deeper
            int root = argb(row[4] == 0 ? 0xE8300C : row[4] < 1 ? 0xD4260A : 0xB81C08, 1f), mid = argb(row[4] == 0 ? 0xFF8A1E : 0xFF6A14, 1f), tip = argb(row[4] == 0 ? 0xFFE27A : row[4] < 1 ? 0xFFB238 : 0xFF8A1E, 1f);
            int edge = argb(row[4] == 0 ? 0xFFF3C4 : 0xFFC04A, 0.9f);
            for (int i = 0; i < n; i++, n0++) {
                float t = i / (float) (n - 1), f = (0.06f + t * 0.94f) * (arm.length - 1);
                int a = Math.min(arm.length - 2, (int) f);
                float bx = arm[a][0] + (arm[a + 1][0] - arm[a][0]) * (f - a), by = arm[a][1] + (arm[a + 1][1] - arm[a][1]) * (f - a);
                double ang = Math.toRadians(100 - 62 * Math.pow(t, 1.25));
                float len = row[1] + (row[2] - row[1]) * (float) Math.pow(t, 0.8), w = len * row[3] * 0.5f;
                float dx = (float) Math.cos(ang), dy = (float) Math.sin(ang), mx = bx + dx * len * 0.55f, my = by + dy * len * 0.55f;
                float z = row[4] * 0.12f + (n0 % 2) * 0.02f;
                float[] p = {bx, by, mx - dy * w, my + dx * w, bx + dx * len, by + dy * len, mx + dy * w, my - dx * w};
                for (int k = 0; k < 8; k++) p[k] /= K;
                out.add(quad(p[0], p[1], root, p[2], p[3], mid, p[4], p[5], tip, p[6], p[7], mid, z, 0));
                line(out, p[2], p[3], p[4], p[5], 0.4f, edge, z, 0.01f); line(out, p[4], p[5], p[6], p[7], 0.4f, edge, z, 0.01f);
                line(out, p[0], p[1], p[4], p[5], 0.3f, edge, z, 0.01f);
            }
        }
        for (int i = 0; i + 1 < arm.length; i++) { // the arm of the wing, over the roots
            float w0 = 1.5f - i * 0.22f, w1 = 1.5f - (i + 1) * 0.22f;
            out.add(quad(arm[i][0] / K, (arm[i][1] - w0) / K, argb(0xFFD35A, 1f), arm[i][0] / K, (arm[i][1] + w0 * 0.6f) / K, argb(0xE8300C, 1f),
                    arm[i + 1][0] / K, (arm[i + 1][1] + w1 * 0.6f) / K, argb(0xE8300C, 1f), arm[i + 1][0] / K, (arm[i + 1][1] - w1) / K, argb(0xFFD35A, 1f), 0.3f, 0));
        }
        return out;
    }

    private static List<float[]> voidRim;
    private static List<Q> voidWing() {
        List<Q> out = new ArrayList<Q>();
        List<float[]> rim = new ArrayList<float[]>();
        rim.add(new float[]{150, -104});
        curve(rim, new float[]{150, -104}, new float[]{128, -54}, new float[]{152, -10}, 6);
        curve(rim, new float[]{152, -10}, new float[]{112, -22}, new float[]{102, 32}, 6);
        curve(rim, new float[]{102, 32}, new float[]{72, 2}, new float[]{52, 54}, 6);
        curve(rim, new float[]{52, 54}, new float[]{30, 12}, new float[]{0, 30}, 6);
        rim.add(new float[]{0, 0});
        final Tint tint = new Tint() { public int at(float x, float y) {
            float d = (float) Math.sqrt((x - 36) * (x - 36) + (y + 84) * (y + 84)) / 150f;
            return argb(mix(0x0B0716, 0x3A1A86, d), 1f);
        } };
        fan(out, 36, -84, rim, tint, 0f);
        int line = argb(0xB98CFF, 1f), bone = argb(0xD4BBFF, 1f);
        for (int i = 0; i + 1 < rim.size(); i++) line(out, rim.get(i)[0], rim.get(i)[1], rim.get(i + 1)[0], rim.get(i + 1)[1], 1.4f, line, 0, 0.02f);
        line(out, 36, -84, 150, -104, 2.2f, bone, 0, 0.03f); line(out, 0, 0, 36, -84, 2.6f, bone, 0, 0.03f);
        float[][] fingers = {{152, -10}, {102, 32}, {52, 54}};
        for (float[] t : fingers) line(out, 36, -84, t[0], t[1], 1.1f, argb(0xB98CFF, 0.75f), 0, 0.02f);
        voidRim = new ArrayList<float[]>(rim); voidRim.add(new float[]{36, -84});
        Random rnd = new Random(31);
        List<float[]> stars = new ArrayList<float[]>();
        while (stars.size() < 30) {
            float x = rnd.nextFloat() * 150, y = -104 + rnd.nextFloat() * 158;
            if (inside(voidRim, x, y)) stars.add(new float[]{x, y, 1.3f + rnd.nextFloat() * 1.6f, 0.8f + rnd.nextFloat() * 2.2f, rnd.nextFloat() * 6.28f});
        }
        voidStars = stars.toArray(new float[0][]);
        return out;
    }

    /** One wing as it is at this moment: the fixed pieces, then whatever moves on it (stars, embers). */
    public static List<Q> wing(String id, float age) {
        if ("wings_butterfly".equals(id)) { if (butterfly == null) butterfly = butterfly(); return butterfly; }
        List<Q> out;
        if ("wings_void".equals(id)) {
            if (voidWing == null) voidWing = voidWing();
            out = new ArrayList<Q>(voidWing);
            for (float[] s : voidStars) {
                float a = 0.25f + 0.75f * (0.5f + 0.5f * (float) Math.sin(age * 0.05f * s[3] + s[4]));
                dot(out, s[0], s[1], s[2], argb(s[3] > 2.2f ? 0xD9C4FF : 0xFFFFFF, a), 0, 0.04f);
            }
            return out;
        }
        if (phoenix == null) phoenix = phoenix();
        out = new ArrayList<Q>(phoenix);
        Random rnd = new Random(9);
        for (int i = 0; i < 9; i++) { // embers falling from the feather tips
            float x = 40 + rnd.nextFloat() * 130, speed = 0.012f + rnd.nextFloat() * 0.014f, off = rnd.nextFloat(), size = 1.8f + rnd.nextFloat() * 2f;
            float p = (age * speed + off) % 1f;
            dot(out, x + (float) Math.sin(p * 9 + i) * 4, 40 + p * 100, size * (1 - p * 0.5f), argb(p < 0.5f ? 0xFFE27A : 0xFF8A2E, (float) Math.sin(p * Math.PI)), 0.1f, 0.05f);
        }
        return out;
    }

    // ------------------------------------------------------------------ hats

    public static boolean hat(String id) { return "hat_headband".equals(id) || "hat_straw".equals(id) || "hat_owlmask".equals(id) || "hat_santa".equals(id); }

    private static float[] b(double x1, double y1, double z1, double x2, double y2, double z2, int rgb) {
        return new float[]{(float) Math.min(x1, x2), (float) Math.min(y1, y2), (float) Math.min(z1, z2), (float) Math.max(x1, x2), (float) Math.max(y1, y2), (float) Math.max(z1, z2), rgb};
    }

    /** The hat's boxes: {x1, y1, z1, x2, y2, z2, rgb}. */
    public static float[][] hatBoxes(String id, float age) {
        List<float[]> o = new ArrayList<float[]>();
        if ("hat_headband".equals(id)) {
            int red = 0xE23C3C, dark = 0xC22B2B;
            o.add(b(-4.35, -6.7, -4.35, 4.35, -4.9, -4.0, red)); o.add(b(-4.35, -6.7, 4.0, 4.35, -4.9, 4.35, red));
            o.add(b(-4.35, -6.7, -4.0, -4.0, -4.9, 4.0, red)); o.add(b(4.0, -6.7, -4.0, 4.35, -4.9, 4.0, red));
            o.add(b(-4.37, -6.72, -4.37, 4.37, -6.3, -4.0, 0xFF6A5E));
            o.add(b(-1.5, -6.5, -4.6, 1.5, -5.1, -4.35, 0xB8BCC6)); o.add(b(-0.9, -6.0, -4.7, 0.9, -5.6, -4.6, 0x555A66));
            o.add(b(-0.9, -6.9, 4.35, 0.9, -4.7, 5.2, dark)); // the knot
            for (int s = -1; s <= 1; s += 2) { // two tails that flutter behind
                for (int i = 0; i < 6; i++) {
                    double z = 5.2 + i * 1.25, sway = Math.sin(age * 0.16 + i * 0.8 + s) * 0.14 * (i + 1);
                    double y = -5.9 + i * (s < 0 ? 0.55 : 0.2) + sway, x = s * (0.5 + i * 0.28) + Math.cos(age * 0.11 + i * 0.6) * 0.08 * i;
                    o.add(b(x - 0.16, y - 0.6 + i * 0.05, z, x + 0.16, y + 0.6 - i * 0.05, z + 1.3, s < 0 ? dark : red));
                }
            }
        } else if ("hat_straw".equals(id)) {
            int straw = 0xE6C76C, shade = 0xC9A548, light = 0xEDD27E;
            o.add(b(-7.2, -8.9, -4.6, 7.2, -8.2, 4.6, straw)); o.add(b(-4.6, -8.9, -7.2, 4.6, -8.2, 7.2, straw)); o.add(b(-6.1, -8.9, -6.1, 6.1, -8.2, 6.1, straw));
            o.add(b(-7.4, -8.75, -3.4, 7.4, -8.35, 3.4, shade)); o.add(b(-3.4, -8.75, -7.4, 3.4, -8.35, 7.4, shade)); // the woven rim
            o.add(b(-4.2, -11.0, -4.2, 4.2, -8.9, 4.2, light));
            o.add(b(-3.6, -12.2, -3.6, 3.6, -11.0, 3.6, light)); o.add(b(-2.6, -12.9, -2.6, 2.6, -12.2, 2.6, straw));
            o.add(b(-4.35, -10.2, -4.35, 4.35, -8.95, 4.35, 0xD43A34));
            o.add(b(4.35, -10.0, 0.4, 4.6, -7.4, 1.6, 0xB82E2A)); // the ribbon's end, hanging at the side
        } else if ("hat_santa".equals(id)) {
            int red = 0xE0283C, deep = 0xC01E30, fur = 0xFFFFFF;
            o.add(b(-4.7, -9.7, -4.7, 4.7, -7.7, 4.7, fur));                 // the fur band
            o.add(b(-4.15, -11.5, -4.15, 4.15, -9.7, 4.15, red));
            o.add(b(-3.4, -13.1, -3.1, 3.4, -11.5, 3.7, deep));
            o.add(b(-2.6, -14.5, -1.9, 2.6, -13.1, 4.0, red));
            o.add(b(-1.9, -15.5, 0.1, 1.9, -14.5, 4.7, deep));               // the top folds over towards the back
            double sw = Math.sin(age * 0.11) * 0.35, sw2 = Math.sin(age * 0.11 - 0.6) * 0.55;
            o.add(b(-1.3 + sw * 0.4, -15.3, 2.8, 1.3 + sw * 0.4, -14.0, 6.2, red));
            o.add(b(-1.0 + sw, -14.3, 5.2, 1.0 + sw, -12.4, 7.0, deep));
            o.add(b(-1.45 + sw2, -12.9, 4.9, 1.45 + sw2, -10.2, 7.7, fur));  // the pompom, swinging a little
        } else if ("hat_owlmask".equals(id)) {
            int body = 0x3A2A6E, dark = 0x2A1D52, rim = 0x8F6BE0, amber = 0xFFB52E, pupil = 0x0A0714;
            // pushed up onto the top of the head, so it leans back as it rises
            o.add(b(-3.0, -9.4, -4.7, 3.0, -8.0, -4.0, body));
            o.add(b(-3.7, -10.9, -4.45, 3.7, -9.4, -3.7, body));
            o.add(b(-3.7, -12.4, -4.2, 3.7, -10.9, -3.4, body));
            o.add(b(-3.3, -13.4, -3.9, 3.3, -12.4, -3.1, dark));
            for (int s = -1; s <= 1; s += 2) {
                o.add(b(s * 2.3, -14.9, -3.7, s * 3.7, -13.4, -2.9, dark));          // ear tufts
                o.add(b(s * 2.7, -15.6, -3.6, s * 3.5, -14.9, -3.0, rim));
                o.add(b(s * 0.7, -12.3, -4.55, s * 3.1, -10.1, -4.3, amber));          // the eyes
                o.add(b(s * 1.4, -11.7, -4.65, s * 2.4, -10.7, -4.5, pupil));
                o.add(b(s * 3.7, -12.4, -4.25, s * 3.9, -9.4, -3.5, rim));
            }
            o.add(b(-0.55, -10.2, -4.95, 0.55, -9.0, -4.6, 0xE89A1C)); // beak
        }
        return o.toArray(new float[0][]);
    }

    // ------------------------------------------------------------------ shields

    private static final String[] KITE = {
            "SSSSSSSSSS", "STTTWWTTTS", "STTWWWWTTS", "STTTWWTTTS", "STTTTTTTTS", "SWTTTTTTWS", "SWWTTTTWWS",
            "StWWTTWWtS", ".StWWWWtS.", ".SttWWttS.", "..SttttS..", "...SttS...", "....SS...."};
    private static final String[] CRYSTAL = {
            "....xx....", "...xabx...", "..xaabbx..", ".xahabbbx.", "xaahabbbbx", "xaaaabbbbx", "xddddeeeex",
            "xddddeeeex", ".xdddeeex.", ".xdddeeex.", "..xddeex..", "...xdex...", "....xx...."};
    private static final String[] ECLIPSE = {
            "...GGGG...", ".GGKKKKGG.", ".GKkkKKKG.", "GKkKKKKKKG", "GKkKKKKKKG", "GKKKKKKKKG", "GKKKKKKKKG",
            "GKKKKKKKKG", "GKKKKKKKKG", ".GKKKKKKG.", ".GGKKKKGG.", "...GGGG..."};

    private static String bare(String id) { int i = id.indexOf('#'); return i < 0 ? id : id.substring(0, i); }
    /** The shield's pixels, one letter each ('.' is empty); null when the shield is not one of these. */
    public static String[] shield(String id) {
        String s = bare(id);
        return "shield_kite".equals(s) ? KITE : "shield_crystal".equals(s) ? CRYSTAL : "shield_eclipse".equals(s) ? ECLIPSE : null;
    }
    /** Shields that give off their own light. */
    public static boolean shieldGlows(String id) { String s = bare(id); return "shield_crystal".equals(s) || "shield_eclipse".equals(s); }
    /** Shields whose pixels change, so they cannot be drawn once and kept. */
    public static boolean shieldMoves(String id) { return "shield_eclipse".equals(bare(id)); }
    /** "shield_kite" with the wearer's team colour attached, as the renderers pass it around. */
    public static String withTeam(String id, int rgb) { return "shield_kite".equals(id) && rgb >= 0 ? id + "#" + Integer.toHexString(rgb & 0xFFFFFF) : id; }

    /** The colour of one pixel, or -1 for none. */
    public static int shieldColor(String id, char c, int row, int col, float age) {
        switch (c) {
            case 'S': return 0xB8C0CC; case 'W': return 0xF4F1EA;
            case 'T': case 't': {
                int team = 0xD63A3A, i = id.indexOf('#');
                if (i >= 0) try { team = Integer.parseInt(id.substring(i + 1), 16); } catch (NumberFormatException ignored) {}
                return c == 'T' ? team : mix(team, 0x000000, 0.28f);
            }
            case 'x': return 0xE8FBFF; case 'a': return 0xBFF4FF; case 'b': return 0x7FE3FF; case 'd': return 0x49BFE8; case 'e': return 0x2F96C9; case 'h': return 0xFFFFFF;
            case 'K': return 0x08070D; case 'k': return 0x241E36;
            case 'G': { // a light that runs round the rim
                double a = Math.atan2(row - 5.5, col - 4.5), at = (age * 0.07) % (Math.PI * 2);
                double tau = Math.PI * 2, d = Math.abs(((a - at) % tau + tau + Math.PI) % tau - Math.PI);
                return mix(0xD98A12, 0xFFF3C4, (float) Math.max(0, 1 - d / 1.3));
            }
            default: return -1;
        }
    }
}
