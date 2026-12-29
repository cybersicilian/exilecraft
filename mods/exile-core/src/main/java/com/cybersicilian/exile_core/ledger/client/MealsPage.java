package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.FoodConfig;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.sense.Fidelity;
import com.cybersicilian.exile.rules.sense.Figures;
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

    private static final ItemStack[] EXAMPLES = {new ItemStack(Items.BREAD), new ItemStack(Items.COOKED_BEEF),
            new ItemStack(Items.COOKED_PORKCHOP), new ItemStack(Items.CARROT)};
    private static final int SECTION = 88;

    static void draw(LedgerCtx c) {
        LedgerView.Meals m = c.view().meals();
        int x = c.lx(), y = c.top();
        heading(c, "calories", x, y, !m.needsOff());
        if (m.needsOff()) c.wrap(tr("meals_lich_tip"), x, y + 26, INK);
        else reserve(c, m, x, y);
        double scale = 20;
        for (double value : m.nutrients()) scale = Math.max(scale, value);
        for (LedgerView.MealLine meal : m.recent())
            for (double value : meal.nutrients().asArray()) scale = Math.max(scale, value);
        balance(c, m, x, y + SECTION, scale);
        reckoning(c, m, c.rx(), y);
        history(c, m, c.rx(), y + SECTION, scale);
    }

    private static void heading(LedgerCtx c, String key, int x, int y, boolean help) {
        c.header(tr(key), x, y);
        if (help) c.right("?", x + w() - 2, y + 1, FADED);
    }

    private static boolean over(LedgerCtx c, int x, int y, int height) {
        return c.mouseX() >= x && c.mouseX() < x + w() && c.mouseY() >= y && c.mouseY() < y + height;
    }

    private static void balance(LedgerCtx c, LedgerView.Meals m, int x, int y, double scale) {
        heading(c, "nutrients", x, y, true);
        int start = y;
        // Leave space for any active table effects below the last nutrient.
        int pitch = Math.clamp((c.bottom() - y - 34 - 11L * c.view().table().size()) / 4, 24, 40);
        y += 23 + pitch / 4;
        for (int i = 0; i < NUTRIENTS.length; i++) {
            c.g().renderItem(EXAMPLES[i], x, y - 4);
            c.text(tr("nutrient." + NUTRIENTS[i]), x + 21, y, INK);
            LedgerInk.bar(c.g(), x + 72, y, w() - 115, 8, (float) (m.nutrients()[i] / scale), NUTRIENT_COLOURS[i]);
            c.right(decimal(m.nutrients()[i]), x + w(), y, INK);
            y += pitch;
        }
        if (over(c, x, start, y - start))
            c.hot().add(x, start, w(), y - start, null, List.of(tr("nutrient_help"), part("balance", mult(m.balance()))));
        for (LedgerView.TableLine t : c.view().table()) {
            if (y > c.bottom() - 10) break;
            c.text(Component.translatable("exile_core.table_effect." + t.effect()), x, y, GOLD);
            c.right(num(t.minutes()) + " min", x + w(), y, FADED);
            y += 11;
        }
    }

    private static String decimal(double value) { return value == 0 ? "0" : Figures.read(value, 1, false, Senses.precision()); }
    private static String num(double value) { return Figures.read(value, 0, true, Senses.precision()); }
    private static String amount(double value) { return ReserveView.amount(value, Senses.precision()); }
    private static String mult(double value) { return "×" + factorValue(value); }

    private static String percent(double fraction) {
        String text = ReserveView.percent(fraction);
        return fraction < .01 ? text : Figures.line(text, Senses.precision());
    }

    private static void reserve(LedgerCtx c, LedgerView.Meals m, int x, int y) {
        double fraction = m.max() <= 0 ? 0 : m.calories() / m.max();
        c.g().renderItem(new ItemStack(Items.BAKED_POTATO), x, y + 20);
        Component count = tr("calories_line", amount(m.calories()), num(m.max()), percent(fraction));
        Component room = tr("room", amount(Math.max(0, m.max() - m.calories())));
        c.text(count, x + 21, y + 24, INK);
        boolean fits = 27 + c.font().width(count) + c.font().width(room) <= w();
        if (fits) c.right(room.getString(), x + w(), y + 24, FADED);
        LedgerInk.bar(c.g(), x, y + 39, w(), 10, ReserveView.visible(fraction, w() - 2), ReserveView.colour(fraction));
        FoodConfig cfg = ExileFood.CFG;
        for (double threshold : cfg.slowBelow()) {
            if (threshold <= 0) continue;
            int mark = x + 1 + (int) Math.round((w() - 2) * threshold);
            c.g().fill(mark, y + 37, mark + 1, y + 51, INK);
        }
        double loss = Cuisine.slowdown(fraction, cfg);
        if (loss > 0) {
            c.text(penalty(fraction, loss), x, y + 56, RED_INK);
            if (!m.starving()) {
                double restore = Math.ceil(m.max() * ReserveView.LOW - m.calories());
                c.text(tr("recover_speed", num(restore)), x, y + 69, INK);
            }
        }
        if (!over(c, x, y, SECTION)) return;
        int steps = Fidelity.steps(Senses.selfAwareness());
        List<Component> tip = new ArrayList<>();
        tip.add(tr("reserve_tip"));
        if (!fits) tip.add(room);
        tip.add(steps == 0 ? tr("continuous") : tr("steps", steps));
        if (steps != 0) tip.add(note(tr("steps_tip")));
        tip.add(rate("rest", m.rest()));
        tip.add(rate("exertion", m.exertion()));
        tip.add(note(tr("work")));
        for (int i = 0; i < cfg.slowBelow().length; i++) {
            double threshold = cfg.slowBelow()[i];
            Component label = threshold == 0 ? tr("empty") : tr("below", num(m.max() * threshold));
            // Show the additional effect that starts at each mark.
            var line = label.copy().append("  ").append(tr("speed", percent(cfg.slowBy()[i])));
            if (threshold == 0) line.append(tr("starving"));
            else if ((float) threshold == Stamina.LOW_CALORIES) line.append(stamina());
            tip.add(line);
        }
        tip.add(note(tr("overflow")));
        c.hot().add(x, y, w(), SECTION, null, tip);
    }

    private static Component rate(String key, double perSecond) {
        return tr(key).copy().append("  ").append(tr("rate", decimal(perSecond * 60)));
    }

    private static Component stamina() {
        return tr("stamina_rate", percent(Stamina.LOW_CALORIE_REGEN_FACTOR));
    }

    private static Component penalty(double fraction, double loss) {
        var text = tr("speed", percent(loss)).copy();
        if (fraction <= 0) text.append(tr("starving"));
        else if (fraction < Stamina.LOW_CALORIES) text.append(stamina());
        return text;
    }

    private static String factorValue(double value) {
        int level = Senses.precision();
        return Figures.exact(level) ? String.format(Locale.ROOT, "%.2f", value) : Figures.read(value, 2, false, level);
    }

    private static void factor(LedgerCtx c, int centre, int y, Item icon, Component label, String number, int ink) {
        c.g().renderItem(new ItemStack(icon), centre - 8, y + 20);
        c.text(label, centre - c.font().width(label) / 2, y + 40, INK);
        c.right(number, centre + c.font().width(number) / 2, y + 53, ink);
    }

    private static void reckoning(LedgerCtx c, LedgerView.Meals m, int x, int y) {
        heading(c, "reckoning", x, y, true);
        if (m.starving()) {
            c.text(tr("paused"), x, y + 29, RED_INK);
            c.right(mult(m.effectiveXp()), x + w(), y + 29, RED_INK);
            c.text(tr("no_calories"), x, y + 47, INK);
        } else {
            factor(c, x + w() / 6, y, Items.MUSHROOM_STEW, tr("meals"), factorValue(m.meals()), INK);
            factor(c, x + w() / 2, y, Items.OAK_DOOR, tr("home_title"), factorValue(m.home()), INK);
            factor(c, x + 5 * w() / 6, y, Items.EXPERIENCE_BOTTLE, tr("all_xp"), mult(m.effectiveXp()), RESONANT);
            // Rounded factors need not multiply to the rounded total.
            if (Figures.exact(Senses.precision())) {
                c.text(Component.literal("×"), x + w() / 3 - 3, y + 53, FADED);
                c.text(Component.literal("="), x + 2 * w() / 3 - 3, y + 53, FADED);
            }
        }
        if (over(c, x, y, SECTION)) c.hot().add(x, y, w(), SECTION, null, parts(m));
    }

    private static void history(LedgerCtx c, LedgerView.Meals m, int x, int y, double scale) {
        heading(c, "recent_meals", x, y, !m.recent().isEmpty());
        if (m.recent().isEmpty()) {
            c.wrap(tr("no_meals"), x, y + 24, FADED);
            return;
        }
        if (over(c, x, y, 36)) {
            c.hot().add(x, y, w(), 36, null, List.of(tr("window", m.recent().size(), m.mealCount(), num(m.remembered()),
                    num(PlayerData.CFG.stomachWindowCalories())), tr("adjusted"), note(tr("window_tip"))));
        }
        y += 21;
        int pitch = (w() - 22) / NUTRIENTS.length;
        for (int i = 0; i < NUTRIENTS.length; i++) {
            int left = x + 22 + pitch * i;
            c.text(tr("nutrient." + NUTRIENTS[i]), left, y, INK);
            c.g().fill(left, y + 10, left + pitch - 6, y + 11, NUTRIENT_COLOURS[i]);
        }
        y += 15;
        String species = viewerSpecies();
        for (LedgerView.MealLine meal : m.recent()) {
            if (y + 26 > c.bottom()) break;
            ResourceLocation id = ResourceLocation.tryParse(meal.food());
            Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            ItemStack stack = item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
            boolean hover = over(c, x, y, 26);
            if (hover) c.g().fill(x, y, x + w(), y + 26, 0x208A5E20);
            if (!stack.isEmpty()) c.g().renderItem(stack, x + 1, y + 5);
            String name = stack.isEmpty() ? meal.food() : stack.getHoverName().getString();
            String cal = num(meal.calories()) + " Cal";
            int calStart = x + w() - c.font().width(cal);
            int nameWidth = calStart - x - 33;
            c.g().drawString(c.font(), c.font().plainSubstrByWidth(name, nameWidth), x + 22, y + 3, INK, false);
            c.right(cal, x + w(), y + 3, INK);
            double[] points = meal.nutrients().asArray();
            nutrientRow(c, x + 22, y + 14, pitch, points, scale);
            Tastes.Taste taste = FoodEvents.Palates.taste(species, stack, FoodTier.byId(meal.tier()).orElse(FoodTier.RAW));
            if (taste != Tastes.Taste.PLAIN) tasteMark(c, taste, calStart - 9, y + 5);
            if (hover) {
                List<Component> tip = new ArrayList<>(List.of(Component.literal(name), tr("tier." + meal.tier())));
                if (taste != Tastes.Taste.PLAIN) tip.add(tr("taste." + taste.id(), mult(taste.factor())));
                if (m.remembered() > 0) tip.add(tr("weight", cal, percent(meal.calories() / m.remembered())));
                c.hot().add(x, y, w(), 26, null, tip);
            }
            y += 26;
        }
    }

    /** Fixed columns and a common scale let you compare the same nutrient down the page.
     * A missing nutrient keeps its empty track, so none of the others move over. */
    private static void nutrientRow(LedgerCtx c, int x, int y, int pitch, double[] points, double scale) {
        int track = pitch - (Figures.exact(Senses.precision()) ? 29 : 39);
        for (int i = 0; i < NUTRIENTS.length; i++) {
            int left = x + i * pitch;
            LedgerInk.bar(c.g(), left, y + 1, track, 6, (float) (points[i] / scale), NUTRIENT_COLOURS[i]);
            String text = decimal(points[i]);
            c.text(Component.literal(text), left + track + 4, y, points[i] == 0 ? FADED : INK);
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
            tip.add(part("density", percent(m.density())));
            tip.add(part("balance", mult(m.balance())));
            tip.add(part("variety", mult(m.variety())));
            tip.add(note(tr("meals_tip", mult(PlayerData.CFG.mealsMax()))));
            tip.add(note(tr("dish_min", num(PlayerData.CFG.varietyMinCalories()))));
        }
        tip.add(tr("home", decimal(m.homeScore())).copy().append(" " + mult(m.home())));
        tip.add(note(tr("home_tip")));
        return tip;
    }

    private static Component part(String key, String value) {
        return Component.literal("  ").append(tr(key)).append(" " + value + ": ").append(tr(key + "_tip")).withStyle(ChatFormatting.GRAY);
    }

    private static Component note(Component c) { return c.copy().withStyle(ChatFormatting.DARK_GRAY); }
}
