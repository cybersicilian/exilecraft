package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.continence.ExileContinence;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The reclaimer's done criteria (#2349): the plant built from its own file forms when its frame is struck with a
 * forming hammer; four night soil and two bone meal (the digester's sludge) put in the inlet (a real barrel) settle into
 * 1000 mB of water in the tank (a real Create tank) and four solids, and the press makes one fertiliser into the outlet
 * (a real barrel); set to soil, eight rot press into one rich soil; the valve's plate shows the water; breaking the
 * frame unforms it and leaves the tank standing with its water. Cycles are run directly, as the clock is the master's.
 * Without the definition, a forming hammer, a frame block or either product's mod, the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ReclaimerGameTest {
    private ReclaimerGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "reclaimer", timeoutTicks = 100)
    public static void aReclaimerFormsPressesAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(Reclaimer.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && TestMultiblocks.canBuild(pattern.get());
        ReclaimerSpec spec = ReclaimerSpec.of(Reclaimer.ID);
        if (!present || hammer.isEmpty() || !spec.fertiliser().present() || !spec.soil().present()) {
            ExileCore.LOGGER.warn("Reclaimer GameTest skipped: definition {}, a hammer, a frame block or a product missing", Reclaimer.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            TestMultiblocks.build(level, p, controller);
            BlockPos frame = controller.offset(1, 0, 0);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, frame, player, hammer.get()) == FormService.Outcome.FORMED, "the reclaimer didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the valve");

            IItemHandler inlet = Reclaimer.items(master, level, Reclaimer.INLET);
            h.assertTrue(inlet != null, "the inlet is a real barrel");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(ExileContinence.NIGHT_SOIL.get(), 4), false).isEmpty(), "night soil goes in");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(Items.BONE_MEAL, 2), false).isEmpty(), "the digester's sludge goes in");

            Reclaimer.Cycle dark = Reclaimer.cycle(master, level, 1);
            h.assertTrue(dark.pressed() == 0 && dark.step() == Reclaimer.Step.NO_BEAM, "with no laser charge the press waits (got " + dark.step() + ")");
            h.assertTrue(dark.sewage() == 4, "settling needs no power: four night soil settle (got " + dark.sewage() + ")");
            h.assertTrue(ReclaimerPanel.state(master).kind() == MachinePanel.Kind.STARVED, "an uncharged reclaimer shows it starves for a laser");
            var settling = MachineActivity.state(master.data()).copy();
            h.assertTrue(settling.getInt("sewage") == 4 && settling.getInt("added_sludge") == 2
                    && settling.getInt("scraps") == 0 && settling.getLong("charge_used") == 0
                    && settling.getInt("water_mb") == 4 * spec.waterPerSewage(), "passive settling");
            BeamCharge.fill(master, Reclaimer.CHARGE_FE, Reclaimer.CHARGE_FE);
            Reclaimer.Cycle c = Reclaimer.cycle(master, level, 1);
            h.assertTrue(c.step() == Reclaimer.Step.PRESSED && BeamCharge.get(master) == Reclaimer.CHARGE_FE - Reclaimer.PRESS_FE, "the pressing spends its charge");
            var pressed = MachineActivity.state(master.data()).copy();
            h.assertTrue(pressed.getInt("water_mb") == 0 && pressed.getInt("pressed") == 1
                    && pressed.getInt("spent_sludge") == 1 && pressed.getLong("charge_used") == Reclaimer.PRESS_FE,
                    "press ran the passive half twice");
            IFluidHandler tank = Reclaimer.water(master, level);
            h.assertTrue(tank != null && tank.getFluidInTank(0).getAmount() == 4 * spec.waterPerSewage(), "their water stands in the tank");
            h.assertTrue(c.pressed() == 1, "the press makes one fertiliser");
            IItemHandler outlet = Reclaimer.items(master, level, Reclaimer.OUTLET);
            h.assertTrue(outlet != null && count(outlet, spec.fertiliser().item()) == 1, "the fertiliser is in the outlet");
            h.assertTrue(Math.round(Reclaimer.solids(master)) == 2 && Reclaimer.sludge(master) == 1, "two solids and one sludge wait in the drum");

            MachineSettings.set(master, ReclaimerPanel.PRESS_SETTING, 1);
            h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet, new ItemStack(ExileFood.ROT.get(), 6), false).isEmpty(), "rot goes in");
            Reclaimer.Cycle soil = Reclaimer.cycle(master, level, 1);
            h.assertTrue(soil.pressed() == 1 && count(outlet, spec.soil().item()) == 1, "set to soil, eight solids press into rich soil");

            var dry = MachineActivity.state(master.data());
            h.assertTrue(dry.getInt("scraps") == 6 && dry.getInt("sewage") == 0 && dry.getInt("water_mb") == 0
                    && dry.getInt("spent_solids") == 8 && dry.getInt("spent_sludge") == 0, "soil used the wet path");
            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(1).share() > 0f, "the valve's plate shows the water");

            var marked=new ItemStack(ExileFood.ROT.get(),3);
            marked.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Drum Lot 44"));
            h.assertTrue(ItemHandlerHelper.insertItemStacked(inlet,marked.copy(),false).isEmpty(),"marked lot admitted");
            Reclaimer.intake(master,level,spec);
            h.assertTrue(ReclaimerReserve.balance(master)==3,"unprocessed lot kept in the drum");
            BlockPos tankAt = Reclaimer.cell(master, Reclaimer.WATER).orElseThrow();
            level.destroyBlock(frame, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the frame unforms the reclaimer");
            IFluidHandler standing = level.getCapability(Capabilities.FluidHandler.BLOCK, tankAt, null);
            h.assertTrue(standing != null && standing.getFluidInTank(0).getAmount() == 4 * spec.waterPerSewage(), "the tank stands with its water");
            var drops=level.getEntitiesOfClass(ItemEntity.class,new net.minecraft.world.phys.AABB(controller).inflate(3));
            int returned=drops.stream().map(ItemEntity::getItem).filter(it->ItemStack.isSameItemSameComponents(it,marked))
                    .mapToInt(ItemStack::getCount).sum();
            h.assertTrue(returned==3,"all and only untouched marked scraps returned");
            h.assertTrue(drops.stream().filter(e->e.getItem().getItem() instanceof ReclaimerReserve).count()==1,
                    "unused beam charge returns in one reserve");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }
}
