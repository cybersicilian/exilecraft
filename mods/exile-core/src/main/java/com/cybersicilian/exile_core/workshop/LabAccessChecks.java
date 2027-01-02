package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.units.Electrolysis;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.Overachiever;
import com.cybersicilian.exile_core.work.Worker;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Against actual bound tags, inventory capabilities and recipes, including the optional high-complexity rows.
 * Fast-forward the courier and work, then let the normal powered/hot server tick deliver the products.
 * The timed cell and heat tests in LabGameTest cover the intervening work and interruption.
 */
final class LabAccessChecks {
    private static final BlockPos TABLE = new BlockPos(1, 1, 1);
    private static final BlockPos CELL = TABLE.west(), STORE = TABLE.east(), FIRE = TABLE.north();
    private static final List<String> METHODS = List.of(
            "nickel_chloride", "electrolyse_nickel_chloride", "fractionate_air", "haber", "ostwald",
            "boron_from_brine", "bismuth_from_lead_slime", "polonium_from_bismuth", "titanium_from_ilmenite");

    private LabAccessChecks() {}

    static void verify(GameTestHelper h) {
        h.setBlock(TABLE, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
        h.setBlock(CELL, Workshops.ELECTROLYSIS_CELL.get().defaultBlockState());
        h.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState());
        h.setBlock(TABLE.south(), Workshops.LEACHING_TUB.get().defaultBlockState());
        h.setBlock(TABLE.above(), Workshops.RETORT.get().defaultBlockState());
        h.setBlock(STORE, Blocks.BARREL.defaultBlockState());
        var lab = (WorkshopTableBlockEntity) h.getBlockEntity(TABLE);
        var store = (Container) h.getBlockEntity(STORE);
        var hand = h.spawn(EntityType.VILLAGER, STORE.above());
        hand.setNoAi(true);
        var player = MockPlayers.join(h, "lab_access");
        try {
            var progress = ExileXp.of(player).progress();
            Skill chemistry = Skill.named("chemistry");
            var worker = Worker.of(player);
            for (String method : METHODS) {
                var recipe = WorkshopRecipes.WORKSHOPS.all("lab").stream()
                        .filter(r -> r.id().toString().equals("exile_core:lab/" + method)).findFirst();
                h.assertTrue(recipe.isPresent(), "expected a loaded method " + method);
                var row = recipe.orElseThrow();
                progress.restoreXp(chemistry, 0);
                run(h, lab, store, worker, row);
                h.assertTrue(progress.xp(chemistry) > 0, method + " did not teach Chemistry");
                int prior = Integer.MAX_VALUE;
                for (int level : new int[]{1, 20, 45, 70, 99}) {
                    Worker operator = Worker.mob(hand, s -> level, s -> ItemStack.EMPTY);
                    int duration = run(h, lab, store, operator, row);
                    progress.restoreXp(chemistry, XpCurve.xpForLevel(level));
                    var reserve = ExileXp.of(player).calories();
                    reserve.eat(reserve.max());
                    h.assertTrue(progress.level(chemistry) == level && run(h, lab, store, worker, row) == duration,
                            method + " same unmodified player and worker time at " + level);
                    h.assertTrue(duration < prior, method + " trade pace at " + level);
                    prior = duration;
                }
            }
            progress.restoreXp(chemistry, XpCurve.xpForLevel(99));
            h.assertTrue(Overachiever.makeLegendary(player, chemistry), "Legendary Chemistry");
            h.assertTrue(progress.level(chemistry) == 15, "ordinary reset level");
            var method = WorkshopRecipes.WORKSHOPS.all("lab").stream()
                    .filter(r -> r.id().toString().equals("exile_core:lab/haber")).findFirst().orElseThrow();
            run(h, lab, store, worker, method);
        } finally {
            hand.discard();
            MockPlayers.leave(player);
        }
    }

    private static int run(GameTestHelper h, WorkshopTableBlockEntity lab, Container store, Worker worker,
                           WorkshopRecipes.Recipe recipe) {
        var name = recipe.id().toString();
        var energy = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(CELL), Direction.UP);
        if (energy == null) throw new IllegalStateException("No cell energy face");
        energy.receiveEnergy(Electrolysis.BUFFER_FE, false);
        h.assertTrue(lab.makeable(lab.scan()).contains(recipe), "rack omitted " + name);
        h.assertTrue(store.isEmpty(), "storage still has inputs before " + name);
        // The next method must draw from its measured stock, never an empty bucket returned to this mock earlier.
        worker.asPlayer().ifPresent(p -> {
            p.getInventory().clearContent();
            var calories = ExileXp.of(p).calories();
            calories.eat(calories.max());
        });
        h.assertFalse(lab.start(worker, recipe, false), "batch ran without ingredients " + name);
        int slot = 0;
        for (var ingredient : recipe.ingredients()) {
            var stack = ingredient.icon().get();
            h.assertTrue(!stack.isEmpty() && ingredient.test().test(stack), "unbound input for " + name);
            // A recipe icon may show three buckets, but a real barrel may only hold one per slot.
            int limit = Math.min(store.getMaxStackSize(), stack.getMaxStackSize());
            h.assertTrue(limit > 0 && stack.getCount() == ingredient.count(), "invalid stock icon for " + name);
            while (!stack.isEmpty()) {
                h.assertTrue(slot < store.getContainerSize(), "bench test needs more working storage");
                store.setItem(slot++, stack.split(limit));
            }
        }
        h.assertTrue(lab.start(worker, recipe, false), "operator refused " + name);
        h.assertTrue(store.isEmpty(), "starter stock left behind for " + name);
        var machine = lab.appliances(lab.scan(), recipe.needs()).stream()
                .filter(a -> a.batch() != null).findFirst().orElseThrow();
        Batch batch = machine.batch();
        int ticks = batch.ticksLeft();
        for (int i = 0; i < 200 && batch.carrying(); i++) batch.tick();
        h.assertTrue(batch.stroke(1.0) && batch.ticksLeft() == 1, "could not advance " + name);
        ApplianceBlockEntity.serverTick(h.getLevel(), machine.getBlockPos(), machine.getBlockState(), machine);
        var products = machine.drain();
        h.assertTrue(machine.batch() == null && products.stream().filter(s -> s.is(recipe.output()))
                .mapToInt(ItemStack::getCount).sum() >= recipe.count(), "wrong yield for " + name);
        for (var side : recipe.byproducts()) {
            h.assertTrue(products.stream().filter(s -> s.is(side.item())).mapToInt(ItemStack::getCount).sum()
                    >= side.count(), "missing byproduct for " + name);
        }
        return ticks;
    }
}
