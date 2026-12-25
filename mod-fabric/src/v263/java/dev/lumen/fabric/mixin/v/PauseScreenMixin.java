package dev.lumen.fabric.mixin.v;

import dev.lumen.fabric.core.Ko;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A "Server List" button under Disconnect, so you can hop servers straight from the pause menu. */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {
    @Shadow private Button disconnectButton;

    protected PauseScreenMixin() { super(Component.empty()); }

    @Inject(method = "init", at = @At("TAIL"))
    private void lumen$servers(CallbackInfo ci) {
        Button d = disconnectButton;
        if (d == null) return; // the menu is hidden (F3+Esc)
        addRenderableWidget(Button.builder(Component.literal(Ko.of("Server List")), b -> minecraft.gui.setScreen(new JoinMultiplayerScreen(this)))
                .bounds(d.getX(), d.getY() + d.getHeight() + 4, d.getWidth(), 20).build());
    }
}
