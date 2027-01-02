package com.cybersicilian.exile_tinkers.infinity;

import com.cybersicilian.exile_core.skills.MiningVeins;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

final class Continuity {
    private static final String LINK = "exileContinuity";

    private Continuity() {}

    static void register() { NeoForge.EVENT_BUS.addListener(Continuity::collect); }

    static boolean bind(ServerPlayer player, ItemStack tool, BlockPos pos) {
        CustomData.update(DataComponents.CUSTOM_DATA, tool, tag -> {
            tag.putLong(LINK, pos.asLong());
            tag.putUUID("continuityOwner", player.getUUID());
            tag.putString("continuityDimension", player.level().dimension().location().toString());
        });
        return true;
    }

    private static void collect(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !event.getState().is(Tags.Blocks.ORES) || event.getBlockEntity() != null
                || InfinityTools.mode(event.getTool()) != InfinityTools.Mode.CONTINUITY) return;
        var data = InfinityTools.data(event.getTool());
        var level = player.serverLevel();
        if (!data.hasUUID("continuityOwner") || !data.getUUID("continuityOwner").equals(player.getUUID())
                || !data.getString("continuityDimension").equals(level.dimension().location().toString())) return;
        var at = BlockPos.of(data.getLong(LINK));
        if (at.distSqr(player.blockPosition()) > 32 * 32 || !level.hasChunkAt(at)
                || !level.getBlockState(at).is(Blocks.BARREL) || !level.mayInteract(player, at)) return;
        var target = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        if (target == null) return;
        var drops = event.getDrops().iterator();
        while (drops.hasNext()) {
            var drop = drops.next();
            var remainder = ItemHandlerHelper.insertItemStacked(target, drop.getItem().copy(), false);
            if (remainder.isEmpty()) drops.remove();
            else drop.setItem(remainder);
        }
        MiningVeins.continueVein(player, event.getPos(), event.getState());
    }
}
