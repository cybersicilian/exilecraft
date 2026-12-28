package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.gaswash.GasWashPlant;
import com.cybersicilian.exile_core.stock.MachineShop;
import com.cybersicilian.exile_core.stock.MetalStock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FittingsGameTest {
    private FittingsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void specialistMounts(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("oritech") || !net.neoforged.fml.ModList.get().isLoaded("chemlib")
                || !net.neoforged.fml.ModList.get().isLoaded("create")) { h.succeed(); return; }
        check(h, "machine_shop", "laser", MachineShop::laserGrade);
        check(h, "gas_wash_plant", "acid", GasWashPlant::acidGrade);
        h.succeed();
    }

    /** Keep one automation connection open while the module is fitted and removed. */
    private static java.util.function.BooleanSupplier feed(GameTestHelper h, FormedMasterBlockEntity m, String role) {
        if (role.equals("laser")) {
            var rack = FormedItemFaces.at(h.getLevel(), m.worldPos(m.layout().cellsOf("rack").getFirst()));
            var plate = MetalStock.pressed(h.getLevel(), new ItemStack(Items.IRON_INGOT));
            h.assertTrue(rack != null && !plate.isEmpty(), "requires the shop rack and iron pressing recipe");
            return () -> rack.insertItem(0, plate.copyWithCount(1), true).isEmpty();
        }
        var manifold = GasWashPlant.manifold(m);
        var acid = BuiltInRegistries.FLUID.getTag(GasWashPlant.ACID).orElseThrow().stream().findFirst().orElseThrow();
        return () -> manifold.fill(new FluidStack(acid.value(), 250), FluidAction.SIMULATE) == 250;
    }

    private static void check(GameTestHelper h, String family, String role, java.util.function.Predicate<FormedMachine> enabled) {
        var level = h.getLevel();
        var frame = FormGameTest.build(h, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, family), FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, family + " failed to form");
            var m = (FormedMasterBlockEntity) level.getBlockEntity(h.absolutePos(frame.controller()));
            var mount = Fittings.of(m).mounts().stream().filter(a -> a.role().equals(role)).findFirst().orElseThrow();
            var site = Fittings.site(m, mount).orElseThrow();
            h.assertTrue(level.isEmptyBlock(site.at()) && !enabled.test(m), "base machine or layout");
            var feed = feed(h, m, role);
            h.assertFalse(feed.getAsBoolean(), "base machine took specialist stock");
            var block = BuiltInRegistries.BLOCK.getOptional(mount.block()).orElseThrow();
            try {
                level.setBlockAndUpdate(site.at(), BuiltInRegistries.BLOCK.getOptional(
                        ResourceLocation.parse("oritech:machine_speed_addon")).orElseThrow().defaultBlockState());
                h.assertFalse(enabled.test(m), "unrelated modifier granted " + role);
                level.setBlockAndUpdate(site.at(), block.defaultBlockState());
                h.assertTrue(enabled.test(m), "missing " + role);
                h.assertTrue(feed.getAsBoolean(), "fitting didn't admit specialist stock");
                var copy = new FormedBody();
                copy.load(m.body().save());
                h.assertTrue(copy.badges().equals(m.body().badges()) && !copy.badges().isEmpty(), "lost fitting coordinates");
            } finally {
                level.setBlockAndUpdate(site.at(), Blocks.AIR.defaultBlockState());
            }
            h.assertFalse(enabled.test(m), "stale " + role);
            h.assertFalse(feed.getAsBoolean(), "cached port still accepts stock after removal");
        } finally { FormGameTest.clear(h, frame); }
    }
}
