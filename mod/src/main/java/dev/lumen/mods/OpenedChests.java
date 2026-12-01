package dev.lumen.mods;

import dev.lumen.core.Category;
import dev.lumen.core.Module;
import dev.lumen.core.Setting;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * Marks the chests you have already looked into (SkyWars, UHC, Blitz), so you do not open the same one twice.
 * The mark is drawn like part of the chest: it is hidden behind walls, never seen through them.
 */
public class OpenedChests extends Module {
    private final Setting.Col color = col("Mark Color", 0xFFFF4D4D);
    private final Setting.Num fill = num("Fill Opacity %", 30, 0, 80, 5);
    private final Setting.Bool outline = bool("Outline", true);
    private final Set<BlockPos> opened = new HashSet<BlockPos>();
    private World world;
    private BlockPos pending;
    private long pendingAt;

    public OpenedChests() { super("Opened Chests", "Marks chests you have already opened (SkyWars, UHC).", Category.VISUAL); }

    @SubscribeEvent
    public void onInteract(PlayerInteractEvent e) {
        if (e.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK || e.entityPlayer != mc.thePlayer || e.pos == null || mc.theWorld == null) return;
        if (mc.theWorld.getBlockState(e.pos).getBlock() instanceof BlockChest) { pending = e.pos; pendingAt = System.currentTimeMillis(); }
    }

    @SubscribeEvent
    public void onGui(GuiOpenEvent e) {
        if (!(e.gui instanceof GuiChest) || mc.theWorld == null) return;
        if (pending != null && System.currentTimeMillis() - pendingAt > 1500) pending = null;
        if (pending == null) { // the click was not reported to us: take the chest under the crosshair instead
            net.minecraft.util.MovingObjectPosition o = mc.objectMouseOver;
            if (o != null && o.typeOfHit == net.minecraft.util.MovingObjectPosition.MovingObjectType.BLOCK && o.getBlockPos() != null
                    && mc.theWorld.getBlockState(o.getBlockPos()).getBlock() instanceof BlockChest) pending = o.getBlockPos();
        }
        if (pending == null) return;
        if (world != mc.theWorld) { opened.clear(); world = mc.theWorld; }
        opened.add(pending);
        Block b = mc.theWorld.getBlockState(pending).getBlock();
        for (EnumFacing f : EnumFacing.HORIZONTALS) { // the other half of a large chest
            BlockPos n = pending.offset(f);
            if (mc.theWorld.getBlockState(n).getBlock() == b) opened.add(n);
        }
        pending = null;
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent e) {
        if (mc.theWorld == null || opened.isEmpty()) return;
        if (world != mc.theWorld) { opened.clear(); world = mc.theWorld; return; }
        RenderManager rm = mc.getRenderManager();
        int c = color.get();
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glPolygonOffset(-1f, -4f);
        GL11.glLineWidth(2f);
        for (Iterator<BlockPos> it = opened.iterator(); it.hasNext(); ) {
            BlockPos p = it.next();
            double dx = p.getX() - rm.viewerPosX, dy = p.getY() - rm.viewerPosY, dz = p.getZ() - rm.viewerPosZ;
            if (dx * dx + dy * dy + dz * dz > 96 * 96) continue;
            if (mc.theWorld.isBlockLoaded(p) && !(mc.theWorld.getBlockState(p).getBlock() instanceof BlockChest)) { it.remove(); continue; }
            double x0 = dx + 0.06, y0 = dy, z0 = dz + 0.06, x1 = dx + 0.94, y1 = dy + 0.88, z1 = dz + 0.94;
            if (fill.value > 0) { GlStateManager.color(r, g, b, (float) (fill.value / 100.0)); box(x0, y0, z0, x1, y1, z1, GL11.GL_QUADS); }
            if (outline.on()) { GlStateManager.color(r, g, b, 0.9f); edges(x0, y0, z0, x1, y1, z1); }
        }
        GL11.glPolygonOffset(0f, 0f);
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glLineWidth(1f);
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    private static void box(double x0, double y0, double z0, double x1, double y1, double z1, int mode) {
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        w.begin(mode, DefaultVertexFormats.POSITION);
        w.pos(x0, y0, z0).endVertex(); w.pos(x1, y0, z0).endVertex(); w.pos(x1, y0, z1).endVertex(); w.pos(x0, y0, z1).endVertex();
        w.pos(x0, y1, z0).endVertex(); w.pos(x0, y1, z1).endVertex(); w.pos(x1, y1, z1).endVertex(); w.pos(x1, y1, z0).endVertex();
        w.pos(x0, y0, z0).endVertex(); w.pos(x0, y1, z0).endVertex(); w.pos(x1, y1, z0).endVertex(); w.pos(x1, y0, z0).endVertex();
        w.pos(x0, y0, z1).endVertex(); w.pos(x1, y0, z1).endVertex(); w.pos(x1, y1, z1).endVertex(); w.pos(x0, y1, z1).endVertex();
        w.pos(x0, y0, z0).endVertex(); w.pos(x0, y0, z1).endVertex(); w.pos(x0, y1, z1).endVertex(); w.pos(x0, y1, z0).endVertex();
        w.pos(x1, y0, z0).endVertex(); w.pos(x1, y1, z0).endVertex(); w.pos(x1, y1, z1).endVertex(); w.pos(x1, y0, z1).endVertex();
        t.draw();
    }

    private static void edges(double x0, double y0, double z0, double x1, double y1, double z1) {
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        w.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);
        double[][] c = {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
        int[] e = {0, 1, 1, 2, 2, 3, 3, 0, 4, 5, 5, 6, 6, 7, 7, 4, 0, 4, 1, 5, 2, 6, 3, 7};
        for (int i : e) w.pos(c[i][0], c[i][1], c[i][2]).endVertex();
        t.draw();
    }
}
