package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.skills.client.PreciseCards;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.Accessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.impl.ui.ArmorElement;
import snownee.jade.impl.ui.HealthElement;
import snownee.jade.impl.ui.TextElement;

/**
 * The look-at panel's figures read at your Precision (#2142; docs/progression/skills-niche-13.md, rules in
 * {@link Figures}): Observation decides which lines show ({@link LookAtMask}), Precision how exact the ones shown read.
 * Health and armour written as figures (a body past the hearts a line holds), and the text of growth, breeding and
 * progress lines, are read through {@link Figures}; hearts and armour drawn as icons, and progress bars, are pictures and
 * stay as drawn. A progress bar's own label is Jade's to write and stays exact (its figure is not reachable through
 * Jade's API). Runs after the mask, so only lines the looker reads are rounded; Creative and Spectator see them exact.
 */
final class LookAtFigures {
    /** The panel lines whose figures Precision governs. */
    static final Set<ResourceLocation> LINES = Set.of(JadeIds.MC_ENTITY_HEALTH, JadeIds.MC_ENTITY_ARMOR,
            JadeIds.MC_CROP_PROGRESS, JadeIds.MC_MOB_GROWTH, JadeIds.MC_MOB_BREEDING, JadeIds.UNIVERSAL_PROGRESS);
    private static final int ICON = 9;

    private LookAtFigures() {}

    /** Rounds the figures on the panel's governed lines at the looker's Precision; nothing from Dead On up. */
    static void read(ITooltip tooltip, Accessor<?> accessor) {
        int level = Senses.precision();
        if (Figures.exact(level)) return;
        for (ResourceLocation tag : LINES) {
            if (tooltip.get(tag).isEmpty()) continue;
            tooltip.replace(tag, rows -> {
                List<List<IElement>> out = new ArrayList<>(rows.size());
                for (List<IElement> row : rows) {
                    List<IElement> next = new ArrayList<>(row.size());
                    for (IElement e : row) next.addAll(read(e, accessor, level));
                    out.add(next);
                }
                return out;
            });
        }
    }

    /** One element as read: text with its figures rounded, health or armour written as figures rewritten; others as they are. */
    private static List<IElement> read(IElement e, Accessor<?> accessor, int level) {
        LivingEntity body = accessor instanceof EntityAccessor ea && ea.getEntity() instanceof LivingEntity l ? l : null;
        if (e instanceof TextElement t) {
            FormattedText r = PreciseCards.read(t.text, level);
            return r == t.text ? List.of(e) : List.of(same(new TextElement(r), e));
        }
        if (e instanceof HealthElement h && h.showText() && body != null) {
            return figure(e, HealthElement.HEART, Figures.read(body.getHealth(), 1, true, level) + "/"
                    + Figures.read(body.getMaxHealth(), 1, true, level));
        }
        if (e instanceof ArmorElement a && a.showText() && body != null) {
            return figure(e, ArmorElement.ARMOR, Figures.read(body.getArmorValue(), 0, true, level));
        }
        return List.of(e);
    }

    /** An icon and a figure in place of an element that wrote its figure itself. */
    private static List<IElement> figure(IElement was, ResourceLocation icon, String text) {
        IElementHelper h = IElementHelper.get();
        return List.of(same(h.sprite(icon, ICON, ICON), was), same(h.spacer(2, 0), was), same(h.text(Component.literal(text)), was));
    }

    private static IElement same(IElement e, IElement was) { return e.tag(was.getTag()).align(was.getAlignment()); }
}
