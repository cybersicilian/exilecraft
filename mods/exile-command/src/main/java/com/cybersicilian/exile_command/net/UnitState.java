package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * One unit as a commander's view sees it, sent by the server: its role and task for the roster, its health, and its
 * order (kind, stance, the points it walks through, and who gave it) so the view draws paths and marks units
 * another commander is driving. {@code order} is empty when the unit follows its own routine; {@code station} is the
 * station a worker works (the roster's station column).
 */
public record UnitState(int id, RoleKind role, Task task, float health, float maxHealth, Optional<OrderKind> order,
                        Stance stance, List<BlockPos> path, Optional<UUID> by, Optional<BlockPos> station) {
    public static final StreamCodec<FriendlyByteBuf, UnitState> CODEC = StreamCodec.of(UnitState::write, UnitState::read);
    /** Waypoints sent per unit; the rest of a long queue isn't drawn. */
    private static final int MAX_PATH = 17;

    public static UnitState of(int id, RoleKind role, Task task, float health, float max, Optional<Order> o,
                               Optional<BlockPos> station) {
        if (o.isEmpty()) {
            return new UnitState(id, role, task, health, max, Optional.empty(), Stance.DEFENSIVE, List.of(), Optional.empty(), station);
        }
        Order order = o.get();
        List<BlockPos> path = new ArrayList<>();
        path.add(order.post());
        order.aim().ifPresent(path::add); // a volley's spot, a wall bearer's facing: drawn as a line out from its post
        order.from().ifPresent(path::add);
        path.addAll(order.queue());
        return new UnitState(id, role, task, health, max, Optional.of(order.kind()), order.stance(),
                List.copyOf(path.subList(0, Math.min(MAX_PATH, path.size()))), order.by(), station);
    }

    /** This unit as it shows with another role (the roster's own change, before the server confirms it). */
    public UnitState withRole(RoleKind r) {
        return new UnitState(id, r, task, health, maxHealth, order, stance, path, by, station);
    }

    private static void write(FriendlyByteBuf buf, UnitState s) {
        buf.writeVarInt(s.id);
        buf.writeVarInt(s.role.ordinal());
        buf.writeVarInt(s.task.ordinal());
        buf.writeFloat(s.health);
        buf.writeFloat(s.maxHealth);
        buf.writeVarInt(s.order.map(k -> k.ordinal() + 1).orElse(0));
        buf.writeVarInt(s.stance.ordinal());
        buf.writeCollection(s.path, (b, p) -> b.writeBlockPos(p));
        buf.writeOptional(s.by, (b, u) -> b.writeUUID(u));
        buf.writeOptional(s.station, (b, p) -> b.writeBlockPos(p));
    }

    private static UnitState read(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        RoleKind role = RoleKind.values()[buf.readVarInt()];
        Task task = Task.values()[buf.readVarInt()];
        float health = buf.readFloat(), max = buf.readFloat();
        int k = buf.readVarInt();
        Optional<OrderKind> order = k == 0 ? Optional.empty() : Optional.of(OrderKind.values()[k - 1]);
        Stance stance = Stance.values()[buf.readVarInt()];
        List<BlockPos> path = buf.readList(b -> b.readBlockPos());
        Optional<UUID> by = buf.readOptional(b -> b.readUUID());
        Optional<BlockPos> station = buf.readOptional(b -> b.readBlockPos());
        return new UnitState(id, role, task, health, max, order, stance, path, by, station);
    }
}
