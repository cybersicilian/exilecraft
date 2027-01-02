package com.cybersicilian.exile_core.food.silo;

import com.cybersicilian.exile_core.multiblock.form.FormedBody;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.nbt.CompoundTag;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed grain silo (#2355, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 2, the Hearth era.
 * Its verb: hold one grain in bulk and keep it from rot, read on a gauge outside. A round timber tower, 5x5 and sized
 * by height ({@code exile/multiblocks/grain_silo_5|7|9.json}, from tools/multiblocks/grain_silo.py); its hollow core
 * holds {@link SiloStore#PER_CELL} grain a block, times the upgrades' capacity.
 *
 * <ul>
 *   <li><b>Hatch</b> (the trapdoor in the roof): a grain stack pours in. Another kind, or anything not grain, knocks
 *       with its why-mark; an empty hand glances at the fill.</li>
 *   <li><b>Chute</b> (the controller, front of the base): an empty hand draws one stack.</li>
 *   <li>Hoppers, chutes and funnels use the hatch and chute too (their item faces, {@link SiloItems}, #2597).</li>
 *   <li><b>Plate</b> (the wall over the chute): the gauge outside, fill and the grain's age; it opens the panel
 *       ({@link SiloPanel}).</li>
 * </ul>
 * Grain is sealed while it is in ({@link SiloStore}). Unformed, everything held drops at the chute. Only an actual transfer changes the grain count.
 * The master also refreshes the sight when the fitted capacity changes.
 */
public final class GrainSilo implements FormedBehaviour, MachinePanelSource {
    /** Heights a silo forms at, its whole height in blocks (one template each, group {@code grain_silo}). */
    static final int[] HEIGHTS = {5, 7, 9};
    static final String HATCH = "hatch", CHUTE = "chute", PLATE = "plate";
    static final GrainSilo INSTANCE = new GrainSilo();

    private GrainSilo() {}

    static ResourceLocation id(int height) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "grain_silo_" + height);
    }

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            for (int h : HEIGHTS) FormBehaviours.register(id(h), INSTANCE);
            SiloItems.register();
        }
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the hatch shows how full the silo is, and of what, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!HATCH.equals(part) || !(m.level() instanceof ServerLevel level)) return null;
        SiloStore store = SiloStore.read(m.data(), level.registryAccess());
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, store.count() / (double) Math.max(1, capacity(m)), store.kind().copyWithCount(1)));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        boolean hatch = HATCH.equals(part), chute = CHUTE.equals(part);
        if (!hatch && !(chute && stack.isEmpty())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = player instanceof ServerPlayer p ? p : null;
        BlockPos at = hit.getBlockPos();
        SiloStore store = SiloStore.read(m.data(), level.registryAccess());
        if (chute) {
            ItemStack out = draw(m, level, store, Integer.MAX_VALUE);
            if (out.isEmpty()) {
                if (sp != null) Cue.no(sp, at, Why.EMPTY);
                return ItemInteractionResult.CONSUME;
            }
            if (!player.getInventory().add(out)) player.drop(out, false);
            return ItemInteractionResult.CONSUME;
        }
        if (stack.isEmpty()) {   // a look in at the hatch: how full, and of what
            if (sp != null) Cue.glance(sp, at, Cue.Gauge.FILL, store.count() / (double) Math.max(1, capacity(m)), store.kind().copyWithCount(1));
            return ItemInteractionResult.CONSUME;
        }
        if (!store.takes(stack)) {
            if (sp != null) {
                if (store.otherKind(stack)) Cue.no(sp, at, Why.WRONG_TOOL, store.kind().copyWithCount(1));   // it holds this kind
                else Cue.no(sp, at, Why.WRONG_TOOL);
            }
            return ItemInteractionResult.CONSUME;
        }
        if (pour(m, level, store, stack) == 0 && sp != null) Cue.no(sp, at, Why.FULL);
        return ItemInteractionResult.CONSUME;
    }

    /** Pours what of {@code stack} fits; saves, sounds and refreshes the plate. Returns how many went in. */
    static int pour(FormedMachine m, ServerLevel level, SiloStore store, ItemStack stack) {
        return pour(m, level, store, stack, true);
    }

    /** As {@link #pour(FormedMachine, ServerLevel, SiloStore, ItemStack)}; a hopper's or chute's trickle ({@link SiloItems}) pours quietly. */
    static int pour(FormedMachine m, ServerLevel level, SiloStore store, ItemStack stack, boolean sound) {
        var grain = stack.copyWithCount(1);
        int limit = capacity(m);
        int moved = store.pour(stack, limit, FoodStacks.today(level));
        if (moved == 0) return 0;
        ProcessWork.commit(m, 20, new ProcessWork.Batch().add(grain, moved),
                new ProcessWork.Batch(), ProcessWork.Destination.CHUTE);
        MachineActivity.emit(m,"silo_in",20,null,only(m,HATCH),grain,moved,-1,store.count());
        save(m, level, store, limit);
        if (!sound) return moved;
        BlockPos hatch = m.layout().cellsOf(HATCH).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
        level.playSound(null, hatch, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8f, 1.3f);
        return moved;
    }

    /** Draws up to {@code n} (one stack at most) from the chute; counted on the Record. */
    static ItemStack draw(FormedMachine m, ServerLevel level, SiloStore store, int n) {
        return draw(m, level, store, n, true);
    }

    /** As {@link #draw(FormedMachine, ServerLevel, SiloStore, int)}; a funnel's or hopper's draw ({@link SiloItems}) is quiet. */
    static ItemStack draw(FormedMachine m, ServerLevel level, SiloStore store, int n, boolean sound) {
        ItemStack out = store.take(n, FoodStacks.today(level));
        if (out.isEmpty()) return out;
        ProcessWork.commit(m, 16, new ProcessWork.Batch(), new ProcessWork.Batch().add(out),
                ProcessWork.Destination.CHUTE);
        MachineActivity.emit(m,"silo_out",16,only(m,CHUTE),null,out,out.getCount(),-1,store.count());
        MachineRecord.add(m, out.getCount());
        save(m, level, store);
        if (sound) level.playSound(null, m.controllerPos(), SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.8f, 0.9f);
        return out;
    }

    private static BlockPos only(FormedMachine m,String part) {
        var cells=m.layout().cellsOf(part);
        return cells.size()==1 ? m.worldPos(cells.getFirst()) : null;
    }

    static void save(FormedMachine m, Level level, SiloStore store) {
        save(m, level, store, capacity(m));
    }

    private static void save(FormedMachine m, Level level, SiloStore store, int limit) {
        store.write(m.data(), level.registryAccess());
        sight(m, limit);
        m.changed();
        MachinePlates.refresh(m);
    }

    /** How much the silo holds: its core's blocks times {@link SiloStore#PER_CELL}, times the upgrades' capacity. */
    static int capacity(FormedMachine m) {
        int base = m.layout().interior().size() * SiloStore.PER_CELL;
        return MachinePanels.upgrades(m).stats().scaled(base);
    }

    @Override
    public void formed(FormedMachine m) {
        new SiloStore().write(m.data(), m.level().registryAccess());
        sight(m, capacity(m));
    }

    static boolean sight(FormedMachine m, int limit) {
        var state = new CompoundTag();
        state.putString("kind", "silo");
        state.putInt("capacity", limit);
        return MachineActivity.sample(m, state);
    }

    // The existing master refreshes the upgrade search at the end of its beat.
    // Use that result on the following tick. A refit must never rewrite stock.
    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m instanceof FormedMasterBlockEntity master) || !(m.level() instanceof ServerLevel level)) return;
        if (Math.floorMod(level.getGameTime() + m.controllerPos().asLong(), FormedBody.UPGRADE_TICKS) != 1
                && MachineActivity.state(m.data()).contains("capacity")) return;
        var fitted = master.body().upgrades();
        if (fitted == null) return;
        int base = m.layout().interior().size() * SiloStore.PER_CELL;
        if (sight(m, fitted.stats().scaled(base))) m.changed();
    }

    @Override
    public void unforming(FormedMachine m) {
        Level level = m.level();
        SiloStore store = SiloStore.read(m.data(), level.registryAccess());
        BlockPos at = m.controllerPos();
        for (ItemStack s : store.drain(FoodStacks.today(level))) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, s);
        m.data().remove(SiloStore.TAG);
    }

    // ---- Panel and plate (SiloPanel) ----------------------------------------------------------------------------

    @Override
    public List<MachineSettings.Def> settings() { return List.of(MachineSettings.TRANSFER); }

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return SiloPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return SiloPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return SiloPanel.flow(m); }

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return SiloPanel.act(m, player, action);
    }
}
