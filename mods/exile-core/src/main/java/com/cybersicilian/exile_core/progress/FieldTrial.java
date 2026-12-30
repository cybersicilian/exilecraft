package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.crafting.RoleMaterials;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Watch one marked location while its witness is present. Never search for nearby terrain. */
final class FieldTrial {
    private static final Map<ServerPlayer, FieldTrial> ACTIVE = new HashMap<>();
    private final ServerLevel level;
    private final BlockPos pos;
    private final boolean quiet;
    private long finish = -1;

    private FieldTrial(ServerPlayer p, BlockPos pos, boolean quiet) {
        level = p.serverLevel();
        this.pos = pos.immutable();
        this.quiet = quiet;
    }

    static void init(IEventBus bus) {
        bus.addListener(FieldTrial::mark);
        bus.addListener(FieldTrial::tick);
        bus.addListener(EventPriority.LOWEST, FieldTrial::work);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> ACTIVE.remove(e.getEntity()));
        bus.addListener((ServerStoppedEvent e) -> ACTIVE.clear());
    }

    private static boolean silent(BlockState state) {
        return state.is(Blocks.SCULK_SHRIEKER) && state.getValue(SculkShriekerBlock.CAN_SUMMON)
                && !state.getValue(SculkShriekerBlock.SHRIEKING);
    }

    private static void mark(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isSpectator() || p instanceof FakePlayer
                || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !RoleMaterials.writingSurface(e.getItemStack())
                || !p.mayBuild() || !p.serverLevel().mayInteract(p, e.getPos())) return;
        var level = p.serverLevel();
        var pos = e.getPos();
        var state = level.getBlockState(pos);
        if (state.is(Blocks.SCULK_SHRIEKER) && Acts.of(p) >= 6) {
            if (silent(state)) {
                ACTIVE.put(p, new FieldTrial(p, pos, true));
                WorkshopTrial.say(p, "listen");
            } else WorkshopTrial.say(p, "wild");
        } else if (state.is(Blocks.FARMLAND) && Acts.of(p) >= 1) {
            if (state.getValue(FarmBlock.MOISTURE) > 0 && level.getBlockState(pos.above()).is(BlockTags.CROPS))
                WorkEvidence.nearby(level, pos, "water");
            else WorkshopTrial.say(p, "irrigate");
        } else if (e.getFace() == net.minecraft.core.Direction.UP && level.getBlockState(pos.above()).isAir()
                && !state.hasBlockEntity() && Acts.of(p) == 1) {
            ACTIVE.put(p, new FieldTrial(p, pos.above(), false));
            WorkshopTrial.say(p, "water");
        } else return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    private static void work(BlockDropsEvent e) {
        if (ACTIVE.isEmpty() || !(e.getBreaker() instanceof ServerPlayer p) || e.getDrops().isEmpty()) return;
        FieldTrial test = ACTIVE.get(p);
        if (test == null || !test.quiet || test.finish >= 0 || test.level != e.getLevel()
                || !test.pos.closerThan(e.getPos(), 8) || e.getState().is(Blocks.SCULK_SHRIEKER)) return;
        // Leave time for vibration travel and the sensor's response. The witness must stay in range.
        test.finish = test.level.getGameTime() + 40;
        WorkshopTrial.say(p, "wait");
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (ACTIVE.isEmpty() || !(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 4 != 0) return;
        FieldTrial test = ACTIVE.get(p);
        if (test == null) return;
        var pos = test.pos;
        var level = test.level;
        if (p.level() != level || !p.isAlive() || p.isSpectator() || !level.isLoaded(pos)
                || !pos.closerToCenterThan(p.position(), test.quiet ? 12 : 48)) {
            WorkshopTrial.say(p, "lost");
        } else if (test.quiet) {
            if (!silent(level.getBlockState(pos))) WorkshopTrial.say(p, "noise");
            else if (test.finish < 0 || level.getGameTime() < test.finish) return;
            else WorkEvidence.nearby(level, pos, "quiet");
        } else {
            var fluid = level.getFluidState(pos);
            if (!fluid.is(FluidTags.WATER) || fluid.isSource()) return;
            WorkshopTrial.share(p, pos, "water");
        }
        ACTIVE.remove(p);
    }
}
