package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile_core.combat.RangedGear;
import com.cybersicilian.exile_core.combat.RangedGear.Draw;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import slimeknights.tconstruct.library.modifiers.hook.build.ConditionalStatModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.ranged.BowAmmoModifierHook;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableBowItem;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/** Read launch state. Tinkers still owns the shot, projectile choice, cost and durability. */
public final class RangedTools implements RangedGear.Adapter {
    private static final ResourceLocation JAVELIN = ResourceLocation.parse("tconstruct:javelin");

    public static void register() { RangedGear.register(new RangedTools()); }

    // Blocking changes the pose to BLOCK even while the launcher is charging.
    @Override public boolean bow(ItemStack s) {
        return s.getItem() instanceof ModifiableBowItem && ToolStack.isInitialized(s);
    }

    @Override public boolean crossbow(ItemStack s) {
        return s.getItem() instanceof ModifiableCrossbowItem && ToolStack.isInitialized(s);
    }

    @Override public boolean loaded(ItemStack s) {
        if (!(s.getItem() instanceof ModifiableCrossbowItem) || !ToolStack.isInitialized(s)) return false;
        ToolStack tool = ToolStack.from(s);
        return !tool.isBroken() && !tool.getPersistentData().getCompound(ModifiableCrossbowItem.KEY_CROSSBOW_AMMO).isEmpty();
    }

    @Override public int throwTicks(ItemStack s) {
        // ThrowingModule checks strictly above ten. Whirling and Slinging also use SPEAR.
        return JAVELIN.equals(BuiltInRegistries.ITEM.getKey(s.getItem())) && s.getUseAnimation() == UseAnim.SPEAR ? 11 : 0;
    }

    private ToolStack arrowBow(ItemStack s) {
        // Delegating bows can cast spells or place turrets. Never simulate their releases.
        if (s.getItem().getClass() != ModifiableBowItem.class || !bow(s)) return null;
        ToolStack tool = ToolStack.from(s);
        return tool.isBroken() || ModifiableBowItem.isBallista(tool)
                || tool.getPersistentData().getInt(GeneralInteractionModifierHook.KEY_DRAWTIME) <= 0
                || GeneralInteractionModifierHook.getActiveModifier(tool).getLevel() > 0 ? null : tool;
    }

    @Override public Draw draw(ItemStack s, Player user, int ticks) {
        ToolStack tool = arrowBow(s);
        if (tool == null) return Draw.NONE;
        float charge = GeneralInteractionModifierHook.getToolCharge(tool, ticks);
        return new Draw(charge, charge * ConditionalStatModifierHook.getModifiedStat(tool, user, ToolStats.VELOCITY));
    }

    @Override public boolean canRepeat(ItemStack s, Player user) {
        ToolStack tool = arrowBow(s);
        if (tool == null) return false;
        var ammo = BowAmmoModifierHook.getAmmo(tool, s, user, ((ModifiableBowItem) s.getItem()).getSupportedHeldProjectiles());
        return !ammo.isEmpty() || user.getAbilities().instabuild
                && !tool.getVolatileData().getBoolean(BowAmmoModifierHook.SKIP_INVENTORY_AMMO);
    }
}
