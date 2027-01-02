package rearth.oritech.block.behavior;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import rearth.oritech.api.energy.EnergyApi;
import rearth.oritech.api.laser.BeamSinks;
import rearth.oritech.api.energy.containers.DynamicEnergyStorage;
import rearth.oritech.block.blocks.interaction.LaserArmBlock;
import rearth.oritech.block.entity.interaction.DestroyerBlockEntity;
import rearth.oritech.block.entity.interaction.LaserArmBlockEntity;
import rearth.oritech.block.entity.processing.AtomicForgeBlockEntity;
import rearth.oritech.block.entity.storage.UnstableContainerBlockEntity;
import rearth.oritech.client.init.ParticleContent;
import rearth.oritech.init.BlockContent;
import rearth.oritech.init.TagContent;

public class LaserArmBlockBehavior {
    static private LaserArmBlockBehavior noop;
    static private LaserArmBlockBehavior transferPowerBehavior;
    static private LaserArmBlockBehavior energizeBuddingBehavior;
    
    /**
     * Perform laser behavior on block
     */
    public boolean fireAtBlock(Level world, LaserArmBlockEntity laserEntity, Block block, BlockPos blockPos, BlockState blockState, BlockEntity blockEntity) {
        if (laserEntity.hasCropFilterAddon && DestroyerBlockEntity.isImmatureCrop(blockState, world, blockPos))
            return false;
        
        // Pack change 13 (#1104): a beam powers only laser blocks. Any other block, energy store or not, it cuts.
        if (blockState.is(TagContent.LASER_POWERED))
            return power(world, blockPos, blockState, blockEntity, laserEntity.energyRequiredToFire(), laserEntity.getBlockPos());

        // an unregistered budding block, attempt to energize it
        if (blockState.is(TagContent.LASER_ACCELERATED))
            return energizeBuddingBehavior.fireAtBlock(world, laserEntity, block, blockPos, blockState, blockEntity);
        
        // passes through, stop targetting this block
        if (blockState.is(TagContent.LASER_PASSTHROUGH))
            return false;
        
        laserEntity.addBlockBreakProgress(laserEntity.energyRequiredToFire());
        if (laserEntity.getBlockBreakProgress() >= laserEntity.getTargetBlockEnergyNeeded())
            laserEntity.finishBlockBreaking(blockPos, blockState);
        return true;
    }
    
    /** Shared terminal for an arm or a paid optical outlet. Only arms have an emitter store. */
    public static boolean power(Level world, BlockPos blockPos, BlockState blockState, BlockEntity blockEntity,
                                long transferCapacity, BlockPos emitter) {
        if (transferCapacity <= 0) return false;
        if (blockEntity instanceof rearth.oritech.block.entity.laser.LaserReceiverBlockEntity receiver)
            receiver.arrive(world.getGameTime());
        var storageCandidate = EnergyApi.BLOCK.find(world, blockPos, blockState, blockEntity, null);
        if (storageCandidate == null && blockEntity instanceof EnergyApi.BlockProvider provider)
            storageCandidate = provider.getEnergyStorage(null);
        if (storageCandidate == null)
            return BeamSinks.deliver(blockEntity, transferCapacity, emitter) > 0;

        if (blockEntity instanceof UnstableContainerBlockEntity unstableContainerBlockEntity)
            storageCandidate = unstableContainerBlockEntity.laserInputStorage;
        var insertAmount = storageCandidate.getCapacity() - storageCandidate.getAmount();
        if (insertAmount <= 0 || storageCandidate.getCapacity() <= 1)
            return false;
        // Offer the whole pulse. The store limits its own intake *after* conversion:
        // one free electrical unit in a receiver needs two beam units at 75%.
        if (storageCandidate instanceof DynamicEnergyStorage dynamicStorage) {
            var inserted = dynamicStorage.insertIgnoringLimit(transferCapacity, true);
            if (inserted > 0 && inserted <= transferCapacity) {
                dynamicStorage.insertIgnoringLimit(transferCapacity, false);
                dynamicStorage.update();
                if (blockEntity instanceof AtomicForgeBlockEntity atomicForgeBlock)
                    atomicForgeBlock.lastWorkedAt = world.getGameTime();
                return true;
            }
            return false;
        } else {
            var inserted = storageCandidate.insert(transferCapacity, true);
            if (inserted > 0 && inserted <= transferCapacity) {
                storageCandidate.insert(transferCapacity, false);
                storageCandidate.update();
                return true;
            }
            return false;
        }
    }

    public static void registerDefaults() {
        noop = new LaserArmBlockBehavior() {
            @Override
            public boolean fireAtBlock(Level world, LaserArmBlockEntity laserEntity, Block block, BlockPos blockPos, BlockState blockState, BlockEntity blockEntity) {
                // don't do anything, and don't keep targetting this block
                return false;
            }
        };
        LaserArmBlock.registerBlockBehavior(Blocks.TARGET, noop);
        LaserArmBlock.registerBlockBehavior(Blocks.BEDROCK, noop);
        
        transferPowerBehavior = new LaserArmBlockBehavior() {
            @Override
            public boolean fireAtBlock(Level world, LaserArmBlockEntity laserEntity, Block block, BlockPos blockPos, BlockState blockState, BlockEntity blockEntity) {
                return power(world, blockPos, blockState, blockEntity, laserEntity.energyRequiredToFire(), laserEntity.getBlockPos());
            }
        };
        LaserArmBlock.registerBlockBehavior(BlockContent.ATOMIC_FORGE_BLOCK, transferPowerBehavior);
        LaserArmBlock.registerBlockBehavior(BlockContent.DEEP_DRILL_BLOCK, transferPowerBehavior);
        LaserArmBlock.registerBlockBehavior(BlockContent.ENCHANTMENT_CATALYST_BLOCK, transferPowerBehavior);
        
        energizeBuddingBehavior = new LaserArmBlockBehavior() {
            @Override
            public boolean fireAtBlock(Level world, LaserArmBlockEntity laserEntity, Block block, BlockPos blockPos, BlockState blockState, BlockEntity blockEntity) {
                
                if (world.getGameTime() % 40 == 0) {    // periodically reset target
                    return false;
                }
                if (blockState.isAir() || !blockState.getFluidState().isEmpty()) return false;
                
                blockState.randomTick((ServerLevel) world, blockPos, world.random);
                ParticleContent.Accelerating(world, Vec3.atLowerCornerOf(blockPos));
                
                return true;
            }
        };
        
        LaserArmBlock.registerBlockBehavior(Blocks.BUDDING_AMETHYST, energizeBuddingBehavior);
    }
}
