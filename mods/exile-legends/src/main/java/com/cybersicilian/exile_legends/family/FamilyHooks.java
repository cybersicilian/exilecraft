package com.cybersicilian.exile_legends.family;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.FolkHooks;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.FolkTraits;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Occasions;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The world side of {@link FamilyRules} (#674): each town's day (couples wedding, #1902; couples expecting, births,
 * coming of age), deaths into the tree, and the Betrothal Ring used on a townsperson or, offered both ways, on another
 * player (#3356).
 */
public final class FamilyHooks implements TownEvents.Listener {
    public static final FamilyHooks INSTANCE = new FamilyHooks();

    private FamilyHooks() {}

    @Override
    public void households(Settlement town, com.cybersicilian.exile_commons.finance.Households budgets) {
        Towns.server().ifPresent(server -> {
            FamilyTree tree=FamilyData.get(server).tree;
            for(Townsperson p:town.people) {
                if(p.isChild(town.day)) {
                    for(UUID parent:tree.parents(p.id)) budgets.dependent("n"+parent);
                } else tree.spouse(p.id).ifPresent(spouse->budgets.married("n"+p.id,"n"+spouse));
            }
        });
    }

    @Override
    public void dayStepped(Settlement s, Settlement.DayReport report) {
        Optional<MinecraftServer> maybe = Towns.server();
        if (maybe.isEmpty()) return;
        MinecraftServer server = maybe.get();
        FolkData folk = FolkData.get(server);
        FamilyTree tree = FamilyData.get(server).tree;
        long day = Towns.day(server);
        Optional<SettlementData.Town> town = Towns.town(server, s);
        for (Townsperson p : s.people) {
            Folk f = folk.folk.get(p.id);
            if (f != null) tree.member(p.id, f.name, false);
        }
        for (FamilyRules.Wedding w : FamilyRules.weddings(s, folk.folk, tree, day)) wed(server, s, town, folk, tree, w, day);
        Random r = new Random(s.id.getMostSignificantBits() ^ day * 17);
        for (FamilyTree.Expecting e : FamilyRules.conceive(s, folk.folk, tree, DailyTick.goods, day, r)) {
            for (UUID parent : List.of(e.a(), e.b())) remember(folk, parent, new Memory("expecting", 6, day, EXPECTED, null, ""), day);
        }
        for (FamilyTree.Expecting e : tree.dueIn(s.id, day)) {
            Folk child = bear(s, folk, tree, e, day, r);
            town.ifPresent(t -> Towns.chronicle(server, t, "townsfolk_born", Map.of("a", tree.name(e.a()),
                    "b", tree.name(e.b()), "child", child.name, "town", s.name), List.of(e.a(), e.b(), child.id), false));
        }
        for (Townsperson p : s.people) {
            if (p.grownOn > 0 && p.grownOn == s.day) {
                if (!p.keepsRole() && !p.employed()) {
                    FamilyRules.missingTrade(s).ifPresent(trade -> p.profession = trade);   // the trade the town lacks
                    SettlementData.get(server).setDirty();
                }
                town.ifPresent(t -> Towns.chronicle(server, t, "townsfolk_came_of_age",
                        Map.of("who", tree.name(p.id), "town", s.name), List.of(p.id), false));
            }
        }
        folk.setDirty();
        FamilyData.get(server).setDirty();
    }

    /**
     * A townsfolk couple weds (#1902): married in the tree, each remembers it, the Chronicle says so, and the town
     * gathers at its square at the next market hour with the couple at its middle ({@link Occasions#wedding}).
     */
    private static void wed(MinecraftServer server, Settlement s, Optional<SettlementData.Town> town, FolkData folk,
                            FamilyTree tree, FamilyRules.Wedding w, long day) {
        tree.marry(w.a(), w.b());
        remember(folk, w.a(), new Memory("wedding", 15, day, 30, w.b(), tree.name(w.b())), day);
        remember(folk, w.b(), new Memory("wedding", 15, day, 30, w.a(), tree.name(w.a())), day);
        town.ifPresent(t -> {
            Towns.chronicle(server, t, "townsfolk_wedding", Map.of("a", tree.name(w.a()), "b", tree.name(w.b()),
                    "town", s.name), List.of(w.a(), w.b()), false);
            Occasions.wedding(server, t, w.a(), w.b());
        });
    }

    /** Days the household looks forward to it; also how long a birth is remembered, doubled. */
    private static final int EXPECTED = FamilyRules.EXPECTING_DAYS + 2;

    private static Folk bear(Settlement s, FolkData folk, FamilyTree tree, FamilyTree.Expecting e, long day, Random r) {
        UUID id = UUID.randomUUID();
        Townsperson child = s.bear(id, s.day + FamilyRules.CHILD_DAYS);
        Folk first = folk.folk.get(e.a()), second = folk.folk.get(e.b());
        Folk c = FamilyRules.child(id, s.id, first, second, FolkTraits.book(), r, FolkRules.drawnFemale(id, Optional.empty()));
        folk.folk.put(id, c);
        tree.born(id, c.name, List.of(e.a(), e.b()), day);
        String given = c.name.split(" ")[0];
        for (UUID parent : List.of(e.a(), e.b())) {
            if (tree.get(parent).map(m -> m.player).orElse(false)) child.relationships.put(parent, FamilyRules.CHILD_REGARD);
            remember(folk, parent, new Memory("birth", 10, day, EXPECTED * 4, id, given), day);
        }
        return c;
    }

    private static void remember(FolkData folk, UUID who, Memory m, long day) {
        Folk f = folk.folk.get(who);
        if (f != null) f.remember(m, day);
    }

    @Override
    public void died(Settlement town, Townsperson person, String how) {
        Towns.server().ifPresent(server -> {
            FamilyData data = FamilyData.get(server);
            var tree=data.tree;
            // Surviving spouse, then oldest living child, parents and siblings. Stable tie on UUID.
            var heir=java.util.stream.Stream.of(tree.spouse(person.id).stream(), tree.children(person.id).stream(),
                    tree.parents(person.id).stream(), tree.siblings(person.id).stream())
                .map(group->group.filter(id->!id.equals(person.id)).map(tree::get).flatMap(Optional::stream)
                    .filter(FamilyTree.Member::alive)
                    .min(java.util.Comparator.comparingLong((FamilyTree.Member m)->m.born).thenComparing(m->m.id)))
                .flatMap(Optional::stream).findFirst();
            SettlementData.get(server).settleInvestor(person.id,heir.map(m->m.id).orElse(null),heir.map(m->m.player).orElse(false));
            data.tree.died(person.id, Towns.day(server)); // a child on the way is still born
            data.setDirty();
        });
    }

    // --- the ring ---

    /** A ring (#exile_legends:proposal_rings) used on a townsperson: they say yes or tell you why not (FamilyRules#refusesProposal). */
    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide() || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(e.getEntity() instanceof ServerPlayer player) || !player.getMainHandItem().is(FamilyInit.PROPOSAL_RINGS)) return;
        MinecraftServer server = player.getServer();
        Entity target = e.getTarget();
        if (target instanceof ServerPlayer other) {
            e.setCancellationResult(InteractionResult.SUCCESS);
            e.setCanceled(true);
            if (server != null) ringPlayer(server, player, other);
            return;
        }
        Optional<Towns.Found> found = server == null ? Optional.empty() : Towns.find(server, target.getUUID());
        if (found.isEmpty()) return;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        Settlement s = found.get().town().settlement;
        Townsperson p = found.get().person();
        Folk f = FolkHooks.ensure(server, s, p);
        FamilyData data = FamilyData.get(server);
        UUID me = Characters.id(player);   // kin and marriage are the character's
        data.tree.member(me, Characters.name(player), true);
        data.tree.member(f.id, f.name, false);
        Optional<String> no = FamilyRules.refusesProposal(f, p, me, data.tree, s.day);
        if (no.isPresent()) {
            Cue.no(player, target, Why.TURNED);
            Cue.say(target, Component.translatable("exile_legends.family.proposal." + no.get()));
            return;
        }
        long day = Towns.day(server);
        data.tree.marry(me, f.id);
        p.relationships.put(me, 100);
        f.remember(new Memory("wedding", 15, day, 30, me, Characters.name(player)), day);
        if (!player.getAbilities().instabuild) player.getMainHandItem().shrink(1);
        Cue.say(target, Component.translatable("exile_legends.family.proposal.yes"));
        player.serverLevel().sendParticles(ParticleTypes.HEART, target.getX(), target.getEyeY() + 0.4, target.getZ(),
                8, 0.4, 0.3, 0.4, 0);
        Towns.chronicle(server, found.get().town(), "townsfolk_wedding", Map.of("a", Characters.name(player),
                "b", f.name, "town", s.name), new ArrayList<>(List.of(f.id)), false);
        data.setDirty();
        FolkData.get(server).setDirty();
        SettlementData.get(server).setDirty();
    }

    /** Offers open between players; a minute long, so they live only while the server runs. */
    private static final RingOffers OFFERS = new RingOffers();

    /**
     * A ring held out to another player (#3356): an offer until they hold one out back within a minute, then the two
     * characters wed. The accepting ring is spent. Two players' marriage has no births (DESIGN-CALLS.md § Living world
     * lane): a household's children are born in a townsperson spouse's town, and here there is none.
     */
    private static void ringPlayer(MinecraftServer server, ServerPlayer player, ServerPlayer other) {
        UUID me = Characters.id(player), them = Characters.id(other);
        if (me.equals(them)) return;
        String myName = Characters.name(player), theirName = Characters.name(other);
        FamilyData data = FamilyData.get(server);
        data.tree.member(me, myName, true);
        data.tree.member(them, theirName, true);
        Optional<String> no = FamilyRules.refusesPlayers(me, them, data.tree);
        if (no.isPresent()) {
            Cue.no(player, other, "already_married".equals(no.get()) ? Why.DONE : Why.TURNED);
            Cue.overheard(player, other, Component.translatable("exile_legends.family.ring." + no.get(), theirName));
            return;
        }
        long now = server.overworld().getGameTime();
        OFFERS.expire(now);
        if (OFFERS.offer(me, them, now) == RingOffers.Answer.OFFERED) {
            Cue.overheard(player, player, Component.translatable("exile_legends.family.ring.offered", theirName));
            Cue.overheard(other, player, Component.translatable("exile_legends.family.ring.asked", myName));
            return;
        }
        data.tree.marry(me, them);
        if (!player.getAbilities().instabuild) player.getMainHandItem().shrink(1);
        Cue.say(player, Component.translatable("exile_legends.family.ring.wed", theirName));
        Cue.say(other, Component.translatable("exile_legends.family.ring.wed", myName));
        for (ServerPlayer p : List.of(player, other)) {
            p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getEyeY() + 0.4, p.getZ(), 8, 0.4, 0.3, 0.4, 0);
        }
        ChronicleData.record(player.serverLevel(), "players_wedding", player.blockPosition(),
                Map.of("a", theirName, "b", myName), new ArrayList<>(), false);
        data.setDirty();
    }
}
