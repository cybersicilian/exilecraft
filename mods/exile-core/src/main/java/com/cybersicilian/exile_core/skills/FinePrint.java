package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyPotency;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import com.cybersicilian.exile_core.alchemy.AlchemyTables;
import com.cybersicilian.exile_core.alchemy.BrewItem;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.ArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Read through a scroll or dose before committing it. Never mutate or consume the inspected stack. */
final class FinePrint {
    private FinePrint() {}

    static boolean readable(ItemStack item) {
        return !item.isEmpty() && (item.has(DataComponents.POTION_CONTENTS)
                || BrewItem.brew(item) != null || ArcanaCraftPerks.isScroll(item)
                || !EnchantmentHelper.getEnchantmentsForCrafting(item).isEmpty());
    }

    static boolean inspect(PerkAction c) {
        var lines = new ArrayList<Component>();
        lines.add(c.h.getHoverName());
        if (ArcanaCraftPerks.isScroll(c.h)) {
            var card = ArcanePages.payload(c.p, c.h);
            lines.add(card.isEmpty() ? Component.literal("× Blank") :
                    Component.literal("−1 → ").append(card.getHoverName()));
        }
        var brew = BrewItem.brew(c.h);
        if (brew != null) {
            var stats = brew.stats();
            if (brew.sludge()) lines.add(Component.literal("× Sludge"));
            if (brew.brewKind() == BrewKind.DRAUGHT && !stats.thrown()) {
                int used = AlchemyEffects.data(c.p).toleranceUsed(c.now);
                int limit = AlchemySkill.tolerance(ExileSkills.level(c.p, Skill.ALCHEMY));
                int after = used + (stats.countsTolerance() ? 1 : 0);
                boolean fits = AlchemySkill.canDrink(used, ExileSkills.level(c.p, Skill.ALCHEMY), !stats.countsTolerance());
                lines.add(Component.literal((fits ? "✓ " : "× ") + "Tolerance  " + used + " → " + after + " / " + limit));
            }
            if (stats.thrown()) lines.add(Component.literal("↗ " + (stats.lingering() ? "Lingering cloud" : "Splash")));
            for (var effect : brew.effects()) {
                var spec = AlchemyTables.effect(effect.id());
                int ticks = spec == null || spec.seconds() <= 0 ? 0 : AlchemyPotency.durationTicks(
                        spec.seconds(), stats.durationMult() * (brew.finishes().contains("decanted") ? .5 : 1),
                        brew.masterwork(), brew.lasting(), AlchemyEffects.CFG);
                lines.add(Component.translatable("exile_core.alchemy.effect." + effect.id())
                        .append(ticks > 0 ? " · " + (ticks / 20.0) + " s" : ""));
                lines.add(Component.translatable("exile_core.alchemy.effect." + effect.id() + ".desc"));
            }
        }
        for (var effect : c.h.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) {
            var on = c.p.getEffect(effect.getEffect());
            var line = Component.literal(effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL ? "! " : "");
            line.append(effect.getEffect().value().getDisplayName()).append(" " + (effect.getAmplifier() + 1));
            if (effect.getDuration() > 1) line.append(" · " + (effect.getDuration() / 20.0) + " s");
            if (on != null) line.append(" · active " + (on.getAmplifier() + 1) + " / "
                    + (on.isInfiniteDuration() ? "∞" : (on.getDuration() / 20.0) + " s"));
            lines.add(line);
        }
        var runes = EnchantmentHelper.getEnchantmentsForCrafting(c.h);
        var worn = EnchantmentHelper.getEnchantmentsForCrafting(c.o);
        for (var rune : runes.keySet()) {
            var line = Component.literal(rune.is(EnchantmentTags.CURSE) ? "! " : "");
            line.append(Enchantment.getFullname(rune, runes.getLevel(rune)));
            if (!c.o.isEmpty()) {
                boolean fits = rune.value().canEnchant(c.o) && worn.keySet().stream()
                        .allMatch(other -> other.equals(rune) || Enchantment.areCompatible(other, rune));
                line.append(fits ? " ✓ " : " × ").append(c.o.getHoverName());
            }
            lines.add(line);
        }
        if (lines.size() == 1) lines.add(Component.literal("∅"));
        Cue.read(c.p, lines);
        return true;
    }
}
