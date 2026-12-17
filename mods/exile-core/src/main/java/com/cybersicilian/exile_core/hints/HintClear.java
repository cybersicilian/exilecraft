package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.RecentHints;
import com.cybersicilian.exile_core.ExileCore;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Client to server: the player cleared these lines (text keys) from the hint journal (Ian, 2026-12-17: "I also want to
 * be able to clean up the journal"). They stay cleared through a login; the Ledger's Diary keeps them.
 */
public record HintClear(List<String> texts) implements CustomPacketPayload {
    public static final Type<HintClear> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hint_clear"));
    public static final StreamCodec<ByteBuf, HintClear> CODEC = ByteBufCodecs.STRING_UTF8
            .apply(ByteBufCodecs.list(RecentHints.MOST)).map(HintClear::new, HintClear::texts);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Clears those of the lines that are among the player's last hints; any other is ignored. */
    void apply(ServerPlayer player) {
        HintsSeen seen = player.getData(ExileHints.SEEN);
        seen.clearLines(texts, RecentHints.of(seen.ids(), HintTable.INSTANCE.book()));
        player.setData(ExileHints.SEEN, seen);
    }
}
