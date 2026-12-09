package com.cybersicilian.exile_command.order;

import com.cybersicilian.exile_command.logic.OrderRules;
import com.cybersicilian.exile_command.logic.Stance;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * A standing order. {@code post} is where it walks to or holds; {@code target} the mob to attack (ATTACK);
 * {@code queue} the waypoints after {@code post} (MOVE, ATTACK_MOVE); {@code from} the other end of a patrol;
 * {@code stance} how readily it fights; {@code by} the commander who gave it last; {@code aim} the spot a VOLLEY looses
 * at, the point a SHIELD_WALL bearer faces, or the point a MOVE or ATTACK_MOVE turns toward once it holds at its last
 * waypoint (a drawn formation's facing, #2619; kept by the HOLD it becomes). The added fields are optional in the saved form, so orders saved
 * before them load as they were.
 */
public record Order(OrderKind kind, BlockPos post, Optional<UUID> target, List<BlockPos> queue, Stance stance,
                    Optional<BlockPos> from, Optional<UUID> by, Optional<BlockPos> aim) {
    private static final Codec<Stance> STANCE_CODEC = Codec.STRING.xmap(Stance::byId, Stance::id);

    public static final Codec<Order> CODEC = RecordCodecBuilder.create(i -> i.group(
            OrderKind.CODEC.fieldOf("kind").forGetter(Order::kind),
            BlockPos.CODEC.fieldOf("post").forGetter(Order::post),
            UUIDUtil.CODEC.optionalFieldOf("target").forGetter(Order::target),
            BlockPos.CODEC.listOf().optionalFieldOf("queue", List.of()).forGetter(Order::queue),
            STANCE_CODEC.optionalFieldOf("stance", Stance.DEFENSIVE).forGetter(Order::stance),
            BlockPos.CODEC.optionalFieldOf("from").forGetter(Order::from),
            UUIDUtil.CODEC.optionalFieldOf("by").forGetter(Order::by),
            BlockPos.CODEC.optionalFieldOf("aim").forGetter(Order::aim)).apply(i, Order::new));

    public static Order move(BlockPos to) {
        return of(OrderKind.MOVE, to);
    }

    public static Order hold(BlockPos at) {
        return of(OrderKind.HOLD, at);
    }

    public static Order attack(BlockPos from, UUID target) {
        return new Order(OrderKind.ATTACK, from, Optional.of(target), List.of(), Stance.DEFENSIVE, Optional.empty(), Optional.empty(), Optional.empty());
    }

    public static Order of(OrderKind kind, BlockPos post) {
        return new Order(kind, post, Optional.empty(), List.of(), Stance.DEFENSIVE, Optional.empty(), Optional.empty(), Optional.empty());
    }

    public static Order patrol(BlockPos from, BlockPos to) {
        return new Order(OrderKind.PATROL, to, Optional.empty(), List.of(), Stance.DEFENSIVE, Optional.of(from), Optional.empty(), Optional.empty());
    }

    /** Volley: stand at {@code at} (walking nearer first while {@code spot} is out of reach) and loose at the spot. */
    public static Order volley(BlockPos at, BlockPos spot) {
        return new Order(OrderKind.VOLLEY, at, Optional.empty(), List.of(), Stance.DEFENSIVE, Optional.empty(), Optional.empty(), Optional.of(spot));
    }

    /** Shield wall: stand at {@code slot} in the line, shield raised toward {@code faces}. */
    public static Order wall(BlockPos slot, BlockPos faces) {
        return new Order(OrderKind.SHIELD_WALL, slot, Optional.empty(), List.of(), Stance.DEFENSIVE, Optional.empty(), Optional.empty(), Optional.of(faces));
    }

    public Order withStance(Stance s) {
        return new Order(kind, post, target, queue, s, from, by, aim);
    }

    /** This order turning toward {@code faces} once it holds at its last waypoint; null clears the facing. */
    public Order facing(@Nullable BlockPos faces) {
        return new Order(kind, post, target, queue, stance, from, by, Optional.ofNullable(faces));
    }

    public Order by(UUID commander) {
        return new Order(kind, post, target, queue, stance, from, Optional.of(commander), aim);
    }

    /** This order with {@code p} queued after its last waypoint. */
    public Order then(BlockPos p) {
        return new Order(kind, post, target, OrderRules.append(queue, p), stance, from, by, aim);
    }

    /** Arrived at {@code post}: on to the next waypoint, a patrol turning round, or holding there. */
    public Order arrived() {
        if (kind == OrderKind.PATROL && from.isPresent()) {
            return new Order(kind, from.get(), target, queue, stance, Optional.of(post), by, aim);
        }
        BlockPos next = OrderRules.next(queue);
        if (next != null) return new Order(kind, next, target, OrderRules.rest(queue), stance, from, by, aim);
        Optional<BlockPos> faces = kind == OrderKind.MOVE || kind == OrderKind.ATTACK_MOVE ? aim : Optional.empty();
        return new Order(OrderKind.HOLD, post, Optional.empty(), List.of(), stance, Optional.empty(), by, faces);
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
