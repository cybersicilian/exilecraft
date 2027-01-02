package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.google.gson.JsonArray;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises a blocked vent on a formed furnace with output from a paid batch. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Scenario38GameTest {
    private Scenario38GameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="scenario38")
    public static void blockedVentRetainsPaidOutputUntilClear(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(SinteringFurnace.ID), "furnace fixture unavailable");
        var level = h.getLevel();
        var frame = FormGameTest.build(h, SinteringFurnace.ID, FormGameTest.hammer());
        try {
            h.assertTrue(!frame.hammer().isEmpty(), "forming hammer required");
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "formation failed");
            var master = (FormedMasterBlockEntity) level.getBlockEntity(h.absolutePos(frame.controller()));
            h.assertTrue(master != null, "missing master");
            h.assertTrue(FormedParts.loadedMaster(level, Bays.at(master, 0, 1, -2)).orElse(null) == master,
                    "ram member is not loaded and linked to the master");
            var powder = powder();
            var recipe = SinteringFurnace.match(powder).orElseThrow();
            var argon = BuiltInRegistries.FLUID.getTag(SinteringFurnace.ARGON)
                    .flatMap(set -> set.stream().findFirst()).orElseThrow().value();
            var input = powder.copyWithCount(recipe.inCount());
            h.assertTrue(SinteringFurnace.load(master, SinteringFurnace.stock(master), input) == recipe.inCount(), "load failed");
            FormedFluidFaces.Tank.put(master, SinteringFurnace.GAS_KEY, SinteringFurnace.TANK_MB,
                    new FluidStack(argon, recipe.argonMb()));
            var charge = SinteringFurnace.charge(master);
            for (int i = 0; i < 4; i++) charge.receiveEnergy(recipe.fe(), false);
            int before = charge.getEnergyStored();
            h.assertTrue(SinteringFurnace.sinter(master, 1) == recipe.output().getCount(), "batch failed");
            h.assertTrue(SinteringFurnace.argon(master) == 0 && charge.getEnergyStored() == before - recipe.fe(), "batch not paid");
            var cold = SinteringFurnace.stock(master);
            var paid = cold.lift(-1);
            h.assertTrue(paid.size() == 1 && ItemStack.isSameItemSameComponents(paid.getFirst(), recipe.output())
                    && paid.getFirst().getCount() == recipe.output().getCount(), "wrong paid output");
            SinteringFurnace.save(master, cold);
            // Seed the legacy pending tray with the actual paid output, as in the recovery fixture.
            var hot = FormedStock.empty(SinteringFurnace.OUTPUT_SLOTS);
            hot.lay(paid.getFirst());
            hot.write(master.data(), "sinter_cooling", level.registryAccess());
            master.data().putInt("sinter_heat", 1);
            var vent = Bays.at(master, 2, 3, -2);
            level.setBlockAndUpdate(vent, Blocks.STONE.defaultBlockState());
            SinterTools.tick(master, level);
            h.assertTrue(master.data().getInt("sinter_heat") == 1
                    && SinterTools.hot(master).onTable(recipe.output()) == recipe.output().getCount()
                    && SinteringFurnace.stock(master).onTable(recipe.output()) == 0, "blocked vent changed output or heat");
            level.setBlockAndUpdate(vent, Blocks.AIR.defaultBlockState());
            SinterTools.tick(master, level);
            h.assertTrue(!master.data().contains("sinter_cooling")
                    && SinteringFurnace.stock(master).onTable(recipe.output()) == recipe.output().getCount(), "cleared vent did not release paid output");
            SinterTools.tick(master, level);
            h.assertTrue(SinteringFurnace.stock(master).onTable(recipe.output()) == recipe.output().getCount(), "retry duplicated output");
        } finally {
            FormGameTest.clear(h, frame);
        }
        h.succeed();
    }

    private static ItemStack powder() {
        for (var e : GsonHelper.getAsJsonArray(SinteringFurnace.spec(), "recipes", new JsonArray())) {
            if (!e.isJsonObject()) continue;
            String id = GsonHelper.getAsString(e.getAsJsonObject(), "in", "");
            var item = id.startsWith("#")
                    ? BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(id.substring(1))))
                        .flatMap(set -> set.stream().findFirst()).map(holder -> new ItemStack(holder.value()))
                    : BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(ItemStack::new);
            if (item.isPresent() && SinteringFurnace.match(item.get()).isPresent()) return item.get();
        }
        throw new AssertionError("No available sintering recipe input");
    }
}
