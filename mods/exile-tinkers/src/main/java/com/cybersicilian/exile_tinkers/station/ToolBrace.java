package com.cybersicilian.exile_tinkers.station;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** Keep the spent marker on the actual tool through transfers and reloads until a repair. */
public final class ToolBrace {
    private static final ResourceLocation KEY=ResourceLocation.parse("exile_tinkers:jury_rig");
    private ToolBrace() {}

    public static boolean rig(ItemStack stack,boolean apply) {
        if (!Salvage.salvageable(stack)) return false;
        var tool=ToolStack.from(stack);
        if (!tool.isBroken() || tool.getDamage()<1 || tool.getPersistentData().getBoolean(KEY)) return false;
        if (apply) {
            tool.setDamage(tool.getDamage()-1);
            if (tool.isBroken()) return false;
            tool.getPersistentData().putBoolean(KEY,true);
        }
        return true;
    }

    public static boolean spend(IToolStackView tool,int amount) {
        if (amount<=0 || tool.isBroken() || !tool.getPersistentData().getBoolean(KEY)) return false;
        if (tool.getCurrentDurability()>1) { repaired(tool); return false; }
        tool.setDamage(tool.getDamage()+1);
        return tool.isBroken();
    }

    public static void repaired(IToolStackView tool) {
        if (!tool.isBroken() && tool.getPersistentData().getBoolean(KEY)) tool.getPersistentData().remove(KEY);
    }
}
