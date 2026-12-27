package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HeartbloodAltarGameTest {
    private HeartbloodAltarGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void bindTheFirstCall(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, CraftingRegistry.STATIONS.get(StationKind.HEARTBLOOD_ALTAR).get());
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity altar))
            throw new GameTestAssertException("missing altar");
        StationTiers.forget(h.getLevel(), altar.getBlockPos());
        altar.refreshTier();
        h.assertTrue(altar.places() == 6 && !altar.owns(2, 0), "the basin stays clear of the six wells");
        var recipes = h.getLevel().getRecipeManager();
        var registries = h.getLevel().registryAccess();
        var stations = StationAssignments.INSTANCE;
        var build = recipes.byKey(ResourceLocation.parse("exile_core:station/heartblood_altar")).orElseThrow();
        h.assertTrue(stations.allows(StationAssignments.STUMP, build, registries)
                && !stations.allows(altar.station(), build, registries), "build the altar before using it");
        if (!ModList.get().isLoaded("exile_frontier")) {
            h.succeed();
            return;
        }

        String suffix = ModList.get().isLoaded("create") ? "" : "_without_create";
        var fork = ResourceLocation.parse("exile_frontier:cracked_tuning_fork" + suffix);
        var recipe = recipes.getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(r -> r.id().equals(fork)).findFirst().orElseThrow();
        for (var r : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!stations.owns(altar.station(), r, registries)) continue;
            h.assertTrue(stations.allows(altar.station(), r, registries)
                    && RecipeRack.layout(r.value(), altar) != null, "unworkable offering " + r.id());
            for (var other : List.of(StationAssignments.HAND, StationAssignments.STUMP, StationKind.WORKBENCH.id(),
                    StationKind.ENGINEERING_BENCH.id(), StationKind.GRAND_ASSEMBLY_TABLE.id(), StationKind.ARCANA_BENCH.id()))
                h.assertTrue(!stations.allows(other, r, registries), r.id() + " leaked to " + other);
        }

        var inputs = RecipeRack.ingredients(recipe.value());
        var layout = RecipeRack.layout(recipe.value(), altar);
        h.assertTrue(layout != null && inputs.size() == 6, "the first call should take six units");
        for (int i = 0; i < inputs.size(); i++) {
            int[] cell = layout.get(i);
            ItemStack here = altar.at(cell[0], cell[1]);
            ItemStack unit = inputs.get(i).getItems()[0];
            altar.setAt(cell[0], cell[1], unit.copyWithCount(here.getCount() + 1));
        }
        var fit = TrayWork.match(altar);
        h.assertTrue(fit != null && fit.holder().id().equals(fork) && TrayWork.strokesFor(altar, fit) == 2,
                "a bare altar binds the fork in two beats");
        ServerPlayer player = MockPlayers.join(h, "bell_caller");
        try {
            var output = recipe.value().getResultItem(registries).getItem();
            altar.craft(player, false);
            h.assertTrue(altar.items().stream().mapToInt(ItemStack::getCount).sum() == 6
                    && player.getInventory().countItem(output) == 0, "the first beat keeps all offerings");
            altar.craft(player, false);
            h.assertTrue(altar.gridEmpty() && player.getInventory().countItem(output) == 1,
                    "the second beat spends one set and gives one fork");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "heartblood_circle")
    public static void ritesKeepTheTrayAndChargeOnlyOnSuccess(GameTestHelper h) {
        var f = FormGameTest.build(h, HeartbloodCircle.ID, FormGameTest.hammer());
        BlockPos pos = h.absolutePos(f.controller().above());
        var altar = (CraftingStumpBlockEntity) h.getLevel().getBlockEntity(pos);
        altar.setAt(0, 0, new ItemStack(Items.COPPER_INGOT, 4));
        h.assertFalse(HeartbloodCircle.formed(h.getLevel(), pos), "a loose stack of blocks cannot cast");
        h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "hammer should close the circle");
        h.assertTrue(HeartbloodCircle.formed(h.getLevel(), pos) && h.getLevel().getBlockEntity(pos) == altar,
                "forming must keep the same altar");
        if (!ModList.get().isLoaded("exile_frontier")) {
            h.succeed(); // Act 1's root is supplied by Frontier.
            return;
        }
        var player = MockPlayers.join(h, "circle_keeper");
        try {
            player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(Items.FEATHER, 2));
            var feather = new HeartbloodMessages.Cast(pos, HeartbloodCircle.Rite.FEATHERFALL);
            var storm = new HeartbloodMessages.Cast(pos, HeartbloodCircle.Rite.STORM_SIGHT);
            var tab = ProgressTabs.INSTANCE.tabs().stream().filter(t -> t.act() == 1).findFirst().orElseThrow();
            var root = h.getLevel().getServer().getAdvancements().get(tab.root());
            if (Acts.of(player) == 0) {
                HeartbloodCircle.cast(player, feather);
                h.assertFalse(player.hasEffect(MobEffects.SLOW_FALLING), "a new arrival has no first school");
                root.value().criteria().keySet().forEach(k -> player.getAdvancements().award(root, k));
            }
            h.assertTrue(Acts.of(player) >= 1, "Tolling Ring opens both schools");
            HeartbloodCircle.cast(player, feather);
            HeartbloodCircle.cast(player, feather);
            h.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING) && player.getInventory().countItem(Items.FEATHER) == 1,
                    "the second click cannot spend another feather");
            var foe = h.spawn(EntityType.ZOMBIE, f.controller().above().north());
            HeartbloodCircle.cast(player, storm);
            h.assertFalse(foe.hasEffect(MobEffects.GLOWING), "the caster cannot pay out of the shared wells");
            player.getInventory().add(new ItemStack(Items.COPPER_INGOT, 2));
            HeartbloodCircle.cast(player, storm);
            HeartbloodCircle.cast(player, storm);
            h.assertTrue(foe.hasEffect(MobEffects.GLOWING) && player.getInventory().countItem(Items.COPPER_INGOT) == 1,
                    "only a fresh reveal consumes copper");
            var mastery = player.getData(Spellcraft.MASTERY);
            h.assertTrue(mastery.marks(School.LIGHTNING) == 1 && mastery.marks(School.EVOCATION) == 1,
                    "each successful cast teaches only its own school");
            h.getLevel().destroyBlock(h.absolutePos(f.struck()), false);
            h.assertFalse(HeartbloodCircle.formed(h.getLevel(), pos), "breaking a corner unforms the base");
            player.removeEffect(MobEffects.SLOW_FALLING);
            HeartbloodCircle.cast(player, feather);
            h.assertTrue(!player.hasEffect(MobEffects.SLOW_FALLING) && player.getInventory().countItem(Items.FEATHER) == 1,
                    "a stale screen cannot cast or charge");
            h.assertTrue(h.getLevel().getBlockEntity(pos) == altar && altar.item(0, 0).getCount() == 4,
                    "the original offerings survived forming, casting and dismantling");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }

}
