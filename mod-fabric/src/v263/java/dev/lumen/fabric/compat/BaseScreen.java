package dev.lumen.fabric.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The client's screens draw through this, so one source serves game versions whose Screen asks for drawing differently. */
public abstract class BaseScreen extends Screen {
    protected BaseScreen(Component title) { super(title); }

    @Override public final void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) { draw(g, mouseX, mouseY, partial); }
    @Override public final void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) { background(g, mouseX, mouseY, partial); }

    protected abstract void draw(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial);
    /** The game's own backdrop unless a screen says otherwise. */
    protected void background(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) { super.extractBackground(g, mouseX, mouseY, partial); }
}
