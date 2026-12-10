package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile_core.data.FoodTable;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.SignatureDish;
import com.cybersicilian.exile_core.food.TableEffects;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * Cooking's Signature Dish and Master Chef at the Cook's Table (#1822).
 * <ul>
 *   <li>The kitchen panel's Settings band chooses the signature's table effect ({@link #EFFECT}) and a Master Chef's
 *       second one ({@link #SECOND}); option 0 is none, the rest {@link TableEffects#ALL} in order.</li>
 *   <li>The signature itself is a recipe book on the table's shelf: a book and quill (its first line names the dish)
 *       or a signed book (its title does). The first dish a Signature Dish cook makes at the table with the book there
 *       binds the book to that recipe ({@link #BOOK_KEY}), so the book carries the signature to any kitchen.</li>
 *   <li>That recipe, cooked again by a Signature Dish cook with the book on the shelf and an effect chosen, comes out
 *       under the book's name carrying the chosen effect in place of its own; a Master Chef's carries the second too.</li>
 *   <li>A Master Chef's other dishes at the kitchen carry two effects: their own and the chosen signature effect.</li>
 * </ul>
 * The diner gets them through {@link SignatureDish} on the stack. A signature dish is no grade better (the old +1-grade
 * flag is gone from {@code Cuisine.rollGrade}).
 */
final class Signature {
    static final String SIGNATURE_DISH = "cooking.signature_dish", MASTER_CHEF = "cooking.master_chef";
    /** On a recipe book's custom data: the kitchen recipe it is the signature of. */
    static final String BOOK_KEY = "exile_signature_recipe";
    static final MachineSettings.Def EFFECT = new MachineSettings.Def("signature", Items.WRITABLE_BOOK,
            "exile_core.kitchen.setting.signature", TableEffects.ALL.size() + 1);
    static final MachineSettings.Def SECOND = new MachineSettings.Def("signature_second", Items.BOWL,
            "exile_core.kitchen.setting.second", TableEffects.ALL.size() + 1);

    private Signature() {}

    /** A dish {@code cook} just made from {@code recipe} at {@code table}: marked a signature dish or a Master Chef's. */
    static void sign(ServerPlayer cook, CooksTableBlockEntity table, ResourceLocation recipe, ItemStack dish) {
        boolean signature = ExileSkills.has(cook, SIGNATURE_DISH), master = ExileSkills.has(cook, MASTER_CHEF);
        if (dish.isEmpty() || !signature && !master) return;
        PanelHost panel = new KitchenPanel(table);
        Optional<String> chosen = effect(panel, EFFECT);
        if (chosen.isEmpty()) return;   // no signature effect chosen on the panel: dishes keep their own
        FoodTable.Entry row = FoodTable.INSTANCE.entry(dish.getItem());
        Cuisine.TableEffectSpec own = row == null ? null : row.tableEffect();
        float minutes = (float) (own == null ? Cuisine.SIGNATURE_MINUTES : own.minutes());
        List<String> effects = new ArrayList<>(2);
        Optional<String> name = signature ? book(table.shelf(), recipe).flatMap(Signature::title) : Optional.empty();
        if (name.isPresent()) {
            effects.add(chosen.get());
            if (master) effect(panel, SECOND).filter(e -> !effects.contains(e)).ifPresent(effects::add);
            dish.set(DataComponents.ITEM_NAME, Component.literal(name.get()));
        } else if (master) {
            if (own != null) effects.add(own.effect());
            if (!effects.contains(chosen.get())) effects.add(chosen.get());
            if (effects.size() < 2) return;   // the chosen effect is the dish's own: nothing to add
        } else {
            return;
        }
        dish.set(ExileFood.SIGNATURE.get(), new SignatureDish(name.orElse(""), effects, minutes));
    }

    /** The table effect a setting chooses, none at option 0. */
    private static Optional<String> effect(PanelHost panel, MachineSettings.Def def) {
        int option = MachineSettings.get(panel, def);
        return option <= 0 || option > TableEffects.ALL.size() ? Optional.empty() : Optional.of(TableEffects.ALL.get(option - 1));
    }

    /**
     * The recipe book on the shelf for {@code recipe}: one bound to it, else the first written, unbound one, which this
     * binds.
     * A book bound to another recipe is another dish's signature and is left alone.
     */
    private static Optional<ItemStack> book(Container shelf, ResourceLocation recipe) {
        ItemStack unbound = ItemStack.EMPTY;
        for (int i = 0; i < shelf.getContainerSize(); i++) {
            ItemStack s = shelf.getItem(i);
            if (!s.is(Items.WRITABLE_BOOK) && !s.is(Items.WRITTEN_BOOK) || title(s).isEmpty()) continue;   // unwritten: no dish yet
            CustomData data = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            if (!data.contains(BOOK_KEY)) {
                if (unbound.isEmpty()) unbound = s;
            } else if (recipe.toString().equals(data.copyTag().getString(BOOK_KEY))) {
                return Optional.of(s);
            }
        }
        if (unbound.isEmpty()) return Optional.empty();
        CustomData.update(DataComponents.CUSTOM_DATA, unbound, tag -> tag.putString(BOOK_KEY, recipe.toString()));
        shelf.setChanged();
        return Optional.of(unbound);
    }

    /** The dish's name from its book: a signed book's title, or a book and quill's first line. */
    private static Optional<String> title(ItemStack book) {
        WrittenBookContent written = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (written != null) return named(written.title().raw());
        WritableBookContent writable = book.get(DataComponents.WRITABLE_BOOK_CONTENT);
        if (writable == null || writable.pages().isEmpty()) return Optional.empty();
        return named(writable.pages().get(0).raw().lines().findFirst().orElse(""));
    }

    private static Optional<String> named(String text) {
        String s = text.strip();
        return s.isEmpty() ? Optional.empty() : Optional.of(s.length() > SignatureDish.MAX_NAME ? s.substring(0, SignatureDish.MAX_NAME).strip() : s);
    }
}
