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

import com.cybersicilian.exile.rules.FoodTier;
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

/**
 * The Meals page: calories and the four nutrients on the left with a good table's effects still on you, and on the
 * right the one multiplier on all skill XP (its parts, meals x home, in its tooltip), with the meals behind it. A meal the diner's
 * species relishes or can't stomach (#1791) carries a small mark, its figure on hover.
 */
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
        y += 20;
        c.text(tr("calories_line", num(m.calories()), num(m.max())), x, y, INK);
        y += 10;
        float f = m.max() <= 0 ? 0 : (float) (m.calories() / m.max());
        LedgerInk.bar(c.g(), x, y, w(), 6, f, f < 0.10f ? 0xFFB03A2E : f < 0.25f ? 0xFFD08A2E : 0xFFD9B44A);
        y += 10;
        if (m.calories() <= 0) y = c.wrap(tr("no_calories"), x, y, RED_INK) + 2;
        y += 4;
        c.text(tr("nutrients"), x, y, INK);
        y += 11;
        for (int i = 0; i < 4; i++) {
            c.text(tr("nutrient." + NUTRIENTS[i]), x, y, INK);
            LedgerInk.bar(c.g(), x + 50, y + 1, w() - 76, 6, (float) (m.nutrients()[i] / 40.0), NUTRIENT_COLOURS[i]);
            c.right(String.format(Locale.ROOT, "%.0f", m.nutrients()[i]), x + w(), y, FADED);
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

    /** The one figure that matters, all skill XP; how meals and home make it is in its tooltip (#1412). */
    private static void reckoning(LedgerCtx c, LedgerView.Meals m, int x, int y) {
        c.header(tr("reckoning"), x);
        y += 20;
        c.text(tr("all_xp"), x, y, RESONANT);
        c.right(mult(m.total()), x + w() - 2, y, RESONANT);
        c.hot().add(x, y - 1, w(), 10, null, parts(m));
        y += 16;
        c.text(tr("recent_meals"), x, y, INK);
        y += 11;
        if (m.recent().isEmpty()) {
            c.wrap(tr("no_meals"), x, y, FADED);
            return;
        }
        String species = viewerSpecies();
        for (LedgerView.MealLine meal : m.recent()) {
            if (y > c.bottom() - 16) break;
            ResourceLocation id = ResourceLocation.tryParse(meal.food());
            Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            ItemStack stack = item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
            if (!stack.isEmpty()) c.g().renderItem(stack, x, y - 3);
            String name = stack.isEmpty() ? meal.food() : stack.getHoverName().getString();
            c.g().drawString(c.font(), c.font().plainSubstrByWidth(name, w() - 68), x + 19, y + 1, INK, false);
            String cal = num(meal.calories()) + " Cal";
            c.right(cal, x + w() - 2, y + 1, FADED);
            List<Component> tip = new ArrayList<>(List.of(Component.literal(name), tr("tier." + meal.tier())));
            Tastes.Taste taste = FoodEvents.Palates.taste(species, stack, FoodTier.byId(meal.tier()).orElse(FoodTier.RAW));
            if (taste != Tastes.Taste.PLAIN) {
                tasteMark(c, taste, x + w() - 2 - c.font().width(cal) - 8, y + 3);
                tip.add(tr("taste." + taste.id(), mult(taste.factor())));
            }
            c.hot().add(x, y - 3, w(), 16, null, tip);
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
            tip.add(part("density", String.format(Locale.ROOT, "%.0f%%", m.density() * 100)));
            tip.add(part("balance", mult(m.balance())));
            tip.add(part("variety", mult(m.variety())));
            tip.add(note(tr("meals_tip")));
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
