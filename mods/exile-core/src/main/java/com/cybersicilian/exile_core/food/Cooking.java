package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.skills.ExileSkills;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Cooking a dish (Skills and perks tab: Cooking; "every action trains exactly one skill. Cooking a dish trains
 * Cooking, even at a Create mixer"). Every kitchen, the Cook's Table, a furnace or a Create machine run by a player,
 * goes through {@link #dishCooked}: it stamps the dish with today's batch day and the cook's quality grade, and
 * trains Cooking through {@link ExileXp#award}. A machine running on its own passes no cook and trains nothing.
 * Every path with a cook rolls the grade through {@link #withFlavor} on what went in (#3032): the Cook's Table,
 * handwork, the prep table and stump, the crafting grid, the furnace and smoker ({@link FurnaceFlavor}), Create's
 * mixer and press ({@code compat.BasinCooking}) and the curing rack.
 */
public final class Cooking {
    private Cooking() {}

    /** The cook's Cooking level: it sets both the kitchen ring and the quality. Nothing boosts it. */
    public static int baseLevel(ServerPlayer cook) { return com.cybersicilian.exile_core.skills.Teaching.level(cook,Skill.COOKING); }

    /**
     * Rolls a grade for this cook; the flat grades come from the Cooking skill file's {@code cooking.quality} (#744).
     * A signature dish is no grade better: it carries its cook's chosen table effects ({@link SignatureDish}, #1822).
     */
    public static int rollGrade(ServerPlayer cook) {
        return Cuisine.rollGrade(baseLevel(cook), ExileSkills.bonus(cook, QUALITY),
                cook.getRandom().nextDouble(), cook.getRandom().nextDouble(), ExileFood.CFG);
    }

    /**
     * A grade rolled at a Cooking level alone: a townsperson's dish (#1233), which has no player grade. The level's
     * own grades and its share of the flat bonus, with no perks; the same roll a player of that level makes without them.
     */
    public static int gradeAt(int cookingLevel, RandomSource random) {
        return Cuisine.rollGrade(cookingLevel, random.nextDouble(), random.nextDouble(), ExileFood.CFG);
    }

    /**
     * A rolled grade with the flavor of the ingredients that went in (#1014): one grade more when at least half of them
     * are savoury ({@link ExileFood#SAVOURY}, {@link Cuisine#flavorGrades}) or spiced ({@link ExileFood#SPICED}, #1402),
     * never past the top grade.
     */
    public static int withFlavor(int grade, java.util.List<ItemStack> used) {
        int savoury = 0, all = 0;
        for (ItemStack s : used) {
            if (s.isEmpty()) continue;
            all += s.getCount();
            if (flavoured(s)) savoury += s.getCount();
        }
        return withFlavor(grade, savoury, all);
    }

    /**
     * As {@link #withFlavor(int, java.util.List)}, from counts already kept: a station that no longer holds its
     * ingredients (the furnace's output slot, {@link FurnaceFlavor}) tallies them as they go in (#3032).
     */
    public static int withFlavor(int grade, int flavoured, int all) {
        return Cuisine.withFlavor(grade, flavoured, all, ExileFood.CFG);
    }

    /** An ingredient that flavours the dish it goes into: savoury produce (#1014) or spiced meat (#1402). */
    public static boolean flavoured(ItemStack s) {
        return !s.isEmpty() && (s.has(ExileFood.SAVOURY.get()) || s.has(ExileFood.SPICED.get()));
    }

    /** The Cooking skill file's flat bonus that adds quality grades. */
    public static final String QUALITY = "cooking.quality";

    /**
     * The hook for every cooking station, including the Create mixer and press: {@code output} has just been made.
     * With a cook, the dish gets the cook's grade and Cooking XP ({@code baseXp}, or the tier default when null,
     * five times the first time this cook makes it). Without one (a machine on its own) it is stamped at grade 0.
     * Returns the same stack, stamped.
     */
    public static ItemStack dishCooked(@Nullable ServerPlayer cook, ItemStack output, Level level, @Nullable Double baseXp) {
        if (output.isEmpty()) return output;
        if (cook == null) return FoodStacks.stampCooked(output, level, 0, 0);
        return dishCooked(cook, output, level, baseXp, rollGrade(cook), baseLevel(cook));
    }

    /** As {@link #dishCooked(ServerPlayer, ItemStack, Level, Double)}, with the grade rolled when cooking began. */
    public static ItemStack dishCooked(ServerPlayer cook, ItemStack output, Level level, @Nullable Double baseXp,
                                       int grade, int cookLevel) {
        FoodStacks.stampCooked(output, level, grade, cookLevel);
        CookingPerks.remedy(cook, output);   // Remedy Cook (#2421)
        Food food = FoodStacks.food(output);
        if (level==cook.serverLevel()) TableSpread.extra(cook,output,food);
        FoodTier tier = food == null ? FoodTier.RAW : food.tier();
        FoodTable.Entry row = FoodTable.INSTANCE.entry(output.getItem());
        double xp = Cuisine.cookingXp(baseXp != null ? baseXp : row == null ? null : row.xp(), tier, ExileFood.CFG);
        if (xp <= 0) return output;
        boolean first = FoodTable.INSTANCE.firstCook(ExileXp.of(cook).progress(),
                food == null ? output.getItem().toString() : food.id());
        ExileXp.award(cook, Skill.COOKING, xp * (output.getCount() + (first ? SkillRules.FIRST_MULTIPLIER - 1.0 : 0.0)));
        return output;
    }
}
