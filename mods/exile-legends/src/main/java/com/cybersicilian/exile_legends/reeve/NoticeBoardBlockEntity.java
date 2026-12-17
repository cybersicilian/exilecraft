package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A notice board's foot. On the server it pins the town's sheets up for each player who comes near, each their own
 * (their errands, what they have taken on), and looks again every {@link #AGAIN} ticks while they stay; nothing is sent
 * when nothing changed. On the client it holds the sheets to draw. Nothing is saved: the sheets are the town's state.
 */
public class NoticeBoardBlockEntity extends BlockEntity {
    /** How near a player must be for the board to be pinned up for them, and how far they go before it forgets them. */
    static final double NEAR = 24, FAR = 40;
    private static final int LOOK = 20, AGAIN = 300;

    private record Shown(long at, String what) {}

    private final Map<UUID, Shown> shown = new HashMap<>();
    /** Client: the sheets as this player reads them. */
    private List<Poster> posters = List.of();
    /** Client: the page turned to. */
    public int page;

    public NoticeBoardBlockEntity(BlockPos pos, BlockState state) {
        super(ReeveInit.NOTICE_BOARD_ENTITY.get(), pos, state);
    }

    static void tick(Level level, BlockPos pos, BlockState state, NoticeBoardBlockEntity board) {
        if (!(level instanceof ServerLevel server) || (level.getGameTime() + pos.asLong()) % LOOK != 0) return;
        Vec3 here = Vec3.atCenterOf(pos);
        long now = level.getGameTime();
        board.shown.keySet().removeIf(id -> !(server.getPlayerByUUID(id) instanceof ServerPlayer p)
                || p.distanceToSqr(here) > FAR * FAR);
        for (ServerPlayer p : server.players()) {
            if (p.distanceToSqr(here) > NEAR * NEAR) continue;
            Shown last = board.shown.get(p.getUUID());
            if (last == null || now - last.at() >= AGAIN) board.show(p);
        }
    }

    /** Pins the board up for {@code player} as it stands now, if it has changed since they last saw it. */
    void show(ServerPlayer player) {
        if (!(level instanceof ServerLevel server)) return;
        Optional<SettlementData.Town> town = SettlementData.get(server.getServer()).townAt(server, worldPosition);
        List<Poster> now = town.map(t -> NoticeBoard.posters(server, t, player)).orElse(List.of());
        String what = now.stream().map(Poster::fingerprint).collect(Collectors.joining("\n"));
        Shown last = shown.put(player.getUUID(), new Shown(server.getGameTime(), what));
        if (last == null || !last.what().equals(what)) ToClient.send(player, new NoticePayloads.Pinned(worldPosition, now));
    }

    public List<Poster> posters() {
        return posters;
    }

    /** Client: the sheets have come. */
    public void pin(List<Poster> next) {
        posters = List.copyOf(next);
    }
}
