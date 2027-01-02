package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile_core.multiblock.form.WorkPass;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.TransferSlot;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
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
 * The formed curing chamber (#2374; docs/food-systems.md § The curing chamber): the larder's upper tier, Act 2, formed
 * with any hammer from {@code exile/multiblocks/curing_chamber.json}, a walled room whose ceiling is a grid of chains.
 * Its verb is the larder's, at scale: each chain is a {@link CuringRack} of four hooks, cured by the same
 * {@link com.cybersicilian.exile.rules.Curing} rule in the room the chamber makes. Point at a chain: a salted cut or a
 * cheese wheel hangs on it, an empty hand takes down its most-cured cut; a full chain knocks. Unformed, every hook's
 * cut drops under its chain. The master checks about every ten seconds and reads the room once a day.
 *
 * <p>Panel (#2582): the wall left of the door is the control part, its plate the hooks filled and the cuts cured
 * ({@link CuringPanel}). Its Take setting makes an empty hand on a chain take down only cured cuts. The Record counts
 * cuts taken down cured.
 */
public final class CuringChamber implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "curing_chamber");
    /** The chain cells' part name in the definition. */
    public static final String HOOKS = "hooks";
    private static final long CHECK_TICKS = 200;
    static final CuringChamber INSTANCE = new CuringChamber();

    private CuringChamber() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedItemFaces.register(INSTANCE, (m, level, part) -> switch (part) {
                case "beam" -> TransferSlot.inlet(s -> CuringRack.hangable(s) && !CuringRack.cheese(s),
                        (s, simulate) -> { if (ready(m)) hang(m, s, simulate); });
                case "wall" -> TransferSlot.unit(simulate -> takeCured(m, simulate));
                default -> null;
            });
        }
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        boolean hanging = CuringRack.hangable(stack);
        if (HOOKS.equals(part) && CuringRack.refused(stack)) {   // unsalted or cured already: told why (#2549)
            if (player instanceof ServerPlayer sp) CuringRack.refuse(sp, hit.getBlockPos(), stack);
            return ItemInteractionResult.sidedSuccess(m.level().isClientSide);
        }
        if (!HOOKS.equals(part) || !hanging && !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        if (!reconcile(m)) return ItemInteractionResult.FAIL;
        ChamberRacks racks = ChamberRacks.read(m.data(), level.registryAccess());
        BlockPos chain = hit.getBlockPos();
        CuringRack rack = racks.at(chain.subtract(m.controllerPos()));
        if (rack == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        ServerPlayer cook = player instanceof ServerPlayer sp ? sp : null;
        long today = FoodStacks.today(level);
        var pass = new WorkPass(m);
        if (!hanging && hand == InteractionHand.MAIN_HAND && reserveCount(m) > 0
                && chain.getY() < m.controllerPos().getY() && rack.marks(false).isEmpty()) {
            if (cook == null || cook.isSpectator() || cook.level() != level || !cook.getMainHandItem().isEmpty()
                    || !cook.canInteractWithBlock(chain, 0) || !level.mayInteract(cook, chain)
                    || !level.mayInteract(cook, m.controllerPos()) || !loaded(m)) return ItemInteractionResult.FAIL;
            int slot = cook.getInventory().getFreeSlot();
            if (slot < 0) {
                Cue.no(cook, chain, Why.FULL);
                return ItemInteractionResult.CONSUME;
            }
            var reserve = ChamberRacks.reserve(m.data(), level.registryAccess());
            boolean readyOnly = CuringPanel.readyOnly(m);
            for (var saved : reserve.all().values()) {
                ItemStack cut = saved.takeDown(level, cook, s -> true, readyOnly);
                if (cut.isEmpty()) continue;
                reserve.storeReserve(m.data(), level.registryAccess());
                HookFlow.recovered(m,chain,cut);
                pass.leg(chain, true, cut, cut.getCount());
                pass.finish(16);
                cook.getInventory().setItem(slot, cut);
                cook.getInventory().setChanged();
                if (cut.has(ExileFood.CURED.get())) MachineRecord.add(m, 1);
                m.changed();
                level.playSound(null, chain, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.6f, 1.1f);
                return ItemInteractionResult.CONSUME;
            }
            Cue.no(cook, chain, Why.TIME);
            return ItemInteractionResult.CONSUME;
        }
        int occupied = HookFlow.occupied(rack);
        if (hanging) {
            var portion = stack.copyWithCount(1);
            if (!rack.hang(stack, today)) {
                if (cook != null) Cue.no(cook, chain, Why.FULL);   // every hook on this chain is full
                return ItemInteractionResult.CONSUME;
            }
            HookFlow.hung(m,chain,rack,occupied);
            pass.leg(chain, false, portion, 1);
            level.playSound(null, chain, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        } else {
            rack.advance(today, climate(m, chain.subtract(m.controllerPos()), room(m, level)), ServiceWork.rate(m));
            boolean readyOnly = CuringPanel.readyOnly(m);
            ItemStack cut = readyOnly ? rack.takeDown(level, cook, s -> true, true) : rack.takeDown(level, cook);
            if (cut.isEmpty()) {
                if (!readyOnly || rack.marks(false).isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
                if (cook != null) Cue.no(cook, chain, Why.TIME);   // set to cured only, and nothing here is cured yet
                return ItemInteractionResult.CONSUME;
            }
            if (cut.has(ExileFood.CURED.get())) MachineRecord.add(m, 1);
            pass.leg(chain, true, cut, cut.getCount());
            HookFlow.taken(m,chain,rack,occupied,cut);
            if (!player.getInventory().add(cut)) player.drop(cut, false);
            level.playSound(null, chain, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.6f, 1.1f);
        }
        pass.finish(16);
        racks.write(m.data(), level.registryAccess());
        m.changed();
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        Level level = m.level();
        if (!(level instanceof ServerLevel server) || (level.getGameTime() + m.controllerPos().asLong()) % CHECK_TICKS != 0) return;
        long today = FoodStacks.today(server);
        boolean complete=reconcile(m);
        HookFlow.climate(m,complete);
        if (complete && m.data().getLong(ChamberRacks.DAY) < today) advance(m, today, room(m, server));
    }

    /** Brings every chain up to {@code today} in the room {@code roomNow} gives (asked at most once). */
    /** A loft shares the base footprint. Never interpret a partial chunk load as demolition. */
    private static boolean loaded(FormedMachine m) {
        for (int x : new int[]{-2, 2}) for (int z : new int[]{-2, 2})
            if (!m.level().isLoaded(m.controllerPos().offset(x, 0, z))) return false;
        return true;
    }

    public static int reserveCount(FormedMachine m) { return ChamberRacks.reserveCount(m.data()); }

    /** A loaded lower hook for the recovery cue. A normal occupied hook keeps its original action. */
    public static Optional<BlockPos> recoveryChain(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || reserveCount(m) == 0 || !loaded(m))
            return Optional.empty();
        var active = ChamberRacks.read(m.data(), level.registryAccess());
        for (var c : m.layout().cellsOf(HOOKS)) {
            var offset = new BlockPos(c.dx(), c.dy(), c.dz());
            var rack = active.at(offset);
            if (offset.getY() < 0 && rack != null && rack.marks(false).isEmpty())
                return Optional.of(m.controllerPos().offset(offset));
        }
        return Optional.empty();
    }

    static boolean reconcile(FormedMachine m) {
        if (!loaded(m)) return false;
        Level level = m.level();
        int lofts = Bays.count(m);
        ChamberRacks racks = ChamberRacks.read(m.data(), level.registryAccess());
        var held = ChamberRacks.reserve(m.data(),level.registryAccess());
        boolean changed = false;
        for (BlockPos offset : List.copyOf(racks.all().keySet())) {
            if (offset.getY() <= 3 * lofts - 1) continue;
            held.park(offset, racks.remove(offset));
            changed = true;
        }
        for (int i = 1; i <= lofts; i++) for (var cell : m.layout().cellsOf(HOOKS)) {
            var offset = new BlockPos(cell.dx(), cell.dy() + 3 * i, cell.dz());
            if (racks.at(offset) == null) {
                racks.restore(offset, held, level.registryAccess(), FoodStacks.today(level));
                changed = true;
            }
        }
        if (changed) {
            held.storeReserve(m.data(), level.registryAccess());
            racks.write(m.data(), level.registryAccess());
            m.changed();
        }
        return true;
    }

    static Supplier<Spoilage.Storage> climate(FormedMachine m, BlockPos offset, Supplier<Spoilage.Storage> base) {
        if (offset.getY() < 0) return base;
        BlockPos under = m.controllerPos().above(offset.getY() - 1);
        return () -> RoomClimates.at(m.level(), under, RoomClimate.AVERAGE_SUN).storage();
    }

    static void advance(FormedMachine m, long today, Supplier<Spoilage.Storage> roomNow) {
        Spoilage.Storage[] room = new Spoilage.Storage[1];
        Supplier<Spoilage.Storage> once = () -> room[0] != null ? room[0] : (room[0] = roomNow.get());
        ChamberRacks racks = ChamberRacks.read(m.data(), m.level().registryAccess());
        boolean moved = false;
        double speed = ServiceWork.rate(m);
        var floors = new java.util.HashMap<Integer, Supplier<Spoilage.Storage>>();
        for (var entry : racks.all().entrySet()) {
            var offset = entry.getKey();
            var storage = floors.computeIfAbsent(offset.getY(), y ->
                    com.google.common.base.Suppliers.memoize(climate(m, offset, once)::get));
            var chain=entry.getValue();
            int was=HookFlow.ready(chain);
            if (chain.advance(today,storage,speed)) {
                HookFlow.ripened(m,m.controllerPos().offset(offset),chain,was);
                moved=true;
            }
        }
        m.data().putLong(ChamberRacks.DAY, today);
        if (moved) racks.write(m.data(), m.level().registryAccess());
        m.changed();
    }

    @Override
    public void formed(FormedMachine m) {
        ChamberRacks racks = new ChamberRacks();
        for (FormLayout.PartCell c : m.layout().cellsOf(HOOKS)) racks.add(new BlockPos(c.dx(), c.dy(), c.dz()));
        racks.write(m.data(), m.level().registryAccess());
        m.data().putLong(ChamberRacks.DAY, FoodStacks.today(m.level()));
    }

    @Override
    public void unforming(FormedMachine m) {
        boolean reconcileLoaded = reconcile(m);
        Level level = m.level();
        ChamberRacks racks = ChamberRacks.read(m.data(), level.registryAccess());
        Supplier<Spoilage.Storage> room = room(m, level);
        long today = FoodStacks.today(level);
        double speed = ServiceWork.rate(m);
        racks.all().forEach((offset, rack) -> {
            if (offset.getY() < 0 || reconcileLoaded) rack.advance(today, climate(m, offset, room), speed);
            BlockPos at = offset.getY() < 0 ? m.controllerPos().offset(offset) : m.controllerPos().below(3);
            List<ItemStack> cuts = rack.release(level);
            for (ItemStack cut : cuts) Containers.dropItemStack(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, cut);
        });
        var at = m.controllerPos().below(3);
        var held = ChamberRacks.reserve(m.data(),level.registryAccess());
        for (var rack : held.all().values()) for (var cut : rack.release(level))
            Containers.dropItemStack(level, at.getX()+.5, at.getY(), at.getZ()+.5, cut);
        new ChamberRacks().storeReserve(m.data(), level.registryAccess());
        m.data().remove(ChamberRacks.RACKS);
    }

    // ---- Panel and plate (#2582; CuringPanel) ------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return CuringPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return CuringPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return CuringPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return CuringPanel.SETTINGS; }

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return CuringPanel.act(m, player, action, arg, value);
    }

    /** The chamber's room: read under its first chain, in the space the cuts hang in. */
    static Supplier<Spoilage.Storage> room(FormedMachine m, Level level) {
        BlockPos under = m.layout().cellsOf(HOOKS).stream().findFirst().map(m::worldPos).orElse(m.controllerPos()).below();
        return () -> RoomClimates.at(level, under, RoomClimate.AVERAGE_SUN).storage();
    }

    /** Wait for the chamber tick to reconcile loft changes. Capability probes never drop or migrate stock. */
    private static boolean ready(FormedMachine m) {
        if (!loaded(m) || !MachineSettings.running(m)) return false;
        int expected = (1 + Bays.count(m)) * m.layout().cellsOf(HOOKS).size();
        return m.data().getList(ChamberRacks.RACKS, net.minecraft.nbt.Tag.TAG_COMPOUND).size() == expected;
    }

    static int hang(FormedMachine m, ItemStack held, boolean simulate) {
        if (!CuringRack.hangable(held)) return 0;
        var level = m.level();
        var racks = ChamberRacks.read(m.data(), level.registryAccess());
        long today = FoodStacks.today(level);
        int before = held.getCount();
        var portion = held.copyWithCount(1);
        var pass = new WorkPass(m);
        for (var entry : racks.all().entrySet()) {
            int available = held.getCount();
            int beforeHooks=HookFlow.occupied(entry.getValue());
            while (!held.isEmpty() && entry.getValue().hang(held, today)) { /* one cut per hook */ }
            if (!simulate && available>held.getCount()) {
                var chain=m.controllerPos().offset(entry.getKey());
                HookFlow.hung(m,chain,entry.getValue(),beforeHooks);
                pass.leg(chain,false,portion,available-held.getCount());
            }
            if (held.isEmpty()) break;
        }
        int hung = before - held.getCount();
        if (hung > 0 && !simulate) {
            pass.finish(20);
            racks.write(m.data(), level.registryAccess());
            m.changed();
        }
        return hung;
    }

    private static ItemStack takeCured(FormedMachine m, boolean simulate) {
        if (!ready(m)) return ItemStack.EMPTY;
        var level = m.level();
        var racks = ChamberRacks.read(m.data(), level.registryAccess());
        for (var entry : racks.all().entrySet()) {
            int before=HookFlow.occupied(entry.getValue());
            var cut = entry.getValue().takeDown(level, null, s -> !CuringRack.cheese(s), true);
            if (cut.isEmpty()) continue;
            if (!simulate) {
                var pass = new WorkPass(m);
                HookFlow.taken(m,m.controllerPos().offset(entry.getKey()),entry.getValue(),before,cut);
                pass.leg(m.controllerPos().offset(entry.getKey()), true, cut, cut.getCount());
                pass.finish(16);
                racks.write(m.data(), level.registryAccess());
                MachineRecord.add(m, 1);
                m.changed();
            }
            return cut;
        }
        return ItemStack.EMPTY;
    }
}
