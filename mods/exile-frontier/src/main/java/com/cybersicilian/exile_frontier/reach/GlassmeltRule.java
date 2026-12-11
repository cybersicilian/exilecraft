package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Glassmelt's rule and heat hazard (#3301; docs/progression/acts/act-10-reaches.md § The four):
 * <ul>
 *   <li><b>Rule (soft):</b> heat is free, cooling is the cost — every furnace in the Glassmelt runs off the ground's
 *       heat even with an empty fuel slot; off-rule uncooled machines run at {@link #OFF_RULE_RATE} (1/4), never
 *       refused, and restore full rate when cooled by water, ice or snow within {@link #COOL_RADIUS} blocks.</li>
 *   <li><b>Hazard:</b> ambient kiln heat strains bodies (alongside Core's {@code BodyTemperature}, reading biome
 *       temperature 2.0) unless cooled by water/ice or Fire Resistance.</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class GlassmeltRule {
    /** Soft gate: uncooled off-rule machines in the Glassmelt run at a quarter rate, never refused. */
    public static final double OFF_RULE_RATE = 0.25;
    public static final int COOL_RADIUS = 3;
    private static final int FURNACE_SCAN = 16;
    private static final int TICK_INTERVAL = 40;

    private GlassmeltRule() {}

    /** Soft rate multiplier for machines in {@code level} (full rate when cooled in the Glassmelt). */
    public static double machineRate(Level level, BlockPos pos) {
        if (level == null || Reach.of(level).orElse(null) != Reach.GLASSMELT) return 1.0;
        return (level instanceof ServerLevel sl && isCooled(sl, pos)) ? 1.0 : OFF_RULE_RATE;
    }

    /** True when water, ice or snow stands within {@link #COOL_RADIUS} blocks of {@code pos}. */
    public static boolean isCooled(ServerLevel level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(
                pos.offset(-COOL_RADIUS, -1, -COOL_RADIUS),
                pos.offset(COOL_RADIUS, 2, COOL_RADIUS))) {
            BlockState st = level.getBlockState(p);
            if (st.is(Blocks.WATER) || st.is(Blocks.ICE) || st.is(Blocks.PACKED_ICE)
                    || st.is(Blocks.BLUE_ICE) || st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.POWDER_SNOW)) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (Reach.of(level).orElse(null) != Reach.GLASSMELT) return;
        if (level.getGameTime() % TICK_INTERVAL != 0 || level.players().isEmpty()) return;

        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            BlockPos center = player.blockPosition();

            // Free furnace heat off the Glassmelt's ground
            for (BlockPos p : BlockPos.betweenClosed(
                    center.offset(-FURNACE_SCAN, -4, -FURNACE_SCAN),
                    center.offset(FURNACE_SCAN, 4, FURNACE_SCAN))) {
                if (level.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity furnace
                        && !furnace.getItem(0).isEmpty() && furnace.getItem(1).isEmpty()) {
                    keepFurnaceLit(level, furnace);
                }
            }

            // Ambient kiln heat hazard unless cooled or warded
            if (!player.isCreative() && !player.hasEffect(MobEffects.FIRE_RESISTANCE)
                    && !player.isInWaterOrRain() && !isCooled(level, center)) {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, true, false));
                level.sendParticles(ParticleTypes.ASH, player.getX(), player.getY() + 1.0, player.getZ(),
                        8, 0.4, 0.5, 0.4, 0.01);
            }
        }
    }

    /** Fuels an empty-fuel-slot furnace in the Glassmelt off the ground's ambient heat. */
    public static void keepFurnaceLit(ServerLevel level, AbstractFurnaceBlockEntity furnace) {
        CompoundTag nbt = furnace.saveWithoutMetadata(level.registryAccess());
        if (nbt.getShort("BurnTime") < 60) {
            nbt.putShort("BurnTime", (short) 200);
            furnace.loadWithComponents(nbt, level.registryAccess());
            furnace.setChanged();
        }
    }
}
