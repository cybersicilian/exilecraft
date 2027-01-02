package com.cybersicilian.exile_core.storage.nearby;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.inventory.HandGrid;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A fill moves ordinary ingredients into the current hand grid. Only the normal result slot crafts. */
public record GridTopUp(int menu, List<Cell> cells) implements CustomPacketPayload {
    public record Cell(int index, ResourceLocation item, int target) {}
    static final Type<GridTopUp> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "grid_top_up"));
    static final StreamCodec<FriendlyByteBuf, GridTopUp> CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeVarInt(msg.menu);
                buf.writeCollection(msg.cells, (b, cell) -> {
                    b.writeVarInt(cell.index);
                    b.writeResourceLocation(cell.item);
                    b.writeVarInt(cell.target);
                });
            },
            buf -> new GridTopUp(buf.readVarInt(), buf.readCollection(
                    FriendlyByteBuf.limitValue(java.util.ArrayList<Cell>::new, HandGrid.SIZE * HandGrid.SIZE), b ->
                    new Cell(b.readVarInt(), b.readResourceLocation(), b.readVarInt()))));

    @Override
    public Type<GridTopUp> type() { return TYPE; }

    void fill(ServerPlayer player) {
        var current = player.containerMenu;
        if (current.containerId != menu || !(current instanceof HandGrid.Host host)
                || !current.stillValid(player) || !current.getCarried().isEmpty()
                || cells.isEmpty() || cells.size() > HandGrid.SIZE * HandGrid.SIZE) return;
        int radius = NearbyStorage.reach(player);
        for (Cell cell : cells) {
            if (cell.index < 0 || cell.index >= host.handCells().size() || cell.target < 1 || cell.target > 64) continue;
            var slot = host.handCells().get(cell.index);
            var sample = BuiltInRegistries.ITEM.get(cell.item).getDefaultInstance();
            if (sample.isEmpty() || !slot.isActive() || !slot.mayPlace(sample)
                    || slot.hasItem() && !ItemStack.isSameItemSameComponents(sample, slot.getItem())) continue;
            int need = Math.min(cell.target, slot.getMaxStackSize(sample)) - slot.getItem().getCount();
            if (need <= 0) continue;
            var got = ExileServices.stockpiles().takeNear(player.serverLevel(), player.blockPosition(), radius,
                    s -> ItemStack.isSameItemSameComponents(s, sample), need, false);
            if (got.isEmpty()) continue;
            var rest = slot.safeInsert(got);
            if (!rest.isEmpty()) player.getInventory().placeItemBackInInventory(rest);
        }
        current.broadcastChanges();
        NearbyStorage.refresh(player, radius);
    }
}
