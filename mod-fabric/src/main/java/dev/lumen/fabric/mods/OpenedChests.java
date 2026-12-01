package dev.lumen.fabric.mods;

import dev.lumen.fabric.core.*;
import dev.lumen.fabric.core.Module;

import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * Marks the chests you have already looked into, so you do not open the same one twice. The mark is drawn like part
 * of the chest: it is hidden behind walls, never seen through them.
 */
public class OpenedChests extends Module {
    private final Setting.Col color = col("Mark Color", 0xFFFF4D4D);
    private final Setting.Num fill = num("Fill Opacity %", 30, 0, 80, 5);
    private final Setting.Bool outline = bool("Outline", true);
    private final Set<BlockPos> opened = new HashSet<>();
    private Object world;
    private boolean wasOpen;

    public OpenedChests() { super("Opened Chests", "Marks chests you have already opened (SkyWars, UHC).", Category.VISUAL); }

    @Override
    public void onTick() {
        if (mc.level == null) return;
        if (world != mc.level) { opened.clear(); world = mc.level; }
        boolean open = mc.gui.screen() instanceof ContainerScreen;
        if (open && !wasOpen && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos p = hit.getBlockPos().immutable();
            BlockState s = mc.level.getBlockState(p);
            if (s.getBlock() instanceof ChestBlock) {
                opened.add(p);
                if (s.getValue(ChestBlock.TYPE) != ChestType.SINGLE) opened.add(p.relative(ChestBlock.getConnectedDirection(s))); // the other half
            }
        }
        wasOpen = open;
    }

    @Override
    public void onFrame(float pt) {
        if (mc.level == null || mc.player == null || opened.isEmpty() || world != mc.level) return;
        int c = color.get() & 0xFFFFFF;
        int fillColor = (int) (fill.value / 100.0 * 255) << 24 | c, line = 0xE6000000 | c;
        GizmoStyle style = fill.value > 0 && outline.on() ? GizmoStyle.strokeAndFill(line, 2f, fillColor) : outline.on() ? GizmoStyle.stroke(line, 2f) : GizmoStyle.fill(fillColor);
        for (Iterator<BlockPos> it = opened.iterator(); it.hasNext(); ) {
            BlockPos p = it.next();
            if (p.distToCenterSqr(mc.player.position()) > 96 * 96) continue;
            if (mc.level.isLoaded(p) && !(mc.level.getBlockState(p).getBlock() instanceof ChestBlock)) { it.remove(); continue; }
            Gizmos.cuboid(new AABB(p.getX() + 0.05, p.getY() - 0.005, p.getZ() + 0.05, p.getX() + 0.95, p.getY() + 0.89, p.getZ() + 0.95), style);
        }
    }
}
