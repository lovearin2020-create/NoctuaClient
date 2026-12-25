package dev.lumen.fabric.compat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** A picture made in memory and handed to the game as a texture; the game changed how that is done in 26.4. */
public final class Tex {
    private final DynamicTexture tex;
    private Tex(DynamicTexture tex) { this.tex = tex; }

    public static Tex register(Identifier id, NativeImage image, String name) {
        DynamicTexture t = new DynamicTexture(() -> name, image);
        Minecraft.getInstance().getTextureManager().register(id, t);
        return new Tex(t);
    }
    /** The pixels, to be changed and then sent again with {@link #upload()}. */
    public NativeImage pixels() { return tex.getPixels(); }
    public void upload() { tex.upload(); }
}
