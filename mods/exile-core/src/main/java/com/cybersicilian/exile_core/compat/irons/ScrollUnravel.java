package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.CircleGate;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Unravelling a found card (docs/progression/spellcraft.md § 5, Skyrim's disenchanting; #1028): use an Iron's scroll on
 * the Arcana bench and it comes apart, and its spell goes on the player's Iron's learned-spell list. The scroll is gone;
 * the spell is known. A scroll beyond the player's Arcana circle won't come apart ({@link CircleGate#mayWrite} says
 * why). The first time a player unravels each spell, Arcana trains (a first, as writing a logic card does).
 */
final class ScrollUnravel {
    private ScrollUnravel() {}

    /** Arcana for a spell's first unravelling, before the first's multiplier. */
    static final double FIRST_XP = 6;

    static void init() {
        NeoForge.EVENT_BUS.addListener(ScrollUnravel::use);
    }

    private static void use(PlayerInteractEvent.RightClickBlock e) {
        ItemStack stack = e.getItemStack();
        if (IronsCards.scrollSpell(stack).isEmpty() || !e.getLevel().getBlockState(e.getPos())
                .is(CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (e.getEntity() instanceof ServerPlayer p) unravel(p, stack, e.getPos());
    }

    /** Takes {@code scroll} apart for {@code p} at the bench at {@code at}; false when it stays whole. */
    static boolean unravel(ServerPlayer p, ItemStack scroll, BlockPos at) {
        Optional<SpellData> d = IronsCards.scrollSpell(scroll);
        if (d.isEmpty()) return false;
        AbstractSpell spell = d.get().getSpell();
        if (!CircleGate.mayWrite(p, IronsCards.circle(spell, d.get().getLevel()))) return false;
        MagicData.getPlayerMagicData(p).getSyncedData().learnSpell(spell);
        scroll.shrink(1);
        p.serverLevel().playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.8f);
        p.serverLevel().sendParticles(ParticleTypes.ENCHANT, at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5,
                24, 0.3, 0.3, 0.3, 0.6);
        String first = "unravel:" + spell.getSpellId();
        if (!ExileXp.of(p).progress().seen(first)) ExileXp.awardFirst(p, Skill.ARCANA, FIRST_XP, first);
        return true;
    }
}
