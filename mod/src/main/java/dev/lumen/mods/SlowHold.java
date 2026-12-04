package dev.lumen.mods;

import dev.lumen.core.Category;
import dev.lumen.core.Module;
import dev.lumen.core.Setting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/**
 * Your own held item drawn smaller, and swung more slowly. Both are looks only: the swing animation is the
 * one you see, clicks and hits are sent exactly as before.
 */
public class SlowHold extends Module {
    public static SlowHold INSTANCE;
    private final Setting.Num size = num("Size", 0.75, 0.3, 1.5, 0.05);
    private final Setting.Num swing = num("Swing Speed", 0.6, 0.2, 1, 0.05);
    private final Setting.Num offX = num("Offset X", 0, -0.6, 0.6, 0.02);
    private final Setting.Num offY = num("Offset Y", 0, -0.6, 0.6, 0.02);
    private final Setting.Bool swords = bool("Swords Only", true);

    public SlowHold() { super("Slow Hold", "Held item drawn smaller and swung slower (looks only).", Category.VISUAL); INSTANCE = this; }

    private boolean applies() {
        if (mc.thePlayer == null) return false;
        if (!swords.on()) return true;
        ItemStack s = mc.thePlayer.getHeldItem();
        return s != null && s.getItem() instanceof ItemSword;
    }

    /** What the first-person item is scaled by; 1 leaves it alone. */
    public float scale() { return applies() ? (float) size.value : 1f; }

    /** How far the held item is moved on screen, right and up; 0 leaves it alone. */
    public float x() { return applies() ? (float) offX.value : 0f; }
    public float y() { return applies() ? (float) offY.value : 0f; }

    /** How many ticks one swing of your arm takes, from the game's own number. */
    public int swingTicks(int original) {
        if (!applies() || swing.value >= 0.999) return original;
        return Math.max(original, Math.round(original / (float) swing.value));
    }
}
