package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.ChatterLines;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/**
 * What a townsperson says that tells the player something, folded into what is already there rather than added as
 * buttons (Ian, 2026-12-11: "simplify NPC menus ... don't just have dialogue for the sake of dialogue"):
 * <ul>
 *   <li>the <b>greeting</b> shows their regard for you, or their mood when it shows ({@link #greeting});</li>
 *   <li>a shop with nothing to trade says <b>why</b>: out of their product, no coin in the treasury to buy, no shop
 *       room of their own ({@link #whyEmpty}), in place of a bare "sold out";</li>
 *   <li>asking about the town names its real <b>shortages</b> and what their own trade lacks ({@link #shortages}, Exile
 *       Legends' town reply), the same goods the town's errands ask for.</li>
 * </ul>
 * Line counts are in {@link ChatterLines}, checked against the lang file by a unit test.
 */
public final class TownChatter {
    /** A shortage worth naming: met less than this share of the day's use. */
    static final double SHORT = 0.75;

    private TownChatter() {}

    /** Why {@code p}'s shop has nothing to trade: their goods, the treasury, their shop room. */
    static Component whyEmpty(SettlementData.Town town, Townsperson p, RandomSource random) {
        Settlement s = town.settlement;
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job == null) return pick("business.wares", ChatterLines.BUSINESS_LINES, random);   // a specialist's wares
        MutableComponent out = pick("business.stock.out", ChatterLines.BUSINESS_LINES, random, good(job.product()));
        if (!job.inputs().isEmpty()) {
            boolean broke = DailyTick.goods.get(job.product()).map(Commodity::baseValue)
                    .map(v -> s.market.treasury() < 4L * v).orElse(false);
            if (broke) out.append(" ").append(pick("business.coin.short", ChatterLines.BUSINESS_LINES, random));
        }
        if (!town.workrooms.containsKey(p.id)) out.append(" ").append(pick("business.room.none", ChatterLines.BUSINESS_LINES, random));
        return out;
    }

    /**
     * The town's two worst shortages ({@link TownWants#shortages}) and the first that {@code p}'s trade uses, as they
     * say it; empty when the town lacks nothing.
     */
    public static Optional<Component> shortages(Settlement s, Townsperson p, RandomSource random) {
        List<Errand.Shortage> short_ = TownWants.shortages(s, DailyTick.goods, SHORT);
        if (short_.isEmpty()) return Optional.empty();
        MutableComponent out = pick("needs.town", ChatterLines.NEEDS_LINES, random, good(short_.get(0).good()));
        if (short_.size() > 1) out.append(" ").append(pick("needs.also", ChatterLines.NEEDS_LINES, random, good(short_.get(1).good())));
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (job != null) {
            for (Errand.Shortage sh : short_) {
                if (job.inputs().containsKey(sh.good())) {
                    out.append(" ").append(pick("needs.mine", ChatterLines.NEEDS_LINES, random, good(sh.good())));
                    break;
                }
            }
        }
        return Optional.of(out);
    }

    /**
     * An everyday greeting that tells you where you stand (2026-12-11): a stranger's hello on first meeting; their
     * regard when it is warmer or colder than neutral; else their mood when it shows; else a plain hello.
     */
    static Component greeting(ServerLevel level, TownspersonEntity e, ServerPlayer player) {
        RandomSource random = e.getRandom();
        Optional<Townsperson> person = e.talkPerson(level);
        if (person.isEmpty()) return plain(random);
        Townsperson p = person.get();
        UUID who = Characters.id(player);
        if (!p.relationships.containsKey(who)) return pick("greet.stranger", ChatterLines.GREET_LINES, random);
        Regard.Level regard = Regard.level(p.relationship(who));
        if (regard != Regard.Level.NEUTRAL) {
            return pick("greet.regard." + regard.name().toLowerCase(Locale.ROOT), ChatterLines.GREET_LINES, random);
        }
        Mood.Band band = Mood.band(p.needs.mood());
        if (band != Mood.Band.CONTENT) return pick("greet.mood." + band.name().toLowerCase(Locale.ROOT), ChatterLines.GREET_LINES, random);
        return plain(random);
    }

    private static Component plain(RandomSource random) {
        return Component.translatable("exile_commons.talk.greet." + (1 + random.nextInt(TownTalk.GREETINGS)));
    }

    static MutableComponent pick(String what, int lines, RandomSource random, Object... args) {
        return Component.translatable("exile_commons.topic." + what + "." + (1 + random.nextInt(lines)), args);
    }

    private static Component good(String good) {
        return Component.translatableWithFallback("exile_commons.good." + good, good.replace('_', ' '));
    }
}
