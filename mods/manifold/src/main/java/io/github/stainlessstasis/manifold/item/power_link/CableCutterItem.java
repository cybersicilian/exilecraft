package io.github.stainlessstasis.manifold.item.power_link;

import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_power.network.PowerGrid;
import io.github.stainlessstasis.manifold.util.Cues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CableCutterItem extends PowerLinkItem {
    private static final Map<UUID, GlobalPos> selectionByPlayer = new HashMap<>();

    public CableCutterItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (!(player instanceof ServerPlayer) || !(context.getLevel() instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        BlockPos resolvedBlockPos = PowerLinkTargets.resolve(serverLevel, context.getClickedPos());
        if (resolvedBlockPos == null) {
            return InteractionResult.PASS;
        }
        GlobalPos resolvedGlobalPos = GlobalPos.of(serverLevel.dimension(), resolvedBlockPos);

        if (player.isCrouching()) {
            selectionByPlayer.remove(player.getUUID());
            Cues.released(player);
            return InteractionResult.SUCCESS;
        }

        PowerGrid powerGrid = FactoryNetwork.get(serverLevel).getPowerGrid();
        if (!powerGrid.getNodes().contains(resolvedGlobalPos)) {
            Cues.no(player, resolvedBlockPos);
            return InteractionResult.FAIL;
        }

        GlobalPos selectionStart = selectionByPlayer.get(player.getUUID());

        if (selectionStart == null) {
            selectionByPlayer.put(player.getUUID(), resolvedGlobalPos);
            Cues.mark(player, resolvedBlockPos);
            Cues.stepped(player, 0);
            return InteractionResult.SUCCESS;
        }

        if (selectionStart.equals(resolvedGlobalPos)) {
            Cues.mark(player, resolvedBlockPos);
            return InteractionResult.SUCCESS;
        }

        if (!powerGrid.hasEdge(selectionStart, resolvedGlobalPos)) {
            Cues.no(player, resolvedBlockPos);
            Cues.mark(player, selectionStart.pos());
            selectionByPlayer.put(player.getUUID(), resolvedGlobalPos);
            return InteractionResult.FAIL;
        }

        powerGrid.removeEdge(selectionStart, resolvedGlobalPos);
        selectionByPlayer.remove(player.getUUID());
        Cues.cut(player);
        return InteractionResult.SUCCESS;
    }
}