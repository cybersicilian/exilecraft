package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.accessory.AccessoryRegistry;
import com.cybersicilian.exile_core.accessory.Fused;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Gemcutting's Unmake (#2421) at the gunsmith's vise: a combined accessory clamped in the jaws and pried (sneak-use with
 * an empty hand) comes apart, for a holder of the perk, into the accessories it was joined from: the host stays in the
 * vise as the plain accessory it was ({@link Fused#plain}), the first part comes to hand and the rest go to the
 * inventory. Its gems are pried first, by {@link GemSetting}, which the vise asks before this.
 */
public final class AccessoryUnmaking implements ItemFitter {
    public static final AccessoryUnmaking INSTANCE = new AccessoryUnmaking();
    public static final String UNMAKE = "gemcutting.unmake";

    private AccessoryUnmaking() {
    }

    @Override
    public boolean handles(ItemStack held) {
        return held.has(AccessoryRegistry.FUSED.get());
    }

    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        return false;
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        return false;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        if (!handles(held) || !ExileSkills.has(smith, UNMAKE)) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> parts = Fused.partsOf(held);
        if (parts.isEmpty()) {
            return ItemStack.EMPTY;
        }
        held.remove(AccessoryRegistry.FUSED.get());
        held.remove(DataComponents.ITEM_NAME);
        for (ItemStack part : parts.subList(1, parts.size())) {
            if (!smith.getInventory().add(part)) {
                smith.drop(part, false);
            }
        }
        return parts.get(0);
    }

    @Override
    public Skill skill() {
        return Skill.GEMCUTTING;
    }
}
