package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.artifact.ArtRecipe.Motif;
import com.cybersicilian.exile.rules.artifact.ArtRecipe.Wear;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.LifeEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * The artifact generator (docs/realms.md R9, #1425): one pure function, a request and a material table in, an artifact
 * out. The same request and table always give the same artifact, so the world turn can run it anywhere.
 *
 * <p>Stats stay inside the band of the request's act, never above: its level is in {@link Scaling#ACT_BANDS}, its
 * rarity is what that level allows, its materials open no later than its act, a legendary has fewer modifier slots
 * than a crafted tool, and an accessory rolls the pack's own accessory affixes at a tier no higher than its rarity.
 * The main material's signature verb, worded for the form's family, is its trait (rule 11), a verb and never a number
 * of points (rule 2); where the role has no wording for that family, the trait is the form's own verb.
 */
public final class ArtifactGenerator {
    /** A crafted Tinkers tool's upgrade slots; a legendary always has fewer. */
    public static final int CRAFTED_MODIFIER_SLOTS = 3;
    /** A relic's passive tier: always the lowest, small by design. */
    public static final Scaling.Rarity PASSIVE_TIER = Scaling.Rarity.COMMON;

    private ArtifactGenerator() {}

    /** A legendary's modifier slots in an act: one, two from Act 6. */
    public static int modifierSlots(int act) { return act >= 6 ? 2 : 1; }

    /** Makes the artifact, with no names to avoid. */
    public static Artifact generate(ArtifactRequest req, List<ArtifactMaterial> table) {
        return generate(req, table, Set.of());
    }

    /**
     * Makes the artifact, its own name none of {@code taken} (the names the world's ledger already holds). Only the
     * name depends on {@code taken}; everything else depends on the request alone.
     *
     * @throws IllegalArgumentException if the table has no material open by the act for one of the form's parts
     */
    public static Artifact generate(ArtifactRequest req, List<ArtifactMaterial> table, Set<String> taken) {
        SplittableRandom rng = new SplittableRandom(req.seed());
        String id = "artifact_" + Long.toUnsignedString(rng.nextLong(), 36);
        ArtifactForm form = req.form().orElseGet(() -> ArtifactForm.byWeight(rng.nextInt(ArtifactForm.TOTAL_WEIGHT)));

        int[] band = Scaling.ACT_BANDS[req.act()];
        int level = band[0] + rng.nextInt(band[1] - band[0] + 1);
        Scaling.Rarity rarity = Scaling.maxRarity(level);

        List<Artifact.PartMaterial> materials = materials(form, req.act(), table, rng);
        ArtifactMaterial main = materials.get(0).material();
        Artifact.Trait trait = trait(form, main);

        String name = ArtifactNames.coin(new SplittableRandom(rng.nextLong()), taken);
        String epithet = ArtifactNames.epithet(main, form, req.house(), req.life());
        String title = ArtifactNames.title(name, main, form, epithet);
        HeirloomPower.Roll power = HeirloomPower.roll(form, id, req.life());
        Artifact.Stats stats = stats(form, req.act(), rarity, materials, main, power.power(), rng);
        List<String> history = ArtifactHistory.write(req, form, materials, rng);
        ArtRecipe art = ArtRecipe.of(form, materials, motif(form, req.life()),
                rng.nextInt(ArtLibrary.ENGRAVING_VARIANTS), wear(req.life()));
        return new Artifact(id, form, req.act(), level, rarity, materials, name, epithet, title, trait, stats, history,
                art, power);
    }

    /**
     * The trait a main material gives a form (#1425): the material's role as worded for the form's family, or, where
     * the role has no wording there (leather on a book), the form's own verb. Never another family's words.
     */
    public static Artifact.Trait trait(ArtifactForm form, ArtifactMaterial main) {
        return main.use(form.family)
                .map(use -> new Artifact.Trait("artifact_" + main.trait(), main.id(), main.word() + ": " + use))
                .orElseGet(() -> new Artifact.Trait("artifact_" + form.verb.id(), main.id(),
                        main.word() + " " + form.noun + ": " + form.verb.text()));
    }

    /** One material per part, main part first, each open by the act; a gem only sometimes. */
    static List<Artifact.PartMaterial> materials(ArtifactForm form, int act, List<ArtifactMaterial> table,
                                                 SplittableRandom rng) {
        List<Artifact.PartMaterial> out = new ArrayList<>();
        for (Part part : form.parts) {
            ArtifactMaterial m = pick(part, act, table, rng);
            if (m == null) throw new IllegalArgumentException("no material open by act " + act + " for the "
                    + part.id() + " of a " + form.id());
            out.add(new Artifact.PartMaterial(part, m));
        }
        if (form.takesGem && rng.nextInt(3) > 0) {
            ArtifactMaterial gem = pick(Part.GEM, act, table, rng);
            if (gem != null) out.add(new Artifact.PartMaterial(Part.GEM, gem));
        }
        return out;
    }

    /** A material for the part, the later-opening ones likelier; null if none is open. */
    private static ArtifactMaterial pick(Part part, int act, List<ArtifactMaterial> table, SplittableRandom rng) {
        List<ArtifactMaterial> open = table.stream().filter(m -> m.fills(part) && m.act() <= act).toList();
        int total = open.stream().mapToInt(m -> weight(m)).sum();
        int roll = total > 0 ? rng.nextInt(total) : 0;
        for (ArtifactMaterial m : open) if ((roll -= weight(m)) < 0) return m;
        return null;
    }

    private static int weight(ArtifactMaterial m) { return 1 + 2 * m.act(); }

    private static Artifact.Stats stats(ArtifactForm form, int act, Scaling.Rarity rarity,
                                        List<Artifact.PartMaterial> materials, ArtifactMaterial main, HeirloomPower power,
                                        SplittableRandom rng) {
        return switch (form.kind) {
            case LEGENDARY -> new Artifact.Legendary(materials, modifierSlots(act));
            case ACCESSORY -> {
                Scaling.Rarity tier = AccessoryAffix.tier(rarity);
                int n = form.affixes.size();
                int first = rng.nextInt(n);
                int second = (first + 1 + rng.nextInt(n - 1)) % n;
                yield new Artifact.Accessory(List.of(
                        new Artifact.Affix(form.affixes.get(first), tier, form.id()),
                        new Artifact.Affix(form.affixes.get(second), tier, form.id())));
            }
            case REGALIA -> {
                AccessoryAffix a = form.affixes.get(rng.nextInt(form.affixes.size()));
                var verb = new ArtifactForm.Verb(power.name().toLowerCase(Locale.ROOT), power.effect);
                String text = verb.text() + main.use(form.family)
                        .map(use -> " Its " + main.word().toLowerCase(Locale.ROOT) + " lends it " + use + ".")
                        .orElse("");
                yield new Artifact.Regalia(verb, text, new Artifact.Affix(a, PASSIVE_TIER, form.id()));
            }
        };
    }

    private static Motif motif(ArtifactForm form, List<LifeEvent> life) {
        LifeEvent e = ArtifactNames.mostTelling(life);
        if (e == null) return form.kind == ArtifactForm.Kind.REGALIA ? Motif.STAR : Motif.HOUSE_MARK;
        return switch (e.deed()) {
            case WAR, PLUNDERED -> Motif.BATTLE;
            case WED -> Motif.KNOT;
            case LOST, STOLEN -> Motif.CHAIN;
            case TREASURED, RECOVERED -> Motif.HOUSE_MARK;
        };
    }

    private static Wear wear(List<LifeEvent> life) {
        if (life.stream().anyMatch(e -> e.deed() == Deed.LOST)) return Wear.TARNISHED;
        if (life.stream().anyMatch(e -> e.deed() == Deed.WAR || e.deed() == Deed.PLUNDERED)) return Wear.BATTERED;
        return life.isEmpty() ? Wear.FINE : Wear.WORN;
    }
}
