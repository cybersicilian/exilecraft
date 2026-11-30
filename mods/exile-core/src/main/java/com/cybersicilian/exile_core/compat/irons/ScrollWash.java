package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.block.alchemist_cauldron.AlchemistCauldronTile;
import io.redspace.ironsspellbooks.config.ServerConfigs;
import io.redspace.ironsspellbooks.item.InkItem;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Iron's scroll recycling, moved to the pack's one cauldron (#216): a spell scroll washed in plain water gives back
 * the ink of its spell's rarity, at Iron's own recycle chance (its {@code scrollRecycleChance} config); on a miss the
 * ink runs off and the scroll is still gone, as in Iron's cauldron.
 */
public final class ScrollWash {
    private ScrollWash() {}

    public static void init() { AlchemistCauldronBlock.addWash(ScrollWash::wash); }

    static ItemStack wash(ItemStack in, RandomSource random) {
        if (!in.is(ItemRegistry.SCROLL.get()) || !ISpellContainer.isSpellContainer(in)
                || ISpellContainer.get(in).isEmpty()) return null;
        InkItem ink = AlchemistCauldronTile.getInkFromScroll(in);
        if (ink == null) return null;
        return random.nextDouble() < ServerConfigs.SCROLL_RECYCLE_CHANCE.get() ? new ItemStack(ink) : ItemStack.EMPTY;
    }
}
