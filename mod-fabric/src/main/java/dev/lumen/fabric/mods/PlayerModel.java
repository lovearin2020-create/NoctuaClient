package dev.lumen.fabric.mods;

import dev.lumen.fabric.core.*;
import dev.lumen.fabric.util.*;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Player Model: your own character standing on the screen, the way another player sees you. Skin, armour, the item in
 * your hand and your cosmetics are the real ones, and it moves with you. Above it are your name as the server colours
 * it and the line under it (the server's own under-name line where there is one, your health otherwise).
 */
public class PlayerModel extends HudModule {
    private final Setting.Bool showName = bool("Show Name", true), showHealth = bool("Show Health", true);
    private final Setting.Bool follow = bool("Head Follows View", true);
    private final Setting.Num angle = num("Angle", 25, -60, 60, 5);

    public PlayerModel() { super("Player Model", "Your own character on screen, as others see you: skin, items, name and health.", END, 6, END, 6); }

    protected boolean hasLumenStyle() { return false; }
    public float width() { return 64; }
    public float height() { return 104; }

    private void tag(Component text, float y) {
        int w = mc.font.width(text);
        float x = width() / 2f - w / 2f;
        Draw.rect(x - 2, y - 1, w + 4, 10, 0x50000000);
        Draw.g().text(mc.font, text, Math.round(x), Math.round(y), 0xFFFFFFFF, false);
    }

    private Component under() {
        try {
            Objective o = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.BELOW_NAME);
            if (o != null) {
                ReadOnlyScoreInfo s = mc.level.getScoreboard().getPlayerScoreInfo(mc.player, o);
                return Component.literal((s == null ? 0 : s.value()) + " ").append(o.getDisplayName());
            }
        } catch (Throwable ignored) {}
        return Component.literal("§f" + (int) Math.ceil(mc.player.getHealth()) + " §c❤");
    }

    public void draw(boolean editing) {
        if (mc.player == null || mc.level == null) return;
        float y = 0;
        if (showName.on()) { tag(mc.player.getDisplayName(), y); y += 11; }
        if (showHealth.on()) tag(under(), y);
        EntityRenderState st;
        try { st = mc.getEntityRenderDispatcher().getRenderer(mc.player).createRenderState(mc.player, 1f); } catch (Throwable t) { return; }
        st.lightCoords = 0xF000F0;
        st.shadowPieces.clear();
        st.outlineColor = 0;
        st.nameTag = null;
        if (st instanceof LivingEntityRenderState l) {
            l.bodyRot = 180f + angle.f();
            if (follow.on()) l.yRot = Math.max(-75f, Math.min(75f, l.yRot)); else { l.yRot = 0f; l.xRot = 0f; }
            l.boundingBoxWidth /= l.scale;
            l.boundingBoxHeight /= l.scale;
            l.scale = 1f;
        }
        // the game draws the figure in real screen coordinates, outside the HUD element's own scale
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        float ox = Math.round(px(sw)), oy = Math.round(py(sh));
        int x0 = Math.round(ox - 20 * scale), y0 = Math.round(oy + 22 * scale), x1 = Math.round(ox + (width() + 20) * scale), y1 = Math.round(oy + height() * scale);
        float size = 38f * scale;
        Quaternionf flip = new Quaternionf().rotateZ((float) Math.PI), tilt = new Quaternionf().rotateX(-6f * 0.017453292f);
        flip.mul(tilt);
        Draw.g().entity(st, size, new Vector3f(0f, st.boundingBoxHeight / 2f + 0.0625f, 0f), flip, tilt, x0, y0, x1, y1);
    }
}
