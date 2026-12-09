package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.ProcessJob;

import com.cybersicilian.exile_core.api.CrewAccess;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** {@link MachinePanel} on the wire (#2552). Every list is capped as it is read, so a bad packet can't ask for much. */
final class MachinePanelCodec {
    static final int MAX = 32;
    private static final StreamCodec<RegistryFriendlyByteBuf, Item> ITEM = ByteBufCodecs.registry(Registries.ITEM);

    static final StreamCodec<RegistryFriendlyByteBuf, MachinePanel> PANEL = StreamCodec.of(MachinePanelCodec::write, MachinePanelCodec::read);

    private MachinePanelCodec() {}

    private static void write(RegistryFriendlyByteBuf b, MachinePanel p) {
        b.writeBlockPos(p.at());
        text(b, p.name());
        b.writeEnum(p.era());
        b.writeEnum(p.state().kind());
        text(b, p.state().why());
        b.writeBoolean(p.state().at() != null);
        if (p.state().at() != null) b.writeBlockPos(p.state().at());
        stack(b, p.state().wanted());
        list(b, p.gauges(), (o, g) -> {
            o.writeEnum(g.kind());
            ITEM.encode(o, g.icon());
            o.writeFloat(g.share());
            o.writeUtf(g.figure());
            o.writeUtf(g.unit());
            o.writeUtf(g.label());
        });
        list(b, p.flow().in(), MachinePanelCodec::buffer);
        b.writeFloat(p.flow().progress());
        list(b, p.flow().out(), MachinePanelCodec::buffer);
        list(b, p.recipe().queue(), MachinePanelCodec::stack);
        b.writeBoolean(p.recipe().locked());
        list(b, p.settings(), (o, s) -> {
            o.writeUtf(s.id());
            stack(o, s.icon());
            text(o, s.label());
            list(o, s.options(), MachinePanelCodec::text);
            o.writeVarInt(s.chosen());
        });
        list(b, p.upgrades().fitted(), (o, f) -> {
            stack(o, f.block());
            o.writeUtf(f.figure());
            text(o, f.kind());
        });
        b.writeVarInt(p.upgrades().open());
        b.writeVarInt(p.upgrades().slots());
        b.writeVarInt(p.upgrades().grade());
        list(b, p.crew(), (o, c) -> {
            o.writeUUID(c.id());
            text(o, c.name());
            o.writeVarInt(c.skill());
            o.writeBoolean(c.on());
        });
        b.writeBoolean(p.worked());
        list(b, p.record(), (o, n) -> o.writeVarInt(n));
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
        b.writeBoolean(p.opens());
    }

    private static MachinePanel read(RegistryFriendlyByteBuf b) {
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
        MachinePanel.Recipe recipe = new MachinePanel.Recipe(readList(b, MachinePanelCodec::readStack), b.readBoolean());
        List<MachinePanel.Setting> settings = readList(b, o -> new MachinePanel.Setting(o.readUtf(), readStack(o), readText(o),
                readList(o, MachinePanelCodec::readText), o.readVarInt()));
        List<MachinePanel.Fitted> fitted = readList(b, o -> new MachinePanel.Fitted(readStack(o), o.readUtf(), readText(o)));
        MachinePanel.Upgrades upgrades = new MachinePanel.Upgrades(fitted, b.readVarInt(), b.readVarInt(), b.readVarInt());
        List<CrewAccess.Hand> crew = readList(b, o -> new CrewAccess.Hand(o.readUUID(), readText(o), o.readVarInt(), o.readBoolean()));
        boolean worked = b.readBoolean();
        List<Integer> record = readList(b, o -> o.readVarInt());
        List<MachinePanel.Job> jobs = readList(b, o -> new MachinePanel.Job(readStack(o),
                readList(o, q -> new MachinePanel.Chip(readStack(q), q.readEnum(ProcessJob.Kind.class), q.readEnum(ProcessJob.Status.class),
                        q.readUtf(), readText(q))),
                o.readBoolean() ? o.readBlockPos() : null));
        return new MachinePanel(at, name, era, state, gauges, new MachinePanel.Flow(in, progress, out), recipe, settings,
                upgrades, crew, worked, record, jobs, b.readBoolean());
    }

    private static void buffer(RegistryFriendlyByteBuf o, MachinePanel.Buffer f) {
        stack(o, f.stack());
        o.writeFloat(f.fill());
        o.writeInt(f.tint());
        o.writeBoolean(f.locked());
        text(o, f.hover());
    }

    private static MachinePanel.Buffer readBuffer(RegistryFriendlyByteBuf o) {
        return new MachinePanel.Buffer(readStack(o), o.readFloat(), o.readInt(), o.readBoolean(), readText(o));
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
}
