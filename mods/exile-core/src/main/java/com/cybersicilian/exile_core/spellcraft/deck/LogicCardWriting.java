package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Writing a logic card at the Arcana bench (docs/progression/spellcraft.md, § 2a; #1499). Use a card on the bench to
 * turn its test to the next on the list; sneak-use to turn its setting (plain or inverted; Repeat's count). The card's
 * face shows the test's sigil. The first time a player writes each kind of card with each test, Arcana trains (a first:
 * {@link ExileXp#awardFirst}, as Automata's cell slots do), and only then, so turning one card round pays nothing.
 * Used on a cell where a vessel lies, the card is laid along the vessel instead ({@link DeckWorktop}).
 */
final class LogicCardWriting {
    private LogicCardWriting() {}

    /** Arcana for a first written card, before the first's multiplier. */
    static final double FIRST_XP = 4;

    static void init() {
        NeoForge.EVENT_BUS.addListener(LogicCardWriting::use);
    }

    private static void use(PlayerInteractEvent.RightClickBlock e) {
        ItemStack stack = e.getItemStack();
        LogicCard card = stack.get(DeckItems.LOGIC.get());
        if (card == null || !e.getLevel().getBlockState(e.getPos())
                .is(CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get())) return;
        if (DeckWorktop.onVessel(e.getLevel(), e.getPos(), e.getHitVec())) return;   // laid along a wand there (#1518)
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        LogicCard written = p.isShiftKeyDown() ? card.nextSetting() : card.nextCheck();
        write(p, stack, written);
    }

    /** Both the worktop and the direct picker use the same card, sound, and once-per-kind credit. */
    static void write(ServerPlayer p, ItemStack stack, LogicCard written) {
        stack.set(DeckItems.LOGIC.get(), written);
        p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 0.7f, 1.3f);
        String first = "write:logic_card:" + name(written.kind().family()) + ":" + name(written.check());
        if (!ExileXp.of(p).progress().seen(first)) ExileXp.awardFirst(p, Skill.ARCANA, FIRST_XP, first);
    }

    private static String name(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }
}
