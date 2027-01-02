package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workables;
import com.cybersicilian.exile.rules.LookAtRules;
import com.cybersicilian.exile_core.compat.jade.LookAtTable;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Tells at rest (docs/diegetic-tells.md, layer 2): every half second the server looks where each player's crosshair
 * rests; on a block within reach that is a station ({@link Workables}) or a {@link Tell}, it sends that player alone
 * the block's dial and the mark of what to do next. Looking away sends a fold. Refusals and click glances are unchanged.
 */
public final class Tells {
    private Tells() {}

    /** How often each player's look is read, in ticks. */
    static final int EVERY = 10;

    /** Server to client: what the block at {@code pos} tells, or a fold ({@code on} false). */
    public record Show(BlockPos pos, boolean on, boolean dialed, int tint, float share, List<ItemStack> holds,
                       byte verb, byte why, List<ItemStack> ghosts, String step, List<Slip> slip) implements CustomPacketPayload {
        public static final Type<Show> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tell"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    buf.writeBoolean(m.on);
                    buf.writeBoolean(m.dialed);
                    buf.writeInt(m.tint);
                    buf.writeFloat(m.share);
                    items(buf, m.holds);
                    buf.writeByte(m.verb);
                    buf.writeByte(m.why);
                    items(buf, m.ghosts);
                    buf.writeUtf(m.step, 64);
                    buf.writeVarInt(m.slip.size());
                    for (Slip s : m.slip) Slip.CODEC.encode(buf, s);
                },
                buf -> new Show(buf.readBlockPos(), buf.readBoolean(), buf.readBoolean(), buf.readInt(), buf.readFloat(),
                        items(buf), buf.readByte(), buf.readByte(), items(buf), buf.readUtf(64), slips(buf)));

        static Show fold(BlockPos pos) { return new Show(pos, false, false, 0, 0, List.of(), (byte) -1, (byte) -1, List.of(), "", List.of()); }

        Show withSlip(List<Slip> lines) {
            return new Show(pos, on, dialed, tint, share, holds, verb, why, ghosts, step, List.copyOf(lines));
        }

        // Dial, ghosts and slip icons are detached copies. Compare their contents, not stack identity.
        boolean sameReading(Show other) {
            if (!pos.equals(other.pos) || on != other.on || dialed != other.dialed || tint != other.tint
                    || Float.compare(share, other.share) != 0 || verb != other.verb || why != other.why
                    || !step.equals(other.step) || slip.size() != other.slip.size()
                    || !ItemStack.listMatches(holds, other.holds) || !ItemStack.listMatches(ghosts, other.ghosts)) return false;
            for (int i = 0; i < slip.size(); i++) {
                Slip a = slip.get(i), b = other.slip.get(i);
                if (!a.skill.equals(b.skill) || !a.value.equals(b.value) || !ItemStack.matches(a.icon, b.icon)) return false;
            }
            return true;
        }

        /** The next step's mark, or null. */
        public Verb mark() { return Verb.of(verb); }

        /** Why it can't work as built, or null. */
        public Why reason() { return Why.of(why); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Renew the last reading on this ordered connection without resending stacks or figures. */
    public record Refresh(BlockPos pos) implements CustomPacketPayload {
        static final Type<Refresh> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tell_refresh"));
        static final StreamCodec<RegistryFriendlyByteBuf, Refresh> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Refresh::pos, Refresh::new);

        @Override public Type<Refresh> type() { return TYPE; }
    }

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<Show> onShow = s -> {};
    public static volatile Consumer<Refresh> onRefresh = r -> {};

    /** Last successfully sent reading per viewer. Re-evaluate skill gates and figures on every poll. */
    private static final Map<UUID, Show> LOOKING = new HashMap<>();

    static void register(PayloadRegistrar r) {
        r.playToClient(Show.TYPE, Show.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onShow.accept(msg)));
        r.optional().playToClient(Refresh.TYPE, Refresh.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onRefresh.accept(msg)));
    }

    static void listen() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            int slot = Math.floorMod(e.getServer().getTickCount(), EVERY);
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers())
                if (Math.floorMod(p.getId(), EVERY) == slot) look(p);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> LOOKING.clear());
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> LOOKING.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> reset(e));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> reset(e));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            LOOKING.remove(e.getEntity().getUUID());
            Stuck.forget(e.getEntity().getUUID());
        });
    }

    private static void reset(PlayerEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Show was = LOOKING.remove(p.getUUID());
        if (was != null) ToClient.send(p, Show.fold(was.pos));
    }

    static void look(ServerPlayer p) {
        UUID id = p.getUUID();
        Show was = LOOKING.get(id);
        Show show = p.isSpectator() ? null : read(p);
        if (was != null) {
            if (show == null || !was.pos.equals(show.pos)) {
                ToClient.send(p, Show.fold(was.pos));
                LOOKING.remove(id);
            } else if (was.sameReading(show) && ToClient.send(p, new Refresh(show.pos))) return;
        }
        if (show != null) {
            if (ToClient.send(p, show)) LOOKING.put(id, show);
            else LOOKING.remove(id);
        }
    }

    /**
     * A line of the sneak-look slip (layer 4): its icon and figure, or, when the looker's skills can't read it, the
     * icon with no figure and the skill that would ({@code value} empty, {@code skill} set).
     */
    public record Slip(ItemStack icon, Component value, String skill) {
        static final StreamCodec<RegistryFriendlyByteBuf, Slip> CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, Slip::icon, ComponentSerialization.TRUSTED_STREAM_CODEC, Slip::value,
                ByteBufCodecs.stringUtf8(64), Slip::skill, Slip::new);

        public boolean read() { return skill.isEmpty(); }
    }

    /** At most this many slip lines go out. */
    static final int SLIP_LINES = 8;

    /** What the block under the player's crosshair tells, or null when it tells nothing; sneaking adds the slip. */
    @Nullable
    static Show read(ServerPlayer p) {
        HitResult hit = p.pick(p.blockInteractionRange(), 1.0f, false);
        if (!(hit instanceof BlockHitResult bh) || hit.getType() != HitResult.Type.BLOCK) return null;
        Tell tell = tellAt(p.serverLevel(), bh.getBlockPos());
        Show show = read(p.serverLevel(), bh.getBlockPos(), tell);
        if (!p.isShiftKeyDown()) return show;
        var lines=show!=null && tell!=null ? slip(p,tell.figures(p)) : List.<Slip>of();
        var extra=com.cybersicilian.exile_core.multiblock.form.MachineReadout.at(p,bh,SLIP_LINES-lines.size());
        if (extra.isEmpty()) return show==null || lines.isEmpty() ? show : show.withSlip(lines);
        if (show==null) show=new Show(bh.getBlockPos(),true,false,0,0,List.of(),(byte)-1,(byte)-1,List.of(),"",List.of());
        List<Slip> combined=new ArrayList<>(lines);
        combined.addAll(extra);
        return show.withSlip(combined);
    }

    /**
     * The slip's lines as this player reads them, by the look-at panel's rules (docs/look-at-panel.md): the figure of a
     * line they read; for one they don't, only its icon and the first skill that reads it. Figures never leave the
     * server for a line the player can't read.
     */
    static List<Slip> slip(ServerPlayer p, List<Tell.Figure> figures) {
        if (figures.isEmpty()) return List.of();
        LookAtRules rules = LookAtTable.rules();
        BitSet known = LookAtTable.known(p);
        List<Slip> out = new ArrayList<>();
        for (Tell.Figure f : figures) {
            if (out.size() >= SLIP_LINES) break;
            int i = rules.match(f.line());
            if (i < 0 || known.get(i)) {
                out.add(new Slip(f.icon().copyWithCount(1), f.value().copy(), ""));
            } else {
                String skill = rules.line(i).firstSkill();
                out.add(new Slip(f.icon().copyWithCount(1), Component.empty(), skill == null ? "observation" : skill));
            }
        }
        return out;
    }

    private static List<Slip> slips(RegistryFriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), SLIP_LINES);
        List<Slip> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(Slip.CODEC.decode(buf));
        return out;
    }

    /** Sources asked, in order, for a block that is no {@link Tell} itself (formed machines register theirs, #2624). */
    private static final List<Tell.Source> SOURCES = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void source(Tell.Source source) { SOURCES.add(source); }

    /**
     * A source for every block in {@code tag}: for a block another mod owns, which can't be a {@link Tell.Source}
     * itself (the mason table's chisel work, #2681). Asked only where the block is in the tag.
     */
    public static void source(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> tag, Tell.Source source) {
        SOURCES.add((level, pos) -> level.getBlockState(pos).is(tag) ? source.tellAt(level, pos) : null);
    }

    /**
     * The tell at {@code pos}: its block entity when that is one, else its block when that is a {@link Tell.Source},
     * else the first registered source that answers; null for none.
     */
    @Nullable
    public static Tell tellAt(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof Tell t) return t;
        if (level.getBlockState(pos).getBlock() instanceof Tell.Source s) {
            Tell t = s.tellAt(level, pos);
            if (t != null) return t;
        }
        for (Tell.Source s : SOURCES) {
            Tell t = s.tellAt(level, pos);
            if (t != null) return t;
        }
        return null;
    }

    @Nullable
    public static Show read(ServerLevel level, BlockPos pos) {
        return read(level, pos, tellAt(level, pos));
    }

    @Nullable
    private static Show read(ServerLevel level, BlockPos pos, @Nullable Tell tell) {
        Tell.Dial dial = tell == null ? null : tell.dial();
        Step step = Workables.at(level, pos).map(w -> w.next(level, pos)).orElse(tell == null ? null : tell.next());
        if (dial == null && step == null) return null;
        Verb verb = step == null ? null : Verb.of(step);
        List<ItemStack> ghosts = switch (step) {
            case Step.Load l -> l.ghosts();
            case Step.Stroke s -> s.ghosts();
            case Step.Take t -> List.of(t.what());
            case null, default -> List.of();
        };
        Why why = step instanceof Step.Blocked ? Why.MISSING : null;
        return new Show(pos, true, dial != null, dial == null ? 0 : dial.gauge().tint, dial == null ? 0 : (float) dial.share(),
                dial == null ? List.of() : dial.holds(), (byte) (verb == null ? -1 : verb.ordinal()),
                (byte) (why == null ? -1 : why.ordinal()), ghosts.stream().filter(s -> !s.isEmpty()).limit(8).map(s -> s.copyWithCount(1)).toList(),
                key(step), List.of());
    }

    /**
     * The step's key, which a process's card lights its step by ({@code "lit"} in the process registry,
     * docs/process-registry.md): {@code load:<what>} ({@code load:fuel}, {@code load:piece}), {@code stroke} (or
     * {@code stroke:<what>} for a named one, {@code stroke:bellows}),
     * {@code take}, {@code wait}, {@code blocked}; empty for none.
     */
    public static String key(@Nullable Step step) {
        return switch (step) {
            case Step.Load l -> "load:" + l.what();
            case Step.Stroke s -> s.what().isEmpty() ? "stroke" : "stroke:" + s.what();
            case Step.Take t -> "take";
            case Step.Wait w -> "wait";
            case Step.Blocked b -> "blocked";
            case null -> "";
        };
    }

    private static void items(RegistryFriendlyByteBuf buf, List<ItemStack> items) {
        buf.writeVarInt(items.size());
        for (ItemStack s : items) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s);
    }

    private static List<ItemStack> items(RegistryFriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 8);
        List<ItemStack> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
        return out;
    }
}
