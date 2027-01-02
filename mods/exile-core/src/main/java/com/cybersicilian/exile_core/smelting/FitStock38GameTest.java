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

/** Withdraws a blocked batch and retries with the native furnace operation. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitStock38GameTest {
    private FitStock38GameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="fitstock38")
    public static void removedInputCannotProduceOrSpendAfterBlockedAttempt(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(SinteringFurnace.ID), "furnace fixture unavailable");
        var level = h.getLevel();
        var frame = FormGameTest.build(h, SinteringFurnace.ID, FormGameTest.hammer());
        try {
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
            h.assertTrue(SinteringFurnace.load(master, SinteringFurnace.stock(master), input) == recipe.inCount(), "first load failed");
            FormedFluidFaces.Tank.put(master, SinteringFurnace.GAS_KEY, SinteringFurnace.TANK_MB,
                    new FluidStack(argon, recipe.argonMb()));
            var charge = SinteringFurnace.charge(master);
            for (int i = 0; i < 4; i++) charge.receiveEnergy(recipe.fe(), false);
            int beforePaid = charge.getEnergyStored();
            h.assertTrue(SinteringFurnace.sinter(master, 1) == recipe.output().getCount(), "first batch failed");
            h.assertTrue(SinteringFurnace.argon(master) == 0 && charge.getEnergyStored() == beforePaid - recipe.fe(), "first batch was not paid");
            var second = powder.copyWithCount(recipe.inCount());
            h.assertTrue(SinteringFurnace.load(master, SinteringFurnace.stock(master), second) == recipe.inCount(), "second load failed");
            int heldPower = charge.getEnergyStored();
            h.assertTrue(heldPower >= recipe.fe(), "insufficient power for retry");
            int heldOutput = SinteringFurnace.stock(master).onTable(recipe.output());
            h.assertTrue(heldOutput == recipe.output().getCount(), "paid output missing");
            h.assertTrue(SinteringFurnace.sinter(master, 1) == 0, "batch advanced without argon");
            h.assertTrue(SinteringFurnace.stock(master).count() == recipe.inCount()
                    && SinteringFurnace.stock(master).onTable(recipe.output()) == heldOutput
                    && charge.getEnergyStored() == heldPower && SinteringFurnace.argon(master) == 0,
                    "blocked attempt changed stock, output or supplies");
            var stock = SinteringFurnace.stock(master);
            var withdrawn = stock.clearBed();
            h.assertTrue(withdrawn.stream().mapToInt(ItemStack::getCount).sum() == recipe.inCount()
                    && withdrawn.stream().allMatch(stack -> ItemStack.isSameItemSameComponents(stack, powder)), "withdrawn input changed");
            SinteringFurnace.save(master, stock);
            h.assertTrue(SinteringFurnace.stock(master).total() == 0, "input remained after withdrawal");
            FormedFluidFaces.Tank.put(master, SinteringFurnace.GAS_KEY, SinteringFurnace.TANK_MB,
                    new FluidStack(argon, recipe.argonMb()));
            int suppliedGas = SinteringFurnace.argon(master);
            h.assertTrue(suppliedGas == recipe.argonMb(), "argon refill failed");
            h.assertTrue(SinteringFurnace.sinter(master, 1) == 0, "batch advanced without input");
            h.assertTrue(SinteringFurnace.stock(master).total() == 0
                    && SinteringFurnace.stock(master).onTable(recipe.output()) == heldOutput
                    && charge.getEnergyStored() == heldPower && SinteringFurnace.argon(master) == suppliedGas,
                    "empty retry changed stock, output or supplies");
            h.succeed();
        } finally {
            FormGameTest.clear(h, frame);
        }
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
