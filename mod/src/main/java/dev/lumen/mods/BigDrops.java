package dev.lumen.mods;

import dev.lumen.core.Category;
import dev.lumen.core.Module;
import dev.lumen.core.Setting;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** Draws the drops that matter (golden apples, heads, gold) larger on the ground so they are easy to spot. */
public class BigDrops extends Module {
    public static BigDrops INSTANCE;
    private final Setting.Num size = num("Size", 2.5, 1.25, 4, 0.25);
    private final Setting.Bool gapple = bool("Golden Apples", true);
    private final Setting.Bool apple = bool("Apples", true);
    private final Setting.Bool gold = bool("Gold Ingots", true);
    private final Setting.Bool head = bool("Heads", true);
    private final Setting.Bool gems = bool("Diamonds And Emeralds", false);
    private final Setting.Bool pearl = bool("Ender Pearls", false);

    public BigDrops() { super("Big Drops", "Important dropped items (golden apples, heads, gold) are drawn larger.", Category.VISUAL); INSTANCE = this; }

    /** 1 when the item keeps its normal size. */
    public float scale(ItemStack s) {
        if (s == null) return 1f;
        Item i = s.getItem();
        boolean big = (gapple.on() && i == Items.golden_apple) || (apple.on() && i == Items.apple) || (gold.on() && i == Items.gold_ingot)
                || (head.on() && i == Items.skull) || (gems.on() && (i == Items.diamond || i == Items.emerald)) || (pearl.on() && i == Items.ender_pearl);
        return big ? (float) size.value : 1f;
    }
}
