package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.fire.FuelTable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Feeding a campfire: use anything that burns on it (not sneaking; sneak to place a log beside it) and its energy goes
 * into the store ({@link CampfireFuel}). Food that cooks on the campfire still goes on the grill. An empty hand reads
 * the fire's stage ({@link CampfireStage}) and how long it has left. Both sides decide from synced data (burn times,
 * tags), so the client doesn't place the log; the server does the work.
 */
public final class CampfireFuelEvents {
    @SubscribeEvent
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        Player player = e.getEntity();
        if (player.isSecondaryUseActive()) return;
        Level level = e.getLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.CAMPFIRES) || !(level.getBlockEntity(pos) instanceof CampfireBlockEntity campfire)) return;
        ItemStack held = e.getItemStack();
        if (held.isEmpty()) {
            if (e.getHand() == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) status(sp, state, campfire);
            return;
        }
        if (!FuelTable.burnable(held) || campfire.getCookableRecipe(held).isPresent()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(player instanceof ServerPlayer sp)) return;
        CampfireFuel f = CampfireFuel.of(campfire);
        int energy = FuelTable.energy(held), max = FuelTable.campfireMaxEnergy();
        if (!FireRules.accepts(f.exile$fuel(), energy, max)) {
            sp.displayClientMessage(Component.translatable(energy <= 0
                    ? "exile_core.campfire.wont_burn" : "exile_core.campfire.full"), true);
            return;
        }
        f.exile$setFuel(FireRules.add(f.exile$fuel(), energy, max));
        FuelTable.consume(sp, held);
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6f, 0.9f);
        CampfireFuel.sync(level, pos, state);
        if (state.getValue(CampfireBlock.LIT)) state = CampfireStage.set(level, pos, state, FireRules.litStage(f.exile$fuel()));
        status(sp, state, campfire);
    }

    /** The stage, then the fuel: "Low embers: about 40 s left. Feed it" (lit) or "Doused: about 2 min of fuel laid" (cold). */
    private static void status(ServerPlayer player, BlockState state, CampfireBlockEntity campfire) {
        int fuel = CampfireFuel.of(campfire).exile$fuel();
        boolean lit = state.getValue(CampfireBlock.LIT);
        int seconds = FireRules.secondsLeft(fuel, FuelTable.campfireTicksPerUnit());
        String key;
        Object amount;
        if (fuel <= 0) {
            key = lit ? "exile_core.campfire.fuel_dying" : "exile_core.campfire.fuel_none";
            amount = 0;
        } else if (seconds < 60) {
            key = lit ? "exile_core.campfire.fuel_seconds" : "exile_core.campfire.laid_seconds";
            amount = seconds;
        } else {
            key = lit ? "exile_core.campfire.fuel_minutes" : "exile_core.campfire.laid_minutes";
            amount = Math.round(seconds / 60f);
        }
        Component stage = CampfireStage.name(CampfireStage.current(state, fuel));
        player.displayClientMessage(Component.translatable("exile_core.campfire.status", stage,
                Component.translatable(key, amount)), true);
    }
}
