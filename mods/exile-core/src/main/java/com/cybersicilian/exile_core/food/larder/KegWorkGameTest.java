package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.Beverages;
import com.cybersicilian.exile_core.work.StationWork;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Workables;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

/**
 * A townsperson brews beer at Brewin' and Chewin's keg from crate to crate (#2806, #2810, {@link KegWork}): the out
 * crate's lid orders beer, the worker lays the recipe's inputs in and fills the base from a bucket (loads), the keg
 * ferments on its own (waits), and the worker pours, one tankard a stroke, each stroke training Fermentation (the
 * station's skill, which the caller awards on {@link StationWork.Outcome#STRUCK}), and takes every serving into the out
 * crate. The batch is read from the mod's own recipe ({@link KegBrews}), so the test follows the pack's recipe. Passes
 * (skips) without Brewin' and Chewin' ({@code -PwithBrewin} puts it on the GameTest runtime).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KegWorkGameTest {
    private static final BlockPos KEG = new BlockPos(1, 1, 1), IN = new BlockPos(2, 1, 1), OUT = new BlockPos(1, 1, 2);
    private static final ResourceLocation KEG_ID = ResourceLocation.fromNamespaceAndPath("brewinandchewin", "keg");
    private static final ResourceLocation BEER = ResourceLocation.fromNamespaceAndPath("brewinandchewin", "beer");
    private static final String FERMENTATION = "fermentation";
    private static final int BREWER_LEVEL = 10;

    private KegWorkGameTest() {}

    /** Long enough for the keg's own ferment, which no test hook shortens. */
    @GameTest(template = "empty", timeoutTicks = 30000)
    public static void aTownspersonLoadsFermentsAndPoursBeerTrainingFermentation(GameTestHelper helper) {
        Block kegBlock = BuiltInRegistries.BLOCK.get(KEG_ID);
        if (kegBlock == Blocks.AIR) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        helper.setBlock(KEG, kegBlock);
        helper.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        helper.setBlock(OUT, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        BlockPos keg = helper.absolutePos(KEG);

        // The station and its skill: the keg is a Workable by #exile_core:station_kegs, training Fermentation.
        Optional<Workable> station = Workables.at(level, keg);
        helper.assertTrue(station.isPresent(), "the keg is no station (#exile_core:station_kegs)");
        helper.assertTrue(Skill.byId(FERMENTATION).isPresent(), "the Fermentation skill is not loaded");
        helper.assertTrue(station.get().skill().map(Skill::id).filter(FERMENTATION::equals).isPresent(),
                "the keg trains " + station.get().skill().map(Skill::id).orElse("nothing") + ", not Fermentation");

        // The order and its batch, from the mod's own recipe.
        Item beer = BuiltInRegistries.ITEM.get(BEER);
        Optional<KegBrews.Brew> brew = KegBrews.forOrder(level, new ItemStack(beer));
        helper.assertTrue(brew.isPresent(), "no fermenting recipe turns out beer");
        Optional<Beverages.Resolved> drink = Beverages.INSTANCE.rows().stream().filter(r -> r.drink().equals(BEER))
                .flatMap(r -> r.resolve().stream()).findFirst();
        helper.assertTrue(drink.isPresent(), "beer has no beverage row (exile/beverages/brewinandchewin.json)");
        int servings = brew.get().base().map(KegBrews.Base::mb).orElse(drink.get().mb()) / drink.get().mb();
        helper.assertTrue(servings > 0, "a batch pours no serving");

        List<ItemStack> supply = new ArrayList<>();
        for (Ingredient i : brew.get().inputs()) supply.add(i.getItems()[0].copyWithCount(1));
        brew.get().base().map(KegBrews.Base::ghost).filter(g -> !g.isEmpty()).ifPresent(g -> supply.add(g.copy()));
        supply.add(new ItemStack(drink.get().container(), servings));
        WorkCrateBlockEntity in = (WorkCrateBlockEntity) helper.getBlockEntity(IN);
        helper.assertTrue(supply.size() <= WorkCrateBlockEntity.SLOTS, "the batch does not fit the in crate");
        for (int slot = 0; slot < supply.size(); slot++) in.setItem(slot, supply.get(slot));
        Worktop.place(level, helper.absolutePos(OUT), WorkCrateBlock.SAMPLE, new ItemStack(beer), new Vector3f());

        Worker brewer = Worker.mob(helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 1, 3)),
                skill -> skill.id().equals(FERMENTATION) ? BREWER_LEVEL : 1, stack -> stack);
        Map<StationWork.Outcome, Integer> seen = new EnumMap<>(StationWork.Outcome.class);
        int inputs = brew.get().inputs().size() + (brew.get().base().isPresent() ? 1 : 0);
        helper.succeedWhen(() -> {
            StationWork.Result r = StationWork.step(level, keg, brewer, WorkCrates.supply(level, keg), WorkCrates.output(level, keg));
            seen.merge(r.outcome(), 1, Integer::sum);
            helper.assertTrue(r.outcome() != StationWork.Outcome.BLOCKED && r.outcome() != StationWork.Outcome.FULL,
                    "the keg stopped: " + r.outcome() + " " + r.step());
            int poured = count((WorkCrateBlockEntity) helper.getBlockEntity(OUT), beer);
            helper.assertTrue(poured == servings, "poured " + poured + " of " + servings + " beer so far");
            helper.assertTrue(seen.getOrDefault(StationWork.Outcome.LOADED, 0) == inputs,
                    "laid in " + seen.getOrDefault(StationWork.Outcome.LOADED, 0) + " of " + inputs + " inputs and base");
            helper.assertTrue(seen.getOrDefault(StationWork.Outcome.WAITING, 0) > 0, "the keg never fermented on its own");
            helper.assertTrue(seen.getOrDefault(StationWork.Outcome.STRUCK, 0) == servings,
                    "each serving is one pour stroke (training Fermentation), got " + seen.getOrDefault(StationWork.Outcome.STRUCK, 0));
            helper.assertTrue(count(in, drink.get().container()) == 0, "tankards were left in the in crate");
        });
    }

    private static int count(WorkCrateBlockEntity crate, Item item) {
        int n = 0;
        for (int i = 0; i < crate.getContainerSize(); i++) if (crate.getItem(i).is(item)) n += crate.getItem(i).getCount();
        return n;
    }
}
