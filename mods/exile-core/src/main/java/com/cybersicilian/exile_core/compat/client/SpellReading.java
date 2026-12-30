package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.compat.ars.ArsCards;
import com.cybersicilian.exile_core.skills.Senses;
import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.spell.AbstractAugment;
import com.hollingsworth.arsnouveau.api.spell.AbstractCastMethod;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.hollingsworth.arsnouveau.api.spell.IFilter;
import com.hollingsworth.arsnouveau.api.spell.ISpellValidator;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.spell.augment.AugmentAmplify;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;

/** A snapshot of one unsaved spell. Calculated on an edit, never by casting, and never in the render loop. */
public record SpellReading(List<Step> steps, int resonance, int circle, int problem, String hint) {
    enum Role { FORM, EFFECT, AUGMENT, FILTER }

    record Step(Role role, String name, String action, ItemStack glyph, int parent) {}

    static String label(String id, Object... args) {
        return I18n.get("exile_core.spell_page." + id, args);
    }

    /** Measurements use the same Precision skill as the card in your inventory. Positions are exact identifiers. */
    String costText() {
        return label("cost", Figures.read(resonance, 0, false, Senses.precision()));
    }

    /**
     * Some add-ons supply translations without registering them in the map that Ars buttons actually read.
     * On book open, link only translated, compatible pairs. Keep the original components for resource reloads.
     */
    public static void completeHelp(List<AbstractSpellPart> known) {
        for (var part : known) {
            for (var augment : part.compatibleAugments) {
                if (part.augmentDescriptions.containsKey(augment)) continue;
                var hint = part.getAugmentLangKey(augment);
                if (hint.getContents() instanceof TranslatableContents tr && I18n.exists(tr.getKey())) {
                    part.augmentDescriptions.putIfAbsent(augment, hint);
                }
            }
        }
    }

    private static Role role(AbstractSpellPart part) {
        if (part instanceof AbstractCastMethod) return Role.FORM;
        if (part instanceof AbstractAugment) return Role.AUGMENT;
        if (part instanceof IFilter) return Role.FILTER;
        return Role.EFFECT;
    }

    private static String key(AbstractSpellPart part) {
        var id = part.getRegistryName();
        return id.getNamespace() + "." + id.getPath();
    }

    private static String action(AbstractSpellPart part, Role role, AbstractSpellPart parent) {
        if (parent != null) {
            String pair = "exile_core.spell_page.pair." + key(parent) + "." + key(part);
            if (I18n.exists(pair)) return I18n.get(pair);
            if (part instanceof AugmentAmplify) return label("boost", parent.getLocaleName());
        }
        String key = "exile_core.spell_page.word." + key(part);
        if (I18n.exists(key)) return I18n.get(key);
        if (role == Role.AUGMENT && parent != null) return label("modifies", parent.getLocaleName());
        return part.getTypeName().getString();
    }

    public static SpellReading read(Spell spell, int cost, ISpellValidator editor) {
        var parts = List.copyOf(spell.unsafeList());
        if (parts.isEmpty()) return new SpellReading(List.of(), 0, 0, -1, label("example"));
        List<Step> steps = new ArrayList<>();
        int last = -1;
        boolean hasEffect = false;
        for (var part : parts) {
            Role role = role(part);
            int parent = role == Role.AUGMENT ? last : -1;
            String modifier = action(part, role, parent < 0 ? null : parts.get(parent));
            if (role != Role.AUGMENT) last = steps.size();
            if (role == Role.EFFECT) hasEffect = true;
            var glyph = part.getGlyph();
            steps.add(new Step(role, part.getLocaleName(), modifier,
                    glyph == null ? ItemStack.EMPTY : glyph.getDefaultInstance(), parent));
        }
        int circle = ArsCards.circle(spell);
        var line = List.copyOf(steps);
        if (line.getFirst().role() != Role.FORM) return new SpellReading(line, cost, circle, 0, label("choose"));
        for (int i = 1; i < line.size(); i++) {
            if (line.get(i).role() == Role.FORM) return new SpellReading(line, cost, circle, i, label("one_form"));
        }

        // A recipe accepted by the editor can still lack a cast method. Conversely the casting validator permits
        // some misplaced augments. Ask both before offering a correction, including for a pasted spell.
        ISpellValidator casting = ArsNouveauAPI.getInstance().getSpellCastingSpellValidator();
        var errors = editor.validate(new ArrayList<>(parts));
        if (errors.isEmpty() && !hasEffect) return new SpellReading(line, cost, circle, -1, label("need"));
        if (errors.isEmpty()) errors = casting.validate(new ArrayList<>(parts));
        if (errors.isEmpty()) return new SpellReading(line, cost, circle, -1, label("save"));
        int at = Math.clamp(errors.getFirst().getPosition(), 0, parts.size() - 1);
        if (line.get(at).role() == Role.AUGMENT && at + 1 < parts.size()) {
            var shifted = new ArrayList<>(parts);
            Collections.swap(shifted, at, at + 1);
            if (editor.validate(shifted).isEmpty() && casting.validate(shifted).isEmpty()) {
                return new SpellReading(line, cost, circle, at,
                        line.size() > 3 ? label("swap", at + 1, at + 2)
                                : label("move", line.get(at).name(), line.get(at + 1).name()));
            }
        }
        var shortened = new ArrayList<>(parts);
        shortened.remove(at);
        boolean resolves = !shortened.isEmpty() && editor.validate(shortened).isEmpty()
                && casting.validate(shortened).isEmpty();
        return new SpellReading(line, cost, circle, at, label(resolves ? "remove" : "invalid", at + 1));
    }
}
