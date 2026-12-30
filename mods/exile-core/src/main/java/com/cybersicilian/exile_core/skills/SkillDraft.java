package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile_core.character.BackgroundPick;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.forms.Forms;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import net.minecraft.server.level.ServerPlayer;

/**
 * Exile Core's side of the level-up {@link Draft}: deals a player's next offer from the skills and feats tables (a form's tree only while in the form; knacks
 * fill what perks and feats leave empty) and
 * the world's {@link PerkCensus}, and keeps one card of it (levels raise no stat: {@code vitals/Vitals}). The Ledger and
 * {@code /exile draft} both come here.
 */
public final class SkillDraft {
    private SkillDraft() {}

    /** A card as the pages show it: what it is called, what it does and which skill it belongs to. */
    public record Shown(Draft.Card card, String name, String text, Skill skill) {}

    /** The trees this player may be dealt from: every skill's, but a form's only while in the form ({@link Forms}). */
    public static List<Perks.Constellation> trees(ServerPlayer player) {
        List<Perks.Constellation> out = new ArrayList<>();
        for (Skill s : Skill.values()) if (Forms.visible(player, s)) SkillTable.constellation(s).ifPresent(out::add);
        return out;
    }

    /** Deals the next offer if one is pending and none is on the table; withdraws an offer the tables no longer know. */
    public static List<String> dealIfNeeded(ServerPlayer player) {
        Progress p = ExileXp.of(player).progress();
        Teaching.offer(player,p);
        if (p.offer().isEmpty() && !p.needsDeal()) return p.offer();
        var rows = new RowOffers(p, ExileSkills.granted(player, InventoryLock.ROWS_GRANT))
                .and(card -> card.kind() != Draft.Kind.FEAT || !BackgroundPick.blocked(player, card.id()));
        if (!p.offer().isEmpty() && p.offer().stream().anyMatch(k -> describe(k)
                .map(c -> !rows.test(c.card()) || (c.skill() != null && !Forms.visible(player, c.skill()))).orElse(true))) p.restoreOffer(List.of());
        return p.deal(trees(player), SkillTable.feats().keySet(), SkillTable.knacks().keySet(), PerkCensus.get(player.server).picked(),
                new SplittableRandom(player.getRandom().nextLong()), rows);
    }

    /** Keeps {@link Draft#PICKS} cards of the offer on the table; the perks and feats among them join the world's census. */
    public static Draft.ChooseResult choose(ServerPlayer player, List<String> keys) {
        dealIfNeeded(player);
        Progress p = ExileXp.of(player).progress();
        Draft.ChooseResult r = p.choose(keys);
        if (r == Draft.ChooseResult.OK) {
            PerkCensus.get(player.server).record(keys.stream().filter(k -> !k.startsWith(Draft.Kind.ATTRIBUTE.id() + ":")).toList());
            dealIfNeeded(player);
        }
        return r;
    }

    /** The card behind a key, with its words, or empty when no table knows it. */
    public static Optional<Shown> describe(String key) {
        Draft.Card c = Draft.Card.parse(key).orElse(null);
        if (c == null) return Optional.empty();
        return switch (c.kind()) {
            case ATTRIBUTE -> com.cybersicilian.exile.rules.Attribute.byId(c.id())
                    .map(a -> new Shown(c, "", "", null));
            case PERK -> SkillTable.node(c.id()).filter(n -> !n.isRoot())
                    .map(n -> new Shown(c, n.name(), n.text(), n.skill()));
            case FEAT -> SkillTable.feat(c.id()).map(f -> new Shown(c, f.name(), f.text(), null));
        };
    }
}
