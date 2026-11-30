package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.logic.OrderRules;
import com.cybersicilian.exile_command.logic.Stance;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * A standing order. {@code post} is where it walks to or holds; {@code target} the mob to attack (ATTACK);
 * {@code queue} the waypoints after {@code post} (MOVE, ATTACK_MOVE); {@code from} the other end of a patrol;
 * {@code stance} how readily it fights; {@code by} the commander who gave it last. The added fields are optional
 * in the saved form, so orders saved before them load as they were.
 */
public record Order(OrderKind kind, BlockPos post, Optional<UUID> target, List<BlockPos> queue, Stance stance,
                    Optional<BlockPos> from, Optional<UUID> by) {
    private static final Codec<Stance> STANCE_CODEC = Codec.STRING.xmap(Stance::byId, Stance::id);

    public static final Codec<Order> CODEC = RecordCodecBuilder.create(i -> i.group(
            OrderKind.CODEC.fieldOf("kind").forGetter(Order::kind),
            BlockPos.CODEC.fieldOf("post").forGetter(Order::post),
            UUIDUtil.CODEC.optionalFieldOf("target").forGetter(Order::target),
            BlockPos.CODEC.listOf().optionalFieldOf("queue", List.of()).forGetter(Order::queue),
            STANCE_CODEC.optionalFieldOf("stance", Stance.DEFENSIVE).forGetter(Order::stance),
            BlockPos.CODEC.optionalFieldOf("from").forGetter(Order::from),
            UUIDUtil.CODEC.optionalFieldOf("by").forGetter(Order::by)).apply(i, Order::new));

    public static Order move(BlockPos to) {
        return of(OrderKind.MOVE, to);
    }

    public static Order hold(BlockPos at) {
        return of(OrderKind.HOLD, at);
    }

    public static Order attack(BlockPos from, UUID target) {
        return new Order(OrderKind.ATTACK, from, Optional.of(target), List.of(), Stance.DEFENSIVE, Optional.empty(), Optional.empty());
    }

    public static Order of(OrderKind kind, BlockPos post) {
        return new Order(kind, post, Optional.empty(), List.of(), Stance.DEFENSIVE, Optional.empty(), Optional.empty());
    }

    public static Order patrol(BlockPos from, BlockPos to) {
        return new Order(OrderKind.PATROL, to, Optional.empty(), List.of(), Stance.DEFENSIVE, Optional.of(from), Optional.empty());
    }

    public Order withStance(Stance s) {
        return new Order(kind, post, target, queue, s, from, by);
    }

    public Order by(UUID commander) {
        return new Order(kind, post, target, queue, stance, from, Optional.of(commander));
    }

    /** This order with {@code p} queued after its last waypoint. */
    public Order then(BlockPos p) {
        return new Order(kind, post, target, OrderRules.append(queue, p), stance, from, by);
    }

    /** Arrived at {@code post}: on to the next waypoint, a patrol turning round, or holding there. */
    public Order arrived() {
        if (kind == OrderKind.PATROL && from.isPresent()) {
            return new Order(kind, from.get(), target, queue, stance, Optional.of(post), by);
        }
        BlockPos next = OrderRules.next(queue);
        if (next != null) return new Order(kind, next, target, OrderRules.rest(queue), stance, from, by);
        return new Order(OrderKind.HOLD, post, Optional.empty(), List.of(), stance, Optional.empty(), by);
    }

    /** The last point this order walks to: where a queued waypoint's formation is measured from. */
    public BlockPos lastGoal() {
        return OrderRules.lastGoal(post, queue);
    }

    /** Whether more waypoints can be queued on this order. */
    public boolean queues() {
        return kind == OrderKind.MOVE || kind == OrderKind.ATTACK_MOVE;
    }
}
