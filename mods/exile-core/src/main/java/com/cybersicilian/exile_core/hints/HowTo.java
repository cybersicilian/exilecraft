package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.Hint;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
 * we're looking at again"). A process's card stands only once on its own; this stands every card the block under the
 * crosshair has again, by the block, for the player and everyone near, as the first time did. The server reads the
 * crosshair itself, so the packet carries nothing. A card not seen yet counts as seen and goes into the Diary.
 */
public record HowTo() implements CustomPacketPayload {
    public static final Type<HowTo> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "how_to"));
    public static final StreamCodec<FriendlyByteBuf, HowTo> CODEC = StreamCodec.unit(new HowTo());
    /** The triggers whose subject is the block itself, so their cards belong to it. */
    static final Set<String> BLOCK_TRIGGERS = Set.of("look", "place");
    /** Least gap between two calls by one player, in ticks: holding the key down stands a card once. */
    private static final long GAP = 10;
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Stands the looked-at block's cards again. Nothing when hints are off, or the block has none. */
    static void recall(ServerPlayer player) {
        if (!ExileHints.enabled() || player.isSpectator()) return;
        long now = player.serverLevel().getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last >= 0 && now - last < GAP) return;
        if (!(player.pick(player.blockInteractionRange(), 1f, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;
        BlockState state = player.level().getBlockState(hit.getBlockPos());
        if (state.isAir()) return;
        List<Hint> cards = HintTable.INSTANCE.book().cards(BLOCK_TRIGGERS, ExileHints.blockMatcher(state));
        if (cards.isEmpty()) return;
        LAST.put(player.getUUID(), now);
        HintTip.Where where = HintTip.Where.of(state, hit.getBlockPos());
        for (Hint h : cards) {
            ExileHints.markSeen(player, h);
            ExileHints.showCard(player, new HintTip(h.text(), where));
        }
    }

    static void forget(UUID player) {
        LAST.remove(player);
    }
}
