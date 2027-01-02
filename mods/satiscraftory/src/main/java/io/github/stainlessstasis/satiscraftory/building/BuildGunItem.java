package io.github.stainlessstasis.satiscraftory.building;

import io.github.stainlessstasis.manifold.factory.LaneManager;
import io.github.stainlessstasis.manifold.factory_component.Laneable;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltBlock;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltBlockEntity;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltLaneRouter;
import io.github.stainlessstasis.manifold.recipe.RecipeIngredient;
import io.github.stainlessstasis.manifold.util.Cues;
import io.github.stainlessstasis.satiscraftory.SatiscraftoryConfig;
import io.github.stainlessstasis.satiscraftory.building.lane.LaneBuildMode;
import io.github.stainlessstasis.satiscraftory.building.lane.LaneBuildModeManager;
import io.github.stainlessstasis.satiscraftory.building.lane.LaneCosts;
import io.github.stainlessstasis.satiscraftory.building.lane.LaneMarker;
import io.github.stainlessstasis.satiscraftory.network.clientbound.SelectedBuildingSyncPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BuildGunItem extends Item {
    private static final Map<UUID, ResourceLocation> selectedBlockByPlayer = new HashMap<>();
    private static @Nullable ResourceLocation clientSelectedId;

    public BuildGunItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public @NotNull InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (!(player instanceof ServerPlayer serverPlayer) || !(context.getLevel() instanceof ServerLevel)) {
            return InteractionResult.SUCCESS; // success is intended to be here so client doesnt open block menus
        }

        if (player.isCrouching()) {
            cycleSelection(serverPlayer);
            return InteractionResult.SUCCESS;
        }

        BlockItem selected = getSelectedBlockItem(serverPlayer);
        LaneBuildMode mode = LaneBuildModeManager.get(serverPlayer);
        if (selected.getBlock() instanceof Laneable && mode.isLane()) {
            return handleLaneClick(context, serverPlayer, selected, mode == LaneBuildMode.LANE_REVERSED);
        }

        return placeSelected(context, serverPlayer);
    }

    private InteractionResult handleLaneClick(UseOnContext context, ServerPlayer player, BlockItem selected, boolean laneReversed) {
        ItemStack dummyStack = new ItemStack(selected);
        BlockPlaceContext placeContext = new BlockPlaceContext(
                context.getLevel(), context.getPlayer(), context.getHand(), dummyStack, context.getHitResult()
        );
        if (!placeContext.canPlace()) return InteractionResult.FAIL;

        BlockPos clickedPos = placeContext.getClickedPos();
        GlobalPos markedPos = LaneMarker.get(player);

        if (markedPos == null || !markedPos.dimension().equals(player.level().dimension())) {
            LaneMarker.mark(player, clickedPos);
            return InteractionResult.SUCCESS;
        }

        Boolean axisHint = LaneMarker.getAxisHint(player);
        BeltLaneRouter.LaneRoute route = BeltLaneRouter.route(markedPos.pos(), clickedPos, axisHint);
        LaneMarker.clear(player);

        if (!route.feasible() || route.length() > LaneManager.MAX_LANE_LENGTH) {
            Cues.no(player, clickedPos);
            Cues.mark(player, markedPos.pos());
            return InteractionResult.FAIL;
        }

        ServerLevel level = (ServerLevel) context.getLevel();
        List<BlockPos> positions = route.positions();

        for (BlockPos pos : positions) {
            if (!BeltLaneRouter.canOccupy(level, pos)) {
                Cues.no(player, pos); // the knock where the lane is blocked
                return InteractionResult.FAIL;
            }
        }

        ResourceLocation selectedId = BuiltInRegistries.ITEM.getKey(selected);
        BuildingCost baseCost = BuildingCosts.get(selectedId);
        boolean buildingCostsEnabled = SatiscraftoryConfig.BUILDING_COSTS.getAsBoolean();

        List<CostInput> laneCost = List.of();
        List<List<RecipeIngredient>> refundShares = List.of();

        if (buildingCostsEnabled && baseCost != null) {
            laneCost = LaneCosts.computeLaneCost(baseCost, route.length());

            try (var payment = new BuildPayment(player)) {
                var missing = payment.missing(laneCost);
                if (missing != null) {
                    Cues.want(player, clickedPos, new ItemStack[]{new ItemStack(missing.displayItem(), missing.amount())});
                    return InteractionResult.FAIL;
                }
                payment.commit();
            }

            refundShares = LaneCosts.apportionRefundShares(CostInput.refunds(laneCost), route.length());
        }

        BeltBlock beltBlock = (BeltBlock) selected.getBlock();

        for (int i = 0; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            BeltLaneRouter.CellPlacement placement = BeltLaneRouter.deriveCellPlacement(positions, i, laneReversed);

            BlockState state = beltBlock.defaultBlockState()
                    .setValue(BeltBlock.SHAPE, placement.shape())
                    .setValue(BeltBlock.REVERSED, placement.reversed());

            level.setBlock(pos, state, Block.UPDATE_ALL);

            if (!refundShares.isEmpty() && level.getBlockEntity(pos) instanceof BeltBlockEntity beltEntity) {
                beltEntity.setRefundShare(refundShares.get(i));
            }
        }

        playPlacementSound(player, positions.getFirst());
        return InteractionResult.SUCCESS;
    }

    private static void playPlacementSound(ServerPlayer player, BlockPos blockPos) {
        ServerLevel level = player.serverLevel();
        BlockState placedState = level.getBlockState(blockPos);
        SoundType soundType = placedState.getSoundType();
        Vec3 pos = blockPos.getCenter();

        player.connection.send(new ClientboundSoundPacket(
                Holder.direct(soundType.getPlaceSound()),
                SoundSource.BLOCKS,
                pos.x(), pos.y(), pos.z(),
                soundType.getVolume(), soundType.getPitch(),
                level.getRandom().nextLong()
        ));
    }

    private InteractionResult placeSelected(UseOnContext context, ServerPlayer player) {
        BlockItem selected = getSelectedBlockItem(player);
        ResourceLocation selectedId = BuiltInRegistries.ITEM.getKey(selected);

        BuildingCost cost = BuildingCosts.get(selectedId);
        boolean buildingCostsEnabled = SatiscraftoryConfig.BUILDING_COSTS.getAsBoolean();
        if (buildingCostsEnabled && cost == null && !player.isCreative()
                && selected.getBlock() instanceof io.github.stainlessstasis.manifold.multiblock.Multiblock<?>) {
            Cues.no(player, context.getClickedPos());
            return InteractionResult.FAIL;
        }
        boolean isLaneable = selected.getBlock() instanceof Laneable;

        List<CostInput> inputs = (buildingCostsEnabled && cost != null)
                ? (isLaneable ? LaneCosts.perBlockFallbackCost(cost) : cost.inputs())
                : List.of();

        ItemStack dummyStack = new ItemStack(selected);
        BlockPlaceContext placeContext = new BlockPlaceContext(
                context.getLevel(),
                context.getPlayer(),
                context.getHand(),
                dummyStack,
                context.getHitResult()
        );

        InteractionResult result;
        try (var payment = new BuildPayment(player)) {
            var missing = payment.missing(inputs);
            if (missing != null) {
                Cues.want(player, context.getClickedPos(), new ItemStack[]{new ItemStack(missing.displayItem(), missing.amount())});
                return InteractionResult.FAIL;
            }
            result = selected.place(placeContext);
            if (result.consumesAction()) payment.commit();
        }

        if (result.consumesAction()) {
            BlockPos placedPos = placeContext.getClickedPos();

            if (isLaneable && !inputs.isEmpty() && context.getLevel() instanceof ServerLevel serverLevel
                    && serverLevel.getBlockEntity(placedPos) instanceof BeltBlockEntity beltEntity) {
                beltEntity.setRefundShare(CostInput.refunds(inputs));
            }

            playPlacementSound(player, placedPos);
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.CONSUME;
    }

    public static boolean hasRequiredItems(Player player, BuildingCost cost) {
        return hasRequiredItems(player, cost.inputs());
    }

    public static boolean hasRequiredItems(Player player, List<CostInput> inputs) {
        Inventory inventory = player.getInventory();
        for (CostInput input : inputs) {
            if (countHeld(inventory, input) < input.amount()) {
                return false;
            }
        }
        return true;
    }

    /** The inputs the player is short of, as stacks of what is still needed (the ghosts of a want cue). */
    public static ItemStack[] missing(Player player, List<CostInput> inputs) {
        Inventory inventory = player.getInventory();
        return inputs.stream()
                .filter(input -> countHeld(inventory, input) < input.amount() && input.displayItem() != Items.AIR)
                .map(input -> new ItemStack(input.displayItem(), input.amount() - countHeld(inventory, input)))
                .toArray(ItemStack[]::new);
    }

    public static void consumeRequiredItems(Player player, BuildingCost cost) {
        consumeRequiredItems(player, cost.inputs());
    }

    public static void consumeRequiredItems(Player player, List<CostInput> inputs) {
        Inventory inventory = player.getInventory();
        for (CostInput input : inputs) {
            removeHeld(inventory, input);
        }
    }

    /** Items in the inventory that pay {@code input} (any item of its tag, for a tag input). */
    public static int countHeld(Inventory inventory, CostInput input) {
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && input.matches(stack)) count += stack.getCount();
        }
        return count;
    }

    private static void removeHeld(Inventory inventory, CostInput input) {
        int remaining = input.amount();
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || !input.matches(stack)) continue;

            int taken = Math.min(remaining, stack.getCount());
            stack.shrink(taken);
            remaining -= taken;
        }
    }

    private static void cycleSelection(ServerPlayer player) {
        UUID uuid = player.getUUID();
        ResourceLocation current = selectedBlockByPlayer.get(uuid);
        var buildingEntries = BuildingCatalog.allForCurrentTier(player.level());

        int index = current == null ? -1 : indexOf(current);
        int nextIndex = (index + 1) % buildingEntries.size();

        ResourceLocation nextId = buildingEntries.get(nextIndex).id();
        selectedBlockByPlayer.put(uuid, nextId);
        syncSelection(player, nextId);
        LaneMarker.clear(player);
    }

    private static int indexOf(ResourceLocation id) {
        var buildingEntries = BuildingCatalog.all();
        for (int i = 0; i < buildingEntries.size(); i++) {
            if (buildingEntries.get(i).id().equals(id)) return i;
        }
        return -1;
    }

    public static void setSelectedBlock(ServerPlayer player, ResourceLocation buildingItemId) {
        selectedBlockByPlayer.put(player.getUUID(), buildingItemId);
        syncSelection(player, buildingItemId);
        LaneMarker.clear(player);
    }

    public static void syncSelection(ServerPlayer player) {
        syncSelection(player, selectedBlockByPlayer.get(player.getUUID()));
    }

    private static void syncSelection(ServerPlayer player, @Nullable ResourceLocation selectedId) {
        ResourceLocation selection = selectedId != null ? selectedId : BuildingCatalog.getFirst().id();
        PacketDistributor.sendToPlayer(player, new SelectedBuildingSyncPacket(selection));
    }

    public static BlockItem getSelectedBlockItem(Player player) {
        ResourceLocation selectedId = selectedBlockByPlayer.get(player.getUUID());
        if (selectedId != null) {
            BuildingCatalog.BuildingEntry entry = BuildingCatalog.byId(selectedId).orElse(null);
            if (entry != null) return entry.blockItem();
        }
        return BuildingCatalog.getFirst().blockItem();
    }

    public static @Nullable ResourceLocation getSelectedBlockId(Player player) {
        return selectedBlockByPlayer.get(player.getUUID());
    }

    public static @Nullable BuildingCost getSelectedBuildingCost(Player player) {
        ResourceLocation selectedId = BuiltInRegistries.ITEM.getKey(getSelectedBlockItem(player));
        return BuildingCosts.get(selectedId);
    }

    public static void applyClientSync(ResourceLocation selectedId) {
        clientSelectedId = selectedId;
    }

    public static BlockItem getSelectedBlockItemClientSide() {
        if (clientSelectedId != null) {
            BuildingCatalog.BuildingEntry entry = BuildingCatalog.byId(clientSelectedId).orElse(null);
            if (entry != null) return entry.blockItem();
        }
        return BuildingCatalog.getFirst().blockItem();
    }

    public static @Nullable BuildingCost getSelectedBuildingCostClientSide() {
        ResourceLocation selectedId = BuiltInRegistries.ITEM.getKey(getSelectedBlockItemClientSide());
        return BuildingCosts.getClientSide(selectedId);
    }
}