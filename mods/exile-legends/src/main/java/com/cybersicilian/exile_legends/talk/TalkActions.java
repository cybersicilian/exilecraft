package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_commons.world.TownTopics;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.annals.Recall;
import com.cybersicilian.exile_legends.family.FamilyData;
import com.cybersicilian.exile_legends.family.FamilyRules;
import com.cybersicilian.exile_legends.family.FamilyTree;
import com.cybersicilian.exile_legends.folk.BreakHooks;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.FolkHooks;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.Gossip;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Tie;
import com.cybersicilian.exile_legends.tale.TaleTalk;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.folk.WordHooks;
import com.cybersicilian.exile_legends.realm.RealmLore;
import com.cybersicilian.exile_legends.realm.RealmRumours;
import com.cybersicilian.exile_legends.reeve.Ask;
import com.cybersicilian.exile_legends.reeve.ReeveData;
import com.cybersicilian.exile_legends.reeve.ReeveHooks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** What each talk option does (#674). Every choice is checked again here: the client only names it. */
public final class TalkActions {
    /** Ticks a "part ways" waits for the player to say it twice. */
    static final int CONFIRM_TICKS = 600;
    private static final Map<UUID, Long> PARTING = new ConcurrentHashMap<>();

    private TalkActions() {}

    record Ctx(MinecraftServer server, ServerPlayer player, Entity target, Towns.Found found, Folk folk, long day,
               Consumer<Component> voice) {
        Settlement town() { return found.town().settlement; }
        Townsperson person() { return found.person(); }
        void say(String key, Object... args) { voice.accept(Component.translatable("exile_legends.talk." + key, args)); }
    }

    static Optional<Ctx> ctx(ServerPlayer player, Entity target) {
        return ctx(player, target, line -> Cue.say(target, line));
    }

    private static Optional<Ctx> ctx(ServerPlayer player, Entity target, Consumer<Component> voice) {
        MinecraftServer server = player.getServer();
        if (server == null) return Optional.empty();
        return Towns.find(server, target.getUUID()).map(found -> new Ctx(server, player, target, found,
                FolkHooks.ensure(server, found.town().settlement, found.person()), Towns.day(server), voice));
    }

    static TalkRules.Facts facts(Ctx c) {
        FamilyTree tree = FamilyData.get(c.server()).tree;
        UUID me = Characters.id(c.player());
        boolean taken = tree.married(c.folk().id) || c.folk().ties.values().stream().anyMatch(t -> t.kind() == Tie.Kind.COUPLE);
        return new TalkRules.Facts(c.person().isChild(c.town().day), me.equals(tree.spouse(c.folk().id).orElse(null)),
                tree.married(me), taken,
                !(c.target() instanceof LivingEntity l && l.isSleeping()) && TownShop.keeps(c.player().serverLevel(), c.person().id),
                c.person().relationship(me), perks(c.player()));
    }

    /** The perks the talk options name that this player has ({@code perk:<id>}). */
    private static java.util.Set<String> perks(ServerPlayer player) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String id : TalkRules.perksNamed(TalkBook.options())) if (ExileSkills.has(player, id)) out.add(id);
        return out;
    }

    /** Runs {@code option} if it may be said now; what they answer goes to the context's voice. */
    private static void run(Ctx c, String option) {
        ServerPlayer player = c.player();
        Entity target = c.target();
        boolean allowed = TalkRules.visible(TalkBook.options(), facts(c)).stream().anyMatch(o -> o.id().equals(option));
        if (!allowed) return;
        switch (option) {
            case "shop" -> TownShop.serve(player, target).ifPresent(c.voice());
            case "chat" -> {
                // Talking it over heads off a break (#1720), theirs or the fight they are in; else they say what's on their mind.
                if (!BreakHooks.talk(c.server(), c.found().town(), c.folk(), player, target, c.day())) {
                    // What they know you did comes first (§ Word gets around), then what is on their mind.
                    c.voice().accept(WordHooks.say(c.server(), c.folk(), Characters.id(player), c.day())
                            .orElseGet(() -> FolkHooks.thought(FolkRules.onMind(c.folk(), c.person().needs, c.day(),
                                    Characters.id(player), FolkHooks.players(c.server())))));
                }
            }
            case "town" -> town(c);
            case "work" -> work(c);
            case "news" -> news(c);
            case "name_drop" -> c.voice().accept(Gossip.nameDrop(c.server(), player, target, c.town(), c.person(), c.folk()));
            case "spin" -> c.voice().accept(Gossip.spin(c.server(), player, c.town()));
            case "court" -> court(c);
            case "family" -> family(c);
            case "tale" -> TaleTalk.press(player, c.found().town(), c.person(), c.folk(), c.day()).ifPresent(c.voice());
            case "start_family" -> c.say("start_family." + FamilyRules.startFamily(Characters.id(player), c.folk(), c.town(),
                    DailyTick.goods, FamilyData.get(c.server()).tree, c.day()).orElse("yes"));
            case "part_ways" -> partWays(c);
            default -> { }
        }
        FolkData.get(c.server()).setDirty();
        FamilyData.get(c.server()).setDirty();
        SettlementData.get(c.server()).setDirty();
    }

    /** The same things to say, in a townsperson's own box (#1810): the shop is already a button there. */
    static final TownTopics.Provider IN_BOX = new TownTopics.Provider() {
        @Override
        public List<Talk.Option> options(ServerPlayer player, TownspersonEntity e) {
            return ctx(player, e).filter(c -> !c.folk().refuses(Characters.id(player), c.day()))
                    .map(c -> TalkRules.visible(TalkBook.options(), facts(c)).stream().filter(o -> !o.id().equals("shop"))
                            .filter(o -> says(c, o.id()))
                            .map(o -> new Talk.Option(BOX + o.id(), label(c, o.id())))
                            .toList()).orElse(List.of());
        }

        @Override
        public boolean handles(String option) { return option.startsWith(BOX) || NeighbourTalk.handles(option); }

        @Override
        public Optional<Component> answer(ServerPlayer player, TownspersonEntity e, String option) {
            if (NeighbourTalk.handles(option)) return NeighbourTalk.answer(player, e, option);
            List<Component> said = new ArrayList<>();
            ctx(player, e, said::add).filter(c -> !c.folk().refuses(Characters.id(player), c.day()))
                    .ifPresent(c -> run(c, option.substring(BOX.length())));
            return said.isEmpty() ? Optional.empty() : Optional.of(said.get(said.size() - 1));
        }

        @Override
        public Optional<List<Talk.Option>> follow(ServerPlayer player, TownspersonEntity e, String option) {
            if ((BOX + "chat").equals(option)) return FavourTalk.afterChat(player, e);
            if ((BOX + "town").equals(option)) return NeighbourTalk.open(player, e);
            return NeighbourTalk.handles(option) ? NeighbourTalk.follow(player) : Optional.empty();
        }
    };
    private static final String BOX = "legends.";

    /** The button's words; a tale's say whom it is with and what it costs. */
    private static Component label(Ctx c, String option) {
        return (option.equals("tale") ? TaleTalk.option(c.player(), c.folk()) : Optional.<Component>empty())
                .orElseGet(() -> Component.translatable("exile_legends.talk.option." + option));
    }

    /**
     * Whether a button would tell the player anything now (Ian, 2026-12-11: "simplify NPC menus ... don't just have
     * dialogue for the sake of dialogue"): Work only while the reeve has an ask open, Family only for someone with kin.
     */
    private static boolean says(Ctx c, String option) {
        return switch (option) {
            case "work" -> !ReeveData.get(c.server()).open(c.town().id).isEmpty();
            case "tale" -> TaleTalk.option(c.player(), c.folk()).isPresent();
            case "family" -> {
                FamilyTree tree = FamilyData.get(c.server()).tree;
                UUID id = c.folk().id;
                yield tree.spouse(id).isPresent() || !tree.parents(id).isEmpty() || !tree.children(id).isEmpty()
                        || !tree.siblings(id).isEmpty() || !c.folk().ties.isEmpty();
            }
            default -> true;
        };
    }

    /** The town's worst need, averaged over its people, in the same words as a person's own complaint. */
    private static void town(Ctx c) {
        c.voice().accept(townReport(c));
    }

    static Component townReport(Ctx c) {
        String[] names = {"food", "home", "work", "safety", "community"};
        double[] sum = new double[5];
        for (Townsperson p : c.town().people) {
            double[] v = {p.needs.food, p.needs.home, p.needs.work, p.needs.safety, p.needs.community};
            for (int i = 0; i < 5; i++) sum[i] += v[i];
        }
        int worst = 0;
        for (int i = 1; i < 5; i++) if (sum[i] < sum[worst]) worst = i;
        boolean fine = sum[worst] / Math.max(1, c.town().population()) >= 45;
        MutableComponent said = Component.translatable(fine ? "exile_legends.thought.content" : "exile_legends.thought.need." + names[worst]);
        // What the town is short of, and what their own trade lacks: the goods its errands ask for (2026-12-11).
        com.cybersicilian.exile_commons.world.TownChatter.shortages(c.town(), c.person(),
                c.player().getRandom()).ifPresent(lack -> said.append(" ").append(lack));
        // The season's work where the town stands, and how far its stores would carry it (#2241).
        SeasonTalk.season(c.town(), DailyTick.goods).ifPresent(season -> said.append(" ").append(season));
        return said;
    }

    private static void work(Ctx c) {
        List<Ask> open = ReeveData.get(c.server()).open(c.town().id);
        if (open.isEmpty()) c.say("work.none");
        else c.say("work.ask", ReeveHooks.what(open.get(0)));
    }

    /** Oral History (docs/history-skill.md): once a day each, something that happened round their town. */
    private static boolean tale(Ctx c) {
        if (!ExileSkills.has(c.player(), "history.oral_history")
                || !NicheActs.oncePerDay(c.target(), "tale:" + Characters.id(c.player()))) return false;
        Optional<String> line = History.tale(c.player(), c.found().town().center, Recall.HERE);
        line.ifPresent(l -> c.voice().accept(Component.literal(l)));
        return line.isPresent();
    }

    /** Word of the nearest other town in this dimension, by how its people feel. */
    private static void news(Ctx c) {
        if (tale(c)) return;
        Optional<Component> town = TaleTalk.news(c.server(), c.town(), c.folk().id, c.day());   // who is at odds, who made it up
        if (town.isPresent()) {
            c.voice().accept(town.get());
            return;
        }
        SettlementData data = SettlementData.get(c.server());
        if (data.hasFlag("realm/star_alloy") && !seenNews(c.player(), "star_alloy")) {
            markNewsSeen(c.player(), "star_alloy");
            c.say("news.star_alloy");
            return;
        }
        long teller = c.target().getUUID().getLeastSignificantBits();
        BlockPos at = c.found().town().center;
        // The world turn's news, pinned once heard (#1423); else the world's old stories (#1658): what folk say of
        // the lord of these lands, or a story of a place near, by turns from one teller to the next.
        // Word of dear grain in a town near comes next (#2241): it is what folk talk of when the stores are thin.
        // An undertaking the town has word of comes first (#1660): its hook, told once, with its patron's court pinned.
        Optional<Component> rumour = com.cybersicilian.exile_legends.story.Undertakings.rumour(c.player(), at)
                .or(() -> com.cybersicilian.exile_legends.story.Undertakings.named(c.player()))   // the name their deeds earned (#1716)
                .or(() -> RealmRumours.tell(c.player(), at, teller))
                .or(() -> com.cybersicilian.exile_legends.story.SkaldPlay.said(c.player(), c.found().town()))     // a script's talk cue (#1722)
                .or(() -> com.cybersicilian.exile_legends.story.SkaldPlay.rumour(c.player(), c.found().town()))   // a script's rumour cue (#1722)
                .or(() -> SeasonTalk.dearGrain(SettlementData.get(c.server()), c.found().town(), DailyTick.goods))
                .or(() -> (teller & 1) == 0 ? RealmLore.talk(c.player(), at).or(() -> RealmRumours.story(c.player(), at, teller))
                        : RealmRumours.story(c.player(), at, teller).or(() -> RealmLore.talk(c.player(), at)));
        if (rumour.isPresent()) {
            c.voice().accept(rumour.get());
            return;
        }
        SettlementData.Town here = c.found().town();
        List<SettlementData.Town> others = new ArrayList<>();
        SettlementData.get(c.server()).towns().forEach(t -> {
            if (t != here && t.dimension.equals(here.dimension)) others.add(t);
        });
        Optional<SettlementData.Town> near = others.stream().min(Comparator.comparingDouble(t -> t.center.distSqr(here.center)));
        if (near.isEmpty()) {
            c.say("news.none");
            return;
        }
        double mood = near.get().settlement.averageMood();
        c.say(mood >= 60 ? "news.good" : mood < 40 ? "news.bad" : "news.fair", near.get().settlement.name);
    }

    private static void court(Ctx c) {
        UUID me = Characters.id(c.player());
        Optional<Memory> last = c.folk().memory("courted", me);
        if (last.isPresent() && last.get().day() == c.day()) {
            c.say("court.enough");
            return;
        }
        c.person().feel(me, Relationship.Event.COURTED);
        c.folk().remember(new Memory("courted", 2, c.day(), 3, me, Characters.name(c.player())), c.day());
        c.say("court.yes");
        c.player().serverLevel().sendParticles(ParticleTypes.HEART, c.target().getX(), c.target().getEyeY() + 0.4,
                c.target().getZ(), 2, 0.3, 0.2, 0.3, 0);
    }

    /** Their family as a parchment: spouse, parents, children, brothers and sisters, the dead marked. */
    private static void family(Ctx c) {
        FamilyTree tree = FamilyData.get(c.server()).tree;
        UUID id = c.folk().id;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("exile_legends.talk.family.title", c.folk().name));
        tree.spouse(id).ifPresent(s -> lines.add(line(tree, "spouse", s)));
        tree.parents(id).forEach(p -> lines.add(line(tree, "parent", p)));
        tree.children(id).forEach(k -> lines.add(line(tree, "child", k)));
        tree.siblings(id).forEach(k -> lines.add(line(tree, "sibling", k)));
        FolkData folk = FolkData.get(c.server());
        for (Tie t : c.folk().ties.values()) {
            Folk other = folk.folk.get(t.other());
            if (other == null || tree.spouse(id).filter(t.other()::equals).isPresent()) continue;
            lines.add(Component.translatable("exile_legends.talk.tie." + t.kind().id(), other.name,
                    t.why().isEmpty() ? Component.empty() : Component.translatable("exile_legends.talk.tie.why." + t.why())));
        }
        if (lines.size() == 1) lines.add(Component.translatable("exile_legends.talk.family.none"));
        Cue.read(c.player(), lines);
    }

    private static Component line(FamilyTree tree, String role, UUID who) {
        boolean dead = tree.get(who).map(m -> !m.alive()).orElse(false);
        return Component.translatable("exile_legends.talk.family." + role + (dead ? ".dead" : ""), tree.name(who));
    }

    /** Said once, they ask if you mean it; said again within half a minute, you part. */
    private static void partWays(Ctx c) {
        UUID me = Characters.id(c.player());
        long now = c.player().serverLevel().getGameTime();
        Long asked = PARTING.remove(me);
        if (asked == null || now - asked > CONFIRM_TICKS) {
            PARTING.put(me, now);
            c.say("part_ways.sure");
            return;
        }
        FamilyData.get(c.server()).tree.part(me, c.folk().id);
        c.person().feel(me, Relationship.Event.PARTED);
        c.folk().remember(new Memory("heartbreak", -15, c.day(), 20, me, Characters.name(c.player())), c.day());
        c.say("part_ways.done");
    }

    private static boolean seenNews(ServerPlayer player, String key) {
        net.minecraft.nbt.CompoundTag kept = player.getPersistentData()
                .getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        return kept.getCompound("exile_legends_news")
                .getCompound(Characters.id(player).toString())
                .getBoolean(key);
    }

    private static void markNewsSeen(ServerPlayer player, String key) {
        net.minecraft.nbt.CompoundTag kept = player.getPersistentData()
                .getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        net.minecraft.nbt.CompoundTag all = kept.getCompound("exile_legends_news");
        String who = Characters.id(player).toString();
        net.minecraft.nbt.CompoundTag mine = all.getCompound(who);
        mine.putBoolean(key, true);
        all.put(who, mine);
        kept.put("exile_legends_news", all);
        player.getPersistentData().put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG, kept);
    }
}
