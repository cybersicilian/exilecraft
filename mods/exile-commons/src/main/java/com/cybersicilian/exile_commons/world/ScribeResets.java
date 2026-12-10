package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * A town Scribe rewrites one skill of your record for coin (#1823, from #98; design doc § Resets: "A town Scribe resets
 * one constellation for a fee in coin. Attributes and feats are permanent."). A townsperson whose trade is scribe has a
 * Rewrite button while you hold perks: it lists each skill you hold perks in with its fee in coins; pick one, the
 * Scribe names what it clears and asks, and Yes pays and clears it. The perks come back as picks for the Ledger's
 * level-up offers ({@link Progress#resetConstellation}: one pick per two perks, rounded up), and the HUD's free picks
 * show them at once. The fee goes into the Scribe's own purse.
 */
public final class ScribeResets implements TownTopics.Provider {
    static final String SCRIBE = "scribe";
    static final String MENU = "scribe_reset", ASK = "scribe_reset.ask:", SURE = "scribe_reset.sure:";
    /** Copper for each perk cleared, and the least a rewrite costs, before the market's level and the Scribe's mood. */
    static final long PER_PERK = 25, LEAST = 50;

    @Override
    public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
        if (scribe(player, e).isEmpty() || held(player).isEmpty()) return List.of();
        return List.of(new Talk.Option(MENU, Component.translatable("exile_commons.talk.scribe_reset")));
    }

    @Override
    public boolean handles(String option) {
        return option.equals(MENU) || option.startsWith(ASK) || option.startsWith(SURE);
    }

    @Override
    public Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option) {
        Optional<Townsperson> scribe = scribe(player, e);
        if (scribe.isEmpty()) return Optional.empty();
        if (option.equals(MENU)) {
            return Optional.of(Component.translatable(held(player).isEmpty() ? "exile_commons.scribe.nothing" : "exile_commons.scribe.which"));
        }
        Optional<Skill> skill = Skill.byId(option.substring(option.indexOf(':') + 1));
        int perks = skill.map(s -> held(player).getOrDefault(s, 0)).orElse(0);
        if (perks == 0) return Optional.of(Component.translatable("exile_commons.scribe.nothing"));
        Component name = SkillTable.name(skill.get().id());
        long fee = fee(perks, scribe.get());
        if (option.startsWith(ASK)) {
            return Optional.of(Component.translatable("exile_commons.scribe.ask", name, perks, picks(perks)));   // the fee is on Yes, in coins
        }
        if (!Purse.pay(player, fee)) {
            Cue.no(player, e, Why.EMPTY);
            return Optional.of(Component.translatable("exile_commons.scribe.short"));
        }
        scribe.get().purse += fee;   // their own coin (docs/economy.md § Purses)
        SettlementData.get(player.getServer()).setDirty();
        int back = reset(player, skill.get());
        player.level().playSound(null, e.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.NEUTRAL, 0.8F, 1.0F);
        return Optional.of(Component.translatable("exile_commons.scribe.done", name, back));
    }

    /** After the list's question, a button per skill held; after a pick, Yes; after the rewrite, the everyday buttons. */
    @Override
    public Optional<List<Talk.Option>> follow(ServerPlayer player, TownspersonEntity e, String option) {
        Optional<Townsperson> scribe = scribe(player, e);
        if (scribe.isEmpty() || option.startsWith(SURE)) return Optional.empty();
        Map<Skill, Integer> held = held(player);
        if (held.isEmpty()) return Optional.empty();
        List<Talk.Option> out = new ArrayList<>();
        if (option.startsWith(ASK)) {
            String id = option.substring(ASK.length());
            Skill.byId(id).filter(held::containsKey).ifPresent(s -> out.add(new Talk.Option(SURE + id,
                    Component.translatable("exile_commons.talk.scribe_sure", SkillTable.name(id)),
                    Purse.asCoins(fee(held.get(s), scribe.get())))));
            out.add(new Talk.Option(MENU, Component.translatable("exile_commons.talk.scribe_other")));
            return Optional.of(out);
        }
        held.forEach((s, perks) -> out.add(new Talk.Option(ASK + s.id(), SkillTable.name(s.id()),
                Purse.asCoins(fee(perks, scribe.get())))));
        return Optional.of(out);
    }

    /** Clears the skill's constellation and refunds its picks; returns the picks given back. Public so GameTests can sign. */
    public static int reset(ServerPlayer player, Skill skill) {
        Progress progress = ExileSkills.progress(player);
        int before = progress.draftCredit();
        SkillTable.constellation(skill).ifPresent(progress::resetConstellation);
        Ledger.syncHud(player, true);   // the free picks on the HUD and the Ledger's offers show the refund
        return progress.draftCredit() - before;
    }

    /** The perks the player holds in each skill, skills in the order their perks were taken. */
    static Map<Skill, Integer> held(ServerPlayer player) {
        Map<Skill, Integer> out = new LinkedHashMap<>();
        for (String id : ExileSkills.progress(player).perks()) {
            SkillTable.node(id).filter(n -> !n.isRoot()).map(Perks.Node::skill).ifPresent(s -> out.merge(s, 1, Integer::sum));
        }
        return out;
    }

    /** What the Scribe asks to rewrite {@code perks} perks: per perk, at least {@link #LEAST}, at today's prices and their mood. */
    static long fee(int perks, Townsperson scribe) {
        return ShopLots.warePrice(Math.max(LEAST, PER_PERK * perks), Market.priceLevel(), Mood.priceFactor(scribe.needs.mood()));
    }

    /** Picks back for {@code perks} perks, as {@link Progress#resetConstellation} refunds them. */
    static int picks(int perks) {
        return (perks + com.cybersicilian.exile.rules.Draft.PICKS - 1) / com.cybersicilian.exile.rules.Draft.PICKS;
    }

    /** The talker as a town's Scribe, in the town ledger; empty for anyone else. */
    private static Optional<Townsperson> scribe(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        return e.talkPerson(level).filter(p -> SCRIBE.equals(p.profession));
    }
}
