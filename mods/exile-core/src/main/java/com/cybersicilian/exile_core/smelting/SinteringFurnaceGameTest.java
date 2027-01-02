package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.google.gson.JsonArray;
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
 * The sintering furnace's done criteria (#3294): built from its own file and struck with a forming hammer, it forms; an
 * iron ingot doesn't load on the press; sinterable powder with argon in the gas manifold and FE at the power port fires
 * one batch into the output chute and spends its argon; breaking a wall cell unforms the building and drops leftover
 * powder. Where this runtime lacks Superb Warfare's carbide powder or an argon fluid in {@code #c:argon}, the sintering
 * cycle is skipped with a log line and the form and unform checks still run.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SinteringFurnaceGameTest {
    private SinteringFurnaceGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "sintering_furnace", timeoutTicks = 100)
    public static void aSinteringFurnaceFormsSintersUnderArgonAndUnforms(GameTestHelper h) {
        if (!FormGameTest.placeable(SinteringFurnace.ID)) {
            ExileCore.LOGGER.warn("Sintering furnace GameTest skipped: {} not placeable here", SinteringFurnace.ID);
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        FormGameTest.Frame f = FormGameTest.build(h, SinteringFurnace.ID, FormGameTest.hammer());
        try {
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "the sintering furnace didn't form");
            BlockPos controller = h.absolutePos(f.controller());
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) {
                throw new AssertionError("no master at the press bay");
            }
            FormedStock s = SinteringFurnace.stock(master);
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 4);
            h.assertTrue(SinteringFurnace.load(master, s, iron) == 0 && iron.getCount() == 4, "the press takes no iron");

            Optional<ItemStack> powder = aPowder();
            Optional<Fluid> argon = BuiltInRegistries.FLUID.getTag(SinteringFurnace.ARGON)
                    .flatMap(set -> set.stream().findFirst()).map(holder -> holder.value());
            int leftoverExpected = 0;
            if (powder.isPresent() && argon.isPresent()) {
                SinteringFurnace.Recipe r = SinteringFurnace.match(powder.get()).orElseThrow();
                int loadCount = r.inCount() + 2;
                leftoverExpected = 2;
                ItemStack in = powder.get().copyWithCount(loadCount);
                h.assertTrue(SinteringFurnace.load(master, SinteringFurnace.stock(master), in) == loadCount,
                        "sinterable powder loads on the press");
                FormedFluidFaces.Tank.put(master, SinteringFurnace.GAS_KEY, SinteringFurnace.TANK_MB,
                        new FluidStack(argon.get(), r.argonMb()));   // argon for one batch only
                var port = SinteringFurnace.charge(master);
                for (int i = 0; i < 4; i++) port.receiveEnergy(r.fe(), false);
                h.assertTrue(SinteringFurnace.sinter(master, 1) == r.output().getCount(),
                        "argon for one batch sinters one batch");
                Optional<ItemStack> out = SinteringFurnace.firstOutput(master);
                h.assertTrue(out.isPresent() && out.get().getCount() == r.output().getCount() && out.get().is(r.output().getItem()),
                        "the output chute holds the sintered ingots: " + out);
                h.assertTrue(SinteringFurnace.argon(master) == 0 && SinteringFurnace.sinter(master, 1) == 0,
                        "no argon, no sintering");
                var outlet = SinteringFurnace.INSTANCE.ports(master).face(SinteringFurnace.OUTPUT);
                if (outlet == null) throw new AssertionError("missing output face");
                var beforeTake = MachineActivity.events(master.data(), level.getGameTime());
                h.assertTrue(beforeTake.stream().anyMatch(e -> "stock_in".equals(e.getString("type"))
                        && e.getInt("count") == loadCount), "no accepted powder");
                var probe = outlet.extractItem(0, 1, true);
                h.assertTrue(probe.is(r.output().getItem()) && probe.getCount() == 1
                        && MachineActivity.events(master.data(), level.getGameTime()).equals(beforeTake),
                        "simulated collection sent a discharge");
                var removed = outlet.extractItem(0, 1, false);
                var departures = MachineActivity.events(master.data(), level.getGameTime()).stream()
                        .filter(e -> "stock_out".equals(e.getString("type"))).toList();
                int left = r.output().getCount() - 1;
                h.assertTrue(removed.is(probe.getItem()) && departures.size() == 1
                        && departures.getFirst().getInt("count") == 1 && departures.getFirst().getLong("value") == left
                        && !departures.getFirst().contains("to"), "direct collection invented a route");
                var job = ProcessWork.Job.read(master.data(), level.registryAccess());
                h.assertTrue(job.unshipped().stream().mapToInt(ProcessWork.Goods::units).sum() == left,
                        "removed material still in the die");
            } else {
                ExileCore.LOGGER.info("Sintering furnace GameTest: no carbide powder or no #c:argon here; the cycle is skipped");
            }

            level.destroyBlock(controller.west(), true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()),
                    "breaking the window unforms the sintering furnace");
            if (powder.isPresent() && argon.isPresent()) {
                int left = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(3)).stream()
                        .filter(e -> e.getItem().is(powder.get().getItem())).mapToInt(e -> e.getItem().getCount()).sum();
                h.assertTrue(left == leftoverExpected, "the press's leftover powder drops: " + left);
            }
            h.succeed();
        } finally {
            FormGameTest.clear(h, f);
        }
    }

    /** The first item matching any recipe in {@code properties.sintering_furnace.recipes} that resolves to a loaded output. */
    private static Optional<ItemStack> aPowder() {
        for (JsonElement e : GsonHelper.getAsJsonArray(SinteringFurnace.spec(), "recipes", new JsonArray())) {
            if (!e.isJsonObject()) continue;
            String match = GsonHelper.getAsString(e.getAsJsonObject(), "in", "");
            Optional<ItemStack> found = match.startsWith("#")
                    ? BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(match.substring(1))))
                            .flatMap(set -> set.stream().findFirst()).map(holder -> new ItemStack(holder.value()))
                    : BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(match)).map(ItemStack::new);
            if (found.isPresent() && !found.get().isEmpty() && SinteringFurnace.match(found.get()).isPresent()) return found;
        }
        return Optional.empty();
    }
}
