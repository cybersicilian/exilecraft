package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.shared.turtle.blocks.TurtleBlockEntity;
import dan200.computercraft.shared.turtle.core.MoveDirection;
import dan200.computercraft.shared.turtle.core.TurnDirection;
import dan200.computercraft.shared.turtle.core.TurtleMoveCommand;
import dan200.computercraft.shared.turtle.core.TurtleTurnCommand;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One server-owned flight per character and machine. The client can ask for a direction, never a position. */
public final class TurtleDrive {
    private static final String DAY = "remote_hands_day";
    static final int DURATION = 1200;
    static final int OPENED = 7;
    private static final Map<ServerPlayer, Session> seats = new IdentityHashMap<>();
    private static int serial;

    private TurtleDrive() {}

    record View(int session, BlockPos at, int facing, int ticks) implements CustomPacketPayload {
        static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core", "turtle_view"));
        static final StreamCodec<FriendlyByteBuf, View> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, View::session, BlockPos.STREAM_CODEC, View::at,
                ByteBufCodecs.VAR_INT, View::facing, ByteBufCodecs.VAR_INT, View::ticks, View::new);
        public Type<View> type() { return TYPE; }
    }

    record Key(int session, int key) implements CustomPacketPayload {
        static final Type<Key> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core", "turtle_key"));
        static final StreamCodec<FriendlyByteBuf, Key> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Key::session, ByteBufCodecs.VAR_INT, Key::key, Key::new);
        public Type<Key> type() { return TYPE; }
    }

    static void init(IEventBus mod, IEventBus game) {
        mod.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToClient(View.TYPE, View.CODEC, (v, ctx) -> TurtleView.receive(v))
                .playToServer(Key.TYPE, Key.CODEC, (k, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer p) drive(p, k);
                }));
        game.addListener((ServerTickEvent.Post event) -> seats.entrySet().removeIf(entry -> {
            Session s = entry.getValue();
            var p = entry.getKey();
            if (s.valid(p)) {
                if (!s.started || s.level.getGameTime() % 20 != 0 || ToClient.send(p, s.view())) return false;
            }
            s.release(p);
            return true;
        }));
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> seats.remove(e.getEntity()));
        game.addListener((ServerStoppedEvent e) -> seats.clear());
    }

    static boolean fresh(CompoundTag state, long day) {
        return !state.contains(DAY) || state.getLong(DAY) < day;
    }

    public static boolean take(ServerPlayer p, BlockPos at, CompoundTag state, boolean apply) {
        var level = p.serverLevel();
        long day = level.getServer().overworld().getDayTime() / 24000L;
        if (seats.containsKey(p) || !fresh(state, day) || !ToClient.canReceive(p, View.TYPE)
                || !TurtleLinks.access(p, level, at) || !(level.getBlockEntity(at) instanceof TurtleBlockEntity turtle)
                || !TurtleLinks.owns(p, turtle) || !off(turtle)
                || seats.values().stream().anyMatch(s -> s.brain == turtle.getAccess())) return false;
        if (!apply) return true;
        var session = new Session(p, turtle.getAccess(), state);
        if (!session.valid(p) || !ToClient.send(p, session.view())) return false;
        seats.put(p, session);
        return true;
    }

    private static boolean off(TurtleBlockEntity turtle) {
        var computer = turtle.getServerComputer();
        return computer == null || !computer.isOn();
    }

    private static void drive(ServerPlayer p, Key key) {
        var s = seats.get(p);
        if (s == null || key.session != s.id) return;
        if (key.key == 0 || !s.valid(p)) {
            seats.remove(p);
            s.release(p);
            return;
        }
        long time = s.level.getGameTime();
        if (!s.started) {
            if (key.key != OPENED) return;
            long day = p.getServer().overworld().getDayTime() / 24000L;
            if (!fresh(s.state, day)) {
                seats.remove(p);
                s.release(p);
                return;
            }
            s.state.putLong(DAY, day);
            s.started = true;
            s.until = time + DURATION;
            return;
        }
        if (time < s.nextCommand || key.key < 1 || key.key > 6) return;
        s.nextCommand = time + 8;
        boolean moved;
        if (key.key == 3 || key.key == 4) {
            var turn = key.key == 3 ? TurnDirection.LEFT : TurnDirection.RIGHT;
            moved = new TurtleTurnCommand(turn).execute(s.brain).isSuccess();
        } else {
            MoveDirection move = switch (key.key) {
                case 1 -> MoveDirection.FORWARD;
                case 2 -> MoveDirection.BACK;
                case 5 -> MoveDirection.UP;
                default -> MoveDirection.DOWN;
            };
            var next = s.brain.getPosition().relative(move.toWorldDir(s.brain));
            if (!s.inReach(p, next)) return;
            moved = new TurtleMoveCommand(move).execute(s.brain).isSuccess();
        }
        if (moved && s.valid(p)) ToClient.send(p, s.view());
    }

    private static final class Session {
        private final int id = ++serial;
        private final ServerLevel level;
        private final ITurtleAccess brain;
        private final UUID character;
        private final CompoundTag state;
        private boolean started;
        private long until;
        private long nextCommand;

        Session(ServerPlayer player, ITurtleAccess brain, CompoundTag state) {
            this.level = player.serverLevel();
            this.brain = brain;
            character = Characters.id(player);
            this.state = state;
            // Reserve the seat for at most five seconds while the client opens the camera.
            until = level.getGameTime() + 100;
        }

        boolean inReach(ServerPlayer p, BlockPos pos) {
            return p.distanceToSqr(pos.getCenter()) <= 32 * 32 && TurtleLinks.access(p, level, pos);
        }

        boolean valid(ServerPlayer p) {
            if (p.isRemoved() || p.level() != level || level.getGameTime() >= until || p.getCamera() != p
                    || p.isPassenger() || p.isSleeping() || p.hurtTime != 0 || p.containerMenu != p.inventoryMenu
                    || !character.equals(Characters.id(p)) || !ExileSkills.has(p, "programming.remote_hands")
                    || brain.isRemoved() || brain.getLevel() != level || !inReach(p, brain.getPosition())) return false;
            return level.getBlockEntity(brain.getPosition()) instanceof TurtleBlockEntity turtle
                    && turtle.getAccess() == brain && off(turtle) && TurtleLinks.owns(p, turtle);
        }

        View view() {
            return new View(id, brain.getPosition(), brain.getDirection().get3DDataValue(),
                    started ? (int) (until - level.getGameTime()) : DURATION);
        }

        void release(ServerPlayer p) {
            if (!p.isRemoved()) ToClient.send(p, new View(id, BlockPos.ZERO, 0, 0));
        }
    }
}
