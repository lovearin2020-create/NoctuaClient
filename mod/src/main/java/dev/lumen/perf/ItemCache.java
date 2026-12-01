package dev.lumen.perf;

import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import org.lwjgl.opengl.GL11;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Keeps the shape of an item (hotbar, inventory, in hand, on the ground) as one ready-made drawing. The game builds an
 * item from a hundred or so little faces every time it is shown; here that is done once and replayed.
 */
public final class ItemCache {
    private static final class Entry { Entry next; int color; int[] tintColors; int list, seen; long used; }
    private static final class Info { int[] tints; Entry head; boolean bad; long used; }

    private static final Map<IBakedModel, Info> MAP = new IdentityHashMap<IBakedModel, Info>();
    private static final int[] NONE = new int[0];
    private static final int[] SCRATCH = new int[4];
    private static Entry compiling;
    private static long lastSweep;
    public static int hits, misses, compiled;

    private ItemCache() {}

    private static int scan(List<BakedQuad> quads, int[] out, int n) {
        if (quads == null) return n;
        for (BakedQuad q : quads) {
            if (q == null) return -1;
            if (!q.hasTintIndex()) continue;
            int t = q.getTintIndex();
            boolean have = false;
            for (int i = 0; i < n; i++) if (out[i] == t) { have = true; break; }
            if (have) continue;
            if (n == out.length) return -1;
            out[n++] = t;
        }
        return n;
    }

    private static Info info(IBakedModel model) {
        Info in = new Info();
        try {
            int[] t = new int[4];
            int n = scan(model.getGeneralQuads(), t, 0);
            for (EnumFacing f : EnumFacing.VALUES) if (n >= 0) n = scan(model.getFaceQuads(f), t, n);
            if (n < 0) in.bad = true;
            else if (n == 0) in.tints = NONE;
            else { in.tints = new int[n]; System.arraycopy(t, 0, in.tints, 0, n); }
        } catch (Throwable e) { in.bad = true; }
        return in;
    }

    /** True when the item was drawn from its ready-made drawing and the game must not draw it again. */
    public static boolean draw(IBakedModel model, int color, ItemStack stack) {
        if (model == null || compiling != null || EntityRenderer.anaglyphEnable) return false;
        long now = System.currentTimeMillis();
        Info in = MAP.get(model);
        if (in == null) {
            if (now - lastSweep > 3000) sweep(now);
            in = info(model);
            MAP.put(model, in);
        }
        in.used = now;
        if (in.bad) return false;
        int n = in.tints.length;
        boolean tinted = color == -1 && stack != null && n > 0;
        if (tinted) {
            try { for (int i = 0; i < n; i++) SCRATCH[i] = stack.getItem().getColorFromItemStack(stack, in.tints[i]); }
            catch (Throwable t) { in.bad = true; return false; }
        }
        Entry e = in.head;
        outer:
        for (; e != null; e = e.next) {
            if (e.color != color || (e.tintColors != null) != tinted) continue;
            if (tinted) for (int i = 0; i < n; i++) if (e.tintColors[i] != SCRATCH[i]) continue outer;
            break;
        }
        if (e == null) {
            e = new Entry();
            e.color = color;
            if (tinted) { e.tintColors = new int[n]; System.arraycopy(SCRATCH, 0, e.tintColors, 0, n); }
            e.next = in.head;
            in.head = e;
        }
        e.used = now;
        if (e.list != 0) {
            hits++;
            GL11.glCallList(e.list);
            GlStateManager.resetColor();
            return true;
        }
        misses++;
        if (++e.seen < 3 || GL11.glGetInteger(GL11.GL_LIST_INDEX) != 0) return false;
        int id = GL11.glGenLists(1);
        if (id == 0) return false;
        e.list = id;
        compiling = e;
        GL11.glNewList(id, GL11.GL_COMPILE);
        return false;
    }

    /** Called when the game has finished drawing an item itself. */
    public static void end() {
        Entry e = compiling;
        if (e == null) return;
        compiling = null;
        GL11.glEndList();
        compiled++;
        GL11.glCallList(e.list);
        GlStateManager.resetColor();
    }

    public static boolean rescue() {
        Entry e = compiling;
        if (e == null) return false;
        compiling = null;
        try { GL11.glEndList(); GL11.glDeleteLists(e.list, 1); } catch (Throwable ignored) {}
        e.list = 0; e.seen = Integer.MIN_VALUE;
        return true;
    }

    private static void sweep(long now) {
        lastSweep = now;
        boolean hard = MAP.size() > 3000;
        for (Iterator<Map.Entry<IBakedModel, Info>> it = MAP.entrySet().iterator(); it.hasNext(); ) {
            Info in = it.next().getValue();
            Entry keep = null;
            for (Entry e = in.head, nx; e != null; e = nx) {
                nx = e.next;
                if (now - e.used > 20000 || hard) { if (e.list != 0) GL11.glDeleteLists(e.list, 1); }
                else { e.next = keep; keep = e; }
            }
            in.head = keep;
            if (keep == null && (hard || now - in.used > 20000)) it.remove();
        }
    }

    public static void clear() {
        if (compiling != null) return;
        try {
            for (Info in : MAP.values()) for (Entry e = in.head; e != null; e = e.next) if (e.list != 0) GL11.glDeleteLists(e.list, 1);
        } catch (Throwable ignored) {}
        MAP.clear();
    }
}
