package com.cybersicilian.exile_core.automata;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The slot on a golem's back. Use a cell on a golem to slot it (a cell already there comes back to you); sneak-use
 * with an empty hand to take it out. The golem's post, the place it works from, is where it stands when the cell goes
 * in. Runs before the golem's own interaction, so a tuff golem doesn't take the cell into its hands.
 *
 * <p>The first cell a player slots into each kind of golem pays Engineering once (a first, Skills tab: Engineering is
 * trained by building machines); slotting more trains nothing, so swapping cells can't be farmed.
 */
public final class CellSlot {
    private static final String OPERATOR = "exile_core:cell_operator";

    public static boolean operates(Mob golem, ServerPlayer player) {
        var data = golem.getPersistentData();
        return data.hasUUID(OPERATOR) && data.getUUID(OPERATOR).equals(player.getUUID());
    }

    /** Persistent data key: the golem's post, as a packed block position. */
    public static final String POST = "exile_core:automaton_post";
    /** Base Engineering XP for a player's first automaton of a kind (the firsts multiplier applies). */
    public static final double FIRST_XP = 20;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Mob golem) || Automata.duty(golem).isEmpty()) return;
        Player p = e.getEntity();
        ItemStack held = e.getItemStack();
        boolean insert = Automata.isCell(held);
        boolean remove = !insert && held.isEmpty() && p.isShiftKeyDown() && !Automata.cell(golem).isEmpty();
        if (!insert && !remove) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(p.level().isClientSide));
        if (!(p instanceof ServerPlayer sp)) return;
        if (insert) slot(golem, sp, held);
        else unslot(golem, sp);
    }

    /** Puts one cell from {@code held} into the golem's back and hands back any cell that was there. */
    public static void slot(Mob golem, ServerPlayer p, ItemStack held) {
        ItemStack old = golem.getItemBySlot(Automata.CELL_SLOT).copy();
        ItemStack in = p.getAbilities().instabuild ? held.copyWithCount(1) : held.split(1);
        golem.setItemSlot(Automata.CELL_SLOT, in);
        golem.setGuaranteedDrop(Automata.CELL_SLOT);
        WorkOrders.clear(golem);
        if (p instanceof FakePlayer) golem.getPersistentData().remove(OPERATOR);
        else golem.getPersistentData().putUUID(OPERATOR, p.getUUID());
        BlockPos post = golem.blockPosition();
        golem.getPersistentData().putLong(POST, post.asLong());
        GolemBody.of(golem).slotted(golem, post);
        if (!old.isEmpty() && !p.addItem(old)) p.drop(old, false);
        int r = Automata.charge(in);
        golem.level().playSound(null, golem.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1f, r > 0 ? 1.4f : 0.6f);
        Cue.glance(p, golem.getEyePosition().add(0, 0.5, 0), Cue.Gauge.FUEL, r / (double) Automaton.CAPACITY, in);   // its charge
        if (r > 0 && !(p instanceof FakePlayer)) {
            String key = "automaton:" + BuiltInRegistries.ENTITY_TYPE.getKey(golem.getType());
            if (!ExileXp.of(p).progress().seen(key)) ExileXp.awardFirst(p, Skill.ENGINEERING, FIRST_XP, key);
        }
    }

    /** Hands the golem's cell to the player. */
    public static void unslot(Mob golem, ServerPlayer p) {
        ItemStack cell = golem.getItemBySlot(Automata.CELL_SLOT).copy();
        WorkOrders.clear(golem);
        golem.getPersistentData().remove(OPERATOR);
        golem.setItemSlot(Automata.CELL_SLOT, ItemStack.EMPTY);
        if (!p.addItem(cell)) p.drop(cell, false);
        golem.level().playSound(null, golem.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.NEUTRAL, 0.8f, 1f);
    }

    /** The golem's post, or where it stands if it has none yet. */
    public static BlockPos post(Mob golem) {
        var d = golem.getPersistentData();
        return d.contains(POST) ? BlockPos.of(d.getLong(POST)) : golem.blockPosition();
    }
}
