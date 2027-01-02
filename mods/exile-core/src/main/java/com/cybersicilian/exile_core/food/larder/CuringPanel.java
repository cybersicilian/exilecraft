package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The curing chamber's panel and plate (#2582): hooks filled and cuts cured on the plate; what hangs in Flow, the cuts
 * still curing in and the cured ones out, each kind with how many hang. From the panel a click takes one down (the
 * most cured of that kind, paid as the chain would pay it) and a right-click hangs the main-hand cuts on the first free
 * hooks. Its one setting, Take, decides what an empty hand on a chain takes down: the most-cured cut, or only a cut
 * that is cured (a wheel always comes down; it only ages). Server side.
 */
final class CuringPanel {
    static final String KEY = "exile_core.curing_chamber.panel.";
    /** What an empty hand on a chain takes: the most-cured cut (0) or only a cured one (1). */
    static final MachineSettings.Def TAKE = new MachineSettings.Def("take", Items.CHAIN, KEY + "take", 2);
    static final List<MachineSettings.Def> SETTINGS = List.of(TAKE, MachineSettings.TRANSFER);
    /** The plate and Flow show this many kinds a side. */
    static final int KINDS = 4;

    private CuringPanel() {}

    static boolean readyOnly(FormedMachine m) { return MachineSettings.get(m, TAKE) == 1; }

    /** Hooks in all, hooks filled, cuts cured. */
    private record Count(int hooks, int hung, int cured) {}

    private static Count count(FormedMachine m) {
        ChamberRacks racks = ChamberRacks.read(m.data(), m.level().registryAccess());
        int hooks = 0, hung = 0, cured = 0;
        for (CuringRack rack : racks.all().values()) {
            hooks += rack.size();
            for (CuringRack.Mark mark : rack.marks(false)) {
                hung++;
                if (mark.cured()) cured++;
            }
        }
        return new Count(hooks, hung, cured);
    }

    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        Count c = count(m);
        var live = List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.CHAIN, c.hung() / (float) Math.max(1, c.hooks()), c.hung() + "/" + c.hooks(),
                        "", KEY + "gauge.hung"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.COOKED_BEEF, c.cured() / (float) Math.max(1, c.hung()),
                        Integer.toString(c.cured()), "", KEY + "gauge.cured"));
        int stored = CuringChamber.reserveCount(m);
        if (stored <= 0) return live;
        // Portion of the actual contents out of circulation, never of active hook capacity.
        var parked = new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BARREL, stored / (float) (stored + c.hung()),
                Integer.toString(stored), "", KEY + "gauge.stored");
        return List.of(live.get(0), live.get(1), parked);
    }

    static MachinePanel.State state(FormedMachine m) {
        Count c = count(m);
        var active = activity(m, c);
        int stored = CuringChamber.reserveCount(m);
        if (stored <= 0) return active;
        // The player still uses the actual chain. A removed loft is never a live
        // buffer, an automation endpoint or a second way to take the same item.
        var chain = CuringChamber.recoveryChain(m);
        String cue = chain.isEmpty() ? "restore" : readyOnly(m) ? "ready" : "recover";
        var line = Component.translatable(KEY + "why." + cue, stored);
        // Preserve the all-cured location and every active fault. An empty room
        // points to the recoverable stock before it suggests adding fresh cuts.
        if (c.hung() == 0) {
            var state = MachinePanel.State.of(active.kind(), line);
            return chain.map(pos -> state.pointing(pos, ItemStack.EMPTY)).orElse(state);
        }
        var message = active.why().copy().append(" · ").append(line);
        return new MachinePanel.State(active.kind(), message,
                active.at() == null ? chain.orElse(null) : active.at(), active.wanted());
    }

    private static MachinePanel.State activity(FormedMachine m, Count c) {
        BlockPos chain = m.layout().cellsOf(CuringChamber.HOOKS).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
        if (c.hung() == 0) {
            ItemStack salted = new ItemStack(Items.BEEF);
            salted.set(Pelts.SALTED.get(), Unit.INSTANCE);
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("empty")).pointing(chain, salted);
        }
        if (c.cured() == c.hung()) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("all_cured")).pointing(chain, ItemStack.EMPTY);
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.curing", c.hung() - c.cured(), c.cured()));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        Map<Item, Integer> curing = kinds(m, false), cured = kinds(m, true);
        Count c = count(m);
        List<MachinePanel.Buffer> in = buffers(curing, Cue.Gauge.FILL.tint, "flow.curing");
        if (in.isEmpty()) in.add(new MachinePanel.Buffer(ItemStack.EMPTY, 0f, Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.empty")));
        return new MachinePanel.Flow(in, c.cured() / (float) Math.max(1, c.hung()), buffers(cured, Cue.Gauge.PROGRESS.tint, "flow.cured"))
                .controls(MachinePanel.Buffer.TAKE | MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE);
    }

    /** Take one down of a kind shown in Flow; hang the main-hand cuts on the first free hooks. */
    static boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        if (!(m.level() instanceof ServerLevel level)) return false;
        if (!CuringChamber.reconcile(m)) return false;
        return switch (action) {
            case MachinePanels.TAKE -> take(m, level, player, MachinePanels.OUT.equals(arg), value);
            case MachinePanels.PUT -> hang(m, level, player);
            default -> false;
        };
    }

    private static boolean take(FormedMachine m, ServerLevel level, ServerPlayer player, boolean cured, int index) {
        List<Item> kinds = new ArrayList<>(kinds(m, cured).keySet());
        if (index < 0 || index >= kinds.size()) return false;
        Item kind = kinds.get(index);
        ChamberRacks racks = ChamberRacks.read(m.data(), level.registryAccess());
        long today = FoodStacks.today(level);
        double speed = ServiceWork.rate(m);
        for (Map.Entry<BlockPos, CuringRack> e : racks.all().entrySet()) {
            CuringRack rack = e.getValue();
            rack.advance(today, CuringChamber.climate(m, e.getKey(), CuringChamber.room(m, level)), speed);
            int before=HookFlow.occupied(rack);
            ItemStack cut = rack.takeDown(level, player, s -> s.is(kind), cured);
            if (cut.isEmpty()) continue;
            if (cut.has(ExileFood.CURED.get())) MachineRecord.add(m, 1);
            racks.write(m.data(), level.registryAccess());
            HookFlow.taken(m,m.controllerPos().offset(e.getKey()),rack,before,cut);
            m.changed();
            level.playSound(null, m.controllerPos().offset(e.getKey()), SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.6f, 1.1f);
            MachinePanels.give(player, cut);
            return true;
        }
        return false;
    }

    private static boolean hang(FormedMachine m, ServerLevel level, ServerPlayer player) {
        if (CuringChamber.hang(m, player.getMainHandItem(), false) == 0) return false;
        level.playSound(null, m.controllerPos(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        return true;
    }

    /** What hangs, by item, with how many: the cured cuts, or the rest (wheels among them). First {@link #KINDS}. */
    private static Map<Item, Integer> kinds(FormedMachine m, boolean cured) {
        Map<Item, Integer> out = new LinkedHashMap<>();
        for (CuringRack rack : ChamberRacks.read(m.data(), m.level().registryAccess()).all().values()) {
            for (CuringRack.Mark mark : rack.marks(false)) {
                if (mark.cured() != cured) continue;
                Item item = mark.item().getItem();
                if (out.containsKey(item) || out.size() < KINDS) out.merge(item, 1, Integer::sum);
            }
        }
        return out;
    }

    private static List<MachinePanel.Buffer> buffers(Map<Item, Integer> kinds, int tint, String hover) {
        List<MachinePanel.Buffer> out = new ArrayList<>();
        kinds.forEach((item, n) -> out.add(new MachinePanel.Buffer(new ItemStack(item, n), 0f, tint, false,
                Component.translatable(KEY + hover, n))));
        return out;
    }

    private static Component why(String id) {
        return Component.translatable(KEY + "why." + id);
    }
}
