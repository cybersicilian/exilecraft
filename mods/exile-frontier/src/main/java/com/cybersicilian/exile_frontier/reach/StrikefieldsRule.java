package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Strikefields' rule and hazard (#3299; docs/progression/acts/act-10-reaches.md § The four):
 * <ul>
 *   <li><b>Rule (soft):</b> current only from the sky — off-rule generators run at {@link #OFF_RULE_RATE} (1/4) in
 *       this Reach, never refused; lightning strikes caught on lightning rods inject {@link #STRIKE_FE} directly into
 *       adjacent or underlying capacitors ({@code Capabilities.EnergyStorage.BLOCK}) and can crystallize
 *       {@code exile_frontier:raw_fulgurium} on struck copper spires.</li>
 *   <li><b>Hazard:</b> strikes seek the tallest conductor; a player standing exposed without a taller lightning rod
 *       nearby draws the bolt unless grounded (the Grounding perk, a grounding band/pendant, or stormproof ward).</li>
 * </ul>
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class StrikefieldsRule {
    /** Soft gate: off-rule power/machines in the Strikefields run at a quarter rate, never refused. */
    public static final double OFF_RULE_RATE = 0.25;
    /** Energy injected into a capacitor directly beneath or beside a struck lightning rod. */
    public static final int STRIKE_FE = 50_000;
    private static final int TICK_INTERVAL = StormBank.PERIOD;
    private static final int ROD_SCAN = 24;

    private StrikefieldsRule() {}

    /** Soft rate multiplier for off-rule generators and machines in {@code level}. */
    public static double machineRate(Level level) {
        return level != null && Reach.of(level).orElse(null) == Reach.STRIKEFIELDS ? OFF_RULE_RATE : 1.0;
    }

    /** True when {@code player} carries grounding protection against Strikefields sky strikes. */
    public static boolean isGrounded(ServerPlayer player) {
        if (ExileSkills.has(player, "arcana.grounding") || ExileSkills.has(player, "grounding.rubber_soles")
                || com.cybersicilian.exile_core.body.Grounding.grounded(player)) { // a Grounding band (#3453)
            return true;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
            if (id != null && (id.getPath().contains("grounding") || id.getPath().contains("shock_pendant"))) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (Reach.of(level).orElse(null) != Reach.STRIKEFIELDS) return;
        if (level.getGameTime() % TICK_INTERVAL != 0 || level.players().isEmpty()) return;

        var struck = new java.util.HashSet<BlockPos>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            BlockPos at = player.blockPosition();
            boolean thunder = Sky.source(level).storms(level, at, 0).stream()
                    .anyMatch(storm -> storm.kind().soaks() && storm.covers(player.getX(), player.getZ()));
            if (!thunder) continue;
            var rods = new java.util.ArrayList<BlockPos>();
            BlockPos rod = tallestRodNear(level, at, ROD_SCAN, rods);
            if (rod != null && (rod.getY() >= player.getEyeY() || !level.canSeeSky(at))) {
                if (struck.add(rod)) {
                    strikeRod(level, rod);
                    strikeField(level, rod, rods, struck);
                }
                continue;
            }
            // No lightning rod in range: hazard seeks an exposed player as tallest conductor
            if (!level.canSeeSky(at)) continue;
            if (player.isCreative() || isGrounded(player)) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(),
                        14, 0.4, 0.6, 0.4, 0.08);
                level.playSound(null, at, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, 0.35F, 1.8F);
            } else {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(Vec3.atBottomCenterOf(at));
                    level.addFreshEntity(bolt);
                }
            }
        }
    }

    /** Strikes a lightning rod, charging adjacent capacitors and occasionally crystallizing Raw Fulgurium. */
    public static int strikeRod(ServerLevel level, BlockPos rod) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(Vec3.atBottomCenterOf(rod));
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        int injected = StormBank.collect(level, rod, STRIKE_FE);
        for (Direction d : Direction.values()) {
            if (injected >= STRIKE_FE) break;
            BlockPos neighbor = rod.relative(d);
            if (!com.cybersicilian.exile_core.world.LoadedBlockGrid.ready(level, neighbor)) continue;
            IEnergyStorage store = level.getCapability(Capabilities.EnergyStorage.BLOCK, neighbor, d.getOpposite());
            if (store == null) store = level.getCapability(Capabilities.EnergyStorage.BLOCK, neighbor, null);
            if (store != null && store.canReceive()) {
                injected += store.receiveEnergy(STRIKE_FE - injected, false);
                if (injected >= STRIKE_FE) break;
            }
        }
        // Struck copper spires crystallize Raw Fulgurium
        BlockState below = level.getBlockState(rod.below());
        if (isCopperSpire(below) && level.getRandom().nextInt(4) == 0) {
            ItemEntity drop = new ItemEntity(level, rod.getX() + 0.5, rod.getY() + 1.1, rod.getZ() + 0.5,
                    new ItemStack(ReachRegistry.RAW_FULGURIUM.get()));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, rod.getX() + 0.5, rod.getY() + 0.8, rod.getZ() + 0.5,
                20, 0.4, 0.5, 0.4, 0.08);
        return injected;
    }

    /** One storm pulse can reach each installed collector above the same Works. Ordinary rods still take one bolt. */
    private static void strikeField(ServerLevel level, BlockPos tallest, java.util.List<BlockPos> rods,
                                    java.util.Set<BlockPos> struck) {
        var master = com.cybersicilian.exile_core.multiblock.form.FormedParts.loadedMaster(level, tallest.below()).orElse(null);
        if (master == null || !ReachWorks.GROUND.matches(master) || !ReachWorks.active(master)) return;
        int remaining = ReachWorks.GROUND.tier(master) - 1;
        for (var rod : rods) {
            if (remaining == 0 || ReachWorks.state(master).getInt("fe") >= ReachWorks.GROUND.tier(master) * StormBank.CAPACITY) break;
            if (struck.contains(rod) || !level.canSeeSky(rod.above())
                    || com.cybersicilian.exile_core.multiblock.form.FormedParts.loadedMaster(level, rod.below()).orElse(null) != master) continue;
            struck.add(rod);
            strikeRod(level, rod);
            remaining--;
        }
    }

    private static BlockPos tallestRodNear(ServerLevel level, BlockPos center, int radius, java.util.List<BlockPos> rods) {
        BlockPos best = null;
        int bestY = Integer.MIN_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (!com.cybersicilian.exile_core.world.LoadedBlockGrid.ready(level, center.getX() + dx, center.getZ() + dz)) continue;
                BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        center.offset(dx, 0, dz)).below();
                if (!level.getBlockState(top).is(Blocks.LIGHTNING_ROD)) continue;
                if (top.distSqr(center) > (double) radius * radius) continue;
                rods.add(top.immutable());
                if (top.getY() > bestY) {
                    bestY = top.getY();
                    best = top.immutable();
                }
            }
        }
        return best;
    }

    private static boolean isCopperSpire(BlockState state) {
        return state.is(Blocks.COPPER_BLOCK) || state.is(Blocks.EXPOSED_COPPER)
                || state.is(Blocks.WEATHERED_COPPER) || state.is(Blocks.OXIDIZED_COPPER)
                || state.is(Blocks.CUT_COPPER) || state.is(Blocks.OXIDIZED_CUT_COPPER);
    }
}
