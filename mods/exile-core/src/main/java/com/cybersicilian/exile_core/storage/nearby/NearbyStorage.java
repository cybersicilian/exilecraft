package com.cybersicilian.exile_core.storage.nearby;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.storage.PackAnimals;
import com.cybersicilian.exile_core.storage.StockpileData;
import com.cybersicilian.exile_core.storage.StockpileService;
import com.cybersicilian.exile_core.storage.StorageRules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Nearby storage from your own inventory (Ian, 2026-11-29; the stump's reach, grown by the storage ladder in
 * {@link NearbyReach}):
 * see what the stockpiles and item containers around you hold, take a stack out, search them (the containers and
 * stockpile cells holding a match light up in the world), and stack your loose items into the storage that already
 * holds them, Terraria-style. Everything goes through {@link ExileServices#stockpiles()}, so the storage rules hold:
 * placeable blocks go to stockpiles, chests take only items.
 */
public final class NearbyStorage {
    /** Most positions one search lights up. */
    static final int MAX_FOUND = 64;
    /** Main inventory slots stacked by "stack to nearby": not the hotbar (0-8), not armour or the off hand. */
    static final int FIRST_MAIN = 9, LAST_MAIN = 35;

    private NearbyStorage() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** Client to server: what is nearby? */
    public record Look() implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(id("nearby_look"));
        public static final StreamCodec<FriendlyByteBuf, Look> CODEC = StreamCodec.unit(new Look());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: take up to a stack of an item from nearby storage. */
    public record Take(ResourceLocation item, int count) implements CustomPacketPayload {
        public static final Type<Take> TYPE = new Type<>(id("nearby_take"));
        public static final StreamCodec<FriendlyByteBuf, Take> CODEC = StreamCodec.of(
                (buf, t) -> { buf.writeResourceLocation(t.item); buf.writeVarInt(t.count); },
                buf -> new Take(buf.readResourceLocation(), buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: stack loose main-inventory items into nearby storage that already holds them. */
    public record Deposit() implements CustomPacketPayload {
        public static final Type<Deposit> TYPE = new Type<>(id("nearby_deposit"));
        public static final StreamCodec<FriendlyByteBuf, Deposit> CODEC = StreamCodec.unit(new Deposit());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: where are these items? */
    public record Find(List<ResourceLocation> items) implements CustomPacketPayload {
        public static final Type<Find> TYPE = new Type<>(id("nearby_find"));
        public static final StreamCodec<FriendlyByteBuf, Find> CODEC = StreamCodec.of(
                (buf, f) -> {
                    buf.writeVarInt(Math.min(f.items.size(), 256));
                    for (int i = 0; i < Math.min(f.items.size(), 256); i++) buf.writeResourceLocation(f.items.get(i));
                },
                buf -> {
                    int n = Math.min(buf.readVarInt(), 256);
                    List<ResourceLocation> out = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) out.add(buf.readResourceLocation());
                    return new Find(out);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: what nearby storage holds, by item, and how far it reaches ({@link NearbyReach}). */
    public record Contents(int reach, Map<ResourceLocation, Long> items) implements CustomPacketPayload {
        public static final Type<Contents> TYPE = new Type<>(id("nearby_contents"));
        public static final StreamCodec<FriendlyByteBuf, Contents> CODEC = StreamCodec.of(
                (buf, c) -> {
                    buf.writeVarInt(c.reach);
                    buf.writeVarInt(c.items.size());
                    c.items.forEach((k, v) -> { buf.writeResourceLocation(k); buf.writeVarLong(v); });
                },
                buf -> {
                    int reach = buf.readVarInt(), n = buf.readVarInt();
                    Map<ResourceLocation, Long> out = new LinkedHashMap<>();
                    for (int i = 0; i < n; i++) out.put(buf.readResourceLocation(), buf.readVarLong());
                    return new Contents(reach, out);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to client: the blocks holding what was searched for. */
    public record Found(List<BlockPos> at) implements CustomPacketPayload {
        public static final Type<Found> TYPE = new Type<>(id("nearby_found"));
        public static final StreamCodec<FriendlyByteBuf, Found> CODEC = StreamCodec.of(
                (buf, f) -> { buf.writeVarInt(f.at.size()); f.at.forEach(buf::writeBlockPos); },
                buf -> {
                    int n = Math.min(buf.readVarInt(), MAX_FOUND);
                    List<BlockPos> out = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) out.add(buf.readBlockPos());
                    return new Found(out);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static volatile Consumer<Contents> onContents = c -> {};
    public static volatile Consumer<Found> onFound = f -> {};

    public static void init(IEventBus modBus) {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.AddReloadListenerEvent e) -> e.addListener(NearbyReach.INSTANCE));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Look.TYPE, Look.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) sendContents(p);
                }))
                .playToServer(Take.TYPE, Take.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) take(p, m);
                }))
                .playToServer(Deposit.TYPE, Deposit.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) deposit(p);
                }))
                .playToServer(Find.TYPE, Find.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) ToClient.send(p, new Found(find(p, Set.copyOf(m.items()))));
                }))
                .playToClient(Contents.TYPE, Contents.CODEC, (m, ctx) -> ctx.enqueueWork(() -> onContents.accept(m)))
                .playToClient(Found.TYPE, Found.CODEC, (m, ctx) -> ctx.enqueueWork(() -> onFound.accept(m))));
    }

    /** How far this player's nearby storage reaches where they stand. */
    static int reach(ServerPlayer p) {
        return NearbyReach.INSTANCE.at(p.level(), p.blockPosition());
    }

    static Map<ResourceLocation, Long> contents(ServerPlayer p, int reach) {
        return ExileServices.stockpiles().contentsNear(p.level(), p.blockPosition(), reach);
    }

    static void sendContents(ServerPlayer p) {
        int reach = reach(p);
        ToClient.send(p, new Contents(reach, contents(p, reach)));
    }

    static void take(ServerPlayer p, Take t) {
        int want = Math.max(1, Math.min(com.cybersicilian.exile.rules.stack.StackSizes.MAX, t.count()));
        ItemStack got = ExileServices.stockpiles().takeNear(p.level(), p.blockPosition(), reach(p),
                s -> BuiltInRegistries.ITEM.getKey(s.getItem()).equals(t.item()), want, false);
        if (!got.isEmpty()) {
            if (!p.getInventory().add(got)) p.drop(got, false);
            p.level().playSound(null, p.blockPosition(), SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.PLAYERS, 0.6f, 1f);
        }
        sendContents(p);
    }

    /** Stacks each loose main-inventory stack whose item nearby storage already holds; returns the items moved. */
    static int deposit(ServerPlayer p) {
        int base = reach(p);
        int reach = SkillGains.raised(base, base * ExileSkills.bonus(p, "tidying.quick_stack_range"), 2 * NearbyReach.MAX);
        BlockPos center = p.blockPosition();
        var deposit = ExileServices.stockpiles().depositNear(p.level(), center, reach);
        Map<ResourceLocation, Long> near = deposit.contents();
        Inventory inv = p.getInventory();
        int moved = 0;
        for (int i = FIRST_MAIN; i <= LAST_MAIN && i < inv.items.size(); i++) {
            ItemStack st = inv.items.get(i);
            if (st.isEmpty() || !near.containsKey(BuiltInRegistries.ITEM.getKey(st.getItem()))) continue;
            ItemStack left = deposit.put(st);
            moved += st.getCount() - left.getCount();
            inv.items.set(i, left);
        }
        if (moved > 0) {
            if (com.cybersicilian.exile_core.event.NicheActs.rationed(p, "tidy", com.cybersicilian.exile_core.event.NicheActs.TIDY_GAP)) {
                com.cybersicilian.exile_core.event.NicheActs.credit(p, com.cybersicilian.exile_core.event.NicheActs.TIDY, null, 0);
            }
            inv.setChanged();
            p.level().playSound(null, p.blockPosition(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.7f, 1f);
        }
        if (moved == 0) p.playNotifySound(SoundEvents.DECORATED_POT_INSERT_FAIL, SoundSource.PLAYERS, 0.6f, 1f);   // nothing to stack
        int now = reach(p);
        ToClient.send(p, new Contents(now, now == reach && center.equals(p.blockPosition())
                ? deposit.contents() : contents(p, now)));
        return moved;
    }

    /** The containers and stockpile cells within reach holding any of {@code items}. */
    static List<BlockPos> find(ServerPlayer p, Set<ResourceLocation> items) {
        if (items.isEmpty() || !(p.level() instanceof ServerLevel level)) return new ArrayList<>();
        return find(level, p.blockPosition(), reach(p), items, false);
    }

    /**
     * The containers, stockpile cells and pack animals within {@code reach} of {@code c} holding any of {@code items}.
     * {@code byBlockEntity} reads containers off the loaded chunks' block entities instead of every block in the box,
     * for reaches past {@link NearbyReach#MAX} (the listening shelf's, {@link ListeningShelfBlock}).
     */
    static List<BlockPos> find(ServerLevel level, BlockPos c, int reach, Set<ResourceLocation> items, boolean byBlockEntity) {
        List<BlockPos> out = new ArrayList<>();
        if (items.isEmpty()) return out;
        BlockPos min = c.offset(-reach, -reach, -reach), max = c.offset(reach, reach, reach);
        Set<BlockPos> seen = new HashSet<>();
        for (Stockpiles.Area area : StockpileData.get(level).touching(min, max)) {
            for (Pos cell : area.cellsIn(StockpileData.pos(min), StockpileData.pos(max))) {
                if (out.size() >= MAX_FOUND) return out;
                BlockPos bp = StockpileData.block(cell);
                if (!level.isLoaded(bp)) continue;
                // A plain block or a pile (StockpileService.held reads both).
                StockpileService.Held held = StockpileService.held(level, bp, level.getBlockState(bp));
                if (held != null && items.contains(BuiltInRegistries.ITEM.getKey(held.item())) && seen.add(bp)) out.add(bp);
            }
        }
        for (BlockPos bp : byBlockEntity ? blockEntitiesIn(level, min, max) : BlockPos.betweenClosed(min, max)) {
            if (out.size() >= MAX_FOUND) break;
            if (!level.isLoaded(bp)) continue;
            BlockState s = level.getBlockState(bp);
            if (!s.is(StorageRules.ITEMS_ONLY)) continue;
            if (s.hasProperty(BlockStateProperties.CHEST_TYPE) && s.getValue(BlockStateProperties.CHEST_TYPE) == ChestType.LEFT) continue;
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, bp.immutable(), null);
            if (h != null && holdsAny(h, items) && seen.add(bp.immutable())) out.add(bp.immutable());
        }
        // Pack animals light up where they stand.
        for (PackAnimals.MobileStorage storage : PackAnimals.mobileStorage(level, min, max)) {
            if (out.size() >= MAX_FOUND) break;
            if (holdsAny(storage.handler(), items) && seen.add(storage.entity().blockPosition())) out.add(storage.entity().blockPosition());
        }
        return out;
    }

    /** Where the block entities stand in the loaded chunks touching the box from {@code min} to {@code max}. */
    private static List<BlockPos> blockEntitiesIn(ServerLevel level, BlockPos min, BlockPos max) {
        List<BlockPos> out = new ArrayList<>();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockPos bp : chunk.getBlockEntities().keySet()) {
                    if (bp.getX() >= min.getX() && bp.getX() <= max.getX() && bp.getY() >= min.getY() && bp.getY() <= max.getY()
                            && bp.getZ() >= min.getZ() && bp.getZ() <= max.getZ()) out.add(bp);
                }
            }
        }
        return out;
    }

    /** Whether {@code h}, or a parts pouch lying in it, holds any of {@code items}. */
    private static boolean holdsAny(IItemHandler h, Set<ResourceLocation> items) {
        if (slotsHold(h, items)) return true;
        for (IItemHandler pouch : com.cybersicilian.exile_core.storage.pouch.Pouches.inside(h)) if (slotsHold(pouch, items)) return true;
        return false;
    }

    private static boolean slotsHold(IItemHandler h, Set<ResourceLocation> items) {
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack st = h.getStackInSlot(i);
            if (!st.isEmpty() && items.contains(BuiltInRegistries.ITEM.getKey(st.getItem()))) return true;
        }
        return false;
    }
}
