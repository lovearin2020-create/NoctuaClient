package dev.lumen.fabric.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Calls whose signature differs between game versions. */
public final class Compat {
    public static void submitPart(SubmitNodeCollector out, ModelPart part, PoseStack ps, RenderType type, int light, int tint) {
        out.submitModelPart(part, ps, type, light, OverlayTexture.NO_OVERLAY, null, tint);
    }

    /** Starts a purely visual arm swing; nothing is sent to the server. */
    public static void visualSwing(LocalPlayer p) {
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
    }

    /** The picture a resource pack carries (pack.png), or null when it has none. */
    public static com.mojang.blaze3d.platform.NativeImage packIcon(net.minecraft.server.packs.repository.Pack pack) throws java.io.IOException {
        if (pack == null) return null;
        try (net.minecraft.server.packs.PackMetadataResources r = pack.openMetadata()) {
            net.minecraft.server.packs.resources.IoSupplier<java.io.InputStream> s = r.getRootResource("pack.png");
            if (s == null) return null;
            try (java.io.InputStream in = s.get()) { return com.mojang.blaze3d.platform.NativeImage.read(in); }
        }
    }

    public static void openFile(java.io.File file) {
        com.mojang.blaze3d.Blaze3D.openPath(file.toPath());
    }

    public static Screen optionsScreen(Screen parent, Options options) {
        return new OptionsScreen(parent, options);
    }

    /** Tells the game that a screen wants typed characters (needed for the search box and text settings). */
    public static void textInput(Object owner, boolean on) {
        try {
            var input = net.minecraft.client.Minecraft.getInstance().textInputManager();
            if (on) input.startTextInput(owner); else input.stopTextInput(owner);
        } catch (Throwable ignored) {}
    }

    /** The Lumen icon on the game window and task bar. This version's window takes a list of PNGs, largest wanted first. */
    public static void windowIcon() {
        try {
            java.util.List<net.minecraft.server.packs.resources.IoSupplier<java.io.InputStream>> icons = new java.util.ArrayList<>();
            for (String f : new String[]{"lumen-48.png", "lumen-32.png", "lumen-16.png"}) {
                icons.add(() -> dev.lumen.fabric.Lumen.class.getResourceAsStream("/assets/lumen/icon/" + f));
            }
            Object window = net.minecraft.client.Minecraft.getInstance().getWindow();
            java.lang.reflect.Method m = window.getClass().getDeclaredMethod("setIcon", java.util.List.class);
            m.setAccessible(true);
            m.invoke(window, icons);
        } catch (Throwable ignored) {
            // Not every platform lets a window change its icon; the game keeps its own then.
        }
    }

    /** See-through entity geometry that is only drawn when it faces the camera (the name differs between game versions). */
    public static RenderType translucentCull(net.minecraft.resources.Identifier texture) {
        return net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucentCull(texture);
    }

    /** Draws a texture in the interface: tw/th are the texture's own size, u/v where to start in it. */
    public static void blit(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.resources.Identifier tex, int x, int y, float u, float v, int w, int h, int tw, int th) {
        g.blit(net.minecraft.client.gui.GuiPipeline.TEXTURED, tex, x, y, u, v, w, h, tw, th);
    }

    /** Repaints the red "hurt" rows of the entity overlay: a new picture, made the way the game makes its own, takes the old one's place. */
    public static void hurtOverlay(int pixel) {
        net.minecraft.client.renderer.texture.OverlayTexture overlay = net.minecraft.client.Minecraft.getInstance().gameRenderer.overlayTexture();
        com.mojang.renderpearl.api.device.GpuDevice device = com.mojang.blaze3d.systems.RenderSystem.getDevice();
        com.mojang.renderpearl.api.textures.GpuTexture texture = device.createTexture(() -> "Entity Color Overlay", 5, com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, 16, 16, 1, 1);
        com.mojang.renderpearl.api.textures.GpuTextureView view = device.createTextureView(texture);
        try (com.mojang.blaze3d.platform.NativeImage px = new com.mojang.blaze3d.platform.NativeImage(16, 16, false)) {
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
                px.setPixel(x, y, y < 8 ? pixel : net.minecraft.util.ARGB.white((int) ((1.0F - x / 15.0F * 0.75F) * 255.0F)));
            px.writeToGpuTexture(device.createCommandEncoder(), texture);
        }
        texture.close();
        com.mojang.renderpearl.api.textures.GpuTextureView old = overlay.getTextureView();
        ((dev.lumen.fabric.mixin.v.OverlayTextureAccessor) overlay).lumen$setView(view);
        old.close();
    }

    public static net.minecraft.client.resources.sounds.SimpleSoundInstance uiSound(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound, float pitch) {
        return net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, pitch, 0.25f);
    }
}
