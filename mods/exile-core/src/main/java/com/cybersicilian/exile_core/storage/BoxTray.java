package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * The in-world tray of a basket, hide sack, crate or bound chest (design bible: Storage; #167): no chest screen. Use
 * it with an empty hand and what it holds stands up on a board over it ({@code client/TrayBoard}); use a picture to
 * take one (sneaking, the stack). Use it with something in hand to put that in; a placeable block it refuses is set
 * down beside it as usual. Everything goes through the box's own {@code canPlaceItem}, so the chest rule holds.
 */
public final class BoxTray {
    /** How close you must stand to take through the tray. */
    private static final double REACH_SQR = 8 * 8;

    private BoxTray() {}

    /** One stack on the tray and the slot it lies in. */
    public record Entry(int slot, ItemStack item) {}

    /**
     * Server to client: what the box at {@code pos} holds, {@code open} slots in all. {@code show}: stand the tray up
     * (an empty-hand use); otherwise only rechalk one already standing (after a put or a take).
     */
    public record View(BlockPos pos, int open, boolean show, List<Entry> entries) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "box_tray_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    buf.writeVarInt(m.open);
                    buf.writeBoolean(m.show);
                    buf.writeVarInt(m.entries.size());
                    for (Entry e : m.entries) {
                        buf.writeVarInt(e.slot());
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, e.item());
                    }
                },
                buf -> {
                    BlockPos pos = buf.readBlockPos();
                    int open = buf.readVarInt();
                    boolean show = buf.readBoolean();
                    int n = buf.readVarInt();
                    List<Entry> entries = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) entries.add(new Entry(buf.readVarInt(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)));
                    return new View(pos, open, show, entries);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: take one (or the whole stack, {@code stack}) from {@code slot} of the box at {@code pos}. */
    public record Take(BlockPos pos, int slot, boolean stack) implements CustomPacketPayload {
        public static final Type<Take> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "box_tray_take"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Take> CODEC = StreamCodec.of(
                (buf, m) -> {
                    buf.writeBlockPos(m.pos);
                    buf.writeVarInt(m.slot);
                    buf.writeBoolean(m.stack);
                },
                buf -> new Take(buf.readBlockPos(), buf.readVarInt(), buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Empty-hand use: hand back what a smaller box no longer has room for, then stand the tray up (or say it's empty). */
    static void open(ServerPlayer player, StorageBoxBlockEntity box) {
        returnOverflow(player, box);
        show(player, box);
    }

    static void returnOverflow(ServerPlayer player, StorageBoxBlockEntity box) {
        if (!box.overflow().isEmpty()) {
            box.overflow().forEach(player.getInventory()::placeItemBackInInventory);
            box.overflow().clear();
            box.setChanged();
        }
    }

    private static void show(ServerPlayer player, StorageBoxBlockEntity box) {
        BlockPos pos = box.getBlockPos();
        if (box.isEmpty()) {
            Cue.no(player, pos, Why.EMPTY);
            return;
        }
        send(player, box, true);
        player.level().playSound(null, pos, box.getBlockState().getBlock() instanceof StorageBoxBlock b && b.crate()
                ? SoundEvents.BARREL_OPEN : SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.6f, 1f);
        box.jog();
    }

    /** Whether the box takes {@code held} at all (the chest rule, a store's one tag). */
    static boolean takes(StorageBoxBlockEntity box, ItemStack held) {
        return !held.isEmpty() && box.openSlots() > 0 && box.canPlaceItem(0, held);
    }

    /** Use with something in hand: as much of it as fits goes in, onto the same kind first. */
    static void put(ServerPlayer player, StorageBoxBlockEntity box, ItemStack held) {
        BlockPos pos = box.getBlockPos();
        int at = 0;
        for (int i = 0; i < box.openSlots(); i++) {
            if (ItemStack.isSameItemSameComponents(box.getItem(i), held)) { at = i; break; }
        }
        if (Places.put(box, at, held, player) == 0) {
            Cue.no(player, pos, Why.FULL);
            return;
        }
        player.level().playSound(null, pos, SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.6f, 1f);
        box.jog();
        send(player, box, false);
    }

    static void take(ServerPlayer player, Take msg) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = msg.pos();
        if (player.isSpectator() || !level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > REACH_SQR) return;
        if (!(level.getBlockEntity(pos) instanceof StorageBoxBlockEntity box)) return;
        if (box.getBlockState().getBlock() instanceof PackChestBlock) return;
        withdraw(player, box, msg.slot(), msg.stack());
        send(player, box, false);
    }

    static void withdraw(ServerPlayer player, StorageBoxBlockEntity box, int slot, boolean stack) {
        BlockPos pos = box.getBlockPos();
        if (slot < 0 || slot >= box.openSlots()) return;
        ItemStack there = box.getItem(slot);
        if (there.isEmpty()) {
            Cue.no(player, pos, Why.EMPTY);
        } else {
            ItemStack got = box.removeItem(slot, stack ? there.getCount() : 1);
            player.getInventory().add(got);
            if (!got.isEmpty()) player.drop(got, false);
            InventoryLock.evict(player);
            player.level().playSound(null, pos, SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.BLOCKS, 0.6f, 1f);
            box.jog();
        }
    }

    private static void send(ServerPlayer player, StorageBoxBlockEntity box, boolean show) {
        if (box.getBlockState().getBlock() instanceof PackChestBlock) return;
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < box.openSlots(); i++) {
            ItemStack s = box.getItem(i);
            if (!s.isEmpty()) entries.add(new Entry(i, s.copy()));
        }
        ToClient.send(player, new View(box.getBlockPos(), box.openSlots(), show, entries));
    }
}
