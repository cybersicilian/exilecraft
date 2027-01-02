package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import static com.cybersicilian.exile_frontier.reach.ReachWorks.*;

/** Plans run on copies. A paid order commits only after every input and every output fits. */
final class ReachBatches {
    private ReachBatches() {}

    private record Feed(Item item, int count) {}
    private record Recipe(List<Feed> input, Feed product, int energy) {}

    private static final Recipe GRIND = new Recipe(List.of(new Feed(ReachRegistry.RAW_TENSIUM.get(), 16)),
            new Feed(MILL.dust, 8), 8_000);
    private static final Recipe RECLAIM = new Recipe(List.of(new Feed(item("exile_frontier:fulgurium_wire"), 48)),
            new Feed(GROUND.dust, 8), 10_000);
    private static final Recipe ALLOY = new Recipe(List.of(new Feed(ReachRegistry.RAW_PRISMIUM.get(), 4),
            new Feed(TEMPER.dust, 1)), new Feed(ReachRegistry.PRISMIUM_INGOT.get(), 1), 2_000);
    private static final List<Recipe> CAST = List.of(ALLOY,
            new Recipe(List.of(new Feed(Items.RAW_IRON, 1)), new Feed(Items.IRON_INGOT, 1), 500),
            new Recipe(List.of(new Feed(Items.RAW_COPPER, 1)), new Feed(Items.COPPER_INGOT, 1), 500),
            new Recipe(List.of(new Feed(Items.RAW_GOLD, 1)), new Feed(Items.GOLD_INGOT, 1), 500));

    private static final class Tray {
        final BarrelBlockEntity barrel;
        final List<ItemStack> slots = new ArrayList<>();

        Tray(BarrelBlockEntity barrel) {
            this.barrel = barrel;
            for (int i = 0; i < barrel.getContainerSize(); i++) slots.add(barrel.getItem(i).copy());
        }

        boolean take(Item item, int amount) {
            int available = 0;
            for (var slot : slots) if (slot.is(item)) available += slot.getCount();
            if (available < amount) return false;
            for (var slot : slots) {
                if (!slot.is(item)) continue;
                int used = Math.min(amount, slot.getCount());
                slot.shrink(used);
                amount -= used;
                if (amount == 0) break;
            }
            return true;
        }

        boolean put(ItemStack stack) {
            int left = stack.getCount();
            for (var slot : slots) {
                if (!ItemStack.isSameItemSameComponents(slot, stack)) continue;
                int add = Math.min(left, slot.getMaxStackSize() - slot.getCount());
                slot.grow(add);
                left -= add;
                if (left == 0) return true;
            }
            for (int i = 0; i < slots.size(); i++) {
                if (!slots.get(i).isEmpty()) continue;
                int add = Math.min(left, stack.getMaxStackSize());
                slots.set(i, stack.copyWithCount(add));
                left -= add;
                if (left == 0) return true;
            }
            return false;
        }

        boolean process(Recipe recipe, int batches) {
            for (var feed : recipe.input) if (!take(feed.item, feed.count * batches)) return false;
            return put(new ItemStack(recipe.product.item, recipe.product.count * batches));
        }

        void commit() {
            for (int i = 0; i < slots.size(); i++) barrel.setItem(i, slots.get(i));
            barrel.setChanged();
        }
    }

    static boolean ship(BarrelBlockEntity input, BarrelBlockEntity output) {
        if (input == output) return false;
        var source = new Tray(input);
        var destination = new Tray(output);
        for (var item : source.slots) {
            if (item.isEmpty()) continue;
            if (!destination.put(item)) return false;
            item.setCount(0);
            destination.commit();
            source.commit();
            return true;
        }
        return false;
    }

    static void run(FormedMasterBlockEntity master, ReachWorks works, ServerLevel level) {
        var data = state(master);
        var barrel = stock(master);
        if (barrel == null) {
            data.putString("status", "Link a stock barrel");
            return;
        }
        if (works == MILL && data.getBoolean("order")) {
            order(master, barrel, level);
            return;
        }
        int count = 0;
        int budget = data.getInt("fe");
        int limit = works.tier(master) * (works == MILL ? 16 : 64);
        var recipes = works == MILL ? List.of(GRIND) : CAST;
        var tray = new Tray(barrel);
        if (works == TEMPER && !tray.take(Items.WATER_BUCKET, 1)) {
            data.putString("status", "Add a water bucket");
            return;
        }
        for (var recipe : recipes) {
            int available = limit - count;
            int batches = Math.min(available, budget / recipe.energy);
            for (var feed : recipe.input) {
                int supply = 0;
                for (var slot : tray.slots) if (slot.is(feed.item)) supply += slot.getCount();
                batches = Math.min(batches, supply / feed.count);
            }
            if (batches == 0) continue;
            if (!tray.process(recipe, batches)) {
                data.putString("status", "Clear output space");
                return;
            }
            count += batches;
            budget -= batches * recipe.energy;
        }
        if (count == 0 || works == TEMPER && !tray.put(new ItemStack(Items.BUCKET))) {
            data.putString("status", count == 0 ? "Waiting for stock or charge" : "Clear output space");
            return;
        }
        tray.commit();
        data.putInt("fe", budget);
        data.putString("status", count + " batches finished");
        master.setChanged();
    }

    /** All four stations contribute to one order. The AE2 inscriber still owns the final recipe. */
    private static void order(FormedMasterBlockEntity mill, BarrelBlockEntity barrel, ServerLevel level) {
        var data = state(mill);
        var ground = resolve(level.getServer(), data.getCompound("ground"));
        if (!active(ground) || !GROUND.matches(ground) || StormLines.station(ground, MILL) != mill) {
            data.putString("status", "Connect Storm Ground");
            return;
        }
        var temper = StormLines.station(ground, TEMPER);
        var veil = StormLines.station(ground, VEIL);
        if (!active(temper) || !active(veil)) {
            data.putString("status", "Connect Temper and Veil");
            return;
        }
        var output = stock(veil);
        if (output == null || output == barrel) {
            data.putString("status", "Link a separate Veil barrel");
            return;
        }
        int batches = Math.min(MILL.tier(mill), VEIL.tier(veil));
        int count = batches * 8;
        if (data.getInt("fe") < GRIND.energy * batches || state(ground).getInt("fe") < RECLAIM.energy * batches
                || state(temper).getInt("fe") < ALLOY.energy * count || state(veil).getInt("fe") < PrismFreight.COST * batches) {
            data.putString("status", "Charging all four Works");
            return;
        }
        var input = new Tray(barrel);
        var destination = new Tray(output);
        if (!input.take(Items.WATER_BUCKET, 1) || !input.put(new ItemStack(Items.BUCKET))
                || !transfer(input, destination, GRIND, batches) || !transfer(input, destination, RECLAIM, batches)
                || !transfer(input, destination, ALLOY, count)) {
            data.putString("status", "Check Lens stock and output space");
            return;
        }
        input.commit();
        destination.commit();
        spend(mill, GRIND.energy * batches);
        spend(ground, RECLAIM.energy * batches);
        spend(temper, ALLOY.energy * count);
        spend(veil, PrismFreight.COST * batches);
        data.putString("status", count + " Lens sets delivered");
    }

    private static boolean transfer(Tray input, Tray destination, Recipe recipe, int batches) {
        for (var feed : recipe.input) if (!input.take(feed.item, feed.count * batches)) return false;
        return destination.put(new ItemStack(recipe.product.item, recipe.product.count * batches));
    }

    /** A nearby inscriber takes a complete set at a time. Its own task, power, room and output checks still run. */
    static void feedInscriber(FormedMasterBlockEntity veil, ServerLevel level) {
        var barrel = stock(veil);
        if (barrel == null || !state(veil).getBoolean("inscribe")) return;
        var tray = new Tray(barrel);
        if (!tray.take(MILL.dust, 1) || !tray.take(GROUND.dust, 1) || !tray.take(ALLOY.product.item, 1)) return;
        for (var direction : net.minecraft.core.Direction.values()) {
            var pos = barrel.getBlockPos().relative(direction);
            if (!com.cybersicilian.exile_core.world.LoadedBlockGrid.ready(level, pos) || !level.shouldTickBlocksAt(pos)) continue;
            if (com.cybersicilian.exile_core.compat.ae2.InscriberFeed.load(level, pos,
                    new ItemStack(MILL.dust), new ItemStack(GROUND.dust), new ItemStack(ALLOY.product.item))) {
                tray.commit();
                return;
            }
        }
    }

    private static void spend(FormedMasterBlockEntity master, int amount) {
        var data = state(master);
        data.putInt("fe", data.getInt("fe") - amount);
        master.setChanged();
    }
}
