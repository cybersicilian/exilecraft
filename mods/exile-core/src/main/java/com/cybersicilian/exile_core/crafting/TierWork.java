package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.recipes.ReachRules;
import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile.rules.station.StationTier;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/**
 * What a station's tier does to the work done on it, grid or tray alike (docs/crafting-stations.md): the tier a recipe
 * needs, the soft botch of reaching past your skill or act, the grade the work comes out at, and the spare piece finer
 * work leaves. A station with no ladder ({@code exile/station_ladders}) is untouched: no botch, plain grade.
 */
final class TierWork {
    private TierWork() {}

    /** The pattern size a recipe needs, as a grid ring: its width or height, a shapeless one by its count. */
    static int ring(CraftingRecipe r) {
        if (r instanceof ShapedRecipe s) return Math.max(s.getWidth(), s.getHeight());
        int n = RecipeRack.ingredients(r).size();
        return Math.max(3, (int) Math.ceil(Math.sqrt(n)));
    }

    /** The tier of this station's ladder a recipe needs by its pattern size, or 1 off a ladder or past its top. */
    static int rank(CraftingStumpBlockEntity be, CraftingRecipe r) {
        return standing(be).map(s -> s.ladder().needs(ring(r), 0).orElse(s.ladder().top())).orElse(1);
    }

    /** Whether reaching for tier {@code rank} botches for {@code player} (soft: skill and act, never a refusal). */
    static boolean botches(ServerPlayer player, CraftingStumpBlockEntity be, int rank, double roll) {
        if (player.getAbilities().instabuild) return false;
        return standing(be).map(s -> {
            StationTier needs = s.ladder().tier(rank);
            int level = com.cybersicilian.exile_core.skills.Teaching.level(player,needs.skill());
            return s.ladder().reach(rank, s.usable(player), level, ReachRules.Config.DEFAULTS).botches(roll);
        }).orElse(false);
    }

    /** The grade {@code player}'s work at this station comes out at. */
    static ForgeQuality grade(ServerPlayer player, CraftingStumpBlockEntity be) {
        return standing(be).map(s -> s.ladder().grade(s.built(), s.usable(player), s.skillLevel(player)))
                .orElse(ForgeQuality.PLAIN);
    }

    /** One more of a stackable result, by the grade's chance: finer work wastes less. */
    static ItemStack extra(ServerPlayer player, CraftingStumpBlockEntity be, ItemStack out, double roll) {
        if (out.getMaxStackSize() <= 1) return ItemStack.EMPTY;
        return roll < StationLadder.extraChance(grade(player, be)) ? out.copyWithCount(1) : ItemStack.EMPTY;
    }

    /**
     * A dish made here (the prep table): stamped and trained as at any cooking station, its grade the cook's roll capped
     * by the tier the kitchen stands at (#2129: "the tier raises the grade cap"), after the flavor of what went in
     * ({@code consumed}, #3032).
     */
    static void cookDish(ServerPlayer player, CraftingStumpBlockEntity be, ItemStack out, java.util.List<ItemStack> consumed) {
        int cap = StationTiers.gradeCap(be.getLevel(), be.getBlockPos(), be.station(), player, ExileFood.CFG.maxGrade());
        int grade = Math.min(Cooking.withFlavor(Cooking.rollGrade(player), consumed), cap);
        com.cybersicilian.exile_core.food.DishIngredients.record(out,consumed);
        Cooking.dishCooked(player, out, be.getLevel(), null, grade, Cooking.baseLevel(player));
    }

    static Optional<StationTiers.Standing> standing(CraftingStumpBlockEntity be) {
        Level level = be.getLevel();
        return level == null ? Optional.empty() : StationTiers.at(level, be.getBlockPos(), be.station());
    }
}
