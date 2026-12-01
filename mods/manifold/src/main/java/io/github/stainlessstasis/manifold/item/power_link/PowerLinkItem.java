package io.github.stainlessstasis.manifold.item.power_link;

import io.github.stainlessstasis.manifold.Manifold;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_power.network.PowerGrid;
import io.github.stainlessstasis.manifold.multiblock.MultiblockFillerRegistry;
import io.github.stainlessstasis.manifold.network.clientbound.ChainStateSyncPacket;
import io.github.stainlessstasis.manifold.util.Cues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class PowerLinkItem extends Item {
    private static final Map<UUID, GlobalPos> chainStartByPlayer = new HashMap<>();

    public PowerLinkItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (!(player instanceof ServerPlayer serverPlayer) || !(context.getLevel() instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        BlockPos resolvedBlockPos = resolveLinkTarget(serverLevel, context.getClickedPos());
        if (resolvedBlockPos == null) {
            Cues.no(player, context.getClickedPos());
            return InteractionResult.FAIL;
        }
        GlobalPos resolvedGlobalPos = GlobalPos.of(serverLevel.dimension(), resolvedBlockPos);

        if (player.isCrouching()) {
            setChainStart(serverPlayer, null);
            Cues.released(player);
            return InteractionResult.SUCCESS;
        }

        PowerGrid powerGrid = FactoryNetwork.get(serverLevel).getPowerGrid();
        GlobalPos chainStartPos = chainStartByPlayer.get(player.getUUID());

        if (chainStartPos == null) {
            if (!canStartChain(serverLevel, resolvedGlobalPos)) {
                Cues.no(player, resolvedBlockPos);
                return InteractionResult.FAIL;
            }

            powerGrid.addNode(resolvedGlobalPos);
            setChainStart(serverPlayer, resolvedGlobalPos);
            Cues.mark(player, resolvedBlockPos);
            Cues.stepped(player, 0);
            return InteractionResult.SUCCESS;
        }

        if (chainStartPos.equals(resolvedGlobalPos)) {
            Cues.mark(player, resolvedBlockPos);
            return InteractionResult.SUCCESS;
        }

        ItemStack heldStack = context.getItemInHand();
        if (!canLink(serverLevel, chainStartPos, resolvedGlobalPos, heldStack)) {
            Cues.no(player, resolvedBlockPos);
            Cues.mark(player, chainStartPos.pos()); // where the cable would come from
            return InteractionResult.FAIL;
        }

        boolean alreadyConnected = powerGrid.hasEdge(chainStartPos, resolvedGlobalPos);
        Manifold.LOGGER.info("[PowerLink] player={} tick={} chainStart={} target={} rawClicked={}",
                player.getName().getString(), serverLevel.getGameTime(),
                chainStartPos, resolvedGlobalPos, context.getClickedPos());
        if (!powerGrid.addEdge(chainStartPos, resolvedGlobalPos)) {
            Cues.no(player, resolvedBlockPos);
            return InteractionResult.FAIL;
        }

        if (!alreadyConnected) {
            onLinkCreated(context, chainStartPos, resolvedGlobalPos);
        }
        setChainStart(serverPlayer, resolvedGlobalPos);

        if (alreadyConnected) Cues.mark(player, resolvedBlockPos);
        else Cues.done(serverLevel, resolvedBlockPos);
        return InteractionResult.SUCCESS;
    }

    @Nullable
    public BlockPos resolveLinkTarget(Level level, BlockPos clickedPos) {
        BlockPos mbControllerPos = MultiblockFillerRegistry.controllerPosAt(level, clickedPos);
        return mbControllerPos != null ? mbControllerPos : clickedPos;
    }

    /** Whether a cable may start here; a refusal is a knock at the block (diegetic feedback, docs/feedback.md). */
    protected boolean canStartChain(ServerLevel level, GlobalPos pos) {
        return true;
    }

    /** Whether a cable may run between these; a refusal knocks at the target and marks the chain's start. */
    protected boolean canLink(ServerLevel level, GlobalPos fromPos, GlobalPos toPos, ItemStack heldStack) {
        return true;
    }

    protected void onLinkCreated(UseOnContext context, GlobalPos fromPos, GlobalPos toPos) {}

    public static void setChainStart(ServerPlayer player, @Nullable GlobalPos globalPos) {
        if (globalPos == null) {
            chainStartByPlayer.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new ChainStateSyncPacket(Optional.empty()));
        } else {
            chainStartByPlayer.put(player.getUUID(), globalPos);
            PacketDistributor.sendToPlayer(player, new ChainStateSyncPacket(Optional.of(globalPos.pos())));
        }
    }

    public static void clearChain(@Nullable ServerPlayer player) {
        if (player != null) {
            setChainStart(player, null);
        }
    }

    public static void resync(ServerPlayer player) {
        GlobalPos pos = chainStartByPlayer.get(player.getUUID());
        BlockPos blockPos = pos != null && pos.dimension().equals(player.level().dimension()) ? pos.pos() : null;
        PacketDistributor.sendToPlayer(player, new ChainStateSyncPacket(Optional.ofNullable(blockPos)));
    }
}