package com.cybersicilian.exile_core.ui.client.dusk;

import static com.cybersicilian.exile_core.ui.client.dusk.CardPages.fact;
import static com.cybersicilian.exile_core.ui.client.dusk.CardTopic.*;

import com.cybersicilian.exile.rules.resist.Resist;
import com.cybersicilian.exile.rules.resist.Resists;
import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.artefact.HeirloomData;
import com.cybersicilian.exile_core.pickpocket.LiftedMark;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.resist.Resistances;
import com.cybersicilian.exile_core.rockhound.Assay;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.skills.SmithingMakePerks;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.Tomes;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.client.event.RenderTooltipEvent.GatherComponents;

final class GearTopics {
    private GearTopics() {}

    static void gather(GatherComponents e, ItemStack stack, Player player) {
        equipment(e, stack, player);
        if (stack.isDamageableItem()) maintenance(e, stack);
        magic(e, stack, player);
        history(e, stack);
    }

    private record Stat(Holder<Attribute> attribute, Operation operation) {
        String format(double amount) {
            boolean percent = operation != Operation.ADD_VALUE;
            return (amount > 0 ? "+" : "") + ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(
                    percent ? amount * 100 : amount) + (percent ? "%" : "");
        }
    }

    private static Map<Stat, Double> stats(ItemStack stack, EquipmentSlot slot) {
        Map<Stat, Double> result = new LinkedHashMap<>();
        if (stack.isEmpty() || !stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .showInTooltip()) return result;
        stack.forEachModifier(slot, (attribute, mod) -> result.merge(new Stat(attribute, mod.operation()), mod.amount(),
                mod.operation() == Operation.ADD_MULTIPLIED_TOTAL ? (a, b) -> (1 + a) * (1 + b) - 1 : Double::sum));
        return result;
    }

    private static void equipment(GatherComponents e, ItemStack stack, Player player) {
        var slot = player.getEquipmentSlotForItem(stack);
        var stats = stats(stack, slot);
        var resist = Resistances.of(stack, player.registryAccess());
        if (stats.isEmpty() && resist.pips().isEmpty()) return;
        var other = GearCompare.rival(stack);
        if (!other.isEmpty() && (other.has(DataComponents.HIDE_TOOLTIP) || Assay.hidden(Assay.id(other)))) other = ItemStack.EMPTY;
        boolean compare = !other.isEmpty();
        var previous = stats(other, slot);
        var before = compare ? Resistances.of(other, player.registryAccess()) : Resists.NONE;
        if (compare) fact(e, EQUIPMENT, "Replacing", other.getHoverName().getString());
        previous.keySet().forEach(key -> stats.putIfAbsent(key, 0.0));
        stats.forEach((key, amount) -> {
            String value = key.format(amount);
            double old = previous.getOrDefault(key, 0.0);
            if (compare && old != amount) value = key.format(old) + " → " + value;
            fact(e, EQUIPMENT, Component.translatable(key.attribute.value().getDescriptionId()).getString(), value);
        });
        for (var k : Resist.values()) {
            int n = resist.get(k), old = before.get(k);
            if (n == 0 && old == 0) continue;
            String value = n == 0 ? "0" : Resists.marks(n);
            if (compare && old != n) value = (old == 0 ? "0" : Resists.marks(old)) + " → " + value;
            fact(e, EQUIPMENT, Component.translatable("attribute.exile_core.resist." + k.id()).getString(), value);
        }
    }

    private static boolean visible(ItemStack stack) {
        return !stack.isEmpty() && !Assay.hidden(Assay.id(stack)) && Known.visible(ItemThing.of(stack));
    }

    static String wear(int left, int max, int precision) {
        if (Figures.showsWear(precision)) return left + " / " + max;
        return left == max ? "Intact" : left * 4L <= max ? "Nearly broken" : "Worn";
    }

    private static void maintenance(GatherComponents e, ItemStack stack) {
        int max = stack.getMaxDamage();
        fact(e, MAINTENANCE, "Durability", wear(max - stack.getDamageValue(), max, Senses.precision()));
        Ingredient repair = stack.getItem() instanceof TieredItem tool ? tool.getTier().getRepairIngredient()
                : stack.getItem() instanceof ArmorItem armor ? armor.getMaterial().value().repairIngredient().get() : Ingredient.EMPTY;
        for (var part : repair.getItems()) {
            if (visible(part) && stack.getItem().isValidRepairItem(stack, part)) {
                fact(e, MAINTENANCE, "Repair With", part.getHoverName().getString());
                break;
            }
        }
        if (stack.isDamaged() && FightSync.clientHas(SmithingMakePerks.REMELT)) {
            var yield = SmithingMakePerks.remeltYield(stack);
            if (visible(yield)) fact(e, MAINTENANCE, "Remelt", yield.getCount() + " × " + yield.getHoverName().getString());
        }
    }

    private static void magic(GatherComponents e, ItemStack stack, Player player) {
        for (var school : Spellcraft.body().focusSchools(stack)) {
            fact(e, MAGIC, "Focus", Component.translatable("exile_core.spellcraft.school." + school.id()).getString());
        }
        if (Tomes.hasPages(stack)) {
            var cards = Tomes.pages(stack);
            for (int i = 0; i < cards.size(); i++) {
                var card = cards.get(i);
                if (!card.isEmpty()) fact(e, MAGIC, "Page " + (i + 1), card.getHoverName().getString());
            }
        }
        // The vanilla renderer respects the stack's show-in-tooltip flag and registry order.
        for (var type : java.util.List.of(DataComponents.ENCHANTMENTS, DataComponents.STORED_ENCHANTMENTS)) {
            var enchants = stack.get(type);
            if (enchants != null && !enchants.isEmpty()) enchants.addToTooltip(Item.TooltipContext.of(player.level()),
                    text -> fact(e, MAGIC, "Enchantment", text.getString()), TooltipFlag.NORMAL);
        }
    }

    private static void history(GatherComponents e, ItemStack stack) {
        var mark = stack.get(LiftedMark.TYPE.get());
        if (mark != null) fact(e, HISTORY, "Owner’s Mark", mark.name());
        var book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (book != null && !stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)) {
            fact(e, HISTORY, "Author", book.author());
            fact(e, HISTORY, "Edition", Component.translatable("book.generation." + book.generation()).getString());
        }
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return;
        fact(e, HISTORY, "Maker", SmithingMakePerks.makerName(stack));
        var lore = stack.get(DataComponents.LORE);
        if (lore == null || !data.contains(HeirloomData.HISTORY)) return;
        var lines = lore.lines();
        int count = Math.clamp(data.copyTag().getInt(HeirloomData.HISTORY), 0, lines.size());
        for (int i = lines.size() - count; i < lines.size(); i++)
            fact(e, HISTORY, "Heirloom", lines.get(i).getString());
    }
}
