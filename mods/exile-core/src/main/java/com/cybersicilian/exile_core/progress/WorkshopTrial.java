package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.world.CleanRooms;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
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
    private StockTrial stock;

    private WorkshopTrial(Bin first) { this.first = first; }

    static void init(IEventBus bus) {
        FieldTrial.init(bus);
        bus.addListener(WorkshopTrial::use);
        bus.addListener(WorkshopTrial::meal);
        bus.addListener(WorkshopTrial::protection);
        bus.addListener(WorkshopTrial::tick);
        bus.addListener(EventPriority.LOWEST, WorkshopTrial::vein);
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> ACTIVE.remove(e.getEntity()));
        bus.addListener((ServerStoppedEvent e) -> ACTIVE.clear());
    }

    private static void meal(LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)
                && e.getItem().getFoodProperties(p) != null && !Progress.knows(p, "exile_core:landfall/supper")
                && !Houses.ownersAt(p.serverLevel(), p.blockPosition()).isEmpty()) WorkEvidence.credit(p, "supper");
    }

    private static void protection(LivingDamageEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getOriginalDamage() >= 6
                && e.getNewDamage() <= e.getOriginalDamage() / 2 && e.getSource().getEntity() instanceof net.minecraft.world.entity.Mob)
            WorkEvidence.credit(p, "protected");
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

    static void say(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable("exile_core.trial." + key), true);
    }

    private static void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator() || p instanceof FakePlayer
                || event.getHand() != InteractionHand.MAIN_HAND) return;
        boolean mark = p.isShiftKeyDown() && RoleMaterials.writingSurface(event.getItemStack());
        if (!mark && ACTIVE.isEmpty()) return;
        var be = p.level().getBlockEntity(event.getPos());
        if (!(be instanceof Container inventory)) return;
        // Opening either bin, even by another player, invalidates the observation before any manual transfer.
        ACTIVE.entrySet().removeIf(entry -> {
            var test = entry.getValue();
            if (mark && entry.getKey() == p && test.second == null && test.first.ref.get() == be) return false;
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
        if (act < 2) return;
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
            String prompt = switch (act) {
                case 2 -> "dispatch";
                case 3 -> "target";
                case 5 -> p.level().dimension() == Level.NETHER ? "target" : "first";
                case 7 -> "dispatch";
                case 8 -> "parts";
                default -> act > 8 ? "target" : "first";
            };
            say(p, prompt);
            return;
        }
        if (act < 4 || test.first.sample == bin.sample) {
            boolean regulate = test.first.pos.equals(bin.pos);
            if ((regulate && act < 3) || (!regulate && (test.first.sample != bin.sample
                    || test.first.pos.distSqr(bin.pos) < 64))) {
                say(p, act == 3 ? "target" : "dispatch");
                return;
            }
            test.second = bin;
            test.stock = new StockTrial(test.first.count(p), bin.count(p), regulate);
            say(p, regulate ? "regulate" : "transfer");
            return;
        }
        test.second = bin;
        test.flow = new FlowTrial(test.first.count(p), bin.count(p), act >= 8);
        say(p, act >= 8 ? "supply" : "sort");
    }

    static void share(ServerPlayer p, BlockPos pos, String action) {
        WorkEvidence.nearby(p.level(), pos, action);
        if (!pos.closerToCenterThan(p.position(), 12)) WorkEvidence.credit(p, action);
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
        if (test.stock != null) {
            boolean regulate = test.first.pos.equals(test.second.pos);
            switch (test.stock.observe(first, regulate ? first : test.second.count(p))) {
                case WAIT -> { return; }
                case DRAWN -> { say(p, regulate ? "recover" : "away"); return; }
                case INVALID -> say(p, "reset");
                case OVERFLOW -> say(p, "overflow");
                case DELIVERED -> {
                    share(p, test.second.pos, "gap");
                    if (Acts.of(p) >= 7) {
                        if (CleanRooms.judge(p.level(), test.second.pos).clean()
                                && !CleanRooms.judge(p.level(), test.first.pos).clean())
                            share(p, test.second.pos, "clean_delivery");
                        else if (Acts.of(p) == 7) say(p, "room");
                    }
                }
                case REGULATED -> {
                    share(p, test.first.pos, "regulated");
                    if (p.level().dimension() == Level.NETHER) share(p, test.first.pos, "nether_depot");
                    if (p.level().dimension().location().toString().equals("rocketnautics:moon")) {
                        if (test.first.sample.getDefaultInstance().getFoodProperties(p) != null
                                && !Houses.ownersAt(p.serverLevel(), test.first.pos).isEmpty())
                            share(p, test.first.pos, "moon_food");
                        else say(p, "pantry");
                    }
                }
            }
            ACTIVE.remove(p);
            return;
        }
        switch (test.flow.observe(first, test.second.count(p))) {
            case WAIT -> { return; }
            case DRAWN -> { say(p, "drawn"); return; }
            case INVALID -> say(p, "reset");
            case SORTED -> share(p, test.second.pos, "sorted");
            case RESTORED -> share(p, test.second.pos, "restocked");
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
