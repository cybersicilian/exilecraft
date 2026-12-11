package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Affinities;
import com.cybersicilian.exile_commons.town.ChatterLines;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Talking a while with a townsperson (2026-12-11, Ian: "we also need vastly more dialogue options"). The everyday box
 * carries one Talk a While button; it opens a row of conversation topics, each answered from what is true in the town
 * right now, and the row stays up so a conversation can go on until Back:
 * <ul>
 *   <li><b>How's your work?</b>, <b>Who lives here?</b>, <b>How's the weather?</b>, <b>Any advice?</b>: the old
 *       topics ({@link TownTopics}), with more lines;</li>
 *   <li><b>How's business?</b> (shopkeepers): their goods against what the town wants, their coin, their own shop
 *       room or none (the shop's state said in their words, not shown as figures);</li>
 *   <li><b>Tell me about yourself.</b>: their skill, whether they founded the place, their room, their mood;</li>
 *   <li><b>Heard any gossip?</b>: one neighbour, by name when about, and the truest thing about them: miserable or
 *       joyful, without a room, fond of you or sour on you, can't abide someone, rich or broke, a master of their trade;</li>
 *   <li><b>What do you make of me?</b>: their regard for the character in their own words, then the town's;</li>
 *   <li><b>What does the town need?</b>: the town's worst shortages ({@link TownWants#shortages}), and what their own
 *       trade is short of; the same shortages their errands ask about;</li>
 *   <li><b>Tell me about this place.</b>: the town's size, its name and how many live there;</li>
 *   <li><b>Pay a compliment</b>: once a day each, a point of regard from someone who already thinks well enough of you
 *       and isn't miserable; brushed off otherwise.</li>
 * </ul>
 * Everything is a line in the talk box, as spoken: no text on the screen besides (docs/diegetic-tells.md). Line counts
 * are in {@link ChatterLines}, checked against the lang file by a unit test.
 */
final class TownChatter {
    static final String TALK = "topic.talk", BACK = "topic.back";
    static final String BUSINESS = "business", SELF = "self", GOSSIP = "gossip", ME = "me", NEEDS = "needs", PLACE = "place",
            COMPLIMENT = "compliment";
    /** The conversation row, in order; {@link TownTopics#TOPICS} come first. */
    static final List<String> MORE = List.of(BUSINESS, SELF, GOSSIP, ME, NEEDS, PLACE, COMPLIMENT);
    private static final String COMPLIMENTED = "exile_compliments";
    /** A shortage worth naming: met less than this share of the day's use. */
    static final double SHORT = 0.75;

    private TownChatter() {}

    /** The conversation row for {@code e}: every topic that fits them, then Back. */
    static List<Talk.Option> menu(ServerPlayer player, TownspersonEntity e) {
        List<Talk.Option> out = new ArrayList<>();
        Optional<Townsperson> person = e.talkPerson(player.serverLevel());
        if (person.isEmpty()) return out;
        boolean child = e.talkTown(player.serverLevel()).map(t -> person.get().isChild(t.settlement.day)).orElse(false);
        for (String t : TownTopics.TOPICS) out.add(option(t));
        for (String t : MORE) {
            if (t.equals(BUSINESS) && !TownShop.keeps(player.serverLevel(), e.getUUID())) continue;
            if (child && (t.equals(BUSINESS) || t.equals(NEEDS))) continue;
            out.add(option(t));
        }
        out.add(new Talk.Option(BACK, Component.translatable("exile_commons.topic.back")));
        return out;
    }

    private static Talk.Option option(String topic) {
        return new Talk.Option(TownTopics.PREFIX + topic, Component.translatable("exile_commons.topic." + topic));
    }

    /** The answer to one of {@link #MORE}, or empty when it is not theirs to answer. */
    static Optional<Component> line(ServerPlayer player, TownspersonEntity e, Townsperson p, String topic) {
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = e.talkTown(level);
        if (town.isEmpty()) return Optional.empty();
        RandomSource random = e.getRandom();
        return switch (topic) {
            case BUSINESS -> Optional.of(business(level, town.get(), p, random));
            case SELF -> Optional.of(self(town.get(), p, random));
            case GOSSIP -> Optional.of(gossip(level, town.get(), p, Characters.id(player), random));
            case ME -> Optional.of(me(town.get().settlement, p, Characters.id(player), random));
            case NEEDS -> Optional.of(needs(town.get().settlement, p, random));
            case PLACE -> Optional.of(place(town.get().settlement, random));
            case COMPLIMENT -> Optional.of(compliment(player, p, random));
            default -> Optional.empty();
        };
    }

    // --- How's business? ---------------------------------------------------------------------------------------

    /** Their product's stock against the town's want, their coin for inputs, and whether the shop room is theirs. */
    static Component business(ServerLevel level, SettlementData.Town town, Townsperson p, RandomSource random) {
        Settlement s = town.settlement;
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        MutableComponent out;
        if (job == null) {
            out = pick("business.wares", ChatterLines.BUSINESS_LINES, random);   // a specialist: their wares
        } else {
            Optional<Commodity> c = DailyTick.goods.get(job.product());
            double stock = s.market.stock(job.product());
            double target = c.map(s::target).orElse(0.0);
            String band = stock < 1 ? "out" : target <= 0 || stock >= target ? "plenty" : stock >= target / 3 ? "some" : "low";
            out = pick("business.stock." + band, ChatterLines.BUSINESS_LINES, random, good(job.product()));
            if (!job.inputs().isEmpty()) {
                boolean flush = c.map(x -> s.market.treasury() >= 4L * x.baseValue()).orElse(true);
                out.append(" ").append(pick("business.coin." + (flush ? "flush" : "short"), ChatterLines.BUSINESS_LINES, random));
            }
        }
        out.append(" ").append(pick("business.room." + (town.workrooms.containsKey(p.id) ? "own" : "none"),
                ChatterLines.BUSINESS_LINES, random));
        return out;
    }

    // --- Tell me about yourself --------------------------------------------------------------------------------

    static Component self(SettlementData.Town town, Townsperson p, RandomSource random) {
        Settlement s = town.settlement;
        if (p.isChild(s.day)) return pick("self.child", ChatterLines.SELF_LINES, random);
        Profession job = p.profession == null ? null : DailyTick.professions.get(p.profession);
        MutableComponent out;
        if (job == null) {
            out = pick(p.isSpecialist() ? "self.traveller" : "self.idle", ChatterLines.SELF_LINES, random);
        } else {
            int level = p.level(job.skill());
            String band = level >= 60 ? "master" : level >= 25 ? "journeyman" : "apprentice";
            out = pick("self.skill." + band, ChatterLines.SELF_LINES, random, trade(p.profession));
        }
        out.append(" ").append(pick(p.founder ? "self.founder" : "self.settled", ChatterLines.SELF_LINES, random, s.name));
        out.append(" ").append(Component.translatable("exile_commons.happiness.room." + TownTalk.room(town, p)));
        out.append(" ").append(pick("self.mood." + band(p), ChatterLines.SELF_LINES, random));
        return out;
    }

    // --- Heard any gossip? -------------------------------------------------------------------------------------

    /** What is worth saying about one neighbour, the most striking thing first. */
    static Component gossip(ServerLevel level, SettlementData.Town town, Townsperson me, UUID player, RandomSource random) {
        Settlement s = town.settlement;
        List<Townsperson> others = s.people.stream().filter(o -> !o.id.equals(me.id) && !o.isChild(s.day)).toList();
        if (others.isEmpty()) return pick("gossip.none", ChatterLines.GOSSIP_LINES, random);
        Townsperson o = others.get(random.nextInt(others.size()));
        Component who = name(level, o);
        List<String> kinds = new ArrayList<>();
        int regard = o.relationship(player);
        if (Regard.level(regard).ordinal() >= Regard.Level.TRUSTED.ordinal()) kinds.add("likes_you");
        if (Regard.level(regard).ordinal() <= Regard.Level.WARY.ordinal()) kinds.add("dislikes_you");
        Mood.Band band = Mood.band(o.needs.mood());
        if (band == Mood.Band.MISERABLE || band == Mood.Band.UNHAPPY) kinds.add("miserable");
        if (band == Mood.Band.JOYFUL) kinds.add("joyful");
        if (!o.housed) kinds.add("unhoused");
        Affinities.Feelings f = Affinities.feelings(s, o);
        if (!f.dislikedNear().isEmpty()) kinds.add("feud");
        if (o.purse >= 10_000) kinds.add("rich");
        if (o.purse <= 0 && o.profession != null) kinds.add("broke");
        Profession job = o.profession == null ? null : DailyTick.professions.get(o.profession);
        if (job != null && o.level(job.skill()) >= 60) kinds.add("master");
        if (o.founder) kinds.add("founder");
        if (kinds.isEmpty()) return pick("gossip.plain", ChatterLines.GOSSIP_LINES, random, who);
        String kind = kinds.get(random.nextInt(kinds.size()));
        if (kind.equals("feud")) {
            return pick("gossip.feud", ChatterLines.GOSSIP_LINES, random, who, neighbourKind(f.dislikedNear().get(0)));
        }
        return pick("gossip." + kind, ChatterLines.GOSSIP_LINES, random, who);
    }

    // --- What do you make of me? -------------------------------------------------------------------------------

    static Component me(Settlement s, Townsperson p, UUID player, RandomSource random) {
        if (!p.relationships.containsKey(player)) return pick("me.stranger", ChatterLines.ME_LINES, random);
        String mine = Regard.level(p.relationship(player)).name().toLowerCase(Locale.ROOT);
        String town = Regard.level((int) Math.round(s.standing(player))).name().toLowerCase(Locale.ROOT);
        return pick("me." + mine, ChatterLines.ME_LINES, random).append(" ")
                .append(pick("me.town." + town, ChatterLines.ME_LINES, random));
    }

    // --- What does the town need? ------------------------------------------------------------------------------

    static Component needs(Settlement s, Townsperson p, RandomSource random) {
        List<Errand.Shortage> short_ = TownWants.shortages(s, DailyTick.goods, SHORT);
        if (short_.isEmpty()) return pick("needs.none", ChatterLines.NEEDS_LINES, random);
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
        return out;
    }

    // --- Tell me about this place ------------------------------------------------------------------------------

    static Component place(Settlement s, RandomSource random) {
        String tier = s.tier.name().toLowerCase(Locale.ROOT);
        return pick("place." + tier, ChatterLines.PLACE_LINES, random, s.name, s.population());
    }

    // --- Pay a compliment --------------------------------------------------------------------------------------

    /** A point of regard once a day each, from someone at least neutral and not miserable; otherwise brushed off. */
    static Component compliment(ServerPlayer player, Townsperson p, RandomSource random) {
        UUID who = Characters.id(player);
        long today = com.cybersicilian.exile_core.calendar.WorldCalendar.today(player.server);
        if (complimented(player, p.id, today, false)) return pick("compliment.again", ChatterLines.COMPLIMENT_LINES, random);
        complimented(player, p.id, today, true);
        if (p.relationship(who) < Regard.Level.NEUTRAL.from || Mood.band(p.needs.mood()) == Mood.Band.MISERABLE) {
            return pick("compliment.cold", ChatterLines.COMPLIMENT_LINES, random);
        }
        p.relationships.put(who, Regard.move(p.relationship(who), 1, Relationship.warmth.applyAsDouble(who),
                java.util.concurrent.ThreadLocalRandom.current().nextDouble()));
        SettlementData.get(player.server).setDirty();
        return pick("compliment.warm", ChatterLines.COMPLIMENT_LINES, random);
    }

    /** Whether this character paid {@code person} a compliment today; {@code mark} records that they have. */
    private static boolean complimented(ServerPlayer player, UUID person, long today, boolean mark) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag all = kept.getCompound(COMPLIMENTED);
        String key = Characters.id(player) + "/" + person;
        if (!mark) return all.getLong(key) == today + 1;   // stored as day + 1, so day 0 is not "never"
        all.putLong(key, today + 1);
        kept.put(COMPLIMENTED, all);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        return true;
    }

    // --- Greetings ---------------------------------------------------------------------------------------------

    /**
     * An everyday greeting that knows the speaker (2026-12-11): their regard for you when it is more than neutral or
     * less, else now and then their mood when it shows, else the hour; a stranger gets a stranger's hello.
     */
    static Component greeting(ServerLevel level, TownspersonEntity e, ServerPlayer player) {
        RandomSource random = e.getRandom();
        Optional<Townsperson> person = e.talkPerson(level);
        if (person.isEmpty()) return pick("greet.time." + hour(level, e), ChatterLines.GREET_LINES, random);
        Townsperson p = person.get();
        UUID who = Characters.id(player);
        if (!p.relationships.containsKey(who)) return pick("greet.stranger", ChatterLines.GREET_LINES, random);
        Regard.Level regard = Regard.level(p.relationship(who));
        if (regard != Regard.Level.NEUTRAL) {
            return pick("greet.regard." + regard.name().toLowerCase(Locale.ROOT), ChatterLines.GREET_LINES, random);
        }
        Mood.Band band = Mood.band(p.needs.mood());
        if (band != Mood.Band.CONTENT && random.nextBoolean()) return pick("greet.mood." + band(p), ChatterLines.GREET_LINES, random);
        return pick("greet.time." + hour(level, e), ChatterLines.GREET_LINES, random);
    }

    /** "morning", "day", "evening" or "night" where they stand. */
    private static String hour(ServerLevel level, Entity e) {
        if (LocalSky.isNightAt(level, e.blockPosition())) return "night";
        long t = level.getDayTime() % 24000L;
        return t < 3000 ? "morning" : t < 11000 ? "day" : "evening";
    }

    // --- Words -------------------------------------------------------------------------------------------------

    private static String band(Townsperson p) {
        return Mood.band(p.needs.mood()).name().toLowerCase(Locale.ROOT);
    }

    static MutableComponent pick(String what, int lines, RandomSource random, Object... args) {
        return Component.translatable("exile_commons.topic." + what + "." + (1 + random.nextInt(lines)), args);
    }

    private static Component good(String good) {
        return Component.translatableWithFallback("exile_commons.good." + good, good.replace('_', ' '));
    }

    private static Component trade(String profession) {
        return Component.translatableWithFallback("exile_commons.trade." + profession, profession.replace('_', ' '));
    }

    /** A neighbour kind from {@code Affinities}: a specialist's id or a trade. */
    private static Component neighbourKind(String key) {
        String k = key.substring(key.indexOf(':') + 1);
        return trade(k);
    }

    /** A townsperson by name when their body is about, else as the town knows them: "the Smith". */
    private static Component name(ServerLevel level, Townsperson o) {
        Entity body = level.getEntity(o.id);
        if (body != null) return body.getDisplayName();
        String key = o.likesKey();
        String k = key == null ? "" : key.substring(key.indexOf(':') + 1);
        return k.isEmpty() ? Component.translatable("exile_commons.topic.gossip.someone")
                : Component.translatable("exile_commons.topic.gossip.the", trade(k));
    }
}
