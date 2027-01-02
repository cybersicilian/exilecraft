package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.dissolving.DissolvingPlant;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Palette and native tank capability coverage; the paid rack needs a separate live fixture. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LeachTierGameTest {
    private static final String[] TANKS = {"create:fluid_tank", "exile_core:reinforced_fluid_tank",
            "exile_core:laminated_fluid_tank"};
    private LeachTierGameTest() {}

    @GameTest(template = "empty", batch = "leach_tiers")
    public static void paletteAndLeachYard(GameTestHelper h) {
        var keys = JsonParser.parseString("""
                {"A":"create:fluid_tank", "B":["minecraft:stone","create:fluid_tank",
                "exile_core:reinforced_fluid_tank"], "C":"create:fluid_pipe",
                "D":"exile_core:laminated_fluid_tank"}
                """).getAsJsonObject();
        ServiceYards.expandTankPalette(keys);
        h.assertTrue(keys.getAsJsonArray("A").size() == 3 && keys.getAsJsonArray("B").size() == 4,
                "tank alternatives or duplicate handling");
        h.assertTrue(keys.get("C").getAsString().equals("create:fluid_pipe")
                && keys.get("D").getAsString().equals("exile_core:laminated_fluid_tank"),
                "unrelated or explicitly tier-only choice broadened");
        var plan = ServiceYards.definition(ResourceLocation.parse("exile_core:dissolving_plant"));
        h.assertTrue(plan != null, "leach yard missing");
        var cells = new java.util.ArrayList<>(plan.cells());
        for (var course : plan.sections().courses()) cells.addAll(course);
        long tanks = cells.stream().filter(c -> c.key().equals("E")).count();
        h.assertTrue(tanks > 3, "base and extension tanks missing");
        for (var cell : cells) if (cell.key().equals("E")) {
            for (var id : TANKS) h.assertTrue(cell.choices().accepts(ResourceLocation.parse(id)),
                    "leach tank rejected " + id);
            h.assertFalse(cell.choices().accepts(ResourceLocation.parse("minecraft:stone")), "tank accepted stone");
        }
        for (var id : TANKS) {
            var fit = plan.sections().inspect(plan.cells(), c -> c.key().equals("E")
                    ? ResourceLocation.parse(id) : c.choices().options().getFirst());
            h.assertTrue(fit.built() && fit.sections() == 2, "yard rejected " + id);
        }
        var broken = plan.sections().inspect(plan.cells(), c -> c.key().equals("G")
                ? ResourceLocation.parse("minecraft:stone") : c.choices().options().getFirst());
        h.assertFalse(broken.built(), "non-pump satisfied pump role");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "leach_tiers")
    public static void tierTankFacesOfferAcid(GameTestHelper h) {
        var level = h.getLevel();
        var acid = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse("chemlib:hydrochloric_acid_fluid")).orElseThrow();
        h.assertTrue(acid.defaultFluidState().is(DissolvingPlant.ACID), "acid tag missing");
        for (int i = 0; i < TANKS.length; i++) {
            var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(TANKS[i])).orElseThrow();
            h.setBlock(new BlockPos(1 + i * 2, 1, 1), block);
        }
        h.runAfterDelay(12, () -> {
            for (int i = 0; i < TANKS.length; i++) {
                var pos = h.absolutePos(new BlockPos(1 + i * 2, 1, 1));
                var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.NORTH);
                h.assertTrue(tank != null, "missing tank face " + TANKS[i]);
                var sample = new FluidStack(acid, 100);
                h.assertTrue(tank.fill(sample, FluidAction.EXECUTE) == 100, "fill " + TANKS[i]);
                var quote = tank.drain(100, FluidAction.SIMULATE);
                h.assertTrue(quote.getAmount() == 100 && FluidStack.isSameFluidSameComponents(quote, sample),
                        "quote " + TANKS[i]);
                var got = tank.drain(quote.copy(), FluidAction.EXECUTE);
                h.assertTrue(got.getAmount() == 100 && FluidStack.isSameFluidSameComponents(got, quote),
                        "drain " + TANKS[i]);
            }
            h.succeed();
        });
    }
}
