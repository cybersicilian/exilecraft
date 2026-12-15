package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_commons.world.Resettle;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.factions.OrderLineAdapter;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
 *
 * <p><b>The other end</b> (#3460): one who has heard the plan and whom no overseer knows for a rebel can sell it.
 * Ask an overseer and it names the hall's price; ask again leaning in and the rising is sold ({@link #sell}): the price goes
 * into the purse, the gangs that stood are chained again, no post unchains anyone after, and the winch stays the
 * overseers'. The seller smiths at the hearths for nothing; the collared will not speak to them. Either end is the
 * line's last beat ({@code rising}, ending {@code free} or {@code sell}), moves the character's standing with the
 * Crown as the order file says, and is told in the towns round about as a rumour ({@code realm.thanok_freed},
 * {@code realm.thanok_sold}).
 */
public final class ThanokRising {
    public static final String ORDER = "thanok";
    /** Gangs that must be unchained before the hall can be stormed. */
    public static final int GANGS_TO_RISE = 3;
    /** Hands in a gang, for the count of the freed who go looking for a town. */
    public static final int HANDS_A_GANG = 6;
    /** What the hall pays for the rising, in copper: six days at a hearth. A first number. */
    public static final long PRICE = 240;
    /** Ticks an overseer's price stands: asked again within them, leaning in, the rising is sold. A minute. */
    static final int OFFER_TICKS = 1200;
    static final String FREE = "free";
    static final String SELL = "sell";
    static final String PLACE = "the Mines of Thanok";
    static final String SPECIES = "runehand";
    private static final double EARSHOT = 32;
    /** The mines from any point in them: the cavern is 400 across. */
    private static final double MINES = 400;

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

    /** A collared hand has told this player what the posts are for. */
    static void heard(ServerPlayer player) {
        ThanokState.get(player.server).hear(Characters.id(player));
    }

    /**
     * Whether this player could sell the rising: it is not over, a collared hand has told them the plan, no overseer
     * knows them for a rebel, and they are not of the collared people (an overseer does not bargain with those).
     */
    static boolean mayInform(ServerPlayer player) {
        ThanokState state = ThanokState.get(player.server);
        UUID who = Characters.id(player);
        return !state.over() && state.heard(who) && !state.rebel(who) && !runehand(player);
    }

    /**
     * A player who {@link #mayInform} speaks to an overseer: it names the hall's price, and asked again leaning in
     * (sneaking) while the price stands, the rising is sold. Two asks and a lean, because it cannot be taken back.
     * True when it was sold.
     */
    static boolean inform(ServerPlayer player, OverseerEntity to) {
        UUID who = Characters.id(player);
        long now = to.level().getGameTime();
        if (!player.isShiftKeyDown() || !to.offered(who, now)) {
            to.offer(who, now + OFFER_TICKS);
            Cue.say(to, Component.translatable("exile_legends.thanok.overseer.offer"));
            return false;
        }
        sell(player, (ServerLevel) to.level(), to);
        return true;
    }

    /** The rising is sold: the gangs go back in their chains, and the hall pays. */
    static void sell(ServerPlayer player, ServerLevel level, OverseerEntity to) {
        ThanokState state = ThanokState.get(level.getServer());
        if (state.over()) return;
        state.sell(Characters.id(player));
        Purse.add(player, PRICE);
        BlockPos pos = to.blockPosition();
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 2.0F, 0.6F);
        for (BondsmanEntity b : level.getEntitiesOfClass(BondsmanEntity.class, new AABB(pos).inflate(MINES, 160, MINES))) {
            b.chain();
        }
        Cue.say(to, Component.translatable("exile_legends.thanok.overseer.sold"));
        ChronicleData.record(level, "realm.thanok_sold", pos, Map.of("who", Characters.name(player), "place", PLACE,
                "line", "The collared hands of Thanok meant to rise, and someone sold them to the overseers first. "
                        + "The gangs are back in their chains."), List.of(player.getUUID()), true);
        OrderLineAdapter.completeBeat(player, ORDER, "rising", SELL);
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
        if (state.over()) return;   // free already, or sold: nobody stands for a broken post now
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
        if (state.sold() || state.unchained() < GANGS_TO_RISE) {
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
        AABB mines = new AABB(pos).inflate(MINES, 160, MINES);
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
        ChronicleData.record(level, "realm.thanok_freed", pos, Map.of("who", Characters.name(player), "place", PLACE,
                "line", "The collared hands of Thanok rose and cut the winch in the Gilded Hall. The overseers are "
                        + "gone, and the magma hearths burn for anyone."), List.of(player.getUUID()), true);
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p == player || state.rebel(Characters.id(p))) OrderLineAdapter.completeBeat(p, ORDER, "rising", FREE);
        }
    }
}
