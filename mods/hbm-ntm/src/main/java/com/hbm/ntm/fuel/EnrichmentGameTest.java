package com.hbm.ntm.fuel;

import com.hbm.ntm.HbmNtm;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The centrifuge cascade (#2523's done-when): natural UF6 piped through Oritech's centrifuge, a grade per pass, reaches
 * weapons grade in as many passes as {@link UraniumGrade} has steps, and each pass's output is the next grade's
 * fluid. It walks the loaded {@code oritech:centrifuge_fluid} recipes as the machine would pick them (by the fluid in
 * its input tank). The port does not compile against Oritech (plan § 3: data only), so the recipe's fluid accessors
 * are read by name; without Oritech (a plain {@code runGameTestServer}) only the grade ladder is checked. Run with
 * {@code -PwithOritech=<fork jar>} for the cascade.
 */
@GameTestHolder(HbmNtm.MODID)
@PrefixGameTestTemplate(false)
public final class EnrichmentGameTest {
    private EnrichmentGameTest() {}

    @GameTest(template = "empty")
    public static void cascadeReachesWeaponsGrade(GameTestHelper helper) {
        int steps = UraniumGrade.NATURAL.passesTo(UraniumGrade.WEAPONS);
        helper.assertTrue(steps > 0, "the grade ladder never reaches weapons grade");
        helper.assertTrue(UraniumGrade.REACTOR.u235 > UraniumGrade.NATURAL.u235 && UraniumGrade.WEAPONS.u235 > UraniumGrade.REACTOR.u235,
                "grades are not in rising U-235 order");
        if (!ModList.get().isLoaded("oritech")) {
            helper.succeed();
            return;
        }
        List<RecipeHolder<?>> centrifuge = helper.getLevel().getRecipeManager().getRecipes().stream()
                .filter(h -> h.id().getNamespace().equals(HbmNtm.MODID) && h.id().getPath().startsWith("centrifuge/"))
                .toList();
        helper.assertTrue(!centrifuge.isEmpty(), "no hbm:centrifuge/* recipe loaded (Oritech is installed)");

        UraniumGrade grade = UraniumGrade.NATURAL;
        int passes = 0;
        while (grade != UraniumGrade.WEAPONS) {
            Optional<Fluid> out = pass(centrifuge, NuclearFluids.UF6.get(grade).source().get());
            helper.assertTrue(out.isPresent(), "no centrifuge pass takes " + grade + " UF6");
            UraniumGrade up = grade.next().orElseThrow();
            helper.assertTrue(out.get().isSame(NuclearFluids.UF6.get(up).source().get()),
                    "a pass on " + grade + " UF6 gives " + out.get() + ", not " + up + " UF6");
            grade = up;
            passes++;
            helper.assertTrue(passes <= UraniumGrade.values().length, "the cascade loops");
        }
        helper.assertTrue(passes == steps, "weapons grade took " + passes + " passes, the ladder has " + steps);
        helper.succeed();
    }

    /**
     * The fluid a recipe whose fluid input takes {@code feed} gives, as Oritech's centrifuge picks by its input tank.
     * Oritech's recipes hold Architectury fluid stacks, so the output's fluid is read by name too.
     */
    private static Optional<Fluid> pass(List<RecipeHolder<?>> recipes, Fluid feed) {
        for (RecipeHolder<?> h : recipes) {
            Recipe<?> r = h.value();
            try {
                Object in = call(r, "getFluidInput");
                if (in == null || !(Boolean) in.getClass().getMethod("matchesFluid", Fluid.class).invoke(in, feed)) continue;
                if (call(r, "getFluidOutputs") instanceof List<?> outs && !outs.isEmpty()
                        && call(outs.getFirst(), "getFluid") instanceof Fluid out) {
                    return Optional.of(out);
                }
            } catch (ReflectiveOperationException | ClassCastException e) {
                throw new IllegalStateException("Oritech's recipe API changed: " + e, e);
            }
        }
        return Optional.empty();
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(method);
        return m.invoke(target);
    }
}
