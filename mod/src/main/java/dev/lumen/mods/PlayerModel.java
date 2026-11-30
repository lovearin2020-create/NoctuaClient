package dev.lumen.mods;

import dev.lumen.core.HudModule;
import dev.lumen.core.Setting;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.MathHelper;

/**
 * Player Model: your own character standing on the screen, the way another player sees you. Skin, armour, the item in
 * your hand and your cosmetics are the real ones, and it moves with you: it swings when you swing, sneaks when you
 * sneak and turns its head where you look. Above it are your name as the server colours it and the line under it
 * (the server's own under-name line where there is one, your health otherwise).
 */
public class PlayerModel extends HudModule {
    private final Setting.Bool showName = bool("Show Name", true), showHealth = bool("Show Health", true);
    private final Setting.Bool follow = bool("Head Follows View", true);
    private final Setting.Num angle = num("Angle", 25, -60, 60, 5);

    public PlayerModel() { super("Player Model", "Your own character on screen, as others see you: skin, items, name and health.", END, 6, END, 6); }

    protected boolean hasLumenStyle() { return false; }
    public float width() { return 64; }
    public float height() { return 104; }

    private void tag(String text, float y) {
        FontRenderer f = mc.fontRendererObj;
        int w = f.getStringWidth(text);
        float x = width() / 2f - w / 2f;
        Gui.drawRect((int) x - 2, (int) y - 1, (int) x + w + 2, (int) y + 9, 0x50000000);
        f.drawString(text, (int) x, (int) y, 0xFFFFFFFF);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** The line shown under a name: the server's (score and its label) when it has one, your health otherwise. */
    private String under(EntityPlayer p) {
        try {
            Scoreboard sb = p.getWorldScoreboard();
            ScoreObjective o = sb == null ? null : sb.getObjectiveInDisplaySlot(2);
            if (o != null) return sb.getValueFromObjective(p.getName(), o).getScorePoints() + " " + o.getDisplayName();
        } catch (Throwable ignored) {}
        return "§f" + MathHelper.ceiling_float_int(p.getHealth()) + " §c❤";
    }

    public void draw(boolean editing) {
        EntityPlayer p = mc.thePlayer;
        if (p == null) return;
        float y = 0;
        if (showName.on()) { tag(ScorePlayerTeam.formatPlayerName(p.getTeam(), p.getName()), y); y += 11; }
        if (showHealth.on()) tag(under(p), y);
        figure(p, width() / 2f, height() - 3, 38f);
    }

    /** The inventory screen's figure, but turned where we say and with the head left to follow the real one. */
    private void figure(EntityPlayer e, float x, float y, float scale) {
        GlStateManager.enableColorMaterial();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 60f);
        GlStateManager.scale(-scale, scale, scale);
        GlStateManager.rotate(180f, 0f, 0f, 1f);
        float a = e.renderYawOffset, b = e.rotationYaw, c = e.rotationPitch, d = e.prevRotationYawHead, f = e.rotationYawHead, pa = e.prevRenderYawOffset, pb = e.prevRotationYaw, pc = e.prevRotationPitch;
        GlStateManager.rotate(135f, 0f, 1f, 0f);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate(-135f, 0f, 1f, 0f);
        GlStateManager.rotate(-6f, 1f, 0f, 0f);
        float yaw = angle.f(), turn = 0, pitch = 0;
        if (follow.on()) { turn = MathHelper.clamp_float(MathHelper.wrapAngleTo180_float(f - a), -75f, 75f); pitch = c; }
        e.renderYawOffset = e.prevRenderYawOffset = yaw;
        e.rotationYawHead = e.prevRotationYawHead = yaw + turn;
        e.rotationYaw = e.prevRotationYaw = yaw + turn;
        e.rotationPitch = e.prevRotationPitch = pitch;
        RenderManager rm = mc.getRenderManager();
        float view = rm.playerViewY;
        rm.setPlayerViewY(180f);
        rm.setRenderShadow(false);
        try { rm.renderEntityWithPosYaw(e, 0.0, 0.0, 0.0, 0f, 1f); } catch (Throwable ignored) {}
        rm.setRenderShadow(true);
        rm.setPlayerViewY(view);
        e.renderYawOffset = a; e.rotationYaw = b; e.rotationPitch = c; e.prevRotationYawHead = d; e.rotationYawHead = f;
        e.prevRenderYawOffset = pa; e.prevRotationYaw = pb; e.prevRotationPitch = pc;
        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }
}
