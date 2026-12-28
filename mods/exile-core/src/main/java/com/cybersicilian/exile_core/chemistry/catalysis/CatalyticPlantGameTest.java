package com.cybersicilian.exile_core.chemistry.catalysis;

import com.cybersicilian.exile_core.multiblock.form.Bays;
import static com.cybersicilian.exile_core.chemistry.catalysis.PlantStores.*;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CatalyticPlantGameTest {
    private CatalyticPlantGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "catalysis", timeoutTicks = 100)
    public static void twoChambersShareOnlyThroughACompleteHeader(GameTestHelper h) {
        var pipe = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:fluid_pipe"));
        if (pipe == Blocks.AIR || LiquidResonance.stack(250).isEmpty()) {
            h.succeed();
            return;
        }
        var level = h.getLevel();
        var frame = FormGameTest.build(h, CatalyticPlant.ID, FormGameTest.hammer());
        var second = frame.controller().east(5);
        try {
            frame.placed().forEach((p, state) -> h.setBlock(p.east(5), state));
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED
                    && FormGameTest.strikeAt(h, frame.struck().east(5), frame.hammer()) == FormService.Outcome.FORMED, "both plants form");
            var a = (FormedMasterBlockEntity) level.getBlockEntity(h.absolutePos(frame.controller()));
            var b = (FormedMasterBlockEntity) level.getBlockEntity(h.absolutePos(second));
            a.data().put(SAMPLE, new ItemStack(Items.LAPIS_LAZULI).save(level.registryAccess()));
            face(a, FEED).insertItem(0, new ItemStack(Items.COBBLESTONE, 16), false);
            carrier(a).fill(LiquidResonance.stack(50), EXECUTE);
            charge(a).receiveEnergy(1000, false);
            carrier(b).fill(LiquidResonance.stack(450), EXECUTE);
            charge(b).receiveEnergy(23000, false);
            h.assertTrue(CatalyticPlant.produce(a, 1) == 0, "no connection, no draw");
            for (int x = 0; x <= 5; x++) {
                h.setBlock(frame.controller().offset(x, 1, -1), pipe);
                h.setBlock(frame.controller().offset(x, 2, -1), Blocks.COPPER_BLOCK);
            }
            h.assertTrue(Bays.line(b).size() == 2 && CatalyticPlant.produce(a, 1) == 1, "aligned header works both ways");
            h.assertTrue(charge(a).getEnergyStored() == 0 && charge(b).getEnergyStored() == 12000
                    && carrier(a).getFluidInTank(0).isEmpty() && carrier(b).getFluidInTank(0).getAmount() == 250
                    && held(b, SAMPLE).isEmpty() && stock(b).table().isEmpty(), "split debit, no shared sample or product");
            h.setBlock(frame.controller().offset(2, 1, -1), Blocks.AIR);
            h.assertTrue(CatalyticPlant.produce(a, 1) == 0 && charge(b).getEnergyStored() == 12000
                    && stock(a).count() == 8, "a gap stops the next job before debits");
            h.succeed();
        } finally {
            for (int x = 0; x <= 5; x++) for (int y = 1; y <= 2; y++)
                h.setBlock(frame.controller().offset(x, y, -1), Blocks.AIR);
            h.setBlock(second, Blocks.AIR);
            frame.placed().keySet().forEach(p -> h.setBlock(p.east(5), Blocks.AIR));
            FormGameTest.clear(h, frame);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "catalysis", timeoutTicks = 100)
    public static void oilNeedsAFullBucketAndFreeTankSpace(GameTestHelper h) {
        var bucket = item("oritech:still_oil_bucket");
        if (bucket.isEmpty() || LiquidResonance.stack(500).isEmpty()) {
            h.succeed(); // Optional integrations absent in a core-only run.
            return;
        }
        var frame = FormGameTest.build(h, CatalyticPlant.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "plant forms");
            var level = h.getLevel();
            var m = (FormedMasterBlockEntity) level.getBlockEntity(h.absolutePos(frame.controller()));
            m.data().put(SAMPLE, bucket.save(level.registryAccess()));
            face(m, FEED).insertItem(0, new ItemStack(Items.CHARCOAL, 16), false);
            carrier(m).fill(LiquidResonance.stack(500), EXECUTE);
            for (int i = 0; i < 4; i++) charge(m).receiveEnergy(20000, false);
            var oil = fluid(CatalyticPlant.route(m));
            h.assertFalse(oil.isEmpty(), "oil registered");
            var tank = product(m);
            h.assertTrue(tank.fill(oil, EXECUTE) == 0, "output is drain-only");
            FormedFluidFaces.Tank.put(m, PRODUCT, Catalysis.TANK, oil.copyWithAmount(15000));
            h.assertTrue(CatalyticPlant.produce(m, 2) == 1 && stock(m).count() == 8, "only one batch fits");
            h.assertTrue(tank.drain(1000, EXECUTE).getAmount() == 1000, "pipe draws one bucket");
            h.assertTrue(CatalyticPlant.produce(m, 1) == 1 && held(m, SAMPLE).is(bucket.getItem()), "full bucket reused");
        } finally {
            FormGameTest.clear(h, frame);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "catalysis", timeoutTicks = 100)
    public static void retainedSampleAndBackpressure(GameTestHelper h) {
        var level = h.getLevel();
        var frame = FormGameTest.build(h, CatalyticPlant.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "plant forms");
            var pos = h.absolutePos(frame.controller());
            if (!(level.getBlockEntity(pos) instanceof FormedMasterBlockEntity m)) throw new AssertionError("no plant");
            var inlet = face(m, FEED);
            var outlet = face(m, OUT);
            var cobble = new ItemStack(Items.COBBLESTONE, 24);
            h.assertTrue(face(m, SAMPLE) == null && face(m, CATALYST) == null, "no access to either original");
            h.assertFalse(inlet.isItemValid(0, cobble), "no route until a sample is seated");
            m.data().put(SAMPLE, new ItemStack(Items.LAPIS_LAZULI).save(level.registryAccess()));
            h.assertFalse(inlet.isItemValid(0, new ItemStack(Items.GLASS)), "reject wrong feed");
            h.assertTrue(inlet.insertItem(0, cobble, true).isEmpty() && stock(m).count() == 0, "simulation is free");
            h.assertTrue(inlet.insertItem(0, cobble, false).isEmpty(), "hopper loads");
            h.assertTrue(inlet.extractItem(0, 64, false).isEmpty(), "inlet cannot be drained");
            if (!LiquidResonance.stack(750).isEmpty()) {
                carrier(m).fill(LiquidResonance.stack(750), EXECUTE);
                charge(m).receiveEnergy(24000, false);
                charge(m).receiveEnergy(12000, false);
                h.assertTrue(CatalyticPlant.produce(m, 1) == 1 && CatalyticPlant.produce(m, 1) == 1, "two batches");
                var out = outlet.extractItem(0, 64, false);
                h.assertTrue(out.is(Items.LAPIS_LAZULI) && out.getCount() == 16, "two batches exported");
                var full = stock(m);
                full.lay(new ItemStack(Items.GLASS, 256));
                save(m, full);
                h.assertTrue(CatalyticPlant.produce(m, 1) == 0 && stock(m).count() == 8
                        && charge(m).getEnergyStored() == 12000 && carrier(m).getFluidInTank(0).getAmount() == 250,
                        "blocked output spends nothing");
                outlet.extractItem(0, 64, false);
                h.assertTrue(CatalyticPlant.produce(m, 2) == 1 && stock(m).count() == 0, "one further batch fits");
                h.assertTrue(outlet.extractItem(3, 64, false).getCount() == 8, "last batch exported");
            }
            h.assertTrue(held(m, SAMPLE).getCount() == 1 && held(m, SAMPLE).is(Items.LAPIS_LAZULI), "sample retained");
            level.destroyBlock(pos.west(), true);
            int recovered = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).stream()
                    .map(ItemEntity::getItem).filter(i -> i.is(Items.LAPIS_LAZULI)).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(recovered == 1, "dismantling returns the original once");
            h.succeed();
        } finally {
            FormGameTest.clear(h, frame);
        }
    }
}
