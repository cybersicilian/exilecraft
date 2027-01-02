package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile_core.api.CrewAccess;
import com.cybersicilian.exile_core.cue.Cue;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.connection.ConnectionType;

/** {@link MachinePanel} on the wire (#2552). Every list is capped as it is read, so a bad packet can't ask for much. */
final class MachinePanelCodec {
    static final int MAX = 32;
    // A Factory Hall can place a port on every roof and wall slot. Other lists retain the smaller bound.
    static final int MAX_PORTS = 256;
    private static final StreamCodec<RegistryFriendlyByteBuf, Item> ITEM = ByteBufCodecs.registry(Registries.ITEM);

    private MachinePanelCodec() {}

    private static RegistryFriendlyByteBuf buffer(RegistryAccess access) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), access, ConnectionType.NEOFORGE);
    }

    static PanelBands encode(RegistryAccess access, MachinePanel p) {
        var b = buffer(access);
        try {
            return write(b, p);
        } finally {
            b.release();
        }
    }

    static byte[] crew(RegistryAccess access, List<CrewAccess.Hand> hands) {
        var b = buffer(access);
        try {
            writeCrew(b, hands);
            return take(b);
        } finally {
            b.release();
        }
    }

    static MachinePanel decode(RegistryAccess access, PanelBands bands, boolean opens) {
        var b = buffer(access);
        try {
            for (var field : bands.fields()) b.writeBytes(field);
            var panel = read(b, opens);
            if (b.isReadable()) throw new IllegalArgumentException("trailing panel data");
            return panel;
        } finally {
            b.release();
        }
    }

    private static byte[] take(RegistryFriendlyByteBuf b) {
        byte[] field = new byte[b.readableBytes()];
        b.readBytes(field);
        b.clear();
        return field;
    }

    private static PanelBands write(RegistryFriendlyByteBuf b, MachinePanel p) {
        var fields = new byte[PanelBands.COUNT][];
        b.writeBlockPos(p.at());
        text(b, p.name());
        b.writeEnum(p.era());
        fields[0] = take(b);
        b.writeEnum(p.state().kind());
        text(b, p.state().why());
        b.writeBoolean(p.state().at() != null);
        if (p.state().at() != null) b.writeBlockPos(p.state().at());
        stack(b, p.state().wanted());
        fields[1] = take(b);
        list(b, p.gauges(), (o, g) -> {
            o.writeEnum(g.kind());
            ITEM.encode(o, g.icon());
            o.writeFloat(g.share());
            o.writeUtf(g.figure());
            o.writeUtf(g.unit());
            o.writeUtf(g.label());
        });
        fields[2] = take(b);
        list(b, p.flow().in(), MachinePanelCodec::buffer);
        fields[3] = take(b);
        b.writeFloat(p.flow().progress());
        fields[4] = take(b);
        list(b, p.flow().out(), MachinePanelCodec::buffer);
        fields[5] = take(b);
        list(b, p.recipe().queue(), MachinePanelCodec::stack);
        b.writeBoolean(p.recipe().locked());
        b.writeBoolean(p.recipe().selectable());
        var batch = p.recipe().batch();
        b.writeBoolean(batch != null);
        if (batch != null) {
            list(b, batch.costs(), MachinePanelCodec::quantity);
            list(b, batch.products(), MachinePanelCodec::quantity);
            b.writeVarInt(batch.ticks());
            b.writeVarInt(batch.limit());
        }
        var orders = p.recipe().orders();
        b.writeBoolean(orders != null);
        if (orders != null) {
            b.writeInt(orders.revision());
            b.writeBoolean(orders.enabled());
            b.writeVarInt(orders.lanes());
            b.writeVarInt(orders.active());
            b.writeVarInt(orders.depth());
            b.writeBoolean(orders.targets());
            b.writeBoolean(orders.conditions());
            b.writeBoolean(orders.flexible());
            b.writeBoolean(orders.filters());
            b.writeVarInt(orders.plans());
            text(b, orders.unit());
            list(b, orders.rows(), (o, row) -> {
                o.writeVarInt(row.lane());
                o.writeVarInt(row.position());
                text(o, row.plan());
                stack(o, row.filter());
                o.writeVarInt(row.amount());
                o.writeVarInt(row.remaining());
                o.writeEnum(row.mode());
                o.writeVarInt(row.priority());
                o.writeEnum(row.gate());
                o.writeEnum(row.status());
                o.writeUUID(row.orderKey());
            });
        }
        fields[6] = take(b);
        list(b, p.settings(), (o, s) -> {
            o.writeUtf(s.id());
            stack(o, s.icon());
            text(o, s.label());
            list(o, s.options(), MachinePanelCodec::text);
            o.writeVarInt(s.chosen());
        });
        fields[7] = take(b);
        list(b, p.upgrades().fitted(), MachinePanelCodec::upgrade);
        list(b, p.upgrades().aboveGrade(), MachinePanelCodec::upgrade);
        list(b, p.upgrades().accepts(), MachinePanelCodec::text);
        b.writeVarInt(p.upgrades().open());
        b.writeVarInt(p.upgrades().slots());
        b.writeVarInt(p.upgrades().grade());
        fields[8] = take(b);
        writeCrew(b, p.crew());
        fields[PanelBands.CREW] = take(b);
        b.writeBoolean(p.worked());
        fields[10] = take(b);
        list(b, p.record(), (o, n) -> o.writeVarInt(n));
        fields[11] = take(b);
        list(b, p.jobs(), (o, j) -> {
            stack(o, j.product());
            list(o, j.chips(), (q, c) -> {
                stack(q, c.icon());
                q.writeEnum(c.kind());
                q.writeEnum(c.status());
                q.writeUtf(c.figure());
                text(q, c.why());
            });
            o.writeBoolean(j.at() != null);
            if (j.at() != null) o.writeBlockPos(j.at());
        });
        fields[12] = take(b);
        int count = Math.min(p.ports().size(), MAX_PORTS);
        b.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            var port = p.ports().get(i);
            b.writeEnum(port.link());
            b.writeBlockPos(port.at());
            b.writeUtf(port.part());
            b.writeEnum(port.access());
            b.writeBoolean(port.face() != null);
            if (port.face() != null) b.writeEnum(port.face());
        }
        fields[13] = take(b);
        writeSignals(b,p.signals());
        fields[PanelBands.SIGNALS] = take(b);
        return new PanelBands(fields);
    }

    private static void writeCrew(RegistryFriendlyByteBuf b, List<CrewAccess.Hand> hands) {
        list(b, hands, (o, c) -> {
            o.writeUUID(c.id());
            text(o, c.name());
            o.writeVarInt(c.skill());
            o.writeBoolean(c.on());
        });
    }

    private static MachinePanel read(RegistryFriendlyByteBuf b, boolean opens) {
        BlockPos at = b.readBlockPos();
        Component name = readText(b);
        MachinePanel.Era era = b.readEnum(MachinePanel.Era.class);
        MachinePanel.Kind kind = b.readEnum(MachinePanel.Kind.class);
        Component why = readText(b);
        @Nullable BlockPos whyAt = b.readBoolean() ? b.readBlockPos() : null;
        MachinePanel.State state = new MachinePanel.State(kind, why, whyAt, readStack(b));
        List<MachinePanel.Gauge> gauges = readList(b, o -> new MachinePanel.Gauge(o.readEnum(Cue.Gauge.class), ITEM.decode(o),
                o.readFloat(), o.readUtf(), o.readUtf(), o.readUtf()));
        List<MachinePanel.Buffer> in = readList(b, MachinePanelCodec::readBuffer);
        float progress = b.readFloat();
        List<MachinePanel.Buffer> out = readList(b, MachinePanelCodec::readBuffer);
        var queue = readList(b, MachinePanelCodec::readStack);
        boolean locked = b.readBoolean(), selectable = b.readBoolean();
        var batch = b.readBoolean() ? new MachinePanel.Batch(readList(b, MachinePanelCodec::readQuantity),
                readList(b, MachinePanelCodec::readQuantity), b.readVarInt(), b.readVarInt()) : null;
        QueueView orders = b.readBoolean() ? new QueueView(b.readInt(), b.readBoolean(), b.readVarInt(),
                b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readBoolean(),
                b.readVarInt(), readText(b), readList(b, o -> new QueueView.Row(o.readVarInt(), o.readVarInt(),
                readText(o), readStack(o), o.readVarInt(), o.readVarInt(), o.readEnum(QueueView.Mode.class),
                o.readVarInt(), o.readEnum(QueueView.Gate.class), o.readEnum(QueueView.Status.class), o.readUUID()))) : null;
        MachinePanel.Recipe recipe = new MachinePanel.Recipe(queue, locked, selectable, batch, orders);
        List<MachinePanel.Setting> settings = readList(b, o -> new MachinePanel.Setting(o.readUtf(), readStack(o), readText(o),
                readList(o, MachinePanelCodec::readText), o.readVarInt()));
        var fitted = readList(b, MachinePanelCodec::readUpgrade);
        var above = readList(b, MachinePanelCodec::readUpgrade);
        var accepts = readList(b, MachinePanelCodec::readText);
        var upgrades = new MachinePanel.Upgrades(fitted, b.readVarInt(), b.readVarInt(), b.readVarInt(), above, accepts);
        List<CrewAccess.Hand> crew = readList(b, o -> new CrewAccess.Hand(o.readUUID(), readText(o), o.readVarInt(), o.readBoolean()));
        boolean worked = b.readBoolean();
        List<Integer> record = readList(b, o -> o.readVarInt());
        List<MachinePanel.Job> jobs = readList(b, o -> new MachinePanel.Job(readStack(o),
                readList(o, q -> new MachinePanel.Chip(readStack(q), q.readEnum(ProcessJob.Kind.class), q.readEnum(ProcessJob.Status.class),
                        q.readUtf(), readText(q))),
                o.readBoolean() ? o.readBlockPos() : null));
        int count = b.readVarInt();
        if (count < 0 || count > MAX_PORTS) throw new IllegalArgumentException("machine ports " + count);
        var ports = new ArrayList<MachinePanel.Port>(count);
        for (int i = 0; i < count; i++) ports.add(new MachinePanel.Port(b.readEnum(MachinePanel.Link.class),
                b.readBlockPos(), b.readUtf(), b.readEnum(MachinePanel.Access.class), b.readBoolean() ? b.readEnum(Direction.class) : null));
        return new MachinePanel(at, name, era, state, gauges, new MachinePanel.Flow(in, progress, out), recipe, settings,
                upgrades, crew, worked, record, jobs, List.copyOf(ports), readSignals(b), opens);
    }

    private static void buffer(RegistryFriendlyByteBuf o, MachinePanel.Buffer f) {
        stack(o, f.stack());
        o.writeFloat(f.fill());
        o.writeInt(f.tint());
        o.writeBoolean(f.locked());
        text(o, f.hover());
        o.writeByte(f.actions());
        o.writeUtf(f.quantity());
    }

    private static MachinePanel.Buffer readBuffer(RegistryFriendlyByteBuf o) {
        return new MachinePanel.Buffer(readStack(o), o.readFloat(), o.readInt(), o.readBoolean(), readText(o), o.readUnsignedByte(), o.readUtf());
    }

    private static void text(RegistryFriendlyByteBuf b, Component c) { ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, c); }

    private static Component readText(RegistryFriendlyByteBuf b) { return ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b); }

    private static void stack(RegistryFriendlyByteBuf b, ItemStack s) { ItemStack.OPTIONAL_STREAM_CODEC.encode(b, s); }

    private static ItemStack readStack(RegistryFriendlyByteBuf b) { return ItemStack.OPTIONAL_STREAM_CODEC.decode(b); }

    private static <T> void list(RegistryFriendlyByteBuf b, List<T> list, BiConsumer<RegistryFriendlyByteBuf, T> each) {
        int n = Math.min(list.size(), MAX);
        b.writeVarInt(n);
        for (int i = 0; i < n; i++) each.accept(b, list.get(i));
    }

    private static <T> List<T> readList(RegistryFriendlyByteBuf b, Function<RegistryFriendlyByteBuf, T> each) {
        int n = b.readVarInt();
        if (n < 0 || n > MAX) throw new IllegalArgumentException("machine panel list of " + n);
        List<T> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(each.apply(b));
        return List.copyOf(out);
    }

    private static void upgrade(RegistryFriendlyByteBuf b, MachinePanel.Fitted f) {
        stack(b, f.block());
        text(b, f.kind());
        b.writeBoolean(f.at() != null);
        if (f.at() != null) b.writeBlockPos(f.at());
        b.writeVarInt(f.grade());
        list(b, f.effects(), MachinePanelCodec::quantity);
    }

    private static MachinePanel.Fitted readUpgrade(RegistryFriendlyByteBuf b) {
        return new MachinePanel.Fitted(readStack(b), readText(b), b.readBoolean() ? b.readBlockPos() : null,
                b.readVarInt(), readList(b, MachinePanelCodec::readQuantity));
    }

    private static void quantity(RegistryFriendlyByteBuf b, MachinePanel.Quantity q) {
        stack(b, q.icon());
        text(b, q.figure());
        text(b, q.name());
        b.writeUtf(q.channel(),64);
        b.writeVarInt(q.amount());
    }

    private static MachinePanel.Quantity readQuantity(RegistryFriendlyByteBuf b) {
        return new MachinePanel.Quantity(readStack(b), readText(b), readText(b), b.readUtf(64), b.readVarInt());
    }

    static byte[] signals(RegistryAccess access, PanelSignals snapshot) {
        var b = buffer(access);
        try {
            writeSignals(b,snapshot);
            return take(b);
        } finally {
            b.release();
        }
    }

    private static void writeSignals(RegistryFriendlyByteBuf b, PanelSignals signals) {
        b.writeVarInt(signals.points().size());
        for (var p:signals.points()) {
            b.writeUtf(p.key(),64);
            b.writeDouble(p.value()).writeDouble(p.capacity()).writeDouble(p.threshold());
            b.writeUtf(p.unit(),128);
            b.writeUtf(p.label(),192);
        }
        b.writeVarInt(signals.changes().size());
        for (var entry:signals.changes()) {
            b.writeVarLong(entry.tick());
            b.writeVarLong(entry.dayTime());
            b.writeEnum(entry.kind());
            text(b,entry.reason());
        }
        ResourceFrame.write(b,signals.contents());
    }

    private static PanelSignals readSignals(RegistryFriendlyByteBuf b) {
        int n=b.readVarInt();
        if (n<0 || n>PanelSignals.MAX_POINTS) throw new IllegalArgumentException("machine observations "+n);
        var points=new ArrayList<PanelSignals.Point>(n);
        for (int i=0;i<n;i++) points.add(new PanelSignals.Point(b.readUtf(64),b.readDouble(),b.readDouble(),
                b.readDouble(),b.readUtf(128),b.readUtf(192)));
        int entries=b.readVarInt();
        if (entries<0 || entries>PanelSignals.MAX_CHANGES) throw new IllegalArgumentException("machine log "+entries);
        var log=new ArrayList<PanelSignals.Change>(entries);
        for (int i=0;i<entries;i++) log.add(new PanelSignals.Change(b.readVarLong(),b.readVarLong(),
                b.readEnum(MachinePanel.Kind.class),readText(b)));
        return new PanelSignals(points,log,ResourceFrame.read(b));
    }
}
