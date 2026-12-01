package dev.lumen.fabric.mods;

import dev.lumen.fabric.core.*;
import dev.lumen.fabric.core.Module;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Draws the drops that matter (golden apples, heads, gold) larger on the ground so they are easy to spot. */
public class BigDrops extends Module {
    private final Setting.Num size = num("Size", 2.5, 1.25, 4, 0.25);
    private final Setting.Bool gapple = bool("Golden Apples", true);
    private final Setting.Bool apple = bool("Apples", true);
    private final Setting.Bool gold = bool("Gold Ingots", true);
    private final Setting.Bool head = bool("Heads", true);
    private final Setting.Bool gems = bool("Diamonds And Emeralds", false);
    private final Setting.Bool pearl = bool("Ender Pearls", false);

    public BigDrops() { super("Big Drops", "Important dropped items (golden apples, heads, gold) are drawn larger.", Category.VISUAL); }

    /** 1 when the item keeps its normal size. */
    public float scale(ItemStack s) {
        if (s == null || s.isEmpty()) return 1f;
        boolean big = (gapple.on() && (s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE))) || (apple.on() && s.is(Items.APPLE)) || (gold.on() && s.is(Items.GOLD_INGOT))
                || (head.on() && s.is(ItemTags.SKULLS)) || (gems.on() && (s.is(Items.DIAMOND) || s.is(Items.EMERALD))) || (pearl.on() && s.is(Items.ENDER_PEARL));
        return big ? size.f() : 1f;
    }
}
