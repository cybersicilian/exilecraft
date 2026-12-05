package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile.rules.defence.Readiness;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.post.Battles;
import com.cybersicilian.exile_command.skill.Commanding;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;

/**
 * Server to client (#1908, #1922): the town's alarm and rally point, its edge as the raiders read it (the weak points
 * layer) and the prep list, every 40 ticks while a view is open and at once when the alarm moves. {@code center} is
 * where the survey stood; {@code fronts} and {@code barriers} run round from {@code first} (radians, 0 east), empty when
 * nothing read the edge. {@code guns} are the town's turrets with their cards (#1924); {@code battle} is the fight under
 * way, else the town's last one.
 */
public record DefenceView(Alarm.State state, boolean heralded, Optional<BlockPos> rally, BlockPos center, double first,
                          List<Front> fronts, List<Integer> barriers, int side, Set<RaidRole> named, Map<RaidRole, BlockPos> aims,
                          List<Gun> guns, List<Readiness.Line> lines, Optional<Battles.Report> battle) implements CustomPacketPayload {
    public static final Type<DefenceView> TYPE = new Type<>(ExileCommand.id("defence"));
    public static final DefenceView NONE = new DefenceView(Alarm.State.PEACE, false, Optional.empty(), BlockPos.ZERO, 0, List.of(),
            List.of(), -1, Set.of(), Map.of(), List.of(), List.of(), Optional.empty());

    /**
     * A turret as its card shows it: rounds in reach (-1 when the post can't count them), whom it shoots first, whether it
     * stands down, whether haulers feed its crate, and whether it has a card at all (only Exile Core's turrets do).
     */
    public record Gun(BlockPos pos, int rounds, Turrets.Priority priority, boolean stoodDown, boolean fed, boolean card) {
        public boolean dry() {
            return rounds == 0;
        }
    }

    /** The turrets with nothing to fire. */
    public List<BlockPos> dry() {
        return guns.stream().filter(Gun::dry).map(Gun::pos).toList();
    }

    public Optional<Gun> gun(BlockPos pos) {
        return guns.stream().filter(g -> g.pos().equals(pos)).findFirst();
    }
    private static final int MAX = 64;
    public static final StreamCodec<FriendlyByteBuf, DefenceView> CODEC = StreamCodec.of(DefenceView::write, DefenceView::read);

    @Override
    public Type<DefenceView> type() {
        return TYPE;
    }

    /** This view as {@code commander} reads it: the raiders' aims only from Commanding 20, Read the Raid (#1951). */
    public DefenceView forCommander(ServerLevel level, UUID commander) {
        if (aims.isEmpty() || Commanding.readsRaid(level, commander)) return this;
        return new DefenceView(state, heralded, rally, center, first, fronts, barriers, side, named, Map.of(), guns, lines, battle);
    }

    private static void write(FriendlyByteBuf b, DefenceView v) {
        b.writeEnum(v.state);
        b.writeBoolean(v.heralded);
        b.writeBoolean(v.rally.isPresent());
        v.rally.ifPresent(b::writeBlockPos);
        b.writeBlockPos(v.center);
        b.writeFloat((float) v.first);
        b.writeVarInt(v.fronts.size());
        for (Front f : v.fronts) {
            b.writeFloat((float) f.wall());
            b.writeBoolean(f.hard());
            b.writeBoolean(f.lip());
            b.writeVarInt(f.footing());
            b.writeVarInt(f.guns());
        }
        b.writeVarInt(v.barriers.size());
        for (int r : v.barriers) b.writeVarInt(r + 1);
        b.writeVarInt(v.side + 1);
        b.writeVarInt(roles(v.named));
        b.writeVarInt(v.aims.size());
        v.aims.forEach((r, p) -> {
            b.writeEnum(r);
            b.writeBlockPos(p);
        });
        b.writeVarInt(Math.min(MAX, v.guns.size()));
        for (Gun g : v.guns.subList(0, Math.min(MAX, v.guns.size()))) {
            b.writeBlockPos(g.pos());
            b.writeVarInt(g.rounds() + 1);
            b.writeEnum(g.priority());
            b.writeBoolean(g.stoodDown());
            b.writeBoolean(g.fed());
            b.writeBoolean(g.card());
        }
        b.writeVarInt(v.lines.size());
        for (Readiness.Line l : v.lines) {
            b.writeEnum(l.need());
            b.writeVarInt(l.answer() == null ? 0 : l.answer().ordinal() + 1);
            b.writeVarInt(roles(l.roles()));
            b.writeVarInt(l.count() + 1);
            b.writeVarInt(l.stretch() + 1);
            b.writeBoolean(l.met());
        }
        b.writeBoolean(v.battle.isPresent());
        v.battle.ifPresent(r -> r.write(b));
    }

    private static DefenceView read(FriendlyByteBuf b) {
        Alarm.State state = b.readEnum(Alarm.State.class);
        boolean heralded = b.readBoolean();
        Optional<BlockPos> rally = b.readBoolean() ? Optional.of(b.readBlockPos()) : Optional.empty();
        BlockPos center = b.readBlockPos();
        double first = b.readFloat();
        int n = cap(b.readVarInt());
        List<Front> fronts = new ArrayList<>(n);
        for (int i = 0; i < n; i++) fronts.add(new Front(b.readFloat(), b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readVarInt()));
        n = cap(b.readVarInt());
        List<Integer> barriers = new ArrayList<>(n);
        for (int i = 0; i < n; i++) barriers.add(b.readVarInt() - 1);
        int side = b.readVarInt() - 1;
        Set<RaidRole> named = roleSet(b.readVarInt());
        n = cap(b.readVarInt());
        Map<RaidRole, BlockPos> aims = new EnumMap<>(RaidRole.class);
        for (int i = 0; i < n; i++) aims.put(b.readEnum(RaidRole.class), b.readBlockPos());
        n = cap(b.readVarInt());
        List<Gun> guns = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            guns.add(new Gun(b.readBlockPos(), b.readVarInt() - 1, b.readEnum(Turrets.Priority.class), b.readBoolean(), b.readBoolean(),
                    b.readBoolean()));
        }
        n = cap(b.readVarInt());
        List<Readiness.Line> lines = new ArrayList<>(n);
        Readiness.Answer[] answers = Readiness.Answer.values();
        for (int i = 0; i < n; i++) {
            Readiness.Need need = b.readEnum(Readiness.Need.class);
            int a = b.readVarInt();
            lines.add(new Readiness.Line(need, a == 0 ? null : answers[a - 1], List.copyOf(roleSet(b.readVarInt())),
                    b.readVarInt() - 1, b.readVarInt() - 1, b.readBoolean()));
        }
        Optional<Battles.Report> battle = b.readBoolean() ? Optional.of(Battles.Report.read(b)) : Optional.empty();
        return new DefenceView(state, heralded, rally, center, first, fronts, barriers, side, named, aims, guns, lines, battle);
    }

    private static int cap(int n) {
        if (n < 0 || n > MAX) throw new IllegalArgumentException("defence view list of " + n);
        return n;
    }

    private static int roles(java.util.Collection<RaidRole> roles) {
        int bits = 0;
        for (RaidRole r : roles) bits |= 1 << r.ordinal();
        return bits;
    }

    private static Set<RaidRole> roleSet(int bits) {
        Set<RaidRole> out = EnumSet.noneOf(RaidRole.class);
        for (RaidRole r : RaidRole.values()) if ((bits & 1 << r.ordinal()) != 0) out.add(r);
        return out;
    }
}
