package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.Recurrence;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The four chargers on the Stellar Cannon's crown (#1962). Exile Wilderness lays each as a plinth, a polished pillar
 * and a copper cap with a lodestone cradle in it ({@code CannonBarrel.chargers}); this makes them work, with no block
 * of its own, so worlds generated before it are charged the same way.
 * <ul>
 *   <li><b>Wake:</b> star matter or a pulse drawn while seating a key wakes the cradle; a light rises on each of the four grates at its foot.</li>
 *   <li><b>Load:</b> a Reach key used on a woken cradle is set in it; a light stands on the cradle. Sneak with an
 *       empty hand to take it back out. Four different keys in the four chargers charge the gun.</li>
 *   <li><b>The Starseed:</b> once the Archon has fallen, a Starseed used on a woken, empty cradle is taken and the
 *       Recurrence begins ({@link Recurrence#loadStarseed}, #1114).</li>
 * </ul>
 * Hint trigger {@value #HINT}, subjects {@code wake}, the key's word ({@code motion}, ...), {@code charged} and
 * {@code starseed}.
 */
public final class CannonChargers {
    public static final String HINT = "exile_frontier:cannon";
    /** The structure the chargers must stand in. */
    public static final ResourceKey<Structure> STELLAR_CANNON = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath("exile_wilderness", "stellar_cannon"));
    /** How far apart the crown's chargers can be: radius 19 on the diagonals, so 38 across. */
    public static final int REACH = 40;

    private CannonChargers() {
    }

    /** A charger's cradle by its shape: a lodestone on polished deepslate, chiseled copper on either side. */
    public static boolean isCradle(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.LODESTONE)
                && level.getBlockState(pos.below()).is(Blocks.POLISHED_DEEPSLATE)
                && level.getBlockState(pos.east()).is(Blocks.WAXED_OXIDIZED_CHISELED_COPPER)
                && level.getBlockState(pos.west()).is(Blocks.WAXED_OXIDIZED_CHISELED_COPPER);
    }

    /** Whether a position is within the Stellar Cannon. */
    public static boolean inCannon(ServerLevel level, BlockPos pos) {
        Optional<Structure> cannon = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOptional(STELLAR_CANNON);
        return cannon.isPresent() && level.structureManager().getStructureAt(pos, cannon.get()).isValid();
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer player)) return;
        BlockPos pos = e.getPos();
        if (!isCradle(level, pos) || !inCannon(level, pos)) return;
        InteractionResult r = CannonTrials.get(level.getServer()).use(level, player, pos, e.getFace(), e.getItemStack());
        if (r == InteractionResult.PASS) r = use(level, player, pos, e.getItemStack());
        if (r != InteractionResult.PASS) {
            e.setCanceled(true);
            e.setCancellationResult(r);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !e.getState().is(Blocks.LODESTONE)) return;
        if (level.dimension() != Level.OVERWORLD || e.isCanceled()) return;
        CannonTrials.get(level.getServer()).broken(level, e.getPos());
        CannonData.get(level.getServer()).forget(e.getPos())
                .ifPresent(k -> Block.popResource(level, e.getPos(), keyStack(k)));
    }

    /** Explicit sneak-use only. Leave weak outputs untouched and never load a neighboring chunk. */
    private static boolean drawPulse(ServerLevel level, ServerPlayer player, BlockPos cradle, CannonData data) {
        final int pulse = 1024;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos at = cradle.relative(side);
            if (!level.isLoaded(at) || !level.mayInteract(player, at)) continue;
            var supply = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, side.getOpposite());
            if (supply == null || !supply.canExtract() || supply.extractEnergy(pulse, true) != pulse) continue;
            if (supply.extractEnergy(pulse, false) != pulse || !data.wake(cradle)) return false;
            announceWake(level, player, cradle);
            return true;
        }
        return false;
    }

    private static void announceWake(ServerLevel level, ServerPlayer player, BlockPos cradle) {
        lightGrates(level, cradle);
        level.playSound(null, cradle, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.4F);
        level.sendParticles(ParticleTypes.END_ROD, cradle.getX() + 0.5, cradle.getY() + 1.2, cradle.getZ() + 0.5,
                40, 0.6, 0.6, 0.6, 0.05);
        Cue.done(level, cradle);
        ExileHints.fire(player, HINT, "wake");
    }

    /** A player uses a held stack on a cradle that is already known to be a charger. PASS when it means nothing here. */
    public static InteractionResult use(ServerLevel level, ServerPlayer player, BlockPos cradle, ItemStack held) {
        CannonData data = CannonData.get(level.getServer());
        if (held.is(CannonRegistry.STAR_MATTER)) {
            if (!data.wake(cradle)) {
                Cue.no(player, cradle, Why.DONE);
                return InteractionResult.SUCCESS;
            }
            held.consume(1, player);
            announceWake(level, player, cradle);
            return InteractionResult.SUCCESS;
        }
        if (Recurrence.isStarseed(held)) {
            // After the Archon the slot that held a key takes the Starseed, and the Recurrence begins (#1114).
            return Recurrence.loadStarseed(level, player, cradle, held);
        }
        Optional<CannonKey> key = CannonKey.of(held);
        if (key.isPresent()) {
            CannonData.Charger c = data.charger(cradle);
            if (!c.awake() && !(player.isShiftKeyDown() && drawPulse(level, player, cradle, data))) {
                Cue.want(player, cradle, Cue.of(CannonRegistry.STAR_MATTER));
                return InteractionResult.SUCCESS;
            }
            if (!data.load(cradle, key.get())) {
                Cue.no(player, cradle, Why.FULL);
                return InteractionResult.SUCCESS;
            }
            held.consume(1, player);
            setLight(level, cradle.above(), true);
            level.playSound(null, cradle, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.0F, 0.8F);
            ExileHints.fire(player, HINT, key.get().word());
            if (CannonData.keys(data.loadedNear(cradle, REACH)).size() == CannonKey.values().length) {
                Cue.done(level, cradle);
                ExileHints.fire(player, HINT, "charged");
            } else {
                Cue.took(level, cradle);
            }
            return InteractionResult.SUCCESS;
        }
        if (held.isEmpty() && player.isShiftKeyDown()) {
            Optional<CannonKey> out = data.unload(cradle);
            if (out.isEmpty()) return InteractionResult.PASS;
            setLight(level, cradle.above(), false);
            if (!player.getInventory().add(keyStack(out.get()))) {
                Block.popResource(level, cradle.above(), keyStack(out.get()));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    static ItemStack keyStack(CannonKey k) {
        return new ItemStack(CannonRegistry.KEYS.get(k).get());
    }

    /** The four grates at the charger's foot sit four below the cradle, two out on each diagonal. */
    private static void lightGrates(ServerLevel level, BlockPos cradle) {
        for (int dx = -2; dx <= 2; dx += 4) {
            for (int dz = -2; dz <= 2; dz += 4) {
                setLight(level, cradle.offset(dx, -3, dz), true);
            }
        }
    }

    private static void setLight(ServerLevel level, BlockPos at, boolean on) {
        if (on && level.getBlockState(at).isAir()) {
            level.setBlockAndUpdate(at, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
        } else if (!on && level.getBlockState(at).is(Blocks.END_ROD)) {
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        }
    }
}
