package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.carry.Carrying;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.data.SkillXpTable;
import com.cybersicilian.exile_core.hints.ExileHints;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Work spends calories and earns skill XP. Eating, living and the hunger gauge moved to the food system
 * ({@code com.cybersicilian.exile_core.food.FoodEvents}).
 *
 * <p>RightClickHarvest (4.7.2, NeoForge) posts a {@code BlockEvent.BreakEvent} for the ripe crop before every
 * right-click harvest (for claim mods), so a right-click harvest pays Farming XP and calories here exactly like
 * breaking the crop (#101). Listening at the lowest priority means a break or harvest that a claim mod cancels pays
 * nothing. It posts that break before its place check, so a crop's break (a block with an {@code age}) pays once the
 * click has run and the crop really changed: a harvest the place check refused pays nothing. Its place event names the
 * ripe crop still standing, which is no placement, so it never marks the crop as player-placed ({@link #onPlace}).
 *
 * <p>Picking pays too: right-clicking a block in a state its {@code "use"} entry names (fruit on Fruits Delight's
 * leaves, a ripe berry bush) pays once the click has run and the block's state has changed, so a click that did
 * nothing (a placed leaf, a sneak with an item in hand, a claim mod's refusal) pays nothing.
 */
public final class WorkEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) return;
        if (Carrying.moving(player)) return; // a lift, not a break (#298)
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos().immutable();
        BlockState state = event.getState();
        if (!HarvestEvents.aged(state)) {
            broke(player, level, pos, state);
            return;
        }
        boolean watered = com.cybersicilian.exile_core.world.FieldWater.wateredHarvest(level, pos, state);
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (player.isRemoved()) return;
            BlockState after = level.getBlockState(pos);
            if (after == state) return;
            broke(player, level, pos, state);
            if (watered) HandActs.fieldHarvested(player);
            // RightClickHarvest, Green Thumb and rice stalks all post this break. Count only a successful
            // reset, once. Pass the ripe state so block tags and literal crop IDs both work.
            if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)
                    && after.is(crop) && crop.getAge(after) == 0) {
                ExileHints.fire(player, "exile_core:replant", state);
            }
        }));
    }

    private static void broke(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        com.cybersicilian.exile_core.character.FlawEvents.broke(player, state, pos);
        SkillXpTable.Award a = SkillXpTable.INSTANCE.forBlock(state);
        if (a != null && PlacedBlocks.takeBack(level, pos, state)) {
            ExileXp.of(player).calories().drain(a.calories()); // set down by a player: the work, not the XP (#81)
            return;
        }
        work(player, a);
    }

    /**
     * A block a player (or a deployer) set down pays no work XP when broken again ({@link PlacedBlocks}). An event
     * whose block was already standing there (RightClickHarvest's permission check on a ripe crop) places nothing.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof Player)) return;
        if (event.getBlockSnapshot().getState() == event.getPlacedBlock()) return;
        if (event.getLevel() instanceof ServerLevel level) PlacedBlocks.placed(level, event.getPos(), event.getPlacedBlock());
    }

    /** The one work path: calories always, skill XP when the table names the block (also {@link HarvestEvents}). */
    static void work(ServerPlayer player, SkillXpTable.Award a) {
        PlayerData data = ExileXp.of(player);
        data.calories().drain(a == null ? SkillXpTable.BASE_WORK_CALORIES : a.calories());
        if (a != null) a.pay(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos().immutable();
        BlockState before = level.getBlockState(pos);
        SkillXpTable.Use use = SkillXpTable.INSTANCE.forUse(before);
        if (use == null) return;
        // A brushable block pays when the find comes out (BrushFindMixin, #1478), never for a click on it.
        if (before.getBlock() instanceof net.minecraft.world.level.block.BrushableBlock) return;
        // the click runs after this event; tell() queues the check until the packet that carried it is done
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (player.isRemoved() || level.getBlockState(pos) == before) return;
            ExileXp.of(player).calories().drain(use.award().calories());
            use.award().pay(player);
        }));
    }
}
