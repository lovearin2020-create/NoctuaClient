package dev.lumen.fabric.mods;

import dev.lumen.fabric.core.*;
import dev.lumen.fabric.core.Module;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;

/** Stops the drop key from throwing away the weapon in your hand. Dropping from the inventory screen still works. */
public class DropGuard extends Module {
    private final Setting.Bool sword = bool("Swords", true);
    private final Setting.Bool bow = bool("Bows", true);
    private final Setting.Bool tools = bool("Pickaxes And Axes", false);

    public DropGuard() { super("Drop Guard", "The drop key will not throw away the sword or bow you are holding.", Category.HUD); }

    public boolean blocks(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        return (sword.on() && s.is(ItemTags.SWORDS)) || (bow.on() && (s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem))
                || (tools.on() && (s.is(ItemTags.PICKAXES) || s.is(ItemTags.AXES)));
    }
}
