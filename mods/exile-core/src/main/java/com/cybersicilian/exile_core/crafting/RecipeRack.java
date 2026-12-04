package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.CraftGrid;
import com.cybersicilian.exile_core.storage.PackAnimals;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The recipe-card rack beside a stump (design: Crafting). Cards you can make now, from your inventory and the
 * storage in reach (4 blocks at Act 0, from the station file), are lit; cards one ingredient short are dimmed. Picking
 * a card lays its ingredients out on the stump's owned cells; a max pick lays out as many sets as you can afford.
 * Only shaped and shapeless recipes that fit the owned cells get a card.
 */
public final class RecipeRack {
    private RecipeRack() {}

    private static final int MAX_CARDS = 120;
    static final int MAX_SETS = 64;

    /** Sends the player the cards this stump can show now. */
    static void open(ServerPlayer player, CraftingStumpBlockEntity stump) {
        Level level = stump.getLevel();
        if (level == null) return;
        HolderLookup.Provider reg = level.registryAccess();
        StackedContents have = new StackedContents();
        Set<Item> present = new HashSet<>();
        for (IItemHandler h : sources(player, level, stump.getBlockPos())) {
            for (int i = 0; i < h.getSlots(); i++) account(h.getStackInSlot(i), have, present);
        }
        for (ItemStack s : stump.items()) account(s, have, present);
        CraftGrid grid = stump.grid();
        List<RackPayloads.Card> ready = new ArrayList<>(), shortOne = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> h : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe r = h.value();
            if (r.isSpecial() || layout(r, grid) == null) continue;
            if (!StationAssignments.INSTANCE.allows(StationAssignments.STUMP, h, reg)) continue;
            ItemStack out = r.getResultItem(reg);
            if (out.isEmpty()) continue;
            int missing = 0;
            for (Ingredient ing : ingredients(r)) if (!anyPresent(ing, present) && ++missing > 1) break;
            if (missing == 0 && have.canCraft(r, null)) ready.add(new RackPayloads.Card(h.id(), out.copy(), true));
            else if (missing <= 1) shortOne.add(new RackPayloads.Card(h.id(), out.copy(), false));
        }
        List<RackPayloads.Card> cards = new ArrayList<>(ready);
        cards.addAll(shortOne);
        if (cards.size() > MAX_CARDS) cards = new ArrayList<>(cards.subList(0, MAX_CARDS));
        PacketDistributor.sendToPlayer(player, new RackPayloads.Cards(stump.getBlockPos(), cards));
    }

    /** Lays a card's ingredients out on the stump, after handing back whatever was there. */
    static void pick(ServerPlayer player, RackPayloads.Pick pick) {
        Level level = player.level();
        if (!(level.getBlockEntity(pick.pos()) instanceof CraftingStumpBlockEntity stump)) return;
        if (player.distanceToSqr(Vec3.atCenterOf(pick.pos())) > 64) return;
        stump.returnAll(player);
        if (layOut(player, stump, pick.recipe(), pick.max() ? MAX_SETS : 1) == 0) {
            Cue.no(player, pick.pos());   // not enough in reach for one set
        }
    }

    /**
     * Lays up to {@code maxSets} whole sets of a recipe's ingredients onto the stump's (empty) grid, from the
     * player's inventory and the storage in reach; returns how many sets went down (0 if not even one).
     */
    static int layOut(ServerPlayer player, CraftingStumpBlockEntity stump, net.minecraft.resources.ResourceLocation id, int maxSets) {
        Level level = player.level();
        RecipeHolder<?> any = level.getRecipeManager().byKey(id).orElse(null);
        if (any == null || !(any.value() instanceof CraftingRecipe recipe)) return 0;
        if (!StationAssignments.INSTANCE.allows(StationAssignments.STUMP, any, level.registryAccess())) return 0;
        List<int[]> cells = layout(recipe, stump.grid());
        if (cells == null) return 0;
        List<Ingredient> ings = ingredients(recipe);

        // Plan against a snapshot of every source slot, one whole set at a time, so a short set takes nothing.
        record Source(IItemHandler handler, int slot, ItemStack stack) {}
        List<Source> pool = new ArrayList<>();
        for (IItemHandler h : sources(player, level, stump.getBlockPos())) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!s.isEmpty()) pool.add(new Source(h, i, s.copy()));
            }
        }
        int[] left = new int[pool.size()];
        for (int j = 0; j < pool.size(); j++) left[j] = pool.get(j).stack().getCount();
        ItemStack[] kind = new ItemStack[ings.size()];
        Map<Long, Integer> take = new HashMap<>(); // (cell index << 32 | pool index) -> count
        int sets = 0;
        while (sets < maxSets) {
            int[] spare = left.clone();
            ItemStack[] chosen = kind.clone();
            List<long[]> set = new ArrayList<>();
            boolean whole = true;
            for (int k = 0; k < ings.size() && whole; k++) {
                int found = -1;
                for (int j = 0; j < pool.size() && found < 0; j++) {
                    ItemStack s = pool.get(j).stack();
                    if (spare[j] <= 0 || !ings.get(k).test(s)) continue;
                    if (chosen[k] != null && (!ItemStack.isSameItemSameComponents(chosen[k], s) || sets + 1 > s.getMaxStackSize())) continue;
                    found = j;
                }
                if (found < 0) whole = false;
                else {
                    spare[found]--;
                    if (chosen[k] == null) chosen[k] = pool.get(found).stack();
                    set.add(new long[]{k, found});
                }
            }
            if (!whole) break;
            left = spare;
            kind = chosen;
            for (long[] e : set) take.merge((e[0] << 32) | e[1], 1, Integer::sum);
            sets++;
        }
        if (sets == 0) return 0;
        for (Map.Entry<Long, Integer> e : take.entrySet()) {
            int k = (int) (e.getKey() >>> 32), j = (int) (e.getKey() & 0xFFFFFFFFL);
            Source src = pool.get(j);
            ItemStack got = src.handler().extractItem(src.slot(), e.getValue(), false);
            if (got.isEmpty()) continue;
            int[] cell = cells.get(k);
            ItemStack here = stump.item(cell[0], cell[1]);
            if (here.isEmpty()) stump.setItem(cell[0], cell[1], got);
            else if (ItemStack.isSameItemSameComponents(here, got)) here.grow(got.getCount());
            else player.getInventory().placeItemBackInInventory(got);
        }
        stump.changed();
        return sets;
    }

    /** Where a recipe's ingredients go on these cells, in {@link #ingredients} order, or null if it can't fit. */
    @Nullable
    static List<int[]> layout(CraftingRecipe recipe, CraftGrid grid) {
        if (recipe instanceof ShapedRecipe shaped) {
            int w = shaped.getWidth(), h = shaped.getHeight();
            String[] shape = new String[h];
            for (int r = 0; r < h; r++) {
                StringBuilder row = new StringBuilder();
                for (int c = 0; c < w; c++) row.append(shaped.getIngredients().get(r * w + c).isEmpty() ? ' ' : 'x');
                shape[r] = row.toString();
            }
            return grid.place(shape);
        }
        if (recipe instanceof ShapelessRecipe) {
            int n = ingredients(recipe).size();
            List<int[]> owned = grid.ownedCells();
            return n == 0 || n > owned.size() ? null : owned.subList(0, n);
        }
        return null;
    }

    /** The recipe's filled slots, in reading order (empty pattern slots skipped). */
    static List<Ingredient> ingredients(CraftingRecipe recipe) {
        List<Ingredient> out = new ArrayList<>();
        for (Ingredient i : recipe.getIngredients()) if (!i.isEmpty()) out.add(i);
        return out;
    }

    /**
     * The player's own inventory, then every container within the station's reach (a double chest once), then the
     * packs of pack animals within it.
     */
    static List<IItemHandler> sources(ServerPlayer player, Level level, BlockPos pos) {
        int reach = StationAssignments.INSTANCE.station(StationAssignments.STUMP).reach();
        List<IItemHandler> out = new ArrayList<>();
        out.add(new PlayerMainInvWrapper(player.getInventory()));
        Set<BlockPos> skip = new HashSet<>();
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach))) {
            if (q.equals(pos) || skip.contains(q) || level.getBlockEntity(q) == null) continue;
            BlockPos at = q.immutable();
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                skip.add(at.relative(ChestBlock.getConnectedDirection(state)));
            }
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
            if (h != null) out.add(h);
        }
        out.addAll(PackAnimals.handlers(level, pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach)));
        return out;
    }

    private static void account(ItemStack s, StackedContents have, Set<Item> present) {
        if (s.isEmpty()) return;
        have.accountStack(s);
        present.add(s.getItem());
    }

    private static boolean anyPresent(Ingredient ing, Set<Item> present) {
        for (ItemStack s : ing.getItems()) if (present.contains(s.getItem())) return true;
        return false;
    }
}
