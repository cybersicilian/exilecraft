package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.google.gson.JsonArray;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Recovery of real paid output and a legacy zero-count bed on a conventionally formed furnace. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SinterRecoveryCycleGameTest {
    private SinterRecoveryCycleGameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="sinter_recovery")
    public static void paidOutputResumesAndStaleStockPromotes(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(SinteringFurnace.ID), "furnace fixture unavailable");
        var level = h.getLevel();
        var frame = FormGameTest.build(h, SinteringFurnace.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "formation failed");
            var master = (FormedMasterBlockEntity) level.getBlockEntity(h.absolutePos(frame.controller()));
            h.assertTrue(master != null, "missing master");
            var powder = powder();
            var recipe = SinteringFurnace.match(powder).orElseThrow();
            var argon = BuiltInRegistries.FLUID.getTag(SinteringFurnace.ARGON)
                    .flatMap(set -> set.stream().findFirst()).orElseThrow().value();
            var input = powder.copyWithCount(recipe.inCount());
            h.assertTrue(SinteringFurnace.load(master, SinteringFurnace.stock(master), input) == recipe.inCount(), "load failed");
            FormedFluidFaces.Tank.put(master, SinteringFurnace.GAS_KEY, SinteringFurnace.TANK_MB,
                    new FluidStack(argon, recipe.argonMb()));
            var charge = SinteringFurnace.charge(master);
            for (int i=0; i<4; i++) charge.receiveEnergy(recipe.fe(), false);
            int before = charge.getEnergyStored();
            h.assertTrue(SinteringFurnace.sinter(master, 1) == recipe.output().getCount(), "batch failed");
            h.assertTrue(SinteringFurnace.argon(master) == 0 && charge.getEnergyStored() == before-recipe.fe(), "batch was not paid");
            var stock = SinteringFurnace.stock(master);
            var actual = stock.lift(-1);
            h.assertTrue(actual.size() == 1 && ItemStack.isSameItemSameComponents(actual.getFirst(), recipe.output())
                    && actual.getFirst().getCount() == recipe.output().getCount(), "wrong paid output");
            SinteringFurnace.save(master, stock);
            // Model an older save containing this actual paid output on the pending tray.
            var hot = FormedStock.empty(SinteringFurnace.OUTPUT_SLOTS);
            hot.lay(actual.getFirst());
            hot.write(master.data(), "sinter_cooling", level.registryAccess());
            master.data().putInt("sinter_heat", 1);
            var saved = master.data().copy();
            master.data().remove("sinter_cooling");
            master.data().remove("sinter_heat");
            master.data().put("sinter_cooling", saved.getCompound("sinter_cooling").copy());
            master.data().putInt("sinter_heat", saved.getInt("sinter_heat"));
            var vent = com.cybersicilian.exile_core.multiblock.form.Bays.at(master,2,3,-2);
            level.setBlockAndUpdate(vent, Blocks.AIR.defaultBlockState());
            SinterTools.tick(master, level);
            h.assertTrue(!master.data().contains("sinter_cooling")
                    && SinteringFurnace.stock(master).onTable(recipe.output()) == recipe.output().getCount(),
                    "resumed paid output did not reach chute");
            SinterTools.tick(master, level);
            h.assertTrue(SinteringFurnace.stock(master).onTable(recipe.output()) == recipe.output().getCount(), "output duplicated");

            var body = master.data().getCompound(SinteringFurnace.STOCK);
            body.put("kind", new ItemStack(Items.STONE).save(level.registryAccess()));
            body.putInt("count", 0);
            var row = new CompoundTag();
            row.put("kind", powder.copyWithCount(1).save(level.registryAccess()));
            row.putInt("count", recipe.inCount());
            var reserves = new ListTag();
            reserves.add(row);
            body.put("reserves", reserves);
            var recovered = SinteringFurnace.stock(master);
            h.assertTrue(recovered.count() == recipe.inCount() && recovered.kinds() == 1
                    && ItemStack.isSameItemSameComponents(recovered.kind(), powder)
                    && recovered.onTable(recipe.output()) == recipe.output().getCount(), "stale stock recovery lost bed or output");
            SinteringFurnace.save(master, recovered);
            h.assertTrue(SinteringFurnace.stock(master).count() == recipe.inCount(), "recovered stock did not persist");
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
