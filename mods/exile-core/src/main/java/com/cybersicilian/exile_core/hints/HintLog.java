package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile.rules.hints.RecentHints;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server to client: the text keys of the last hints the player met and has not cleared ({@link HintClear}), newest first ({@link RecentHints}), for the journal
 * at the screen's edge ({@code hints/client/HintJournal}). Read off what the player has seen once a second and sent
 * when it changed, so a login, a change of character and a note written by an advancement all reach it the same way.
 */
public record HintLog(List<String> texts) implements CustomPacketPayload {
    public static final Type<HintLog> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hint_log"));
    public static final StreamCodec<ByteBuf, HintLog> CODEC = ByteBufCodecs.STRING_UTF8
            .apply(ByteBufCodecs.list(RecentHints.MOST)).map(HintLog::new, HintLog::texts);
    private static final int EVERY = 20;

    /** Client-side: the journal. Set by the client init so this class never loads client code. */
    public static volatile Consumer<HintLog> onLog = l -> {};

    /** What each online player was last sent. */
    private static final Map<UUID, List<String>> SENT = new ConcurrentHashMap<>();

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Called every player tick; nothing is shown while hints are switched off. */
    static void tick(ServerPlayer player) {
        if (player.tickCount % EVERY != 0) return;
        HintsSeen seen = player.getData(ExileHints.SEEN);
        List<String> now = !ExileHints.enabled() ? List.of() : RecentHints.of(seen.ids(), HintTable.INSTANCE.book())
                .stream().filter(text -> !seen.cleared().contains(text)).toList();
        if (now.equals(SENT.get(player.getUUID()))) return;
        if (ToClient.send(player, new HintLog(now))) SENT.put(player.getUUID(), now);
    }

    static void forget(UUID player) { SENT.remove(player); }
}
