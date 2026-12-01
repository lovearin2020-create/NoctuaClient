package dev.lumen.mods;

import dev.lumen.core.Category;
import dev.lumen.core.Module;
import dev.lumen.core.Setting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/** Stops the drop key from throwing away the weapon in your hand. Dropping from the inventory screen still works. */
public class DropGuard extends Module {
    public static DropGuard INSTANCE;
    private final Setting.Bool sword = bool("Swords", true);
    private final Setting.Bool bow = bool("Bows", true);
    private final Setting.Bool tools = bool("Pickaxes And Axes", false);

    public DropGuard() { super("Drop Guard", "The drop key will not throw away the sword or bow you are holding.", Category.HUD); INSTANCE = this; }

    public boolean blocks(ItemStack s) {
        if (s == null) return false;
        Item i = s.getItem();
        return (sword.on() && i instanceof ItemSword) || (bow.on() && i instanceof ItemBow) || (tools.on() && (i instanceof ItemPickaxe || i instanceof ItemAxe));
    }
}
