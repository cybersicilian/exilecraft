package com.cybersicilian.exile_core.soil;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.ExileCore;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/**
 * Soil N-P-K (#2501; the design bible's "Climate, soil and living things", #21): every field soil the
 * {@link SoilTable} names holds nitrogen, phosphorus and potassium. A crop on it grows each stage at full pace while
 * the soil holds its comfort level, with odds easing as its limiting nutrient empties below that
 * ({@link SoilNutrients#growthOdds}, #2604), and draws its demand when it grows; a surplus drains at the soil's pace;
 * left fallow the soil recovers toward its own base by game time, so a field worked every season wears out and a rested
 * one comes back. Amendments (night soil, bone meal, Create: Biomass's mechanical fertilizer) put nutrients back when
 * spread on the soil or on a crop standing on it. Dynamic Trees' rooty soil reads and drains the same nutrients
 * ({@code mixin/compat/dynamictrees/RootySoilNutrientsMixin}). Immersive Weathering's loamy, silty, sandy and earthen
 * clay farmlands each carry their own base. Server thread only.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class SoilFertility {
    private static final double DAY = 24000;

    private SoilFertility() {}

    /** The soil under {@code crop}, or null when the table names none. */
    @Nullable
    public static BlockPos soilUnder(ServerLevel level, BlockPos crop) {
        BlockPos below = crop.below();
        return SoilTable.INSTANCE.soil(level.getBlockState(below)).isPresent() ? below : null;
    }

    /** What the soil at {@code pos} holds now, recovered since last touched; empty when the table names no soil there. */
    public static Optional<SoilNutrients> nutrients(ServerLevel level, BlockPos pos) {
        return SoilTable.INSTANCE.soil(level.getBlockState(pos)).map(soil -> nutrients(level, pos, soil));
    }

    /** As {@link #nutrients(ServerLevel, BlockPos)} for a soil already looked up. */
    public static SoilNutrients nutrients(ServerLevel level, BlockPos pos, SoilTable.Soil soil) {
        SoilData.Stored stored = SoilData.get(level).get(pos);
        if (stored == null) return soil.base();
        long now = level.getGameTime();
        double days = Math.max(0, now - stored.tick()) / DAY;
        double rise = days * soil.recovery();
        return stored.nutrients().recoveredToward(soil.base(), rise, rise * soil.drainage());
    }

    /**
     * The odds a growth step drawing {@code demand} goes ahead on the soil at {@code pos} ({@link
     * SoilNutrients#growthOdds} against the soil's comfort level, #2604): 1 where the table names no soil. Dynamic Trees'
     * rooty soil rolls it each random tick (#2633).
     */
    public static double odds(ServerLevel level, BlockPos pos, SoilNutrients demand) {
        return SoilTable.INSTANCE.soil(level.getBlockState(pos))
                .map(soil -> nutrients(level, pos, soil).growthOdds(demand, soil.comfortLevel()))
                .orElse(1.0);
    }

    /** Sets the soil at {@code pos}; a soil back at its base is forgotten (it reads as base untouched). */
    public static void set(ServerLevel level, BlockPos pos, SoilTable.Soil soil, SoilNutrients n) {
        SoilData data = SoilData.get(level);
        if (n.equals(soil.base())) data.forget(pos);
        else data.put(pos, n, level.getGameTime());
    }

    /** {@code demand} drawn from the soil at {@code pos} (a crop's stage, a tree's growth); nothing if it is no soil. */
    public static void draw(ServerLevel level, BlockPos pos, SoilNutrients demand) {
        SoilTable.INSTANCE.soil(level.getBlockState(pos)).ifPresent(soil ->
                set(level, pos, soil, nutrients(level, pos, soil).depletedBy(demand)));
    }

    /**
     * A crop's growth stage on the soil at {@code pos}: {@code demand} drawn, then {@code gives} put back (a legume's
     * nitrogen, #21), as one change; nothing if it is no soil.
     */
    public static void grow(ServerLevel level, BlockPos pos, SoilNutrients demand, SoilNutrients gives) {
        SoilTable.INSTANCE.soil(level.getBlockState(pos)).ifPresent(soil ->
                set(level, pos, soil, nutrients(level, pos, soil).depletedBy(demand).amendedBy(gives)));
    }

    /** {@code add} put on every soil within {@code radius} of {@code at} (same height and one below). Returns how many. */
    public static int amend(ServerLevel level, BlockPos at, int radius, SoilNutrients add) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-radius, -1, -radius), at.offset(radius, 0, radius))) {
            Optional<SoilTable.Soil> soil = SoilTable.INSTANCE.soil(level.getBlockState(p));
            if (soil.isEmpty()) continue;
            BlockPos fixed = p.immutable();
            set(level, fixed, soil.get(), nutrients(level, fixed, soil.get()).amendedBy(add));
            n++;
        }
        return n;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPre(CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level) || e.getResult() == CropGrowEvent.Pre.Result.DO_NOT_GROW) return;
        BlockPos at = e.getPos().below();
        Optional<SoilTable.Soil> soil = SoilTable.INSTANCE.soil(level.getBlockState(at));
        if (soil.isEmpty()) return;
        SoilNutrients have = nutrients(level, at, soil.get());
        double odds = have.growthOdds(SoilTable.INSTANCE.demand(e.getState()), soil.get().comfortLevel());
        if (odds < 1 && level.random.nextDouble() >= odds) e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    @SubscribeEvent
    public static void onPost(CropGrowEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos soil = soilUnder(level, e.getPos());
        if (soil != null) grow(level, soil, SoilTable.INSTANCE.demand(e.getOriginalState()),
                SoilTable.INSTANCE.gives(e.getOriginalState()));
    }

    /**
     * An amendment spread on a soil, or on a crop standing on one: its nutrients go into the soil around (a deployer
     * spreads it too). One that replaces bone meal is used up here and grows nothing; bone meal and night soil still
     * do their own growth afterwards.
     */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        ItemStack held = e.getItemStack();
        Optional<SoilTable.Amendment> a = SoilTable.INSTANCE.amendment(held);
        if (a.isEmpty()) return;
        BlockPos at = e.getPos();
        BlockState clicked = level.getBlockState(at);
        BlockPos centre = SoilTable.INSTANCE.soil(clicked).isPresent() ? at : soilUnder(level, at);
        if (centre == null) return;
        int amended = amend(level, centre.above(), a.get().radius(), a.get().add());
        if (amended == 0 || !a.get().replacesBonemeal()) return;
        if (!e.getEntity().getAbilities().instabuild) held.shrink(1);
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, centre.above(), 15);
        level.playSound(null, centre, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.6f, 1.1f);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) { e.addListener(SoilTable.INSTANCE); }
}
