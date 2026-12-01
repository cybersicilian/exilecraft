package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.factory.MachineBoost;
import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Drive shards and echo cores on Create (#1116): a boosted millstone's stress impact is Create's times the boost's
 * power, and a milling roll made while an echo-cored millstone ticks gives twice the stacks. Needs Create in the dev run
 * ({@code -PwithIntegratedFarming}); registered by {@link CreateCompat} only when Create is loaded.
 */
@PrefixGameTestTemplate(false)
public final class CreateBoostGameTest {
    private static final String BATCH = "exile_machine_boost_create";
    private static final BlockPos MILL = new BlockPos(1, 2, 1);

    private CreateBoostGameTest() {}

    private static KineticBlockEntity millstone(GameTestHelper h) {
        h.setBlock(MILL, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "millstone")));
        return (KineticBlockEntity) h.getBlockEntity(MILL);
    }

    /** One, two and three shards and an echo core scale the millstone's stress impact by the boost's power. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void shardsAndCoresScaleStress(GameTestHelper h) {
        KineticBlockEntity mill = millstone(h);
        float base = mill.calculateStressApplied();
        if (base <= 0 || MachineBoosts.adapter(mill) == null) { h.fail("the millstone is not a boostable machine"); return; }
        for (MachineBoost b : List.of(new MachineBoost(1, false), new MachineBoost(3, false), new MachineBoost(0, true))) {
            MachineBoosts.set(mill, b);
            float got = mill.calculateStressApplied();
            if (Math.abs(got - base * b.power()) > 1e-3 * base) { h.fail(b + " gave stress " + got + " against " + base); return; }
        }
        MachineBoosts.set(mill, MachineBoost.NONE);
        if (mill.calculateStressApplied() != base) { h.fail("emptying the slot left the stress changed"); return; }
        h.succeed();
    }

    /** A milling roll under an echo-cored millstone's tick doubles each stack. */
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = BATCH)
    public static void anEchoCoreDoublesARoll(GameTestHelper h) {
        KineticBlockEntity mill = millstone(h);
        MachineBoosts.set(mill, new MachineBoost(0, true));
        RecipeType<?> milling = AllRecipeTypes.MILLING.getType();
        ProcessingRecipe<?, ?> r = null;
        for (RecipeHolder<?> holder : h.getLevel().getRecipeManager().getRecipes()) {
            if (holder.value().getType() == milling && holder.value() instanceof ProcessingRecipe<?, ?> p) { r = p; break; }
        }
        if (r == null) { h.fail("no milling recipes"); return; }
        int plain = r.rollResults(RandomSource.create(7)).stream().mapToInt(ItemStack::getCount).sum();
        MachineBoosts.ticking(mill);
        int echoed;
        try {
            echoed = r.rollResults(RandomSource.create(7)).stream().mapToInt(ItemStack::getCount).sum();
        } finally {
            MachineBoosts.ticking(null);
        }
        if (echoed != plain * 2) h.fail("echo roll " + echoed + " against " + plain);
        else h.succeed();
    }
}
