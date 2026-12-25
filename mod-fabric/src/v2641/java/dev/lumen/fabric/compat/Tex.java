package dev.lumen.fabric.compat;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** A picture made in memory and handed to the game as a texture; the game changed how that is done in 26.4. */
public final class Tex {
    private final NativeImage image;
    private final TextureResources res;
    private Tex(NativeImage image, TextureResources res) { this.image = image; this.res = res; }

    public static Tex register(Identifier id, NativeImage image, String name) {
        TextureResources r = TextureResources.from2dImage(() -> name, image);
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(r));
        return new Tex(image, r);
    }
    /** The pixels, to be changed and then sent again with {@link #upload()}. */
    public NativeImage pixels() { return image; }
    public void upload() { image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), res.texture()); }
}
