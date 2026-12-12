package com.cybersicilian.exile_core.artefact;

import com.cybersicilian.exile.rules.artifact.ArtefactState;
import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Artefacts (Ian, 2026-12-06): unique weapons and pieces that exist once per server. Once one is made, nobody else
 * can have another. Each is craftable, findable or purchasable ({@link ArtefactSpecs}); a crafted one takes the quality
 * system's grade, a found or bought one a legendary's. Plan: docs/progression/balance.md § Content to fill the road.
 *
 * <ul>
 *   <li>The genuine stack carries a {@link Mark}: the Artefact's id and the token the {@link ArtefactLedger} holds.
 *       A mark without a token is <em>pending</em>: a shop's listing or a loot roll not yet claimed.</li>
 *   <li>{@link #claim} makes it: only an unmade Artefact can be claimed, and the stack gets its token.</li>
 *   <li>Every two seconds each player's inventory is swept: a pending mark is claimed (or the stack removed if the
 *       Artefact is already made); a held one records its holder; a copy (wrong token, or the same token twice) is
 *       removed.</li>
 *   <li>An item entity carrying it that leaves the world with its stack (lava, the void, a despawn) loses it; a lost
 *       Artefact returns to its source after seven in-game days ({@link ArtefactState#RETURN_TICKS}).</li>
 *   <li>Shops refuse a pending Artefact that is already made ({@link #refuses}, used by Core's shop).</li>
 * </ul>
 *
 * Other mods extend it: {@link #finisher} turns a bare item into the thing a find or a sale hands out (Exile Tinkers
 * builds a graded tool), and {@link #store} adds a place a mark survives (Tinkers' persistent tool data, which outlives
 * a rebuild at the Tinker Station).
 */
public final class Artefacts {
    /** The mark on an Artefact's stack: its id, and its token once claimed. */
    public record Mark(ResourceLocation id, Optional<UUID> token) {
        public static final Codec<Mark> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(Mark::id),
                UUIDUtil.CODEC.optionalFieldOf("token").forGetter(Mark::token)).apply(i, Mark::new));
        public static final StreamCodec<ByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Mark::id, ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Mark::token, Mark::new);

        public boolean pending() {
            return token.isEmpty();
        }
    }

    /** A place a stack's mark is kept: the data component, plus any a mod adds. */
    public interface MarkStore {
        Optional<Mark> read(ItemStack stack);

        void write(ItemStack stack, @Nullable Mark mark);
    }

    /** Turns a generated realm artifact's profile and base stack into its real runtime item (#3287). */
    @FunctionalInterface
    public interface GeneratedAdapter {
        ItemStack adapt(ItemStack base, ArtifactProfile profile, RandomSource random);
    }

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Mark>> MARK =
            COMPONENTS.registerComponentType("artefact", b -> b.persistent(Mark.CODEC).networkSynchronized(Mark.STREAM_CODEC));
    private static final DeferredRegister<LootItemFunctionType<?>> LOOT =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, ExileCore.MODID);
    /** {@code exile_core:artefact}: a find ({@link ArtefactLoot}). */
    public static final DeferredHolder<LootItemFunctionType<?>, LootItemFunctionType<ArtefactLoot>> LOOT_FUNCTION =
            LOOT.register("artefact", () -> new LootItemFunctionType<>(ArtefactLoot.CODEC));

    private static final MarkStore COMPONENT = new MarkStore() {
        @Override
        public Optional<Mark> read(ItemStack stack) {
            return Optional.ofNullable(stack.get(MARK.get()));
        }

        @Override
        public void write(ItemStack stack, @Nullable Mark mark) {
            if (mark == null) stack.remove(MARK.get());
            else stack.set(MARK.get(), mark);
        }
    };
    private static final List<MarkStore> STORES = new CopyOnWriteArrayList<>(List.of(COMPONENT));
    private static final List<UnaryOperator<ItemStack>> FINISHERS = new CopyOnWriteArrayList<>();
    private static final List<GeneratedAdapter> ADAPTERS = new CopyOnWriteArrayList<>();
    static final int SWEEP_TICKS = 40, RETURN_SWEEP_TICKS = 1200;

    private Artefacts() {}

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        LOOT.register(modBus);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(ArtefactGameTest.class));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(ArtefactSpecs.INSTANCE));
        NeoForge.EVENT_BUS.addListener(Artefacts::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Artefacts::onLeave);
        NeoForge.EVENT_BUS.addListener(Artefacts::onServerTick);
    }

    /** Adds a place marks are kept; reads try each in turn, writes go to all. */
    public static void store(MarkStore store) {
        STORES.add(store);
    }

    /** Adds a step that turns a bare item into what a find or a sale hands out (a mod builds and grades its tools). */
    public static void finisher(UnaryOperator<ItemStack> step) {
        FINISHERS.add(step);
    }

    /** Adds a runtime adapter that turns a generated realm artifact's profile into real gear/affixes (#3287). */
    public static void artifactAdapter(GeneratedAdapter adapter) {
        ADAPTERS.add(adapter);
    }

    /** Runs registered {@link #finisher} steps over {@code stack} (e.g. building and grading a Tinkers tool). */
    public static ItemStack finish(ItemStack stack) {
        ItemStack out = stack;
        for (UnaryOperator<ItemStack> f : FINISHERS) out = f.apply(out);
        return out;
    }

    /** Runs registered {@link #artifactAdapter} steps to realize {@code profile}'s stats on {@code base} (#3287). */
    public static ItemStack adaptArtifact(ItemStack base, ArtifactProfile profile, RandomSource random) {
        ItemStack out = base;
        for (GeneratedAdapter a : ADAPTERS) {
            ItemStack next = a.adapt(out, profile, random);
            if (next != null && !next.isEmpty()) out = next;
        }
        return finish(out);
    }

    public static Optional<Mark> mark(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        for (MarkStore s : STORES) {
            Optional<Mark> m = s.read(stack);
            if (m.isPresent()) return m;
        }
        return Optional.empty();
    }

    static void write(ItemStack stack, @Nullable Mark mark) {
        for (MarkStore s : STORES) s.write(stack, mark);
    }

    public static ArtefactState state(MinecraftServer server, ResourceLocation id) {
        return ArtefactLedger.get(server).state(id);
    }

    /** Whether its source may make it now. */
    public static boolean available(MinecraftServer server, ResourceLocation id) {
        return state(server, id).claimable();
    }

    /**
     * Makes the Artefact {@code id} as {@code stack}: true, with the stack marked genuine, if it was unmade; false and
     * the stack untouched if it already exists. {@code holder} may be null (a loot roll, a bench), the sweep records
     * whoever picks it up.
     */
    public static boolean claim(MinecraftServer server, ResourceLocation id, ItemStack stack, @Nullable UUID holder) {
        ArtefactLedger ledger = ArtefactLedger.get(server);
        ArtefactState now = ledger.state(id);
        if (!now.claimable() || stack.isEmpty()) return false;
        UUID token = UUID.randomUUID();
        ledger.put(id, now.claim(token, holder));
        write(stack, new Mark(id, Optional.of(token)));
        return true;
    }

    /** A stack of the Artefact as its seller or a find hands it out, marked pending until someone holds it. */
    public static ItemStack pending(ArtefactSpecs.Spec spec) {
        ItemStack stack = finish(new ItemStack(spec.item()));
        write(stack, new Mark(spec.id(), Optional.empty()));
        return stack;
    }

    /** Whether a shop must refuse this result: a pending Artefact that has been made since it was listed. */
    public static boolean refuses(MinecraftServer server, ItemStack result) {
        return mark(result).filter(m -> m.pending() && !available(server, m.id())).isPresent();
    }

    /** Whether the stack is the one genuine copy of its Artefact. */
    public static boolean genuine(MinecraftServer server, ItemStack stack) {
        return mark(stack).flatMap(m -> m.token().map(t -> state(server, m.id()).genuine(t))).orElse(false);
    }

    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % SWEEP_TICKS == 0) sweep(p);
    }

    /** Claims pending marks, records the holder, removes copies. Public for GameTests. */
    public static void sweep(ServerPlayer player) {
        MinecraftServer server = player.server;
        ArtefactLedger ledger = ArtefactLedger.get(server);
        Inventory inv = player.getInventory();
        Set<UUID> seen = new HashSet<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            Optional<Mark> found = mark(stack);
            if (found.isEmpty()) continue;
            Mark m = found.get();
            if (m.pending()) {
                if (!claim(server, m.id(), stack, player.getUUID())) remove(player, inv, i);
                continue;
            }
            UUID token = m.token().get();
            ArtefactState s = ledger.state(m.id());
            if (!s.genuine(token) || !seen.add(token) || heldElsewhere(server, player, m.id(), token)) {
                remove(player, inv, i);
                continue;
            }
            ledger.put(m.id(), s.heldBy(player.getUUID()));
            HOLDING.put(m.id(), new Held(player.getUUID()));
        }
    }

    /** Who was last seen holding each Artefact, so the same token in a second player's pack is the copy. */
    private record Held(UUID player) {}

    private static final Map<ResourceLocation, Held> HOLDING = new HashMap<>();

    private static boolean heldElsewhere(MinecraftServer server, ServerPlayer here, ResourceLocation id, UUID token) {
        Held last = HOLDING.get(id);
        if (last == null || last.player().equals(here.getUUID())) return false;
        ServerPlayer other = server.getPlayerList().getPlayer(last.player());
        if (other == null) return false;
        for (ItemStack s : other.getInventory().items) {
            if (mark(s).flatMap(Mark::token).filter(token::equals).isPresent()) return true;
        }
        return false;
    }

    private static void remove(ServerPlayer player, Inventory inv, int slot) {
        inv.setItem(slot, ItemStack.EMPTY);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.6F, 0.6F);
    }

    private static void onLeave(EntityLeaveLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof ItemEntity item)) return;
        Entity.RemovalReason why = item.getRemovalReason();
        if (why == null || !why.shouldDestroy()) return;   // unloaded or changed dimension: still in the world
        ItemStack stack = item.getItem();
        if (stack.isEmpty()) return;   // picked up or absorbed: the stack lives on elsewhere
        MinecraftServer server = item.getServer();
        if (server == null || !genuine(server, stack)) return;
        lose(server, mark(stack).get().id());
    }

    /** The Artefact was destroyed or lost now; it returns to its source after {@link ArtefactState#RETURN_TICKS}. */
    public static void lose(MinecraftServer server, ResourceLocation id) {
        ArtefactLedger ledger = ArtefactLedger.get(server);
        ledger.put(id, ledger.state(id).lose(server.overworld().getGameTime()));
        HOLDING.remove(id);
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % RETURN_SWEEP_TICKS != 0) return;
        settle(server, server.overworld().getGameTime());
    }

    /** Returns every Artefact lost long enough to its source. Public for GameTests. */
    public static void settle(MinecraftServer server, long now) {
        ArtefactLedger ledger = ArtefactLedger.get(server);
        for (ResourceLocation id : ledger.known()) ledger.put(id, ledger.state(id).settle(now));
    }

    /** Bought Artefacts a seller may list now: its specs at or below {@code act} that are unmade. */
    public static List<ArtefactSpecs.Spec> forSale(MinecraftServer server, ResourceLocation seller, int act) {
        List<ArtefactSpecs.Spec> out = new ArrayList<>();
        for (ArtefactSpecs.Spec s : ArtefactSpecs.INSTANCE.soldBy(seller, act)) if (available(server, s.id())) out.add(s);
        return out;
    }
}
