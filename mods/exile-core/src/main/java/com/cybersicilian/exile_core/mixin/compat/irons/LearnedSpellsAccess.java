package com.cybersicilian.exile_core.mixin.compat.irons;

import io.redspace.ironsspellbooks.api.magic.LearnedSpellData;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * A player's own Iron's learned list (private in Iron's 3.16.4). {@code isSpellLearned} answers true for every spell that
 * needs no learning, so "has this player learned it" (unravelled it at the Arcana bench, #3041) reads the list itself.
 */
@Mixin(value = SyncedSpellData.class, remap = false)
public interface LearnedSpellsAccess {
    @Accessor("learnedSpellData")
    LearnedSpellData exile$learned();
}
