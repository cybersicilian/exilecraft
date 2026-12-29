package com.cybersicilian.exile_core.progress;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Paper marks a pair of ordinary inventories for a live test. No saved state or ticking blocks. */
final class WorkshopTrial {
    private static final Map<ServerPlayer, WorkshopTrial> ACTIVE = new HashMap<>();
    private final Bin first;
    private Bin second;
    private FlowTrial flow;

    private WorkshopTrial(Bin first) { this.first = first; }

    static void init(IEventBus bus) {
        bus.addListener(WorkshopTrial::use);
        bus.addListener(WorkshopTrial::tick);
        bus.addListener(EventPriority.LOWEST, WorkshopTrial::vein);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> ACTIVE.remove(e.getEntity()));
        bus.addListener((ServerStoppedEvent e) -> ACTIVE.clear());
    }

    private record Bin(BlockPos pos, WeakReference<BlockEntity> ref, Item sample) {
        static Bin mark(BlockEntity be, Container inventory) {
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (!stack.isEmpty()) return new Bin(be.getBlockPos(), new WeakReference<>(be), stack.getItem());
            }
            return null;
        }

        long count(ServerPlayer player) {
            var be = ref.get();
            if (!(be instanceof Container inventory) || be.isRemoved() || be.getLevel() != player.level()
                    || !player.level().isLoaded(pos) || player.level().getBlockEntity(pos) != be
                    || !pos.closerToCenterThan(player.position(), 48)) return -1;
            long count = 0;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                var stack = inventory.getItem(i);
                if (stack.isEmpty()) continue;
                if (!stack.is(sample)) return -1;
                count += stack.getCount();
            }
            return count;
        }
    }

    private static void say(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("exile_core.trial." + key), true);
    }

    private static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || p instanceof FakePlayer
                || event.getHand() != InteractionHand.MAIN_HAND) return;
        boolean mark = p.isShiftKeyDown() && event.getItemStack().is(Items.PAPER);
        if (!mark && ACTIVE.isEmpty()) return;
        var be = p.level().getBlockEntity(event.getPos());
        if (!(be instanceof Container inventory)) return;
        // Opening either bin, even by another player, invalidates the observation before any manual transfer.
        ACTIVE.entrySet().removeIf(entry -> {
            var test = entry.getValue();
            if (test.first.ref.get() != be && (test.second == null || test.second.ref.get() != be)) return false;
            say(entry.getKey(), "reset");
            return true;
        });
        if (!mark || !inventory.stillValid(p) || !p.mayBuild() || !p.serverLevel().mayInteract(p, event.getPos())) return;
        if (inventory.getContainerSize() > 128) {
            say(p, "large");
            return;
        }
        int act = Acts.of(p);
        if (act < 4) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        Bin bin = Bin.mark(be, inventory);
        if (bin == null || bin.count(p) <= 0) {
            say(p, "single");
            return;
        }
        WorkshopTrial test = ACTIVE.get(p);
        if (test == null || test.second != null || test.first.count(p) <= 0) {
            ACTIVE.put(p, new WorkshopTrial(bin));
            say(p, "first");
            return;
        }
        if (test.first.sample == bin.sample) {
            say(p, "different");
            return;
        }
        test.second = bin;
        test.flow = new FlowTrial(test.first.count(p), bin.count(p), act >= 8);
        say(p, act >= 8 ? "supply" : "sort");
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (ACTIVE.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        WorkshopTrial test = ACTIVE.get(p);
        if (test == null) return;
        long first = test.first.count(p);
        if (first < 0 || !p.isAlive() || p.isSpectator()) {
            ACTIVE.remove(p);
            say(p, "reset");
            return;
        }
        if (test.second == null) return;
        switch (test.flow.observe(first, test.second.count(p))) {
            case WAIT -> { return; }
            case DRAWN -> { say(p, "drawn"); return; }
            case INVALID -> say(p, "reset");
            case SORTED -> WorkEvidence.credit(p, "sorted");
            case RESTORED -> WorkEvidence.credit(p, "restocked");
        }
        ACTIVE.remove(p);
    }

    /** Read only the six faces of a productive ore break. The player chooses how to locate the seam. */
    private static void vein(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || e.getDrops().isEmpty()
                || !e.getState().is(Tags.Blocks.ORES) || !Progress.knows(p, "exile_frontier:warden/root")
                || Progress.knows(p, "exile_frontier:warden/excavator")) return;
        int adjacent = 0;
        for (Direction side : Direction.values()) {
            var next = e.getPos().relative(side);
            if (e.getLevel().isLoaded(next) && e.getLevel().getBlockState(next).is(e.getState().getBlock())
                    && ++adjacent == 2) {
                WorkEvidence.credit(p, "vein");
                return;
            }
        }
    }
}
