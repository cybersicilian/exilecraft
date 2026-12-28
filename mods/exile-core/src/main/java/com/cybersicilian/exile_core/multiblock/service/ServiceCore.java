package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Existing cores still work in frames. A core behind an observer repeats the watched face. */
public final class ServiceCore extends Block {
    public ServiceCore(Properties properties) { super(properties); }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return 0;
        int best = 0;
        for (var side : ServiceLink.SIDES) {
            var link = ServiceLink.from(server, pos, side);
            if (link == null) continue;
            var target = link.target();
            var s = level.getBlockState(target);
            if (s.getBlock() instanceof ServiceCore) continue;
            if (s.hasAnalogOutputSignal()) best = Math.max(best, s.getAnalogOutputSignal(level, target));
            else {
                var power = level.getCapability(Capabilities.EnergyStorage.BLOCK, target, side);
                if (power != null && power.getMaxEnergyStored() > 0)
                    best = Math.max(best, (int) (15L * power.getEnergyStored() / power.getMaxEnergyStored()));
                else best = Math.max(best, 1);
            }
        }
        return Math.clamp(best, 0, 15);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer who)) return InteractionResult.SUCCESS;
        var server = who.serverLevel();
        if (ServiceBook.current().bridges().contains(ServiceLink.id(server.getBlockState(pos.above())))) {
            for (var side : ServiceLink.SIDES) {
                var link = ServiceLink.from(server, pos, side);
                if (link != null) Cue.mark(who, link.target());
            }
            who.displayClientMessage(Component.translatableWithFallback("exile_core.service.bridge", "North → South   •   West → East"), true);
            return InteractionResult.CONSUME;
        }
        if (ServiceLink.isolated(server, pos)) {
            Cue.mark(who, pos.above());
            return InteractionResult.CONSUME;
        }
        var text = Component.empty();
        boolean found = false;
        for (Direction side : ServiceLink.SIDES) {
            var link = ServiceLink.from(server, pos, side);
            if (link == null) continue;
            Cue.mark(who, link.target());
            if (found) text.append("  ·  ");
            found = true;
            text.append(Component.translatableWithFallback(link.host().getNamespace() + ".multiblock." + link.host().getPath(),
                    link.host().getPath().replace('_', ' ')));
            var module = link.module(server);
            if (module != null) text.append(" + ").append(Component.translatableWithFallback(
                    "exile_core.service." + module.name(), module.name().replace('_', ' ')));
            else {
                var options = ServiceBook.current().caps().entrySet().stream()
                        .filter(e -> e.getValue().hosts().contains(link.host()))
                        .map(e -> BuiltInRegistries.BLOCK.get(e.getKey()))
                        .filter(b -> b != Blocks.AIR).map(ItemStack::new)
                        .filter(stack -> !stack.isEmpty()).toArray(ItemStack[]::new);
                if (server.getBlockState(pos.above()).isAir()) {
                    options = java.util.Arrays.copyOf(options, options.length + 1);
                    options[options.length - 1] = new ItemStack(Blocks.LEVER);
                    Cue.want(who, pos.above(), options);
                }
                else if (!server.getBlockState(pos.above()).isAir() && !server.getBlockState(pos.above()).is(Blocks.LEVER)) Cue.no(who, pos.above(), Why.PLACE);
            }
        }
        if (!found) {
            Cue.want(who, pos.relative(hit.getDirection().getOpposite()), Blocks.OBSERVER);
            return InteractionResult.PASS;
        }
        who.displayClientMessage(text, true);
        return InteractionResult.CONSUME;
    }

    private void schedule(Level level, BlockPos pos) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, 20);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide) schedule(level, pos);
    }
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moved) {
        if (!level.isClientSide) {
            level.invalidateCapabilities(pos);
            schedule(level, pos);
        }
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean connected = false;
        for (var side : ServiceLink.SIDES) {
            var eye = pos.relative(side);
            if (level.isLoaded(eye) && level.getBlockState(eye).is(Blocks.OBSERVER)) connected = true;
        }
        level.updateNeighbourForOutputSignal(pos, this);
        if (connected) {
            ServiceTransfer.tick(level, pos);
            // An observer reports block changes but not a capability change inside an unchanged machine.
            level.invalidateCapabilities(pos);
            schedule(level, pos);
        }
    }
}
