package com.cybersicilian.exile_core.multiblock.panel;

import net.minecraft.network.chat.HoverEvent;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.form.StockPort;
import com.cybersicilian.exile_core.multiblock.form.TransferSlot;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PortContractGameTest {
    private PortContractGameTest() {}

    @GameTest(template = "empty")
    public static void cachedConnectionsAndPanelAgree(GameTestHelper h) {
        stock(h.getLevel().registryAccess());
        transfers();
        wire(h.getLevel().registryAccess());
        h.succeed();
    }

    private static void check(boolean condition, String problem) {
        if (!condition) throw new AssertionError(problem);
    }

    static void stock(RegistryAccess registries) {
        var data = new CompoundTag();
        var writes = new AtomicInteger();
        var open = new AtomicBoolean(true);
        var stock = new StockPort("in", "out", 2, () -> FormedStock.read(data, "work", 2, registries),
                s -> { s.write(data, "work", registries); writes.incrementAndGet(); }, s -> s.is(Items.IRON_INGOT), () -> 75);
        var feed = new AtomicBoolean(false);
        var eject = new AtomicBoolean(false);
        var in = new LivePorts.Items(new LivePorts.Bound<>(stock.face("in"), open::get), feed::get, eject::get);
        var out = new LivePorts.Items(new LivePorts.Bound<>(stock.face("out"), open::get), feed::get, eject::get);
        var offered = new ItemStack(Items.IRON_INGOT, 60);
        offered.set(DataComponents.CUSTOM_NAME, Component.literal("Batch A"));
        check(!in.isItemValid(0, offered) && in.insertItem(0, offered, true) == offered
                && in.insertItem(0, offered, false) == offered && writes.get() == 0, "closed feed accepted items");
        feed.set(true);
        check(in.isItemValid(0, offered), "cached feed did not reopen");
        check(stock.face("wall") == null && out.getSlots() == 2 && in.getSlotLimit(0) == 75, "wrong face or capacity");
        check(in.insertItem(0, new ItemStack(Items.GOLD_INGOT), false).getCount() == 1, "wrong payment");
        check(in.insertItem(1, offered, false).getCount() == 60 && out.insertItem(0, offered, false).getCount() == 60,
                "invalid slot or reverse insertion");
        check(in.insertItem(0, offered, true).isEmpty() && writes.get() == 0 && data.isEmpty(), "simulation wrote stock");
        check(in.insertItem(0, offered, false).isEmpty() && offered.getCount() == 60, "mutated caller's stack");
        check(in.insertItem(0, new ItemStack(Items.IRON_INGOT), false).getCount() == 1, "mixed components");
        check(in.insertItem(0, offered, true).getCount() == 45 && in.getStackInSlot(0).getCount() == 60, "partial preview");
        check(in.insertItem(0, offered, false).getCount() == 45 && in.getStackInSlot(0).getCount() == 75, "overfill");
        check(ItemStack.isSameItemSameComponents(offered, in.getStackInSlot(0)), "lost component after NBT round trip");
        check(in.extractItem(0, 1, false).isEmpty() && writes.get() == 2, "pulled raw stock");
        var snapshot = stock.read().get();
        snapshot.use(6);
        snapshot.lay(new ItemStack(Items.IRON_NUGGET, 12));
        snapshot.lay(new ItemStack(Items.GOLD_NUGGET, 4));
        stock.save().accept(snapshot);
        check(!snapshot.fits(List.of(new ItemStack(Items.REDSTONE))), "invented table space");
        var shown = stock.flow(.25f);
        check(shown.in().getFirst().stack().getCount() == 64 && shown.out().size() == 2, "panel used invalid stack sizes");
        check(out.extractItem(0, 5, true).isEmpty() && out.extractItem(0, 5, false).isEmpty()
                && out.getStackInSlot(0).getCount() == 12 && writes.get() == 3, "closed eject lost stock");
        feed.set(false);
        eject.set(true);
        check(out.extractItem(0, 5, true).getCount() == 5 && writes.get() == 3, "preview consumed output");
        check(out.extractItem(0, 5, false).getCount() == 5 && out.getStackInSlot(0).getCount() == 7, "partial pull");
        check(out.extractItem(0, 64, false).getCount() == 7 && out.getStackInSlot(0).is(Items.GOLD_NUGGET), "table shifted twice");
        check(out.extractItem(-1, 1, false).isEmpty() && out.extractItem(0, 0, false).isEmpty(), "invalid pull");
        check(MachinePanels.permitted(shown, new MachinePanels.Act(BlockPos.ZERO, "put", "in", 0)), "missing put");
        for (var arg : List.of("out", "other"))
            check(!MachinePanels.permitted(shown, new MachinePanels.Act(BlockPos.ZERO, "put", arg, 0)), "write through " + arg);
        check(!MachinePanels.permitted(shown, new MachinePanels.Act(BlockPos.ZERO, "take", "out", -1)), "negative slot");
        check(!MachinePanels.permitted(shown, new MachinePanels.Act(BlockPos.ZERO, "crank", "in", 0)), "invented crank");
        feed.set(true);
        open.set(false);
        check(in.getSlots() == 0 && in.insertItem(0, offered, false) == offered && out.extractItem(0, 1, false).isEmpty()
                && writes.get() == 5, "cached item face stayed open");
    }

    static void transfers() {
        var open = new AtomicBoolean(true);
        var store = new EnergyStorage(100);
        var wire = new LivePorts.Energy(new LivePorts.Bound<>(store, open::get));
        var tank = new FluidTank(1000);
        var hose = new LivePorts.Fluids(new LivePorts.Bound<>(tank, open::get));
        var water = new FluidStack(Fluids.WATER, 600);
        check(wire.receiveEnergy(150, true) == 100 && wire.getEnergyStored() == 0, "energy preview");
        check(hose.fill(water, FluidAction.SIMULATE) == 600 && tank.isEmpty(), "fluid preview");
        check(wire.receiveEnergy(130, false) == 100 && hose.fill(water, FluidAction.EXECUTE) == 600
                && hose.fill(water, FluidAction.EXECUTE) == 400, "wrong transfer capacity");
        open.set(false);
        check(!wire.canExtract() && !wire.canReceive() && wire.extractEnergy(20, false) == 0 && store.getEnergyStored() == 100,
                "stale energy transfer");
        check(hose.getTanks() == 0 && hose.drain(300, FluidAction.EXECUTE).isEmpty() && tank.getFluidAmount() == 1000,
                "stale fluid transfer");
        var used = new AtomicInteger();
        var feed = TransferSlot.inlet(s -> s.is(Items.COAL), (stack, simulate) -> {
            stack.shrink(1);
            if (!simulate) used.incrementAndGet();
        });
        var coal = new ItemStack(Items.COAL, 3);
        check(feed.insertItem(0, coal, true).getCount() == 2 && used.get() == 0, "spent fuel during simulation");
        check(feed.insertItem(0, coal, false).getCount() == 2 && coal.getCount() == 3 && used.get() == 1, "fuel cost");
    }

    static void wire(RegistryAccess access) {
        for (var face : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var mount = MachinePlates.Mount.FULL;
            var dial = new MachinePanel.Gauge(com.cybersicilian.exile_core.cue.Cue.Gauge.FILL, Items.BUCKET,
                    .25f, "25%", "", "fill");
            var plate = new MachinePlates.Plate(BlockPos.ZERO, face, MachinePanel.Era.MILL, List.of(dial, dial, dial), mount,
                    MachinePlates.Lever.HOLD);
            var point = net.minecraft.world.phys.Vec3.atLowerCornerOf(face.getCounterClockWise().getNormal()).scale(.29);
            var saved = plate.save();
            var copy = MachinePlates.Plate.load(saved);
            check(copy.equals(plate) && copy.hitsLever(face, point) && !copy.hitsLever(face.getOpposite(), point)
                    && !copy.hitsLever(face, point.scale(-1)) && !copy.hitsLever(face, point.add(0, .21, 0)),
                    "run lever hit box " + face);
            check(copy.reading(point) == -1 && copy.reading(point.scale(-1)) == 0
                    && copy.reading(point.scale(-.32)) == 1 && copy.reading(point.scale(.36)) == 2,
                    "pointed dial " + face);
            saved.remove("run");
            check(!MachinePlates.Plate.load(saved).hitsLever(face, point), "invisible lever on an old save");
        }
        var name = Component.literal("Factory Hall");
        var ghost = Component.literal("Speed").withStyle(s -> s.withHoverEvent(
                new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(new ItemStack(Items.BRICK)))));
        var ports = java.util.stream.IntStream.range(0, 90).mapToObj(i ->
                new MachinePanel.Port(MachinePanel.Link.ITEM_OUT, BlockPos.ZERO.east(i), "staging",
                        MachinePanel.Access.FITTED, net.minecraft.core.Direction.SOUTH)).toList();
        var stack = new ItemStack(Items.BRICK, 2);
        var input = new MachinePanel.Buffer(stack, .5f, 0, false, name, MachinePanel.Buffer.PUT | MachinePanel.Buffer.STROKE, "2/4");
        var batch = PanelReadings.batch(stack, new ItemStack(Items.BRICKS), 120, 2, 2000, 250, "gas").batch();
        var tuned = new MachinePanel.Fitted(new ItemStack(Items.GOLD_BLOCK), name, BlockPos.ZERO.west(), 2,
                MachinePanels.effects(new UpgradeEffect(.5, -.25, 0, 0, 0, false)));
        var high = new MachinePanel.Fitted(new ItemStack(Items.DIAMOND_BLOCK), name, BlockPos.ZERO.east(), 7,
                MachinePanels.effects(new UpgradeEffect(0, 0, .5, 0, 0, true)));
        var panel = new MachinePanel(BlockPos.ZERO, name, MachinePanel.Era.MILL,
                MachinePanel.State.of(MachinePanel.Kind.WORKING, name), List.of(),
                new MachinePanel.Flow(List.of(input), .5f, List.of()), new MachinePanel.Recipe(List.of(stack), false, true, batch),
                List.of(), new MachinePanel.Upgrades(List.of(tuned), 3, 2, 3, List.of(high), List.of(name, ghost)),
                List.of(), false, List.of(1), List.of(), ports, true);
        var encoded = MachinePanelCodec.encode(access, panel);
        instruments(access, panel, encoded);
        contents(access, panel, encoded);
        check(encoded.since(MachinePanelCodec.encode(access, panel)).mask() == 0, "identical snapshots differ");
        stack.shrink(1);
        var delta = MachinePanelCodec.encode(access, panel).since(encoded);
        check(Integer.bitCount(delta.mask()) == 2, "stack change resent unrelated bands");
        var after = MachinePanelCodec.decode(access, delta.applyTo(encoded), false);
        check(BlockPos.ZERO.west().equals(after.upgrades().fitted().getFirst().at()), "missing fitted location");
        check(MachinePanels.permitted(after.flow(), new MachinePanels.Act(BlockPos.ZERO, "crank", "in", 0))
                && !MachinePanels.permitted(after.flow(), new MachinePanels.Act(BlockPos.ZERO, "crank", "out", 0))
                && !MachinePanels.permitted(after.flow(), new MachinePanels.Act(BlockPos.ZERO, "crank", "in", 1)), "crank gate");
        var u = after.upgrades();
        check(u.fitted().getFirst().effects().get(1).figure().getString().equals("-25%")
                        && u.aboveGrade().getFirst().grade() == 7 && u.aboveGrade().getFirst().effects().size() == 2
                        && u.accepts().getFirst().equals(name), "lost cost or incorrectly counted a high-grade attachment");
        var hint = u.accepts().getLast().getStyle().getHoverEvent();
        check(hint != null && hint.getValue(HoverEvent.Action.SHOW_ITEM).getItemStack().is(Items.BRICK), "missing ghost");
        check(after.ports().equals(ports) && after.recipe().selectable() && !after.opens(), "missing ports or action");
        check(after.recipe().batch() != null && after.recipe().batch().ticks() == 120 && after.recipe().batch().limit() == 2
                && after.recipe().batch().costs().size() == 3 && after.recipe().batch().products().getFirst().icon().is(Items.BRICKS)
                && after.flow().in().getFirst().quantity().equals("2/4"), "missing cost, timing or storage reading");
        check(after.flow().in().getFirst().stack().getCount() == 1 && after.flow().in().getFirst().allows(MachinePanel.Buffer.PUT),
                "stale click state");
    }

    private static void instruments(RegistryAccess access, MachinePanel panel, PanelBands original) {
        var shears = new ItemStack(Items.SHEARS);
        shears.setDamageValue(shears.getMaxDamage() / 2);
        var wear = PanelSignals.Point.durability(shears).orElseThrow();
        check(wear.capacity() == shears.getMaxDamage() && wear.value() == shears.getMaxDamage() - shears.getDamageValue()
                && PanelSignals.Point.durability(ItemStack.EMPTY).isEmpty()
                && PanelSignals.Point.durability(new ItemStack(Items.BRICK)).isEmpty(), "invalid remaining uses");
        for (int action : new int[]{MachinePanel.Buffer.PUT, MachinePanel.Buffer.TAKE}) {
            var tool = new MachinePanel.Buffer(shears, 1, 0, false, panel.name(), action);
            var slot = new MachinePanel(panel.at(), panel.name(), panel.era(), panel.state(), panel.gauges(),
                    new MachinePanel.Flow(List.of(tool), .5f, List.of()), panel.recipe(), panel.settings(), panel.upgrades(),
                    panel.crew(), panel.worked(), panel.record(), panel.jobs(), panel.ports(), true);
            var reading = MachineSensors.readings(slot).get("wear");
            check(action == MachinePanel.Buffer.PUT ? reading == null : wear.equals(reading), "display icons have no wear");
        }
        var cold = new MachinePanel.Gauge(com.cybersicilian.exile_core.cue.Cue.Gauge.HEAT, Items.TORCH, 0, "-", "", "idle");
        var idle = new MachinePanel(panel.at(), panel.name(), panel.era(), panel.state(), List.of(cold), panel.flow(),
                panel.recipe(), panel.settings(), panel.upgrades(), panel.crew(), panel.worked(), panel.record(), panel.jobs(),
                panel.ports(), true);
        check(MachineSensors.readings(idle).get("heat") == null, "an absent workpiece has no temperature");
        var trace = new PanelSignals(List.of(wear, PanelSignals.Point.cycle(170, 600)),
                List.of(new PanelSignals.Change(70, 12345, MachinePanel.Kind.BLOCKED, Component.literal("Full"))));
        var observed = new MachinePanel(panel.at(), panel.name(), panel.era(), panel.state(), panel.gauges(), panel.flow(),
                panel.recipe(), panel.settings(), panel.upgrades(), panel.crew(), panel.worked(), panel.record(), panel.jobs(),
                panel.ports(), trace, true);
        var delta = MachinePanelCodec.encode(access, observed).since(original);
        check(Integer.bitCount(delta.mask()) == 1, "reading changed unrelated bands");
        check(trace.equals(MachinePanelCodec.decode(access, delta.applyTo(original), true).signals()), "lost the wear or fault");
    }

    /** Same acceptance path as the sight packet and the drawer. A band is replaced, never merged by slot. */
    private static void contents(RegistryAccess access, MachinePanel panel, PanelBands base) {
        var liquid=new FluidStack(Fluids.WATER,100);
        liquid.set(DataComponents.CUSTOM_NAME,Component.literal("Filtered"));
        var tool=new ItemStack(Items.SHEARS);
        tool.setDamageValue(39);
        var a=PanelResource.tank("tank.1.0",1,0,liquid,4000);
        var b=PanelResource.tank("tank.1.1",1,1,FluidStack.EMPTY,2000);
        var c=PanelResource.item("wear",-1,0,tool,1,1);
        var d=PanelResource.energy("charge.43.0",43,0,net.minecraft.resources.ResourceLocation.parse("neoforge:energy"),1200,8000);
        var frame=new PanelSignals(List.of(),List.of(),List.of(a,b,c,d));
        liquid.setAmount(13);
        tool.setDamageValue(201);
        a.fluid().setAmount(900);
        c.item().setDamageValue(220);
        check(a.fluid().getAmount()==100 && c.item().getDamageValue()==39,"mutable resources escaped");
        var full=base.withSignals(MachinePanelCodec.signals(access,frame));
        var delta=full.since(base);
        check(delta.mask()==1<<PanelBands.SIGNALS,"resource changes escaped their band");
        var restored=MachinePanelCodec.decode(access,delta.applyTo(base),true).signals();
        check(restored.content("tank")==null && restored.content("flow.1.0").amount()==100,"crossed tank channels");
        check(restored.content("tank.1.1").empty() && restored.content("tank.2.0")==null,"empty treated as unknown");
        check(a.sameChannel(restored.content("tank.1.0")) && c.sameChannel(restored.content("wear"))
                && d.sameChannel(restored.content("balance")),"stack components or energy lost");
        check(MachinePanelCodec.decode(access,base.since(full).applyTo(full),false).signals().contents().isEmpty(),
                "stale identity after empty snapshot");
        check(java.util.Arrays.equals(MachinePanelCodec.signals(access,frame.withoutContents()),
                MachinePanelCodec.signals(access,PanelSignals.EMPTY)),"old peers received an extension");
        var mismatched=new PanelSignals(List.of(new PanelSignals.Point("tank.1.0",99,4000,0,"mb","test")),
                List.of(),List.of(a));
        check(mismatched.content("tank.1.0")==null,"an unrelated vessel supplied the medium");
        check(!PanelResource.fluidName(a.fluid()).getString().isBlank(),"missing fluid name");
        var diverging=PanelResource.tank("tank.1.0",1,0,new FluidStack(Fluids.WATER,150),4000);
        check(!a.sameChannel(diverging),"different fluid component counted as flow");
        var trace=new SignalTrace();
        java.util.function.BiFunction<Long,PanelResource,PanelSignals> take=(time,sample)->{
            var amount=new PanelSignals.Point("tank",sample.amount(),4000,0,"mb","same");
            var signals=new PanelSignals(List.of(amount,amount.named(sample.key())),List.of(),List.of(sample));
            return trace.observe(new SignalTrace.Sample(time,0,panel.state(),signals));
        };
        check(take.apply(1L,a).get("flow")==null && take.apply(6L,diverging).get("flow")==null,"identity reset");
        var hot=PanelResource.tank("tank.1.0",1,0,new FluidStack(Fluids.LAVA,700),4000);
        check(take.apply(11L,hot).get("flow.1.0")==null,"fluid change looked like production");
        var empty=PanelResource.tank("tank.1.0",1,0,FluidStack.EMPTY,4000);
        var drained=take.apply(16L,empty);
        check(drained.get("flow").value()==-140 && drained.get("flow.1.0").value()==-140,"missing final transfer");
    }
}
