package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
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
    /** Record the lighter, never a bystander. Bow drills and vanilla ignition both signal the lit block. */
    @SubscribeEvent
    public void ignition(net.neoforged.neoforge.event.VanillaGameEvent event) {
        if (!(event.getCause() instanceof ServerPlayer player)
                || event.getVanillaEvent() != net.minecraft.world.level.gameevent.GameEvent.BLOCK_CHANGE
                        && event.getVanillaEvent() != net.minecraft.world.level.gameevent.GameEvent.BLOCK_PLACE) return;
        var level = player.serverLevel();
        var pos = net.minecraft.core.BlockPos.containing(event.getEventPosition());
        if (!level.hasChunkAt(pos)) return;
        var state = level.getBlockState(pos);
        if (Flues.lit(state)) {
            if (state.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock && Flues.chimney(player)
                    || com.cybersicilian.exile_core.skills.FeatKit.feat(player, "flue") && !level.canSeeSky(pos.above()))
                Flues.set(level.getChunkAt(pos), pos, true);
            return;
        }
        if (!(state.getBlock() instanceof CampfireBlock) || !state.getValue(CampfireBlock.LIT)
                || !(level.getBlockEntity(pos) instanceof CampfireBlockEntity fire)) return;
        var fuel = CampfireFuel.of(fire);
        if (fuel.exile$burning()) return;
        boolean vent = com.cybersicilian.exile_core.skills.BuiltWork.draws(level,pos)
                || com.cybersicilian.exile_core.skills.FeatKit.feat(player, "flue")
                && !level.canSeeSky(pos.above());
        if (fuel.exile$vented() != vent) {
            fuel.exile$setVented(vent);
            CampfireFuel.sync(level, pos, state);
        }
    }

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
            if (energy <= 0) Cue.no(sp, pos, Why.WRONG_TOOL);
            else Cue.glance(sp, pos, Cue.Gauge.FUEL, 1.0);   // already heaped full
            return;
        }
        f.exile$setFuel(FireRules.add(f.exile$fuel(), energy, max));
        FuelTable.consume(sp, held);
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6f, 0.9f);
        CampfireFuel.sync(level, pos, state);
        if (state.getValue(CampfireBlock.LIT)) state = CampfireStage.set(level, pos, state, FireRules.litStage(f.exile$fuel()));
        status(sp, state, campfire);
    }

    /**
     * A look at the fire. The burn stage is the fire itself (its model, light, flames and smoke); the fuel dial
     * shows how much is laid or left against a full heap. No text.
     */
    private static void status(ServerPlayer player, BlockState state, CampfireBlockEntity campfire) {
        int fuel = CampfireFuel.of(campfire).exile$fuel();
        Cue.glance(player, campfire.getBlockPos(), Cue.Gauge.FUEL, fuel / (double) Math.max(1, FuelTable.campfireMaxEnergy()));
    }
}
