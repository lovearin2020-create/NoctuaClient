package dev.lumen.fabric.mods;

import dev.lumen.fabric.core.*;
import dev.lumen.fabric.core.Module;

import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * Your own held item drawn smaller, and swung more slowly. Both are looks only: the swing animation is the
 * one you see, clicks and hits are sent exactly as before.
 */
public class SlowHold extends Module {
    private final Setting.Num size = num("Size", 0.75, 0.3, 1.5, 0.05);
    private final Setting.Num swing = num("Swing Speed", 0.6, 0.2, 1, 0.05);
    private final Setting.Num offX = num("Offset X", 0, -0.6, 0.6, 0.02);
    private final Setting.Num offY = num("Offset Y", 0, -0.6, 0.6, 0.02);
    private final Setting.Bool swords = bool("Swords Only", true);

    public SlowHold() { super("Slow Hold", "Held item drawn smaller and swung slower (looks only).", Category.VISUAL); }

    private boolean applies() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        if (!swords.on()) return true;
        ItemStack s = mc.player.getMainHandItem();
        return s != null && !s.isEmpty() && s.is(ItemTags.SWORDS);
    }

    /** What the first-person item in that arm is scaled by; 1 leaves it alone. With Swords Only it is the sword's arm. */
    public float scale(HumanoidArm arm) {
        Minecraft mc = Minecraft.getInstance();
        if (!applies() || (swords.on() && arm != mc.player.getMainArm())) return 1f;
        return (float) size.value;
    }

    /** How far the item in that arm is moved on screen, towards its own side and up; 0 leaves it alone. */
    public float x(HumanoidArm arm) { return moves(arm) ? (float) offX.value * (arm == HumanoidArm.RIGHT ? 1f : -1f) : 0f; }
    public float y(HumanoidArm arm) { return moves(arm) ? (float) offY.value : 0f; }
    private boolean moves(HumanoidArm arm) { return applies() && (!swords.on() || arm == Minecraft.getInstance().player.getMainArm()); }

    /** How many ticks one swing of your arm takes, from the game's own number. */
    public int swingTicks(int original) {
        if (!applies() || swing.value >= 0.999) return original;
        return Math.max(original, Math.round(original / (float) swing.value));
    }
}
