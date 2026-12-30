package com.cybersicilian.exile_core.event;

import net.minecraft.core.registries.BuiltInRegistries;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.SkillXpTable;
import com.cybersicilian.exile_core.food.TableEffects;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The right-click harvests RightClickHarvest can't see (#101). RightClickHarvest harvests {@link CropBlock}s and posts a
 * break event first, so {@link WorkEvents} pays them. Two kinds are left, and both pay through {@link WorkEvents#work}:
 * <ul>
 *   <li>{@code #exile_core:harvest/lower_half}: the stalk of a two-block crop (Farmer's Delight rice). A click on it
 *       harvests the ripe crop above the way RightClickHarvest would: a break event first (claims, XP), the crop's own
 *       drops less one seed, replanted at age 0; with no seed in the drops it is not replanted.</li>
 *   <li>{@code #exile_core:harvest/on_use}: a plant that harvests itself on use (sweet berries, Stats &amp; Power
 *       blueberries, Farmer's Delight tomatoes, cave vines). The block does the work; a tick later Core sees its stage
 *       fall (age down, or berries gone) and pays the harvest.</li>
 * </ul>
 * <p>Green Thumb (a dish's table effect, #97): breaking a ripe crop harvests it in place instead, so it replants as
 * you harvest. It also catches RightClickHarvest's break event: the crop is then harvested once, here, and paid once
 * (through this class's own break event; RightClickHarvest's is cancelled and stops).
 *
 * <p>{@link RightClickHarvestGameTest} fails on any crop neither mod covers and {@code exile/right_click_harvest.json}
 * doesn't exempt.
 */
public final class HarvestEvents {
    public static final TagKey<Block> LOWER_HALF = tag("harvest/lower_half");
    public static final TagKey<Block> ON_USE = tag("harvest/on_use");

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    /** True while {@link #harvest} posts its own break event, so Green Thumb doesn't catch it again. */
    private static boolean harvesting;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (harvesting || !(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) return;
        if (!(event.getState().getBlock() instanceof CropBlock crop) || !crop.isMaxAge(event.getState())) return;
        if (!TableEffects.has(player, TableEffects.GREEN_THUMB)) return;
        if (harvest(player, player.serverLevel(), event.getPos(), event.getState(), crop)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSecondaryUseActive()) return;
        ServerLevel level = player.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(LOWER_HALF)) {
            BlockState above = level.getBlockState(pos.above());
            if (above.getBlock() instanceof CropBlock crop && crop.isMaxAge(above) && harvest(player, level, pos.above(), above, crop)) {
                player.swing(InteractionHand.MAIN_HAND, true);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        } else if (state.is(ON_USE)) {
            MinecraftServer server = level.getServer();
            server.tell(new TickTask(server.getTickCount() + 1, () -> {
                if (!player.isRemoved() && picked(state, level.getBlockState(pos))) {
                    com.cybersicilian.exile_core.character.FlawEvents.broke(player, state, pos);
                    WorkEvents.work(player, SkillXpTable.INSTANCE.forHarvest(state));
                }
            }));
        }
    }

    /** Harvests the ripe crop at {@code pos} in place; false when a claim or protection cancels the break. */
    static boolean harvest(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState ripe, CropBlock crop) {
        harvesting = true;
        try {
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, ripe, player)).isCanceled()) return false;
        } finally {
            harvesting = false;
        }
        List<ItemStack> drops = Block.getDrops(ripe, level, pos, null, player, player.getMainHandItem());
        ItemStack seed = crop.getCloneItemStack(level, pos, ripe);
        boolean replant = reserveSeed(drops, seed);
        if (replant) {
            level.setBlock(pos, crop.getStateForAge(0), Block.UPDATE_ALL);
            ExileHints.fire(player, "exile_core:replant", BuiltInRegistries.BLOCK.getKey(crop).toString());
        }
        else level.destroyBlock(pos, false, player);
        for (ItemStack d : drops) if (!d.isEmpty()) Block.popResource(level, pos, d);
        level.playSound(null, pos, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1f, 1f);
        return true;
    }

    /** Pay from the first matching stack, the child selected by the crop loot modifier. */
    public static boolean reserveSeed(List<ItemStack> drops, ItemStack seed) {
        if (seed.isEmpty()) return false;
        for (ItemStack d : drops) {
            if (d.isEmpty() || !ItemStack.isSameItem(d, seed)) continue;
            d.shrink(1);
            return true;
        }
        return false;
    }

    /** A plant with a growth stage ({@code age}): the kind right-click harvest resets in place. */
    static boolean aged(BlockState state) {
        for (Property<?> p : state.getProperties()) if (p instanceof IntegerProperty && "age".equals(p.getName())) return true;
        return false;
    }

    /** True when the same block lost its harvest: its age fell or its berries went. Growth (bone meal) never counts. */
    static boolean picked(BlockState before, BlockState after) {
        if (!after.is(before.getBlock())) return false;
        for (Property<?> p : before.getProperties()) {
            if (p instanceof IntegerProperty age && "age".equals(p.getName()) && after.getValue(age) < before.getValue(age)) return true;
            if (p instanceof BooleanProperty b && "berries".equals(p.getName()) && before.getValue(b) && !after.getValue(b)) return true;
        }
        return false;
    }
}
