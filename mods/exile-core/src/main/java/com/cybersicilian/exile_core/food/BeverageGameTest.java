package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Beverages are fluids: the table loads without a bad row, every row whose mods are loaded resolves to a drink, a
 * source fluid and a container, and Exile Core's own drink fluids are registered whole (type, source, flowing). The
 * dev run loads only Exile Core, so the other mods' rows are checked by their ids' namespaces, not their items; the
 * recipes the table makes are checked by {@code tools/beverages/gen_beverages.py --check}.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BeverageGameTest {
    private BeverageGameTest() {}

    @GameTest(template = "empty")
    public static void tableResolves(GameTestHelper helper) {
        List<Beverages.Row> rows = Beverages.INSTANCE.rows();
        if (Beverages.INSTANCE.errors() > 0 || rows.size() < 40) {
            helper.fail(Beverages.INSTANCE.errors() + " bad beverage rows; " + rows.size() + " loaded");
            return;
        }
        for (Beverages.Row row : rows) {
            boolean loaded = Stream.of(row.drink(), row.fluid(), row.container()).map(ResourceLocation::getNamespace)
                    .allMatch(ns -> ns.equals("minecraft") || ModList.get().isLoaded(ns));
            if (row.mb() <= 0) helper.fail(row.drink() + " serves " + row.mb() + " mB");
            if (!loaded) continue;
            Beverages.Resolved r = row.resolve().orElse(null);
            if (r == null) {
                helper.fail(row.drink() + ": its mods are loaded but an id is missing");
                return;
            }
            if (!r.fluid().isSource(r.fluid().defaultFluidState())) helper.fail(row.fluid() + " is not a source fluid");
        }
        Beverages.Resolved tea = rows.stream().filter(r -> r.drink().getPath().equals("herb_tea")).findFirst()
                .flatMap(Beverages.Row::resolve).orElse(null);
        if (tea == null || tea.drink() != CampfireRegistry.HERB_TEA.get() || tea.container() != Items.GLASS_BOTTLE
                || tea.fluid() != fluid("herb_tea")) {
            helper.fail("herb tea does not resolve to its item, its fluid and a glass bottle: " + tea);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void drinkFluidsRegistered(GameTestHelper helper) {
        for (Beverages.DrinkFluid f : Beverages.FLUIDS) {
            Fluid source = fluid(f.name());
            Fluid flowing = fluid("flowing_" + f.name());
            if (source != f.source().get() || flowing != f.flowing().get()) {
                helper.fail(f.name() + " is not registered under its own ids");
                return;
            }
            if (source.getFluidType() != f.type().get() || flowing.getFluidType() != f.type().get()
                    || f.flowing().get().getSource() != source || !source.isSource(source.defaultFluidState())) {
                helper.fail(f.name() + ": type, source and flowing do not agree");
                return;
            }
        }
        helper.succeed();
    }

    private static Fluid fluid(String path) {
        return BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }
}
