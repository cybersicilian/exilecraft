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
import net.minecraft.world.level.block.BonemealableBlock;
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
 * one comes back. Amendments (night soil, bone meal, bone ash, potash, saltpeter, ammonia, Create: Biomass's mechanical
 * fertilizer) put nutrients back when spread on the soil or on a crop standing on it. Each soil also has a pH (#979):
 * lime raises it, acid rain lowers it, it drifts back to the soil's own, and a crop below its {@code ph_min} slows
 * ({@link SoilTable#phOdds}). Dynamic Trees' rooty soil reads and drains the same nutrients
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

    /** The soil's pH now (#979), drifted back toward its own since last set. */
    public static double ph(ServerLevel level, BlockPos pos, SoilTable.Soil soil) {
        SoilData.StoredPh stored = SoilData.get(level).ph(pos);
        if (stored == null) return soil.ph();
        double step = Math.max(0, level.getGameTime() - stored.tick()) / DAY * soil.phRecovery();
        return stored.ph() < soil.ph() ? Math.min(soil.ph(), stored.ph() + step) : Math.max(soil.ph(), stored.ph() - step);
    }

    /** Sets the soil's pH, kept within the table's bounds; a soil back at its own pH is forgotten. */
    public static void setPh(ServerLevel level, BlockPos pos, SoilTable.Soil soil, double ph) {
        double v = Math.clamp(ph, SoilTable.PH_LOW, SoilTable.PH_HIGH);
        SoilData data = SoilData.get(level);
        if (Math.abs(v - soil.ph()) < 0.005) data.forgetPh(pos);
        else data.putPh(pos, v, level.getGameTime());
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

    /**
     * The odds a growth stage of {@code crop} goes ahead on the soil at {@code pos}: its limiting nutrient against the
     * soil's comfort level (#2604) times its pH (#979); 1 where the table names no soil. Crops roll it each stage; the
     * seed drill reads it before it sows (#912).
     */
    public static double cropOdds(ServerLevel level, BlockPos pos, BlockState crop) {
        Optional<SoilTable.Soil> soil = SoilTable.INSTANCE.soil(level.getBlockState(pos));
        if (soil.isEmpty()) return 1.0;
        return nutrients(level, pos, soil.get()).growthOdds(SoilTable.INSTANCE.demand(crop), soil.get().comfortLevel())
                * SoilTable.phOdds(ph(level, pos, soil.get()), SoilTable.INSTANCE.phMin(crop));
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
        return amend(level, at, radius, add, 0);
    }

    /** As {@link #amend(ServerLevel, BlockPos, int, SoilNutrients)}, also moving each soil's pH by {@code ph} (lime, #979). */
    public static int amend(ServerLevel level, BlockPos at, int radius, SoilNutrients add, double ph) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-radius, -1, -radius), at.offset(radius, 0, radius))) {
            Optional<SoilTable.Soil> soil = SoilTable.INSTANCE.soil(level.getBlockState(p));
            if (soil.isEmpty()) continue;
            BlockPos fixed = p.immutable();
            set(level, fixed, soil.get(), nutrients(level, fixed, soil.get()).amendedBy(add));
            if (ph != 0) setPh(level, fixed, soil.get(), ph(level, fixed, soil.get()) + ph);
            n++;
        }
        return n;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPre(CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level) || e.getResult() == CropGrowEvent.Pre.Result.DO_NOT_GROW) return;
        double odds = cropOdds(level, e.getPos().below(), e.getState());
        if (odds < 1 && level.random.nextDouble() >= odds) e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    @SubscribeEvent
    public static void onPost(CropGrowEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos soil = soilUnder(level, e.getPos());
        if (soil != null) {
            SoilNutrients gives = com.cybersicilian.exile_core.skills.FarmPerks.coverCropNitrogen(
                    level, e.getPos(), e.getOriginalState(), SoilTable.INSTANCE.gives(e.getOriginalState()));
            grow(level, soil, SoilTable.INSTANCE.demand(e.getOriginalState()), gives);
        }
    }

    /**
     * An amendment spread on a soil, or on a crop standing on one: its nutrients and pH go into the soil around (a
     * deployer spreads it too). Bone meal and night soil on a crop they can grow still do their own growth afterwards,
     * and are used up by it; anywhere else (on the soil itself, a ripe crop) and for one that replaces bone meal, the
     * item is used up here and grows nothing, so one bone meal is never an endless supply of phosphorus.
     */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        ItemStack held = e.getItemStack();
        Optional<SoilTable.Amendment> a = SoilTable.INSTANCE.amendment(held);
        if (a.isEmpty()) return;
        BlockPos at = e.getPos();
        BlockState clicked = level.getBlockState(at);
        boolean onSoil = SoilTable.INSTANCE.soil(clicked).isPresent();
        BlockPos centre = onSoil ? at : soilUnder(level, at);
        if (centre == null) return;
        int amended = amend(level, centre.above(), a.get().radius(), a.get().add(), a.get().ph());
        if (amended == 0) return;
        if (!a.get().replacesBonemeal() && !onSoil && clicked.getBlock() instanceof BonemealableBlock b
                && b.isValidBonemealTarget(level, at, clicked)) return;   // its own use grows the crop and spends it
        if (!e.getEntity().getAbilities().instabuild) held.shrink(1);
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, centre.above(), 15);
        level.playSound(null, centre, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.6f, 1.1f);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) { e.addListener(SoilTable.INSTANCE); }
}
