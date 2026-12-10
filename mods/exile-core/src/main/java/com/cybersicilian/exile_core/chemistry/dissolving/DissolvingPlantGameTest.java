package com.cybersicilian.exile_core.chemistry.dissolving;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.google.gson.JsonElement;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The dissolving plant's done criteria (#2343): built from its own file and struck with a forming hammer, it forms; an
 * iron ingot doesn't load on the washer; one ore that dissolves, with acid in the tank and a charge at the port, lays one
 * dust on the column (one for one, no multiplier) and spends its acid; breaking the tank unforms it and drops the ore
 * left. The cycle needs an item in one of the definition's ore tags and a fluid in {@code #c:hydrochloric_acid}; where
 * this runtime has neither (the Moon's ores are #943's), the cycle is skipped with a log line and the form and unform
 * still run.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DissolvingPlantGameTest {
    private DissolvingPlantGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "dissolving_plant", timeoutTicks = 100)
    public static void aDissolvingPlantFormsDissolvesOneForOneAndUnforms(GameTestHelper h) {
        if (!FormGameTest.placeable(DissolvingPlant.ID)) {
            ExileCore.LOGGER.warn("Dissolving plant GameTest skipped: {} not placeable here", DissolvingPlant.ID);
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        FormGameTest.Frame f = FormGameTest.build(h, DissolvingPlant.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "the dissolving plant didn't form");
            BlockPos controller = h.absolutePos(f.controller());
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the washer");
            FormedStock s = DissolvingPlant.stock(master);
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 4);
            h.assertTrue(DissolvingPlant.load(master, s, iron) == 0 && iron.getCount() == 4, "the washer takes no iron");

            Optional<ItemStack> ore = anOre();
            Optional<Fluid> acid = BuiltInRegistries.FLUID.getTag(DissolvingPlant.ACID)
                    .flatMap(set -> set.stream().findFirst()).map(holder -> holder.value());
            if (ore.isPresent() && acid.isPresent()) {
                ItemStack in = ore.get().copyWithCount(3);
                h.assertTrue(DissolvingPlant.load(master, DissolvingPlant.stock(master), in) == 3, "the ore loads on the washer");
                FormedFluidFaces.Tank.put(master, DissolvingPlant.ACID_KEY, DissolvingPlant.TANK_MB,
                        new FluidStack(acid.get(), DissolvingPlant.acidPerOre()));   // acid for one ore only
                var port = DissolvingPlant.charge(master);
                for (int i = 0; i < 8; i++) port.receiveEnergy(DissolvingPlant.fePerOre(), false);
                h.assertTrue(DissolvingPlant.dissolve(master, 1) == 1, "acid for one ore dissolves one ore");
                Optional<ItemStack> dust = DissolvingPlant.firstDust(master);
                h.assertTrue(dust.isPresent() && dust.get().getCount() == 1 && dust.get().is(DissolvingPlant.product(ore.get()).getItem()),
                        "one ore gives one dust of its metal: " + dust);
                h.assertTrue(DissolvingPlant.acid(master) == 0 && DissolvingPlant.dissolve(master, 1) == 0, "no acid, no dissolving");
            } else {
                ExileCore.LOGGER.info("Dissolving plant GameTest: no ore in the definition's tags or no hydrochloric acid here; the cycle is skipped");
            }

            level.destroyBlock(controller.west(), true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the tank unforms the plant");
            if (ore.isPresent() && acid.isPresent()) {
                int left = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(3)).stream()
                        .filter(e -> e.getItem().is(ore.get().getItem())).mapToInt(e -> e.getItem().getCount()).sum();
                h.assertTrue(left == 2, "the washer's ore drops: " + left);
            }
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }

    /** The first item in any of the definition's ore tags (or an ore named by id) that dissolves. */
    private static Optional<ItemStack> anOre() {
        for (JsonElement e : GsonHelper.getAsJsonArray(DissolvingPlant.spec(), "dissolves", new com.google.gson.JsonArray())) {
            String match = GsonHelper.getAsString(e.getAsJsonObject(), "ore", "");
            Optional<ItemStack> found = match.startsWith("#")
                    ? BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(match.substring(1))))
                            .flatMap(set -> set.stream().findFirst()).map(holder -> new ItemStack(holder.value()))
                    : BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(match)).map(ItemStack::new);
            if (found.isPresent() && !found.get().isEmpty() && !DissolvingPlant.product(found.get()).isEmpty()) return found;
        }
        return Optional.empty();
    }
}
