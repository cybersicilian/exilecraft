package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The corner post's view of its stockpile (empty hand on a corner post), and taking from it: a kind with one on top
 * of the pile can be lifted off into your hands, one at a time or a stack; the blocks leave the world from the top.
 * The view never puts anything in: a stockpile is stocked by setting blocks down in it.
 */
public final class StockpileView {
    /** How close you must stand to the post to take through the view. */
    private static final double TAKE_REACH_SQR = 8 * 8;

    private StockpileView() {}

    static void use(ServerPlayer player, ServerLevel level, BlockPos pos) {
        Stockpiles.Area area = StockpileData.get(level).byCorner(pos);
        if (area == null) {
            Stockpiles.Size size = Ropes.sizeFor(player);
            player.displayClientMessage(Component.translatable("exile_core.stockpile.post", size.maxSide(), size.maxSide(), size.maxHeight()), true);
            return;
        }
        sendView(player, level, pos, area);
    }

    private static void sendView(ServerPlayer player, ServerLevel level, BlockPos post, Stockpiles.Area area) {
        List<StockpilePayloads.Entry> entries = StockpileService.INSTANCE.view(level, area);
        int used = 0;
        for (StockpilePayloads.Entry e : entries) used += e.count();
        PacketDistributor.sendToPlayer(player, new StockpilePayloads.View(post, used,
                area.capacity() * StockpileData.get(level).perCell(area), area.height(), StockpileData.get(level).cap(area), entries));
    }

    static void take(ServerPlayer player, StockpilePayloads.Take msg) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = msg.pos();
        if (player.isSpectator() || !level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > TAKE_REACH_SQR) return;
        Stockpiles.Area area = StockpileData.get(level).byCorner(pos);
        if (area == null) return;
        Item item = BuiltInRegistries.ITEM.get(msg.item());
        if (item == Items.AIR) return;
        ItemStack got = StockpileService.INSTANCE.takeFromTop(level, area, item, msg.stack() ? new ItemStack(item).getMaxStackSize() : 1);
        if (got.isEmpty()) {
            player.displayClientMessage(Component.translatable("exile_core.stockpile.buried", new ItemStack(item).getHoverName()), true);
        } else {
            if (!player.getInventory().add(got) && !got.isEmpty()) player.drop(got, false);
            InventoryLock.evict(player);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.3f, 1f);
        }
        sendView(player, level, pos, StockpileWatcher.recompute(level, area));
    }
}
