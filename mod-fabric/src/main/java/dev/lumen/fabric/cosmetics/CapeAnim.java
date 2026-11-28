package dev.lumen.fabric.cosmetics;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.util.Random;

/** The capes that move: each is painted again for the moment it is shown at. Plain Java2D, shared by every game version. */
public final class CapeAnim {
    private CapeAnim() {}

    public static boolean is(String id) {
        return "cape_eclipse".equals(id) || "cape_starfall".equals(id) || "cape_nebula".equals(id)
                || "cape_moonlit".equals(id) || "cape_koi".equals(id) || "cape_owl".equals(id) || "cape_thunder".equals(id);
    }

    private static Color rgba(int rgb, double a) { return new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) Math.max(0, Math.min(255, a))); }

    private static void glow(Graphics2D g, double x, double y, double r, int rgb, double alpha) {
        g.setPaint(new RadialGradientPaint((float) x, (float) y, (float) r, new float[]{0f, 1f}, new Color[]{rgba(rgb, alpha), rgba(rgb, 0)}));
        g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
    }

    /** Stars that keep their places and fade in and out, each at its own pace. */
    private static void twinkle(Graphics2D g, int w, int h, double t, int seed, int n) {
        Random rnd = new Random(seed);
        for (int i = 0; i < n; i++) {
            double x = rnd.nextDouble() * w, y = rnd.nextDouble() * h, s = w * (0.006 + rnd.nextDouble() * 0.012);
            double a = 0.35 + 0.65 * (0.5 + 0.5 * Math.sin(t * (0.8 + rnd.nextDouble() * 2.2) + rnd.nextDouble() * 6.28));
            g.setColor(rgba(0xFFFFFF, 235 * a));
            g.fill(new Ellipse2D.Double(x - s, y - s, s * 2, s * 2));
        }
    }

    /** Paints one face (w by h) of the cape as it looks t seconds in. */
    public static void paint(Graphics2D g, String id, int w, int h, double t) {
        if ("cape_nebula".equals(id)) nebula(g, w, h, t);
        else if ("cape_starfall".equals(id)) starfall(g, w, h, t);
        else if ("cape_moonlit".equals(id)) moonlit(g, w, h, t);
        else if ("cape_koi".equals(id)) koi(g, w, h, t);
        else if ("cape_owl".equals(id)) owl(g, w, h, t);
        else if ("cape_thunder".equals(id)) thunder(g, w, h, t);
        else eclipse(g, w, h, t);
    }

    private static void nebula(Graphics2D g, int w, int h, double t) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x0A0620), 0, h, new Color(0x160B3A)));
        g.fillRect(0, 0, w, h);
        int[] cols = {0xFF4FA3, 0x7A5BFF, 0x2FD0E0, 0xFF8A3D};
        for (int i = 0; i < 4; i++) {
            double a = t * (0.35 + i * 0.09) + i * 1.7;
            double x = w * (0.5 + 0.38 * Math.sin(a)), y = h * (0.5 + 0.36 * Math.cos(a * 0.8 + i));
            glow(g, x, y, w * (0.75 + 0.12 * Math.sin(t * 0.6 + i)), cols[i], i == 3 ? 95 : 150);
        }
        twinkle(g, w, h, t, 71, 26);
    }

    private static void starfall(Graphics2D g, int w, int h, double t) {
        g.setPaint(new LinearGradientPaint(0, 0, 0, h, new float[]{0f, 0.65f, 1f}, new Color[]{new Color(0x04071A), new Color(0x0D1B4D), new Color(0x1E3A7A)}));
        g.fillRect(0, 0, w, h);
        twinkle(g, w, h, t, 19, 34);
        Random rnd = new Random(5);
        for (int i = 0; i < 4; i++) {
            double period = 1.9 + rnd.nextDouble() * 1.6, p = (t / period + rnd.nextDouble()) % 1.0;
            double sx = w * (0.15 + rnd.nextDouble() * 0.9), sy = -h * 0.1 + rnd.nextDouble() * h * 0.35;
            if (p > 0.55) continue; // a pause between falls
            double k = p / 0.55, x = sx - w * 0.9 * k, y = sy + h * 0.75 * k, len = w * 0.42;
            double fade = Math.sin(k * Math.PI);
            g.setStroke(new BasicStroke(Math.max(1f, w * 0.02f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setPaint(new GradientPaint((float) x, (float) y, rgba(0xFFFFFF, 240 * fade), (float) (x + len * 0.77), (float) (y - len * 0.64), rgba(0x9FC4FF, 0)));
            g.draw(new Line2D.Double(x, y, x + len * 0.77, y - len * 0.64));
            glow(g, x, y, w * 0.07, 0xFFFFFF, 220 * fade);
        }
    }

    private static void eclipse(Graphics2D g, int w, int h, double t) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x05060F), 0, h, new Color(0x1A1238)));
        g.fillRect(0, 0, w, h);
        twinkle(g, w, h, t, 43, 28);
        double cx = w * 0.5, cy = h * 0.34, r = w * 0.27;
        double phase = (t / 9.0) % 1.0;                 // the shadow crosses once every nine seconds
        double off = (phase * 2 - 1) * r * 2.3;         // from one side to the other
        double total = Math.max(0, 1 - Math.abs(off) / (r * 0.6)); // 1 when the shadow sits right on the moon
        glow(g, cx, cy, r * (2.1 + 0.7 * total), 0xF5C542, 70 + 150 * total);
        g.setColor(new Color(0xF4EFD8));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        java.awt.Shape old = g.getClip();
        g.setClip(new Ellipse2D.Double(cx - r - 1, cy - r - 1, r * 2 + 2, r * 2 + 2));
        g.setColor(new Color(0x07060F));
        g.fill(new Ellipse2D.Double(cx + off - r * 1.02, cy - r * 1.02, r * 2.04, r * 2.04));
        g.setClip(old);
        if (total > 0) {
            g.setStroke(new BasicStroke((float) (w * 0.018)));
            g.setColor(rgba(0xFFD86B, 255 * total));
            g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        }
        // a thin band of light across the lower half that swells at totality
        g.setPaint(new LinearGradientPaint(0, (float) (h * 0.62), 0, h, new float[]{0f, 1f}, new Color[]{rgba(0xF5C542, 0), rgba(0xF5C542, 40 + 90 * total)}));
        g.fillRect(0, (int) (h * 0.62), w, h);
    }

    // ---- the quieter capes: a still picture with one part of it alive ----

    /** A shape from SVG path text (absolute M, L, C, Q and Z only). */
    static java.awt.geom.Path2D path(String d) {
        java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([MLCQZ])([^MLCQZ]*)").matcher(d);
        while (m.find()) {
            String[] a = m.group(2).trim().isEmpty() ? new String[0] : m.group(2).trim().split("[ ,]+");
            double[] v = new double[a.length];
            for (int i = 0; i < a.length; i++) v[i] = Double.parseDouble(a[i]);
            char c = m.group(1).charAt(0);
            if (c == 'M') p.moveTo(v[0], v[1]);
            else if (c == 'L') for (int i = 0; i + 1 < v.length; i += 2) p.lineTo(v[i], v[i + 1]);
            else if (c == 'C') for (int i = 0; i + 5 < v.length; i += 6) p.curveTo(v[i], v[i + 1], v[i + 2], v[i + 3], v[i + 4], v[i + 5]);
            else if (c == 'Q') for (int i = 0; i + 3 < v.length; i += 4) p.quadTo(v[i], v[i + 1], v[i + 2], v[i + 3]);
            else p.closePath();
        }
        return p;
    }

    /** Puts the drawing on a 160-wide sheet with its origin where the pictures were designed around; returns what to restore. */
    private static java.awt.geom.AffineTransform sheet(Graphics2D g, int w) {
        java.awt.geom.AffineTransform old = g.getTransform();
        double u = w / 160.0;
        g.translate(w / 2.0, 125 * u);
        g.scale(u, u);
        return old;
    }

    private static void moonlit(Graphics2D g, int w, int h, double t) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x070B24), 0, h, new Color(0x243A7A)));
        g.fillRect(0, 0, w, h);
        twinkle(g, w, h, t * 0.5, 23, 30);
        java.awt.geom.AffineTransform old = sheet(g, w);
        double pulse = 0.5 + 0.5 * Math.sin(t * 0.9);
        glow(g, 18, -38, 62 + 16 * pulse, 0xCFE0FF, 70 + 80 * pulse);
        java.awt.geom.Area moon = new java.awt.geom.Area(new Ellipse2D.Double(18 - 38, -38 - 38, 76, 76));
        moon.subtract(new java.awt.geom.Area(new Ellipse2D.Double(34 - 33, -48 - 33, 66, 66)));
        g.setColor(new Color(0xF3F0D8));
        g.fill(moon);
        g.setColor(rgba(0x050818, 220));
        g.fill(path("M-80,131 L-80,70 Q-50,40 -20,74 Q10,50 40,80 Q60,62 80,76 L80,131 Z"));
        g.setTransform(old);
    }

    private static void fish(Graphics2D g, double x, double y, double deg, boolean red) {
        java.awt.geom.AffineTransform old = g.getTransform();
        g.translate(x, y); g.rotate(Math.toRadians(deg));
        Color white = new Color(0xF4F1EA), scarlet = new Color(0xE8412F);
        g.setColor(red ? scarlet : white);
        g.fill(path("M0,40 C-10,50 -20,62 -22,72 C-10,66 -4,60 0,52 C4,60 10,66 22,72 C20,62 10,50 0,40 Z"));
        g.setColor(rgba(0xF4F1EA, 205));
        g.fill(path("M-13,-8 C-26,-4 -30,6 -26,12 C-20,8 -15,4 -12,0 Z"));
        g.fill(path("M13,-8 C26,-4 30,6 26,12 C20,8 15,4 12,0 Z"));
        g.setColor(white);
        g.fill(path("M0,-42 C16,-36 18,10 4,34 L0,40 L-4,34 C-18,10 -16,-36 0,-42 Z"));
        g.setColor(scarlet);
        if (red) {
            g.fill(path("M0,-42 C12,-38 15,-22 13,-12 C4,-18 -6,-18 -13,-12 C-15,-22 -12,-38 0,-42 Z"));
            g.fill(new Ellipse2D.Double(3 - 9, 12 - 12, 18, 24));
        } else {
            g.fill(new Ellipse2D.Double(-2 - 9, -10 - 13, 18, 26));
            g.setColor(new Color(0xF0A020));
            g.fill(new Ellipse2D.Double(3 - 6, 20 - 8, 12, 16));
        }
        g.setColor(new Color(0x111111));
        g.fill(new Ellipse2D.Double(-7.6, -33.6, 3.2, 3.2)); g.fill(new Ellipse2D.Double(4.4, -33.6, 3.2, 3.2));
        g.setTransform(old);
    }

    private static void koi(Graphics2D g, int w, int h, double t) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x141A22), 0, h, new Color(0x0B1F2A)));
        g.fillRect(0, 0, w, h);
        java.awt.geom.AffineTransform old = sheet(g, w);
        // rings that widen and fade, each pond spot in its own time
        double[][] spots = {{-30, -60}, {35, 40}, {-40, 90}, {50, -95}};
        g.setStroke(new BasicStroke(1.6f));
        for (int i = 0; i < spots.length; i++) {
            for (int k = 0; k < 3; k++) {
                double p = (t * 0.22 + i * 0.27 + k / 3.0) % 1.0, r = 8 + p * 44;
                g.setColor(rgba(0x7FB6C9, 70 * (1 - p)));
                g.draw(new Ellipse2D.Double(spots[i][0] - r, spots[i][1] - r, r * 2, r * 2));
            }
        }
        fish(g, -22, -30, 28 + 4 * Math.sin(t * 0.8), true);
        fish(g, 26, 44, 205 + 4 * Math.sin(t * 0.8 + 2), false);
        double[][] pads = {{52, -70}, {-55, 60}, {-10, 105}};
        for (double[] p : pads) {
            g.setColor(rgba(0x3F8A5A, 190));
            g.fill(new java.awt.geom.Arc2D.Double(p[0] - 9, p[1] - 9, 18, 18, 20, 320, java.awt.geom.Arc2D.PIE));
        }
        g.setTransform(old);
    }

    /** The owl's face, as on the cape and on the mask: 108 wide, around its own middle. */
    static void owlFace(Graphics2D g, int body, boolean shut) {
        g.setColor(new Color(body));
        g.fill(path("M-42,-40 L-30,-66 L-12,-46 Q0,-50 12,-46 L30,-66 L42,-40 Q54,0 40,44 Q20,70 0,70 Q-20,70 -40,44 Q-54,0 -42,-40 Z"));
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(rgba(0xFFFFFF, 34));
        double[][] rows = {{-22, 20, 14}, {8, 20, 14}, {-8, 38, 16}, {-28, 40, 12}, {16, 40, 12}};
        for (double[] r : rows) g.draw(new java.awt.geom.QuadCurve2D.Double(r[0], r[1], r[0] + r[2] / 2, r[1] + 8, r[0] + r[2], r[1]));
        for (int s = -1; s <= 1; s += 2) {
            double x = s * 19;
            g.setColor(new Color(0x0A0714)); g.fill(new Ellipse2D.Double(x - 17, -33, 34, 34));
            if (shut) {
                g.setColor(new Color(0xE89A1C));
                g.draw(new java.awt.geom.QuadCurve2D.Double(x - 11, -16, x, -10, x + 11, -16));
            } else {
                g.setColor(new Color(0xFFB52E)); g.fill(new Ellipse2D.Double(x - 13, -29, 26, 26));
                g.setColor(new Color(0x0A0714)); g.fill(new Ellipse2D.Double(x - 6, -22, 12, 12));
                g.setColor(Color.WHITE); g.fill(new Ellipse2D.Double(x + 0.8, -22.2, 4.4, 4.4));
            }
        }
        g.setColor(new Color(0xE89A1C));
        g.fill(path("M-6,-4 L6,-4 L0,10 Z"));
    }

    private static void owl(Graphics2D g, int w, int h, double t) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x2A1D52), 0, h, new Color(0x0C0918)));
        g.fillRect(0, 0, w, h);
        twinkle(g, w, h * 3 / 5, t * 0.5, 61, 18);
        java.awt.geom.AffineTransform old = sheet(g, w);
        glow(g, 0, -30, 66, 0xB9A5FF, 105);
        g.setColor(rgba(0xE9E3FF, 30)); g.fill(new Ellipse2D.Double(-52, -82, 104, 104));
        double blink = t % 5.5;
        g.translate(0, -8);
        owlFace(g, 0x1B1430, blink < 0.16 || (blink > 0.34 && blink < 0.46)); // a double blink now and then
        g.translate(0, 8);
        g.setColor(new Color(0x0A0714));
        g.fill(path("M-80,66 Q-20,56 80,72 L80,82 Q-10,66 -80,78 Z"));
        g.setColor(new Color(0xE89A1C));
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double[][] toes = {{-16, 60, 70}, {-8, 62, 71}, {8, 62, 71}, {16, 60, 70}};
        for (double[] toe : toes) g.draw(new Line2D.Double(toe[0], toe[1], toe[0], toe[2]));
        g.setTransform(old);
    }

    private static void thunder(Graphics2D g, int w, int h, double t) {
        g.setPaint(new LinearGradientPaint(0, 0, 0, h, new float[]{0f, 0.55f, 1f}, new Color[]{new Color(0x2B3148), new Color(0x171A28), new Color(0x0C0E16)}));
        g.fillRect(0, 0, w, h);
        // it strikes every three seconds: a flash, a flicker, and an afterglow that dies away
        double p = t % 3.0;
        double strike = p < 0.10 ? 1 : p < 0.16 ? 0.25 : p < 0.30 ? 0.9 : p < 0.9 ? Math.max(0, 0.6 * (1 - (p - 0.30) / 0.6)) : 0;
        java.awt.geom.AffineTransform old = sheet(g, w);
        Random rnd = new Random(11);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(rgba(0x9FB4E6, 120));
        for (int i = 0; i < 26; i++) {
            double x = -78 + rnd.nextDouble() * 156, y = -50 + (rnd.nextDouble() * 190 + t * 150) % 190;
            g.draw(new Line2D.Double(x, y, x - 4, y + 12));
        }
        java.awt.geom.Path2D bolt = path("M8,-58 L-22,4 L0,2 L-26,70 L30,-14 L6,-12 L28,-58 Z");
        if (strike > 0) {
            glow(g, 0, 0, 95, 0xFFE46B, 170 * strike);
            g.setColor(rgba(0xFFF8C8, 255 * Math.min(1, strike * 1.3)));
            g.fill(bolt);
        }
        int[][] clouds = {{-40, -92, 46, 24, 0x3D445C}, {30, -98, 52, 26, 0x474F6A}, {0, -78, 60, 24, 0x343A50}, {-58, -70, 30, 16, 0x2C3145}, {56, -72, 32, 16, 0x2C3145}};
        for (int[] c : clouds) {
            int base = c[4], lit = 0xC9D2F0;
            int r = (int) ((base >> 16 & 255) + ((lit >> 16 & 255) - (base >> 16 & 255)) * strike * 0.5), gg = (int) ((base >> 8 & 255) + ((lit >> 8 & 255) - (base >> 8 & 255)) * strike * 0.5), b = (int) ((base & 255) + ((lit & 255) - (base & 255)) * strike * 0.5);
            g.setColor(new Color(r, gg, b));
            g.fill(new Ellipse2D.Double(c[0] - c[2], c[1] - c[3], c[2] * 2, c[3] * 2));
        }
        g.setTransform(old);
        if (strike > 0) { g.setColor(rgba(0xDDE6FF, 46 * strike)); g.fillRect(0, 0, w, h); }
    }
}
