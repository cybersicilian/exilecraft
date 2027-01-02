package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Diegetic feedback, the pack's one replacement for action-bar text (Design tab, one-mod rule: no expository
 * on-screen text; feedback is diegetic). Every Exile mod reports what happened through the world itself:
 * <ul>
 *   <li>{@link #no}: it won't. A dull "doesn't fit" knock and a puff of dust where you tried; nothing changes.</li>
 *   <li>{@link #want}: it won't, and here is what it needs. The same knock, and a ghost of the missing thing (or the
 *       things that would do, in turn) bobs over the block for a moment.</li>
 *   <li>{@link #glance}: a look at how far along something is. A small brass dial over the block fills to the
 *       share given, tinted for what it measures (heat, fill, fuel, progress), with the thing it holds in its face.
 *       No numbers: exact figures live in the Ledger and in tooltips.</li>
 *   <li>{@link #done} and {@link #took}: it worked. Sounds and particles every nearby player shares.</li>
 *   <li>{@link #made}: a station made something. The pieces lift and gather over it and what they made pops up
 *       there ({@link Made}); everyone near sees it.</li>
 *   <li>{@link #spent}: you are too tired (out of calories). A stomach growl and the calorie bar shudders.</li>
 * </ul>
 * Refusals and glances go only to the player who acted; successes are heard by everyone near. The client side is
 * {@code cue.client.CueRenderer}.
 */
public final class Cue {
    private Cue() {}

    /** What the dial measures; its tint. */
    public enum Gauge {
        PROGRESS(0xFF6FA8D8), HEAT(0xFFE0703A), FILL(0xFFB8913E), FUEL(0xFFF0B040), WATER(0xFF4A90C8),
        WEAR(0xFF9A8A7A), LIFE(0xFF7AB85A), TIME(0xFFEADCB8);

        public final int tint;

        Gauge(int tint) { this.tint = tint; }
    }

    /** The kinds of {@link Show}; public so a Ponder scene can play the same cues (compat/ponder/SceneCues). */
    public static final byte NO = 0, WANT = 1, GLANCE = 2, SPENT = 3, MARK = 4, SHOW = 5, SNEAK_PRICE = 6, UPGRADE = 7;

    /**
     * Server to client: one cue for this player to see. {@code why} is a refusal's reason ({@link Why} ordinal, -1 for
     * none); {@code named} asks for the mark's name under it, the first time this player meets it.
     */
    public record Show(byte kind, Vec3 at, float value, int tint, List<ItemStack> items, byte why, boolean named,
                       Component caption) implements CustomPacketPayload {
        public Show(byte kind, Vec3 at, float value, int tint, List<ItemStack> items, byte why, boolean named) {
            this(kind, at, value, tint, items, why, named, Component.empty());
        }

        public Show(byte kind, Vec3 at, float value, int tint, List<ItemStack> items) {
            this(kind, at, value, tint, items, (byte) -1, false);
        }

        /** The refusal's reason, or null. */
        public Why reason() { return Why.of(why); }

        public static final Type<Show> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "cue"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Show> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeByte(m.kind);
                    buf.writeDouble(m.at.x);
                    buf.writeDouble(m.at.y);
                    buf.writeDouble(m.at.z);
                    buf.writeFloat(m.value);
                    buf.writeInt(m.tint);
                    buf.writeVarInt(m.items.size());
                    for (ItemStack s : m.items) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s);
                    buf.writeByte(m.why);
                    buf.writeBoolean(m.named);
                    // Only upgrade cues carry a contextual label. Keep all other packets byte-for-byte unchanged.
                    if (m.kind == UPGRADE) ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, m.caption);
                },
                buf -> {
                    byte kind = buf.readByte();
                    Vec3 at = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                    float value = buf.readFloat();
                    int tint = buf.readInt();
                    int n = Math.min(buf.readVarInt(), 8);
                    List<ItemStack> items = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) items.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                    return new Show(kind, at, value, tint, items, buf.readByte(), buf.readBoolean(),
                            kind == UPGRADE ? ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf) : Component.empty());
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Set by the client init so this class never loads client code on a server. */
    public static volatile Consumer<Show> onShow = s -> {};

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> {
            var r = e.registrar("1");
            r.playToClient(Show.TYPE, Show.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onShow.accept(msg)));
            Words.register(r);
            Talk.register(r);
            Marks.init(r);
            com.cybersicilian.exile_core.ask.Tracker.register(r);   // the quest tracker (#2683)
            Made.register(r);
            Handed.register(r);
            Tells.register(r);
        });
        Why.init(modBus);
        CueCommand.init();
        Marks.listen();
        com.cybersicilian.exile_core.ask.Tracker.listen();
        Tells.listen();
        Dialogues.init();
        Barks.init();   // what speaking foes say at a fight's moments (docs/dialogue)
    }

    // ---- Words that belong to the world (see Words) ----------------------------------------------------------

    /** A speaker's line, in a bubble over their head for everyone in earshot. */
    public static void say(Entity speaker, net.minecraft.network.chat.Component line) { Words.say(speaker, line); }

    /** The same, in a speaker's own voice (a machine's creak) instead of the murmur. */
    public static void say(Entity speaker, net.minecraft.network.chat.Component line, SoundEvent voice) {
        Words.say(speaker, line, voice);
    }

    /** A speaker's line that only {@code listener} hears: overheard, not said to everyone near. */
    public static void overheard(ServerPlayer listener, Entity speaker, net.minecraft.network.chat.Component line) {
        Words.overheard(listener, speaker, line);
    }

    /** The player reads a document: a parchment opens with these lines. */
    public static void read(ServerPlayer player, List<? extends net.minecraft.network.chat.Component> lines) {
        Words.read(player, lines);
    }

    /** It won't, from a creature: the knock and dust at its head rather than a block. */
    public static void no(ServerPlayer player, Entity at, Why why) { no(player, at.getEyePosition().add(0, -0.2, 0), why); }

    /** @deprecated give the reason: {@link #no(ServerPlayer, Entity, Why)} (docs/diegetic-tells.md). */
    @Deprecated
    public static void no(ServerPlayer player, Entity at) { no(player, at.getEyePosition().add(0, -0.2, 0)); }

    // ---- Refusals --------------------------------------------------------------------------------------------

    /** It won't, and why: a dull knock, a puff of dust and the reason's brass mark at the block. */
    public static void no(ServerPlayer player, BlockPos pos, Why why) { no(player, Vec3.atCenterOf(pos), why); }

    public static void no(ServerPlayer player, Vec3 at, Why why) { refuse(player, at, why, List.of()); }

    /** It won't, held item or not: knocked at the player's own hands (an item used in the air), with its reason. */
    public static void no(ServerPlayer player, Why why) { no(player, hands(player), why); }

    /** @deprecated give the reason: {@link #no(ServerPlayer, BlockPos, Why)}. */
    @Deprecated
    public static void no(ServerPlayer player, BlockPos pos) { no(player, Vec3.atCenterOf(pos)); }

    /** @deprecated give the reason: {@link #no(ServerPlayer, Vec3, Why)}. */
    @Deprecated
    public static void no(ServerPlayer player, Vec3 at) { send(player, new Show(NO, at, 0, 0, List.of())); }

    /** @deprecated give the reason: {@link #no(ServerPlayer, Why)}. */
    @Deprecated
    public static void no(ServerPlayer player) { no(player, hands(player)); }

    /**
     * It won't, for this reason, and these would answer it: the knock, the mark, and a ghost of each in turn (the right
     * tool for {@link Why#WRONG_TOOL}, a skill's book for {@link Why#UNSKILLED}). With no things it is a plain refusal.
     */
    public static void no(ServerPlayer player, BlockPos pos, Why why, ItemStack... answer) {
        refuse(player, Vec3.atCenterOf(pos), why, ghosts(answer));
    }

    /** A station upgrade varies by recipe and room. Keep the required change visible on every refusal. */
    public static void upgrade(ServerPlayer player, BlockPos pos, Component caption, ItemStack... examples) {
        Vec3 at = Vec3.atCenterOf(pos);
        Stuck.refused(player, at, Why.MISSING);
        send(player, new Show(UPGRADE, at, 0, 0, ghosts(examples), (byte) Why.MISSING.ordinal(), true, caption));
    }

    static void refuse(ServerPlayer player, Vec3 at, Why why, List<ItemStack> ghosts) {
        boolean named = Why.firstMeeting(player, why);
        Stuck.refused(player, at, why);   // the third equal refusal here stands the how-to card again (layer 3)
        send(player, new Show(ghosts.isEmpty() ? NO : WANT, at, 0, 0, ghosts, (byte) why.ordinal(), named));
    }

    static List<ItemStack> ghosts(ItemStack... what) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack s : what) if (s != null && !s.isEmpty() && items.size() < 8) items.add(s.copyWithCount(1));
        return items;
    }

    /** It won't, and this is what it wants: a ghost of each in turn over the block. */
    public static void want(ServerPlayer player, BlockPos pos, ItemStack... what) { want(player, Vec3.atCenterOf(pos), what); }

    public static void want(ServerPlayer player, BlockPos pos, ItemLike... what) { want(player, Vec3.atCenterOf(pos), stacks(what)); }

    public static void want(ServerPlayer player, Vec3 at, ItemStack... what) {
        refuse(player, at, Why.MISSING, ghosts(what));
    }

    public static void want(ServerPlayer player, List<ItemStack> what, BlockPos pos) {
        want(player, Vec3.atCenterOf(pos), what.toArray(ItemStack[]::new));
    }

    /** A sneak-use purchase. Keep the full price on both the offer and the refusal, even on repeat attempts. */
    public static void sneakPrice(ServerPlayer player, BlockPos pos, TagKey<Item> tag, int count, boolean refused) {
        Vec3 at = Vec3.atCenterOf(pos);
        List<ItemStack> options = List.of(of(tag));
        for (ItemStack stack : options) stack.setCount(count);
        if (refused) {
            Stuck.refused(player, at, Why.MISSING);
        } else {
            player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.25f, 1.6f);
        }
        send(player, new Show(SNEAK_PRICE, at, 0, 0, options, refused ? (byte) Why.MISSING.ordinal() : -1, true));
    }

    /** Shows what this is set to make (a ghost of it, no knock): the clay form chosen, the knapping head picked. */
    public static void show(ServerPlayer player, BlockPos pos, ItemStack... what) { show(player, Vec3.atCenterOf(pos), what); }

    /** As {@link #show(ServerPlayer, BlockPos, ItemStack...)}, at a point: the side of a stump to use next (#2677). */
    public static void show(ServerPlayer player, Vec3 at, ItemStack... what) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack s : what) if (s != null && !s.isEmpty() && items.size() < 8) items.add(s.copyWithCount(1));
        if (items.isEmpty()) return;
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.25f, 1.6f);
        ToClient.send(player, new Show(SHOW, at, 0, 0, items));
    }

    /**
     * Shows a ghost of {@code what} with {@code count} beside it (#2818): what a hauler sets off to fetch for a station,
     * and how many it brings. {@link #show(ServerPlayer, BlockPos, ItemStack...)} keeps a ghost's count at one.
     */
    public static void show(ServerPlayer player, BlockPos pos, ItemStack what, int count) {
        if (what == null || what.isEmpty()) return;
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.25f, 1.6f);
        ToClient.send(player, new Show(SHOW, Vec3.atCenterOf(pos), 0, 0, List.of(what.copyWithCount(Math.max(1, count)))));
    }

    /**
     * Shows a load of ghosts in turn, each with its own count (#2827): every kind a hauler sets off to fetch for one
     * station. Eight at most, as {@link #show(ServerPlayer, BlockPos, ItemStack...)}.
     */
    public static void showLoad(ServerPlayer player, BlockPos pos, List<ItemStack> load) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack s : load) if (s != null && !s.isEmpty() && items.size() < 8) items.add(s.copyWithCount(Math.max(1, s.getCount())));
        if (items.isEmpty()) return;
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.25f, 1.6f);
        ToClient.send(player, new Show(SHOW, Vec3.atCenterOf(pos), 0, 0, items));
    }

    /** Points at a spot without a sound (a puff of dust): the gap in a kiln's lining, the open side of a pit. */
    public static void mark(ServerPlayer player, BlockPos pos) {
        ToClient.send(player, new Show(MARK, Vec3.atCenterOf(pos), 0, 0, List.of()));
    }

    // ---- Glances ---------------------------------------------------------------------------------------------

    /** How far along: a dial over the block filled to {@code share} (0..1), with what it holds in its face. */
    public static void glance(ServerPlayer player, BlockPos pos, Gauge gauge, double share, ItemStack... holds) {
        glance(player, Vec3.atCenterOf(pos), gauge, share, holds);
    }

    public static void glance(ServerPlayer player, Vec3 at, Gauge gauge, double share, ItemStack... holds) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack s : holds) if (s != null && !s.isEmpty() && items.size() < 8) items.add(s.copyWithCount(1));
        send(player, new Show(GLANCE, at, (float) Math.max(0, Math.min(1, share)), gauge.tint, items));
    }

    /** The player is out of calories: a growl, and the calorie bar shudders. */
    public static void spent(ServerPlayer player) {
        player.playNotifySound(SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.35f, 0.5f);
        send(player, new Show(SPENT, player.position(), 0, 0, List.of()));
    }

    // ---- Successes (everyone near hears these) ---------------------------------------------------------------

    /** Something finished: a soft chime and a few motes. */
    public static void done(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7f, 1.3f);
        motes(level, Vec3.atCenterOf(pos).add(0, 0.4, 0), ParticleTypes.WAX_OFF, 6, 0.3);
    }

    /**
     * Something was made on this block: each piece lifts from where it lay and they gather over the block, then what
     * they made pops up there and is gone (several burst outward). The station still plays its own sound.
     */
    public static void made(ServerLevel level, BlockPos pos, List<Made.Piece> from, List<ItemStack> made) {
        Made.show(level, over(pos), from, made);
    }

    /** Something was made from things out of sight (crates, storage): only the popup of what it made. */
    public static void made(ServerLevel level, BlockPos pos, List<ItemStack> made) {
        Made.show(level, over(pos), List.of(), made);
    }

    /** Something was made and handed straight to {@code taker}: it pops up, then flies to their hand. */
    public static void made(ServerLevel level, BlockPos pos, ItemStack made, Entity taker) {
        Made.show(level, over(pos), List.of(), List.of(made), taker);
    }

    /** Where a station's pieces meet and its made things pop up: a little over the block's top. */
    static Vec3 over(BlockPos pos) { return Vec3.atBottomCenterOf(pos).add(0, 1.4, 0); }

    /** Something was taken in (a piece set down, a log stacked, a coin paid): a light set-down knock. */
    public static void took(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.6f, 1.1f);
    }

    /** The stir's sound, a paddle through water (in-world vessels, #1097). */
    public static final SoundEvent STIR = SoundEvents.BOAT_PADDLE_WATER;

    /** Something was stirred (a pot on the fire): a slosh and a few splashes over it. */
    public static void stirred(ServerLevel level, BlockPos pos) {
        burst(level, Vec3.atCenterOf(pos).add(0, 0.4, 0), STIR, 0.6f, 1.3f, ParticleTypes.SPLASH, 8);
    }

    /** A sound and a little burst at a point, for everyone near. */
    public static void burst(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch, ParticleOptions particle, int count) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
        motes(level, at, particle, count, 0.25);
    }

    public static void motes(ServerLevel level, Vec3 at, ParticleOptions particle, int count, double spread) {
        level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread * 0.6, spread, 0.01);
    }

    // ---- Helpers ---------------------------------------------------------------------------------------------

    /** A point just in front of the player's hands, for cues about an item used in the air. */
    public static Vec3 hands(Entity e) {
        return e.getEyePosition().add(e.getLookAngle().scale(0.8)).add(0, -0.35, 0);
    }

    /** Up to eight items of a tag, for a ghost that cycles through what would do. */
    public static ItemStack[] of(TagKey<Item> tag) {
        List<ItemStack> out = new ArrayList<>();
        BuiltInRegistries.ITEM.getTag(tag).ifPresent(set -> {
            for (var h : set) {
                if (out.size() >= 8) break;
                out.add(new ItemStack(h));
            }
        });
        return out.toArray(ItemStack[]::new);
    }

    static ItemStack[] stacks(ItemLike... items) {
        ItemStack[] out = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) out[i] = new ItemStack(items[i]);
        return out;
    }

    private static void send(ServerPlayer player, Show show) {
        if (show.kind == UPGRADE || show.kind == NO || show.kind == WANT || show.kind == SNEAK_PRICE && show.reason() != null) {
            player.playNotifySound(SoundEvents.DECORATED_POT_INSERT_FAIL, SoundSource.BLOCKS, 0.7f, 1.0f);
        }
        ToClient.send(player, show);
    }
}
