package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_commons.world.Resettle;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.factions.OrderLineAdapter;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The rising of Thanok (docs/places/mines-of-thanok.md § The uprising, #2267): the place's order line
 * ({@code legends/orders/thanok.json}), played in the world, not in a menu.
 *
 * <ol>
 *   <li><b>The warrens</b>: speak with a collared hand ({@link BondsmanEntity}).</li>
 *   <li><b>Unchain</b>: break a gang's shackle post. The gang rises and fights; the overseers in earshot come for
 *   whoever did it, and know them from then on. A gang freed by its own kin counts twice: the warrens trust them
 *   first.</li>
 *   <li><b>The rising</b>: with {@link #GANGS_TO_RISE} gangs unchained, cut the winch over the Hearth shaft in the
 *   Gilded Hall. Thanok's iron no longer goes down to Kaplan's keep; the overseers break and leave; the hearths open
 *   to anyone; and the freed hands look for homes in the cavern towns ({@link Resettle#freed}).</li>
 * </ol>
 *
 * Before enough gangs are up, the winch is the overseers' and will not be cut.
 */
public final class ThanokRising {
    public static final String ORDER = "thanok";
    /** Gangs that must be unchained before the hall can be stormed. */
    public static final int GANGS_TO_RISE = 3;
    /** Hands in a gang, for the count of the freed who go looking for a town. */
    public static final int HANDS_A_GANG = 6;
    static final String SPECIES = "runehand";
    private static final double EARSHOT = 32;

    private ThanokRising() {}

    /** Whether a player's character is of the collared people. */
    static boolean runehand(Player player) {
        Species s = Characters.species(player);
        return s != null && SPECIES.equals(s.id());
    }

    /** Whether the overseers know this player for a rebel, in a Thanok not yet free. */
    static boolean wanted(Player player) {
        if (player.getServer() == null) return false;
        ThanokState state = ThanokState.get(player.getServer());
        return !state.free() && state.rebel(Characters.id(player));
    }

    @Nullable
    static OverseerEntity nearestOverseer(ServerLevel level, BlockPos pos, double within) {
        OverseerEntity best = null;
        for (OverseerEntity o : level.getEntitiesOfClass(OverseerEntity.class, new AABB(pos).inflate(within))) {
            if (!o.routed() && (best == null || o.distanceToSqr(pos.getX(), pos.getY(), pos.getZ())
                    < best.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()))) {
                best = o;
            }
        }
        return best;
    }

    /** A shackle post or the winch broken by a player's hand. */
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockState state = event.getState();
        if (state.is(ThanokInit.SHACKLE.get())) {
            unchain(player, level, event.getPos());
        } else if (state.is(ThanokInit.WINCH.get()) && !cut(player, level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    /** A gang's post is broken: the gang is up, and the overseers have seen who did it. */
    static void unchain(ServerPlayer player, ServerLevel level, BlockPos pos) {
        ThanokState state = ThanokState.get(level.getServer());
        if (state.free()) return;
        state.unchain(Characters.id(player), runehand(player) ? 2 : 1);
        level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5F, 0.7F);
        BondsmanEntity voice = null;
        for (BondsmanEntity b : level.getEntitiesOfClass(BondsmanEntity.class, new AABB(pos).inflate(10))) {
            b.rise();
            if (voice == null) voice = b;
        }
        if (voice != null) {
            Cue.say(voice, Component.translatable(state.unchained() >= GANGS_TO_RISE
                    ? "exile_legends.thanok.bondsman.enough" : "exile_legends.thanok.bondsman.unchained"));
        }
        for (OverseerEntity o : level.getEntitiesOfClass(OverseerEntity.class, new AABB(pos).inflate(EARSHOT))) {
            o.setTarget(player);
        }
        OrderLineAdapter.completeBeat(player, ORDER, "unchain", null);
    }

    /** The winch is struck: true when it is cut (the rising won, or a winch in a Thanok already free). */
    static boolean cut(ServerPlayer player, ServerLevel level, BlockPos pos) {
        ThanokState state = ThanokState.get(level.getServer());
        if (state.free()) return true;
        if (state.unchained() < GANGS_TO_RISE) {
            Cue.no(player, pos, Why.OWNED);
            OverseerEntity keeper = nearestOverseer(level, pos, EARSHOT);
            if (keeper != null) {
                Cue.say(keeper, Component.translatable("exile_legends.thanok.overseer.winch"));
                keeper.setTarget(player);
            }
            return false;
        }
        win(player, level, pos, state);
        return true;
    }

    private static void win(ServerPlayer player, ServerLevel level, BlockPos pos, ThanokState state) {
        int hands = state.unchained() * HANDS_A_GANG;
        state.setFree();
        level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 4.0F, 0.5F);
        level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 4.0F, 0.5F);
        AABB mines = new AABB(pos).inflate(400, 160, 400);
        for (OverseerEntity o : level.getEntitiesOfClass(OverseerEntity.class, mines)) o.rout();
        BondsmanEntity voice = null;
        for (BondsmanEntity b : level.getEntitiesOfClass(BondsmanEntity.class, mines)) {
            b.rise();
            if (voice == null || b.distanceToSqr(player) < voice.distanceToSqr(player)) voice = b;
        }
        if (voice != null) Cue.say(voice, Component.translatable("exile_legends.thanok.bondsman.free"));
        // The freed look for homes: the cavern towns take them first (Commons).
        int housed = Resettle.freed(level, pos, SPECIES, hands, Resettle.CAVERN_TOWNS);
        ExileLegends.LOG.info("Thanok is free: {} of {} freed hands found a town.", housed, hands);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p == player || state.rebel(Characters.id(p))) OrderLineAdapter.completeBeat(p, ORDER, "rising", null);
        }
    }
}
