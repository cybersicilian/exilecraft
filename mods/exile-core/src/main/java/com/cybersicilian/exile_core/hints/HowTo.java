package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Client to server: the How-to key (H) was pressed (Ian, 2026-12-03: "we need some way to bring up tooltips of blocks
 * we're looking at again"; 2026-12-04: "I don't know how to reopen them"). It stands every card the block under the
 * crosshair has again, by the block, for the player and everyone near, as the first time did. On no block, or a block
 * with none, it stands the last card the player was shown again, before them, so a card about an item or a craft
 * comes back too. The server reads the crosshair itself, so the packet carries nothing. A card not seen yet counts as
 * seen and goes into the Diary.
 */
public record HowTo() implements CustomPacketPayload {
    public static final Type<HowTo> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "how_to"));
    public static final StreamCodec<FriendlyByteBuf, HowTo> CODEC = StreamCodec.unit(new HowTo());
    /** The triggers whose subject is the block itself, so their cards belong to it. */
    static final Set<String> BLOCK_TRIGGERS = Set.of("look", "place");
    /** Least gap between two calls by one player, in ticks: holding the key down stands a card once. */
    private static final long GAP = 10;
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();
    /** The last card each player was shown as its learner, for H with no block to ask. */
    private static final Map<UUID, HintTip> SHOWN = new ConcurrentHashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Stands the looked-at block's cards again, or else the last card shown. Nothing when hints are off. */
    static void recall(ServerPlayer player) {
        if (!ExileHints.enabled() || player.isSpectator()) return;
        long now = player.serverLevel().getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last >= 0 && now - last < GAP) return;
        if (!standBlockCards(player)) {
            HintTip shown = SHOWN.get(player.getUUID());
            if (shown == null) return;
            ExileHints.showCard(player, new HintTip(shown.text(), HintTip.Where.titled(shown.where().title())));
        }
        LAST.put(player.getUUID(), now);
    }

    /** Stands the looked-at block's cards; false when the crosshair rests on no block, or on one with none. */
    private static boolean standBlockCards(ServerPlayer player) {
        if (!(player.pick(player.blockInteractionRange(), 1f, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return false;
        return standCards(player, hit.getBlockPos());
    }

    /**
     * The stuck rule (docs/diegetic-tells.md, layer 3): refused the same way at a block three times in a minute, its
     * cards stand again, as H would, so the step strip shows the step the player is on.
     */
    static void stuck(ServerPlayer player, BlockPos pos) {
        if (!ExileHints.enabled() || player.isSpectator()) return;
        if (standCards(player, pos)) LAST.put(player.getUUID(), player.serverLevel().getGameTime());
    }

    /** Stands the cards of the block at {@code pos}; false when it has none. */
    private static boolean standCards(ServerPlayer player, BlockPos pos) {
        BlockState state = player.level().getBlockState(pos);
        if (state.isAir()) return false;
        boolean any = stand(player, HintTable.INSTANCE.book().cards(BLOCK_TRIGGERS, ExileHints.blockMatcher(state)),
                HintTip.Where.of(state, pos));
        for (HintPlaces.Place place : HintPlaces.at(player.serverLevel(), pos, state)) {   // a place's cards too (#2780)
            any |= stand(player, HintTable.INSTANCE.book().cards(BLOCK_TRIGGERS, HintPlaces.matcher(place)),
                    ExileHints.placeWhere(player, place));
        }
        return any;
    }

    private static boolean stand(ServerPlayer player, List<Hint> cards, HintTip.Where where) {
        for (Hint h : cards) {
            ExileHints.markSeen(player, h);
            ExileHints.showCard(player, new HintTip(h.text(), where));
        }
        return !cards.isEmpty();
    }

    /** Notes the card a player was just shown as its learner. */
    static void shown(ServerPlayer learner, HintTip tip) {
        SHOWN.put(learner.getUUID(), tip);
    }

    static void forget(UUID player) {
        LAST.remove(player);
        SHOWN.remove(player);
    }
}
