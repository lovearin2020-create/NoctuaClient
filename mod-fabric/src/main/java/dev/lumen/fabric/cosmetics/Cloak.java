package dev.lumen.fabric.cosmetics;

import java.util.ArrayList;
import java.util.List;

/**
 * The Santa cloak: a cloth that hangs from the shoulders and is worn in the wings slot. Plain numbers, so every game
 * version draws the same cloth. Model pixels (1/16 block), y downwards, the back of the player towards +z.
 */
public final class Cloak {
    private Cloak() {}

    public static boolean is(String id) { return "wings_santacloak".equals(id); }

    /** One four-cornered piece of the cloth: x, y, z of each corner, and each corner's colour. */
    public static final class Piece {
        public final float[] p = new float[12];
        public final int[] c = new int[4];
    }

    private static final int COLS = 28, ROWS = 16;
    private static final float LENGTH = 19.6f;
    private static final int RED = 0xD31C30, RED_DEEP = 0x7A0C1A, FUR = 0xF6F3EC, FUR_SHADE = 0xD9D6CF, GOLD = 0xE9B93A;

    private static int shade(int rgb, float k) {
        int r = Math.min(255, (int) ((rgb >> 16 & 255) * k)), g = Math.min(255, (int) ((rgb >> 8 & 255) * k)), b = Math.min(255, (int) ((rgb & 255) * k));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
    private static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) ((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t), g = (int) ((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t), bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | bl;
    }

    private static void box(List<Piece> out, float x1, float y1, float z1, float x2, float y2, float z2, int rgb) {
        float[][] f = {
                {x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, 1f}, {x1, y2, z2, x2, y2, z2, x2, y2, z1, x1, y2, z1, 0.66f},
                {x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, 0.88f}, {x2, y1, z2, x2, y2, z2, x1, y2, z2, x1, y1, z2, 0.88f},
                {x1, y1, z2, x1, y2, z2, x1, y2, z1, x1, y1, z1, 0.76f}, {x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, 0.76f}};
        for (float[] q : f) {
            Piece pc = new Piece();
            System.arraycopy(q, 0, pc.p, 0, 12);
            int c = shade(rgb, q[12]);
            pc.c[0] = pc.c[1] = pc.c[2] = pc.c[3] = c;
            out.add(pc);
        }
    }

    /**
     * The cloak at this moment.
     * @param lean  how far the wearer's movement lifts it off the back, in degrees (the game's own cape angle; about 6 standing)
     * @param sway  how far it swings to the side, in degrees
     * @param speed 0 standing still to 1 running
     * @param age   the wearer's age in ticks
     * @param armored whether a chestplate is worn: the cloak then sits outside it
     */
    public static List<Piece> build(float lean, float sway, float speed, float age, boolean armored) {
        float out0 = armored ? 1.15f : 0f;
        List<Piece> out = new ArrayList<Piece>(COLS * ROWS + 40);
        speed = Math.max(0f, Math.min(1f, speed));
        // a running wearer's legs kick back: the cloth rides out over them instead of letting them through
        lean = Math.max(lean + 14f * speed, 6f + 38f * speed);
        lean = Math.max(2f, Math.min(118f, lean));
        sway = Math.max(-40f, Math.min(40f, sway));
        float[][][] at = new float[ROWS + 1][COLS + 1][3];
        float[][] lit = new float[ROWS + 1][COLS + 1];
        float cy = 0.35f, cz = 2.25f + out0, ds = LENGTH / ROWS;
        float side = (float) Math.sin(Math.toRadians(sway));
        for (int r = 0; r <= ROWS; r++) {
            float v = r / (float) ROWS;
            // the cloth bends away from the back more the further down it hangs
            double th = Math.toRadians(lean * (0.22f + 0.78f * v));
            if (r > 0) { cy += Math.cos(th) * ds; cz += Math.sin(th) * ds; }
            float half = 4.7f + 3.7f * (float) Math.pow(v, 0.8);
            for (int c = 0; c <= COLS; c++) {
                float u = c / (float) COLS * 2f - 1f;
                // folds that run down the cloth and deepen towards the hem; the wind of a run sends waves down it
                double ridge = Math.sin(u * Math.PI * 3.0) + 0.22 * Math.sin(u * Math.PI * 7.0 + 1.3);
                double fold = ridge * (0.10 + 1.25 * v);
                double wave = Math.sin(v * 6.2 + u * 1.7 - age * 0.55) * 0.95 * speed * v
                        + Math.sin(v * 3.1 - age * 0.33 + u * 0.6) * 0.5 * speed * v
                        + Math.sin(age * 0.06 + u * 2.0) * 0.12 * v; // it is never quite still
                double off = fold + wave;
                at[r][c][0] = u * half * (1f + 0.05f * speed * (float) Math.sin(age * 0.4 + v * 4)) + side * LENGTH * v * v * 0.55f;
                at[r][c][1] = (float) (cy - Math.sin(th) * off) + (r == ROWS ? (float) ridge * 0.45f : 0f);
                at[r][c][2] = (float) (cz + Math.cos(th) * off) + Math.abs(u) * Math.abs(u) * 0.35f * (1f - v);
                // ridges catch the light, the valleys between them are darker
                lit[r][c] = (float) (0.78 + 0.26 * ridge * (0.25 + 0.75 * v) + 0.12 * Math.cos(v * 6.2 + u * 1.7 - age * 0.55) * speed * v);
            }
        }
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                Piece pc = new Piece();
                int[][] ix = {{r, c}, {r + 1, c}, {r + 1, c + 1}, {r, c + 1}};
                boolean fur = r >= ROWS - 2 || c < 2 || c >= COLS - 2;
                for (int i = 0; i < 4; i++) {
                    float[] p = at[ix[i][0]][ix[i][1]];
                    float k = lit[ix[i][0]][ix[i][1]];
                    pc.p[i * 3] = p[0]; pc.p[i * 3 + 1] = p[1]; pc.p[i * 3 + 2] = p[2];
                    float v = ix[i][0] / (float) ROWS;
                    pc.c[i] = fur ? shade(mix(FUR_SHADE, FUR, (k - 0.5f) / 0.5f), 1f) : shade(mix(RED_DEEP, RED, (k - 0.5f) / 0.5f), 0.72f + 0.30f * Math.min(1.05f, k));
                }
                out.add(pc);
                if (fur) { // the trim is thick: a second skin a little way off the cloth
                    Piece t = new Piece();
                    for (int i = 0; i < 4; i++) {
                        float v = ix[i][0] / (float) ROWS;
                        double th = Math.toRadians(lean * (0.22f + 0.78f * v));
                        t.p[i * 3] = pc.p[i * 3] * 1.015f; t.p[i * 3 + 1] = pc.p[i * 3 + 1] - (float) Math.sin(th) * 0.42f + (r >= ROWS - 2 && ix[i][0] == ROWS ? 0.25f : 0f);
                        t.p[i * 3 + 2] = pc.p[i * 3 + 2] + (float) Math.cos(th) * 0.42f;
                        t.c[i] = shade(mix(FUR_SHADE, FUR, (lit[ix[i][0]][ix[i][1]] - 0.45f) / 0.5f), 1f);
                    }
                    out.add(t);
                }
            }
        }
        // the fur collar across the shoulders, the band that holds it at the front, and its clasp
        box(out, -5.0f - out0 * 0.4f, -0.75f, 1.9f, 5.0f + out0 * 0.4f, 1.25f, 3.35f + out0, FUR);
        box(out, -4.25f, -0.2f, -2.75f - out0, 4.25f, 1.15f, -2.0f, FUR);
        box(out, -0.85f, -0.05f, -3.05f - out0, 0.85f, 1.3f, -2.75f - out0, GOLD);
        return out;
    }
}
