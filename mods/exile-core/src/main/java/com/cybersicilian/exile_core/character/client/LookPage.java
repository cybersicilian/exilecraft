package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.Appearance.Pick;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile_core.character.client.ChoiceRows.Choice;
import com.cybersicilian.exile_core.character.client.ChoiceRows.Colour;
import com.cybersicilian.exile_core.character.client.ChoiceRows.Picture;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

/**
 * The Look page of the creation sheet (docs/characters.md): wear the account's own skin, or build a look from the kit:
 * the body, its tone and eyes, and a slot at a time (hair, beard, scars, ears, tails, ...) whose parts are shown on the
 * sleeper itself, with their colours. Every change shows on the figure at once.
 */
final class LookPage {
    private static final int CELL_W = 27, HEAD_H = 27, BODY_H = 44;
    private static final String BODY = "body";
    private static final Random RNG = new Random();
    private final Draft draft;
    final ChoiceRows rows = new ChoiceRows();
    /** The slot whose parts are shown, or {@link #BODY}. */
    private String open = BODY;

    LookPage(Draft draft) { this.draft = draft; }

    void render(GuiGraphics g, Font font, int mx, int my) {
        rows.begin(g, font, mx, my);
        choices();
        rows.end();
    }

    private void choices() {
        Appearance a = draft.look;
        LookKit kit = Draft.kit();
        if (!kit.dresses(draft.speciesId())) {
            rows.text(tr("none_loaded"));
            return;
        }
        List<Choice> skin = new ArrayList<>(List.of(
                new Choice(tr("built"), !a.own(), () -> draft.look(built(kit))),
                new Choice(tr("own"), a.own(), () -> draft.look(a.withOwn(true)))));
        if (!a.own()) skin.add(new Choice(tr("roll"), false, draft::rollLook));
        rows.words(skin);
        if (a.own()) {
            rows.text(tr("own_text"));
            return;
        }
        List<LookKit.Slot> slots = kit.slots(draft.speciesId());
        List<Choice> tabs = new ArrayList<>();
        tabs.add(tab(BODY, tr("body")));
        slots.forEach(s -> tabs.add(tab(s.id(), Component.literal(s.name()))));
        rows.words(tabs);
        rows.gap(2);
        LookKit.Tone tone = kit.tone(a.tone()).orElse(kit.tones(draft.speciesId()).get(0));
        slots.stream().filter(s -> s.id().equals(open)).findFirst()
                .ifPresentOrElse(s -> slot(kit, s, a, tone), () -> body(kit, a, tone));
    }

    private Choice tab(String slot, Component name) {
        return new Choice(name, slot.equals(open), () -> {
            open = slot;
            rows.top();
        });
    }

    private void body(LookKit kit, Appearance a, LookKit.Tone tone) {
        rows.words(List.of(new Choice(tr("slender"), a.slender(), () -> draft.look(a.withSlender(true))),
                new Choice(tr("broad"), !a.slender(), () -> draft.look(a.withSlender(false)))));
        rows.label(tr("tone"), Component.literal(tone.name()));
        rows.colours(kit.tones(draft.speciesId()).stream().map(t -> new Colour(new Choice(Component.literal(t.name()),
                t.id().equals(a.tone()), () -> draft.look(kit.withTone(a, t))), t.swatch())).toList());
        List<LookKit.Swatch> eyes = kit.eyes(tone);
        rows.label(tr("eyes"), name(eyes.stream().filter(e -> e.id().equals(a.eyes())).map(LookKit.Swatch::name).findFirst()));
        rows.colours(eyes.stream().map(e -> new Colour(new Choice(Component.literal(e.name()), e.id().equals(a.eyes()),
                () -> draft.look(a.withEyes(e.id()))), e.rgb())).toList());
    }

    /** A slot's parts, each shown on this look, then their colours. */
    private void slot(LookKit kit, LookKit.Slot slot, Appearance a, LookKit.Tone tone) {
        Pick now = a.pick(slot.id());
        List<LookKit.Part> parts = kit.parts(slot.id(), draft.speciesId());
        Optional<LookKit.Part> worn = parts.stream().filter(p -> p.id().equals(now.part())).findFirst();
        rows.label(Component.literal(slot.name()), worn.<Component>map(p -> Component.literal(p.name())).orElse(none(slot)));
        int firstPart = slot.required() ? 0 : 1;
        rows.pictures(CELL_W, slot.view().equals("head") ? HEAD_H : BODY_H, parts.size() + firstPart, index -> {
            if (index < firstPart) return cell(slot, none(slot), worn.isEmpty(), a.with(slot.id(), now.withPart("")));
            LookKit.Part part = parts.get(index - firstPart);
            Appearance next = a.with(slot.id(), picked(kit, slot, part, now, tone));
            return cell(slot, Component.literal(part.name()), part.equals(worn.orElse(null)), next);
        });
        if (worn.isEmpty() || !worn.get().coloured()) return;
        List<Colour> colours = new ArrayList<>();
        if (!slot.follows().isEmpty()) colours.add(new Colour(new Choice(tr("follows." + slot.follows()), now.colour().isEmpty(),
                () -> draft.look(a.with(slot.id(), now.withColour("")))), followed(kit, slot, a, tone)));
        for (LookKit.Swatch s : kit.colours(slot, tone)) colours.add(new Colour(new Choice(Component.literal(s.name()),
                s.id().equals(now.colour()), () -> draft.look(a.with(slot.id(), now.withColour(s.id())))), s.rgb()));
        rows.label(tr("colour"), name(colours.stream().filter(c -> c.choice().on()).map(c -> c.choice().name().getString()).findFirst()));
        rows.colours(colours);
    }

    private Picture cell(LookKit.Slot slot, Component name, boolean on, Appearance look) {
        return new Picture(new Choice(name, on, () -> draft.look(look)),
                (g, x, y, w, h) -> Figure.cell(g, look, Draft.kit().build(draft.speciesId(), look), slot.view(), x, y, w, h));
    }

    /** A part picked in the colour the slot has, or the first when it has none to follow. */
    private static Pick picked(LookKit kit, LookKit.Slot slot, LookKit.Part p, Pick now, LookKit.Tone tone) {
        List<LookKit.Swatch> colours = kit.colours(slot, tone);
        boolean first = p.coloured() && now.colour().isEmpty() && slot.follows().isEmpty() && !colours.isEmpty();
        return new Pick(p.id(), first ? colours.get(0).id() : now.colour());
    }

    /** The colour a slot follows, as a swatch shows it. */
    private static int followed(LookKit kit, LookKit.Slot slot, Appearance a, LookKit.Tone tone) {
        if (slot.follows().equals(LookKit.TONE)) return tone.swatch();
        return kit.slot(slot.follows()).flatMap(s -> kit.colours(s, tone).stream()
                .filter(c -> c.id().equals(a.pick(s.id()).colour())).findFirst()).map(LookKit.Swatch::rgb).orElse(tone.swatch());
    }

    /** A built look to switch to from the own skin: the one last built, fitted to the species, else a rolled one. */
    private Appearance built(LookKit kit) {
        Appearance back = draft.look.withOwn(false);
        return back.tone().isEmpty() ? kit.roll(draft.speciesId(), RNG) : kit.fit(back, draft.speciesId(), RNG);
    }

    private static Component name(Optional<String> name) { return Component.literal(name.orElse("")); }

    private static Component tr(String key) { return Component.translatable("exile_core.creation.look." + key); }

    /** What a slot left empty is called: "None", or the slot's own word for it (a physique's is "Average"). */
    private static Component none(LookKit.Slot slot) {
        return I18n.exists("exile_core.creation.look.none." + slot.id()) ? tr("none." + slot.id()) : tr("none");
    }
}
