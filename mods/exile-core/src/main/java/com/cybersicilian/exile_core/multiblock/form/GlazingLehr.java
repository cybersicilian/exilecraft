package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

/** The framed lehr holds one paid batch through warming, soaking and cooling.
 * The original unframed hand machine retains its existing operation and saves. */
final class GlazingLehr implements StockMachine {
    private static final String STOCK = "stroke_stock", WORK = "lehr_work", PERIOD = "lehr_period", PAID = "lehr_paid";
    private final HandProcess original;
    GlazingLehr(HandProcess original) { this.original = original; }

    HandProcess unframed() { return original; }

    private boolean framed(FormedMachine m) {
        return m instanceof FormedMasterBlockEntity master && !master.frameOffsets().isEmpty();
    }
    private FormedStock stock(FormedMachine m) {
        return FormedStock.read(m.data(), STOCK, 1, m.level().registryAccess());
    }
    private void save(FormedMachine m, FormedStock stock) {
        stock.write(m.data(), STOCK, m.level().registryAccess());
        m.changed();
    }
    @Override public StockPort ports(FormedMachine m) {
        if (!framed(m)) return original.ports(m);
        return new StockPort("plate", "bed", 1, () -> stock(m), s -> save(m, s),
                s -> s.is(Items.GLASS_PANE), () -> 64);
    }
    @Override public boolean acceptsFeed(FormedMachine m, ItemStack stack) {
        return framed(m) ? stack.is(Items.GLASS_PANE) : original.acceptsFeed(m, stack);
    }
    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player,
                                                InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!framed(m)) return original.use(m, part, player, hand, stack, hit);
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!m.level().isClientSide() && stack.is(Items.GLASS_PANE)) ports(m).load(stock(m), stack, false);
        return ItemInteractionResult.SUCCESS;
    }
    @Override public void formed(FormedMachine m) { original.formed(m); }
    @Override public boolean ticks() { return true; }
    private boolean clear(FormedMachine m) {
        var cursor = new BlockPos.MutableBlockPos();
        for (var cell : m.layout().requiredAir()) {
            cursor.setWithOffset(m.controllerPos(), cell.dx(), cell.dy(), cell.dz());
            if (!m.level().isLoaded(cursor) || !m.level().getBlockState(cursor).isAir()) return false;
        }
        return true;
    }
    @Override public void serverTick(FormedMachine m) {
        if (!framed(m)) { original.serverTick(m); return; }
        if (!(m.level() instanceof ServerLevel level) || !MachineSettings.running(m) || !clear(m)) return;
        // Existing strokes already delivered their output. Honor their recovery on upgrade.
        if (level.getGameTime() < m.data().getLong("stroke_ready")) return;
        var data = m.data();
        var s = stock(m);
        int work = data.getInt(WORK);
        int period = data.getInt(PERIOD);
        if (work == 0) {
            if (!s.kind().is(Items.GLASS_PANE) || s.count() < 16) return;
            var paid = s.kind().copyWithCount(16);
            s.use(16);
            data.put(PAID, paid.save(m.level().registryAccess()));
            period = CycleRemainder.take(data, 70 * MachinePanels.upgrades(m).stats().workTime());
            data.putInt(PERIOD, Math.max(3, period));
            data.putInt(WORK, 1); // The paid input is now held by this machine.
            save(m, s);
            return;
        }
        if (work < period) {
            data.putInt(WORK, work + 1);
            m.changed();
            return;
        }
        var product = new ItemStack(Items.GLASS, 4);
        var socket = MachineSettings.ejects(m) ? Fittings.port(m, "deliver").orElse(null) : null;
        if (socket != null && !level.isLoaded(socket.at())) return;
        var outlet = Dispatch.chute(m).orElse(null);
        if (outlet == null) {
            if (!s.fits(List.of(product))) return;
            s.lay(product);
        } else if (!Dispatch.accepts(m, outlet, product)) return;
        // Remove the paid work only after a destination has accepted the whole result.
        data.remove(WORK);
        data.remove(PERIOD);
        data.remove(PAID);
        save(m, s);
        MachineRecord.add(m, 4);
        if (outlet != null) Dispatch.deliver(level, m, outlet, product);
    }
    @Override public void unforming(FormedMachine m) {
        if (!framed(m)) { original.unforming(m); return; }
        if (m.data().getInt(WORK) > 0) {
            var p = m.controllerPos();
            Containers.dropItemStack(m.level(), p.getX() + .5, p.getY() + .5, p.getZ() + .5,
                    ItemStack.parseOptional(m.level().registryAccess(), m.data().getCompound(PAID)));
            m.data().remove(PAID);
            m.data().remove(WORK);
            m.data().remove(PERIOD);
        }
        original.unforming(m);
    }
    @Override public float progress(FormedMachine m) {
        if (!framed(m)) return original.progress(m);
        int work = m.data().getInt(WORK), period = m.data().getInt(PERIOD);
        return work == 0 ? 1 : Math.clamp((float) work / Math.max(1, period), 0f, 1f);
    }
    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        if (!framed(m)) return original.gauges(m);
        float progress = progress(m);
        return List.of(new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.GLASS_PANE, progress,
                Math.round(progress * 100) + "%", "", "exile_core.hand_process.ready"));
    }
    @Override public MachinePanel.State state(FormedMachine m) {
        if (!framed(m)) return original.state(m);
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        int work = m.data().getInt(WORK), period = m.data().getInt(PERIOD);
        if (!clear(m)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED,
                Component.translatable("exile_core.hand_process.clear"));
        if (work > 0 && work >= period) {
            var socket = MachineSettings.ejects(m) ? Fittings.port(m, "deliver").orElse(null) : null;
            if (socket != null && !m.level().isLoaded(socket.at()))
                return MachinePanel.State.of(MachinePanel.Kind.BLOCKED,
                        Component.translatable("exile_core.hand_process.unloaded"));
            var outlet = Dispatch.chute(m).orElse(null);
            var product = new ItemStack(Items.GLASS, 4);
            if (outlet == null && !stock(m).fits(List.of(product)))
                return MachinePanel.State.of(MachinePanel.Kind.BLOCKED,
                        Component.translatable("exile_core.hand_process.full"));
        }
        String stage = work == 0 ? "Awaiting Feed" : work >= period ? "Awaiting Output"
                : work * 3 < period ? "Warming" : work * 3 < period * 2 ? "Soaking" : "Cooling";
        return MachinePanel.State.of(work == 0 ? MachinePanel.Kind.IDLE : MachinePanel.Kind.WORKING,
                Component.literal(stage));
    }
    @Override public MachinePanel.Recipe recipe(FormedMachine m) { return original.recipe(m); }
    @Override public List<MachineSettings.Def> settings() {
        return List.of(MachineSettings.RUN, MachineSettings.REDSTONE, MachineSettings.FEED, MachineSettings.EJECT);
    }
    @Override public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return framed(m) ? StockMachine.super.act(m, player, action, arg, value)
                : original.act(m, player, action, arg, value);
    }
    @Override public MachinePanel.Flow flow(FormedMachine m) {
        return framed(m) ? StockMachine.super.flow(m) : original.flow(m);
    }
    @Override public Tell tell(FormedMachine m, String part) {
        return framed(m) ? Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, progress(m), new ItemStack(Items.GLASS_PANE, 16)))
                : original.tell(m, part);
    }
}
