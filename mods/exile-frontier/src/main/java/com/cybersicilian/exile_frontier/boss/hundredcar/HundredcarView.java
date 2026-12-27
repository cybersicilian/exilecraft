package com.cybersicilian.exile_frontier.boss.hundredcar;

import com.cybersicilian.exile.rules.boss.TrainPath;
import com.cybersicilian.exile.rules.boss.TrainRules;
import com.cybersicilian.exile.rules.boss.TrainSet;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The train as the clients know it (docs/bosses/30-hundredcar.md § The path buffer, #3078). The cars are positions,
 * not entities: the server tells every client that tracks the head where each piece's head is each tick
 * ({@link Sync}), and each client runs the same {@link TrainPath} for each piece, so a hundred cars cost a few bytes
 * a tick. A piece is laid out whole (one point a car) when a client first hears of it, when it is cut or joined, and
 * every {@link #RELAY} ticks, so a client that drifted is put right.
 *
 * <p>Pure data on both sides: {@code client/HundredcarRenderer} draws from it.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class HundredcarView {
    private HundredcarView() {
    }

    /** Ticks between two whole layouts of a piece. */
    static final int RELAY = 40;

    /** One piece on a client. */
    public static final class PieceView {
        public final int id;
        public TrainPath path;
        public TrainSet.Doing doing = TrainSet.Doing.RUNS;
        /** Client ticks since it started what it is doing: the stall's lids, the burnout running down its cars. */
        public int age;
        /** The Coil has it: every coupling stands open. Cars from {@link #deepFrom} on swim deep (Hollow). */
        public boolean coiled;
        public int deepFrom;
        /** Cars whose lenses charge or fire, and whose hopper lids tip. */
        public BitSet lens = new BitSet(), lids = new BitSet();
        private BitSet pins = new BitSet(), worn = new BitSet(), frayed = new BitSet();

        /** Lower collars on a raised pin. No damage estimate for a closed or hidden coupling. */
        public int wear(int n) {
            return !open(n) || !worn.get(n) ? 0 : frayed.get(n) ? 2 : 1;
        }

        PieceView(int id, TrainPath path) {
            this.id = id;
            this.path = path;
        }

        public int cars() {
            return path.cars();
        }

        /** Where car {@code n} is drawn: on the path, the deep tail {@link TrainSet#DEEP_UNDER} under it. */
        public Vec3 car(int n) {
            TrainPath.Point p = path.car(n);
            return new Vec3(p.x(), p.y() - (n >= deepFrom ? TrainSet.DEEP_UNDER : 0.0), p.z());
        }

        /** The way car {@code n} faces, or null before it has moved. */
        public @Nullable Vec3 facing(int n) {
            TrainPath.Point f = path.facing(n);
            return f == null ? null : new Vec3(f.x(), f.y(), f.z());
        }

        /** Whether the coupling behind car {@code n} burns amber: the end-of-train lamps. */
        public boolean amber(int n) {
            return n < path.couplings() && TrainRules.amber(path.cars(), n);
        }

        /** The furthest cut that leaves a rear too short to dig, if this pin is currently hittable. */
        public boolean lastShortPin(int n) {
            return open(n) && TrainRules.cut(path.cars(), n).rear() == TrainRules.AMBER;
        }

        /** Whether the coupling behind car {@code n} stands open. */
        public boolean open(int n) {
            return n >= 0 && n < path.couplings() && n + 1 < deepFrom && pins.get(n)
                    && doing != TrainSet.Doing.BURNS && doing != TrainSet.Doing.CRAWLS;
        }
    }

    private static final Map<Integer, Map<Integer, PieceView>> TRAINS = new ConcurrentHashMap<>();

    /** The pieces of the train whose head is entity {@code boss}, as this client last heard. */
    public static Collection<PieceView> of(int boss) {
        Map<Integer, PieceView> train = TRAINS.get(boss);
        return train == null ? List.of() : train.values();
    }

    /** The head is gone from this client: its train is forgotten. */
    public static void forget(int boss) {
        TRAINS.remove(boss);
    }

    // A car lid occupies bit 0..99. Older readers only ask about those car indices.
    // Mark an authoritative tick at 100, then send the open coupling indices at 101..199.
    // Two optional 99-bit bands follow. A fresh train stays at most 25 bytes, a worn one at most 50 of 64.
    // Older readers ignore these bands. Neither damage nor exposure is guessed from the rounded path.
    private static final int PIN_START = TrainRules.WHOLE + 1;
    private static final int WORN = PIN_START + TrainRules.WHOLE - 1;
    private static final int FRAYED = WORN + TrainRules.WHOLE - 1;

    static byte[] indicators(BitSet lids, BitSet pins) {
        return indicators(lids, pins, n -> 0);
    }

    static byte[] indicators(BitSet lids, BitSet pins, java.util.function.IntUnaryOperator wear) {
        BitSet result = lids.get(0, TrainRules.WHOLE);
        result.set(TrainRules.WHOLE);
        for (int n = pins.nextSetBit(0); n >= 0 && n < TrainRules.WHOLE - 1; n = pins.nextSetBit(n + 1)) {
            result.set(PIN_START + n);
            int stage = wear.applyAsInt(n);
            if (stage >= 1) result.set(WORN + n);
            if (stage >= 2) result.set(FRAYED + n);
        }
        return result.toByteArray();
    }

    /** One piece in a {@link Sync}: where its head is, and its whole layout when {@code points} is not empty. */
    public record PieceState(int id, int cars, byte doing, boolean coiled, int deepFrom, double x, double y, double z,
            float[] points, byte[] lens, byte[] lids) {
        static void write(FriendlyByteBuf buf, PieceState s) {
            buf.writeVarInt(s.id);
            buf.writeVarInt(s.cars);
            buf.writeByte(s.doing);
            buf.writeBoolean(s.coiled);
            buf.writeVarInt(s.deepFrom);
            buf.writeDouble(s.x);
            buf.writeDouble(s.y);
            buf.writeDouble(s.z);
            buf.writeVarInt(s.points.length);
            for (float f : s.points) buf.writeFloat(f);
            buf.writeByteArray(s.lens);
            buf.writeByteArray(s.lids);
        }

        static PieceState read(FriendlyByteBuf buf) {
            int id = buf.readVarInt(), cars = buf.readVarInt();
            byte doing = buf.readByte();
            boolean coiled = buf.readBoolean();
            int deepFrom = buf.readVarInt();
            double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
            float[] points = new float[Math.min(buf.readVarInt(), 3 * (TrainRules.WHOLE + 8))];
            for (int i = 0; i < points.length; i++) points[i] = buf.readFloat();
            return new PieceState(id, cars, doing, coiled, deepFrom, x, y, z, points, buf.readByteArray(64), buf.readByteArray(64));
        }

        /**
         * A piece's whole layout for a client: one point a car from behind its tail up to its head, each as its
         * offset from the head, oldest first, as {@link TrainPath#advance} takes them.
         */
        static float[] layout(TrainPath path) {
            TrainPath.Point head = path.head();
            int n = path.cars() + 1;
            float[] out = new float[3 * n];
            for (int i = 0; i < n; i++) {
                TrainPath.Point p = path.at((n - i) * TrainPath.SPACING);
                out[3 * i] = (float) (p.x() - head.x());
                out[3 * i + 1] = (float) (p.y() - head.y());
                out[3 * i + 2] = (float) (p.z() - head.z());
            }
            return out;
        }
    }

    /** The train of the head with entity id {@code boss}: every piece it has now. A piece left out is gone. */
    public record Sync(int boss, List<PieceState> pieces) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ExileFrontier.id("hundredcar_train"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of((buf, msg) -> {
            buf.writeVarInt(msg.boss);
            buf.writeVarInt(msg.pieces.size());
            for (PieceState s : msg.pieces) PieceState.write(buf, s);
        }, buf -> {
            int boss = buf.readVarInt(), n = Math.min(buf.readVarInt(), 64);
            List<PieceState> pieces = new ArrayList<>(n);
            for (int i = 0; i < n; i++) pieces.add(PieceState.read(buf));
            return new Sync(boss, pieces);
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client: takes one tick of the train. Also what a GameTest calls to check the mirror against the server's path. */
    public static void accept(Sync msg) {
        Map<Integer, PieceView> train = TRAINS.computeIfAbsent(msg.boss, b -> new ConcurrentHashMap<>());
        Set<Integer> seen = new HashSet<>();
        TrainSet.Doing[] doings = TrainSet.Doing.values();
        for (PieceState s : msg.pieces) {
            if (s.cars < 1 || s.cars > TrainRules.WHOLE
                    || (s.points.length != 0 && s.points.length != 3 * (s.cars + 1))) continue;
            PieceView view = train.get(s.id);
            TrainPath.Point head = new TrainPath.Point(s.x, s.y, s.z);
            if (s.points.length >= 3) { // laid out whole
                TrainPath path = new TrainPath(s.cars);
                for (int i = 0; i + 2 < s.points.length; i += 3) {
                    path.advance(new TrainPath.Point(s.x + s.points[i], s.y + s.points[i + 1], s.z + s.points[i + 2]));
                }
                path.advance(head);
                if (view == null) train.put(s.id, view = new PieceView(s.id, path));
                else view.path = path;
            } else if (view == null || view.cars() != s.cars) {
                continue; // not heard of whole yet: its layout follows
            } else {
                view.path.advance(head);
            }
            // If a cut arrived without its new layout, retire the old piece until a full relay arrives.
            seen.add(s.id);
            TrainSet.Doing doing = doings[Math.floorMod(s.doing, doings.length)];
            view.age = doing == view.doing ? view.age + 1 : 0;
            view.doing = doing;
            view.coiled = s.coiled;
            view.deepFrom = s.deepFrom;
            view.lens = BitSet.valueOf(s.lens);
            BitSet marks = BitSet.valueOf(s.lids);
            int cars = Math.min(view.cars(), TrainRules.WHOLE);
            view.lids = marks.get(0, cars);
            int joints = cars - 1;
            view.pins = marks.get(TrainRules.WHOLE) ? marks.get(PIN_START, PIN_START + joints) : new BitSet();
            view.worn = marks.get(WORN, WORN + joints);
            view.worn.and(view.pins);
            view.frayed = marks.get(FRAYED, FRAYED + joints);
            view.frayed.and(view.worn);
        }
        train.keySet().retainAll(seen);
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> accept(msg)));
    }
}
