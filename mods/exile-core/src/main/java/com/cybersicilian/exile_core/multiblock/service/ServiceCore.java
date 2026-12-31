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

/** Existing cores still work in frames. A core behind a Smart Observer repeats the watched face. */
public final class ServiceCore extends Block {
    private static final net.minecraft.world.level.block.state.properties.IntegerProperty POWER =
            net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER;

    public ServiceCore(Properties properties) {
        super(properties.lightLevel(s -> s.getValue(POWER) / 2));
        registerDefaultState(stateDefinition.any().setValue(POWER, 0));
    }

    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWER);
    }

    @Override protected boolean isSignalSource(BlockState state) { return state.getValue(POWER) > 0; }
    @Override protected int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(POWER);
    }

    /** Draw over the observer casing. A short single, double or triple stitch also reads without colour. */
    static void trace(ServerLevel level, ServiceLink link, boolean inward) {
        int count = ServiceLink.tier(level, link.core()).units();
        var side = link.side();
        var eye = link.target().relative(side);
        double height = level.getBlockState(eye.above()).isAir() ? 2.02 : 1.06;
        for (int i = 0; i < count; i++) {
            double offset = .23 * (i - (count - 1) * .5);
            double v = inward ? .055 : -.055;
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                    eye.getX() + .5 + offset * side.getStepZ(), eye.getY() + height,
                    eye.getZ() + .5 + offset * side.getStepX(), 0, side.getStepX() * v, .006, side.getStepZ() * v, 1);
        }
    }

    private static String grade(ServerLevel level, BlockPos pos) {
        return "I".repeat(ServiceLink.tier(level, pos).units()) + "  ";
    }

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

    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (hand == net.minecraft.world.InteractionHand.MAIN_HAND && !stack.isEmpty()
                && (stack.is(net.minecraft.world.item.Items.BOOK) || player.getOffhandItem().is(net.minecraft.world.item.Items.BOOK))) {
            if (player instanceof ServerPlayer server) RouteWork.use(server, pos, stack);
            return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer who)) return InteractionResult.SUCCESS;
        var server = who.serverLevel();
        if (ServiceBook.current().bridges().contains(ServiceLink.id(server.getBlockState(pos.above())))) {
            for (var side : ServiceLink.SIDES) {
                var link = ServiceLink.from(server, pos, side);
                if (link != null) { Cue.mark(who, link.target()); trace(server, link, true); }
            }
            who.displayClientMessage(Component.translatableWithFallback("exile_core.service.bridge", grade(server, pos) + "North → South   •   West → East"), true);
            return InteractionResult.CONSUME;
        }
        if (ServiceLink.isolated(server, pos)) {
            Cue.mark(who, pos.above());
            return InteractionResult.CONSUME;
        }
        var text = Component.literal(grade(server, pos));
        boolean found = false;
        for (Direction side : ServiceLink.SIDES) {
            var link = ServiceLink.from(server, pos, side);
            if (link == null) continue;
            Cue.mark(who, link.target());
            trace(server, link, true);
            if (found) text.append("  ·  ");
            found = true;
            var module = link.module(server);
            var plan = module == null ? null : ServiceYards.plan(link,module);
            if (plan != null && YardReadout.show(who,link,module,plan,text)) continue;
            text.append(Component.translatableWithFallback(link.host().getNamespace() + ".multiblock." + link.host().getPath(),
                    link.host().getPath().replace('_', ' ')));
            if (module != null) text.append(" + ").append(Component.translatableWithFallback(
                    "exile_core.service." + module.name(), module.name().replace('_', ' ')));
            if (module != null) {
                long service = ServiceBoost.remaining(server, link, module);
                if (service > 0) text.append(" ↑ +1 · " + ((service + 19) / 20) + "s");
            } else {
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
            ServiceEye.ingredient().ifPresent(eye -> Cue.want(who, pos.relative(hit.getDirection().getOpposite()), eye));
            return InteractionResult.PASS;
        }
        who.displayClientMessage(text, true);
        return InteractionResult.CONSUME;
    }

    static boolean signalMatches(ServerLevel level, BlockPos core, boolean clearNight) {
        return level.getBlockState(core).getValue(POWER) == (clearNight ? 15 : 0);
    }

    static void refreshSky(ServerLevel level, BlockPos core) {
        var state = level.getBlockState(core);
        if (!(state.getBlock() instanceof ServiceCore)) return;
        int signal = 0;
        for (var side : ServiceLink.SIDES) {
            var link = ServiceLink.from(level, core, side);
            if (link != null && link.module(level) != null)
                signal = Math.max(signal, ServiceWork.nightSignal(level, link));
        }
        if (signal != state.getValue(POWER)) level.setBlockAndUpdate(core, state.setValue(POWER, signal));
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
        int signal = 0;
        ServiceLink first = null;
        boolean shared = false;
        for (var side : ServiceLink.SIDES) {
            var eye = pos.relative(side.getOpposite());
            if (!level.isLoaded(eye) || !ServiceEye.isEye(level.getBlockState(eye))) continue;
            connected = true;
            var link = ServiceLink.from(level, pos, side);
            if (link == null) continue;
            var module = link.module(level);
            if (module == null) continue;
            long phase = level.getGameTime() / 20 + pos.asLong();
            if ((phase & 1) == 0) {
                var yard = ServiceYards.plan(link, module);
                if (yard != null) yard.signal(level, link, phase / 2);
            }
            signal = Math.max(signal, ServiceWork.nightSignal(level, link));
            if (first == null) first = link;
            else if (Math.floorMod(level.getGameTime() / 20 + pos.asLong(), 4) == 0) {
                if (!shared) trace(level, first, false);
                shared = true;
                trace(level, link, false);
            }
        }
        if (signal != state.getValue(POWER)) level.setBlockAndUpdate(pos, state.setValue(POWER, signal));
        level.updateNeighbourForOutputSignal(pos, this);
        if (connected) {
            ServiceTransfer.tick(level, pos);
            // An observer reports block changes but not a capability change inside an unchanged machine.
            level.invalidateCapabilities(pos);
            schedule(level, pos);
        }
    }
}
