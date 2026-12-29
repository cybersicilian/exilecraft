package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.mult;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.num;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.FoodConfig;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.sense.Fidelity;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.ReserveView;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile.rules.Tastes;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.food.FoodEvents;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Spendable reserve on the left, and the diet and home that determine skill XP on the right. */
final class MealsPage {
    private MealsPage() {}

    static final int[] NUTRIENT_COLOURS = {0xFFC8862A, 0xFFA83A2A, 0xFFD8B43A, 0xFF5A8A2A};
    static final String[] NUTRIENTS = {"carbs", "protein", "fat", "vitamins"};
    /** The taste marks' ink: a relished meal's green, a disliked one's red. */
    static final int RELISH_INK = 0xFF4A7A2A;

    static void draw(LedgerCtx c) {
        LedgerView.Meals m = c.view().meals();
        int x = c.lx(), y = c.top();
        c.header(tr("calories"), x);
        y += 21;
        if (m.needsOff()) {
            y = c.wrap(tr("meals_lich_tip"), x, y, INK) + 8;
        } else {
            y = reserve(c, m, x, y);
        }
        c.header(tr("nutrients"), x, y);
        y += 20;
        y = c.wrap(tr("nutrient_help"), x, y, FADED) + 3;
        double scale = 40;
        for (double value : m.nutrients()) scale = Math.max(scale, value);
        for (int i = 0; i < NUTRIENTS.length; i++) {
            c.text(tr("nutrient." + NUTRIENTS[i]), x, y, INK);
            LedgerInk.bar(c.g(), x + 50, y + 1, w() - 84, 6, (float) (m.nutrients()[i] / scale), NUTRIENT_COLOURS[i]);
            c.right(decimal(m.nutrients()[i]), x + w(), y, INK);
            y += 11;
        }
        y += 6;
        for (LedgerView.TableLine t : c.view().table()) {   // a good table's effects still on you
            if (y > c.bottom() - 10) break;
            c.text(Component.translatable("exile_core.table_effect." + t.effect()), x, y, GOLD);
            c.right(t.minutes() + " min", x + w(), y, FADED);
            y += 10;
        }
        reckoning(c, m, c.rx(), c.top());
    }

    private static String decimal(double value) { return String.format(Locale.ROOT, "%.1f", value); }

    private static String amount(double value) {
        return value > 0 && value < 1 ? "<1" : num(Math.floor(value));
    }

    private static int reserve(LedgerCtx c, LedgerView.Meals m, int x, int y) {
        double fraction = m.max() <= 0 ? 0 : m.calories() / m.max();
        int start = y;
        c.text(tr("calories_line", amount(m.calories()), num(m.max()), ReserveView.percent(fraction)), x, y, INK);
        c.right(tr("room", amount(Math.max(0, m.max() - m.calories()))).getString(), x + w(), y, INK);
        y += 11;
        LedgerInk.bar(c.g(), x, y, w(), 8, ReserveView.visible(fraction, w() - 2), ReserveView.colour(fraction));
        FoodConfig cfg = ExileFood.CFG;
        for (double threshold : cfg.slowBelow()) {
            if (threshold <= 0) continue;
            int mark = x + 1 + (int) Math.round((w() - 2) * threshold);
            c.g().fill(mark, y - 1, mark + 1, y + 9, INK);
        }
        y += 11;
        int steps = Fidelity.steps(Senses.selfAwareness());
        c.text(steps == 0 ? tr("continuous") : tr("steps", steps), x, y, FADED);
        c.hot().add(x, start, w(), y + 10 - start, null, List.of(tr("reserve_tip"), note(tr("steps_tip")), note(tr("overflow"))));
        y += 14;
        row(c, x, y, tr("rest"), tr("rate", decimal(m.rest() * 60)).getString(), INK);
        row(c, x, y + 11, tr("exertion"), tr("rate", decimal(m.exertion() * 60)).getString(), INK);
        y = c.wrap(tr("work"), x, y + 22, FADED) + 5;
        double loss = Cuisine.slowdown(fraction, cfg);
        for (int i = 0; i < cfg.slowBelow().length; i++) {
            double threshold = cfg.slowBelow()[i];
            boolean active = loss > 0 && loss == cfg.slowBy()[i];
            Component label = threshold == 0 ? tr("empty") : tr("below", num(m.max() * threshold));
            if (active) label = Component.literal("▶ ").append(label);
            Component effect = tr("speed", ReserveView.percent(cfg.slowBy()[i]));
            if (threshold == 0) effect = effect.copy().append(tr("starving"));
            else if ((float) threshold == Stamina.LOW_CALORIES)
                effect = effect.copy().append(tr("stamina_rate", ReserveView.percent(Stamina.LOW_CALORIE_REGEN_FACTOR)));
            row(c, x, y, label, effect.getString(), active ? RED_INK : INK);
            y += 11;
        }
        return y + 5;
    }

    private static void row(LedgerCtx c, int x, int y, Component label, String value, int colour) {
        c.text(label, x, y, colour);
        c.right(value, x + w(), y, colour);
    }

    /** The skill XP gate is separate from the multiplier a meal will restore. */
    private static void reckoning(LedgerCtx c, LedgerView.Meals m, int x, int y) {
        c.header(tr("reckoning"), x);
        y += 21;
        int start = y;
        row(c, x, y, tr(m.starving() ? "paused" : "all_xp"), mult(m.effectiveXp()), m.starving() ? RED_INK : RESONANT);
        y += 12;
        if (m.starving()) y = c.wrap(tr("no_calories"), x, y, RED_INK) + 3;
        row(c, x, y, tr("meals"), mult(m.meals()), INK);
        y += 11;
        if (!m.needsOff()) {
            row(c, x + 10, y, tr("density"), ReserveView.percent(m.density()), FADED);
            row(c, x + 10, y + 10, tr("balance"), mult(m.balance()), FADED);
            row(c, x + 10, y + 20, tr("variety"), mult(m.variety()), FADED);
            y += 31;
        }
        row(c, x, y, tr("home", decimal(m.homeScore())), mult(m.home()), INK);
        c.hot().add(x, start, w(), y + 10 - start, null, parts(m));
        y += 16;
        c.header(tr("recent_meals"), x, y);
        y += 20;
        if (m.recent().isEmpty()) {
            c.wrap(tr("no_meals"), x, y, FADED);
            return;
        }
        y = c.wrap(tr("window", m.recent().size(), m.mealCount(), num(m.remembered()),
                num(PlayerData.CFG.stomachWindowCalories())), x, y, INK) + 2;
        y = c.wrap(tr("window_tip"), x, y, FADED) + 6;
        String species = viewerSpecies();
        for (LedgerView.MealLine meal : m.recent()) {
            if (y > c.bottom() - 16) break;
            ResourceLocation id = ResourceLocation.tryParse(meal.food());
            Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            ItemStack stack = item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
            if (!stack.isEmpty()) c.g().renderItem(stack, x, y - 3);
            String name = stack.isEmpty() ? meal.food() : stack.getHoverName().getString();
            String cal = num(meal.calories()) + " Cal";
            String share = m.remembered() > 0 ? ReserveView.percent(meal.calories() / m.remembered()) : "";
            int edge = x + w() - 34;
            int nameWidth = edge - x - 32 - c.font().width(cal);
            c.g().drawString(c.font(), c.font().plainSubstrByWidth(name, nameWidth), x + 19, y + 1, INK, false);
            c.right(cal, edge, y + 1, INK);
            c.right(share, x + w(), y + 1, FADED);
            Tastes.Taste taste = FoodEvents.Palates.taste(species, stack, FoodTier.byId(meal.tier()).orElse(FoodTier.RAW));
            if (taste != Tastes.Taste.PLAIN) tasteMark(c, taste, edge - c.font().width(cal) - 8, y + 3);
            if (c.mouseX() >= x && c.mouseX() < x + w() && c.mouseY() >= y - 3 && c.mouseY() < y + 13) {
                List<Component> tip = new ArrayList<>(List.of(Component.literal(name), tr("tier." + meal.tier())));
                if (taste != Tastes.Taste.PLAIN) tip.add(tr("taste." + taste.id(), mult(taste.factor())));
                if (!share.isEmpty()) tip.add(tr("weight", cal, share));
                double[] points = meal.nutrients().asArray();
                tip.add(note(tr("adjusted")));
                for (int i = 0; i < points.length; i++)
                    tip.add(tr("nutrient." + NUTRIENTS[i]).copy().append("  " + decimal(points[i])));
                c.hot().add(x, y - 3, w(), 16, null, tip);
            }
            y += 17;
        }
    }

    /** The species of whoever reads the Ledger: tastes are theirs. "" before a body is made. */
    private static String viewerSpecies() {
        var player = Minecraft.getInstance().player;
        return player == null ? "" : player.getData(Characters.DATA).species();
    }

    /** A small inked triangle: pointing up for a relished meal, down for one the diner can't stomach. */
    private static void tasteMark(LedgerCtx c, Tastes.Taste taste, int x, int y) {
        boolean up = taste == Tastes.Taste.RELISH;
        int ink = up ? RELISH_INK : RED_INK;
        for (int row = 0; row < 3; row++) {
            int half = up ? row : 2 - row;   // 1, 3 and 5 pixels wide
            c.g().fill(x + 2 - half, y + row, x + 3 + half, y + row + 1, ink);
        }
    }

    /** The multiplier's parts: meals (density, balance, variety) times home, each with what moves it. */
    private static List<Component> parts(LedgerView.Meals m) {
        List<Component> tip = new ArrayList<>();
        tip.add(tr(m.needsOff() ? "meals_lich" : "meals").copy().append(" " + mult(m.meals())));
        if (m.needsOff()) tip.add(note(tr("meals_lich_tip")));
        else {
            tip.add(part("density", ReserveView.percent(m.density())));
            tip.add(part("balance", mult(m.balance())));
            tip.add(part("variety", mult(m.variety())));
            tip.add(note(tr("meals_tip", mult(PlayerData.CFG.mealsMax()))));
            tip.add(note(tr("dish_min", PlayerData.CFG.varietyMinCalories())));
        }
        tip.add(tr("home", String.format(Locale.ROOT, "%.1f", m.homeScore())).copy().append(" " + mult(m.home())));
        tip.add(note(tr("home_tip")));
        return tip;
    }

    private static Component part(String key, String value) {
        return Component.literal("  ").append(tr(key)).append(" " + value + ": ").append(tr(key + "_tip")).withStyle(ChatFormatting.GRAY);
    }

    private static Component note(Component c) { return c.copy().withStyle(ChatFormatting.DARK_GRAY); }
}
