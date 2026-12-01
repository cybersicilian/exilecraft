package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.command.SquadUpkeep;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * One of the town's squads as a commander's view sees it (#1049): its number and name, its supply crate if set, and
 * each member's id with how its upkeep stands today (the roster shows UNFED or UNPAID). Members are ids, not
 * entity ids, since a squad keeps members that are out of sight or unloaded.
 */
public record SquadView(int number, String name, Optional<BlockPos> supply, List<Member> members) {
    public static final StreamCodec<FriendlyByteBuf, SquadView> CODEC = StreamCodec.of(SquadView::write, SquadView::read);

    public record Member(UUID id, SquadUpkeep.Status status) {
    }

    public boolean has(UUID id) {
        for (Member m : members) if (m.id.equals(id)) return true;
        return false;
    }

    public Optional<SquadUpkeep.Status> status(UUID id) {
        for (Member m : members) if (m.id.equals(id)) return Optional.of(m.status);
        return Optional.empty();
    }

    private static void write(FriendlyByteBuf buf, SquadView s) {
        buf.writeVarInt(s.number);
        buf.writeUtf(s.name, 64);
        buf.writeOptional(s.supply, (b, p) -> b.writeBlockPos(p));
        buf.writeCollection(s.members, (b, m) -> {
            b.writeUUID(m.id);
            b.writeVarInt(m.status.ordinal());
        });
    }

    private static SquadView read(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        String name = buf.readUtf(64);
        Optional<BlockPos> supply = buf.readOptional(b -> b.readBlockPos());
        List<Member> members = buf.readList(b -> new Member(b.readUUID(), SquadUpkeep.Status.values()[b.readVarInt()]));
        return new SquadView(n, name, supply, members);
    }
}
