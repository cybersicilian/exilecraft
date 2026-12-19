package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.resident.LodgingNetwork;
import com.cybersicilian.exile_commons.resident.Lodgings;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.Why;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Moving a specialist to another town (Ian, 2026-12-18: "we also need to be able to move them around"). Their talk box
 * has a Move button for whoever may ask ({@link #mayAsk}); it stands the lodge's board of towns up beside them
 * ({@link Lodgings#choices}), and the town picked is where they go, as the same person: their skills, purse and
 * regard for everyone go with them. Their old room comes free, and their old town waits {@link #AWAY_DAYS} days
 * before another of their kind may come by the daily step, so a move is a move and not a way to copy them.
 *
 * <p>Moving them to another room of the same town is {@link RoomOffers}. A rescued resident still in the lodge is
 * {@link Lodgings}' to place; this takes over once they live in a town.
 */
public final class Relocations {
    static final String MOVE = "move_town";
    /** Days the town they left goes without another of their kind arriving by itself. */
    public static final int AWAY_DAYS = 30;

    private Relocations() {
    }

    /** The Move button, for a specialist living in a town when {@code player} may ask them to go. */
    static Optional<Talk.Option> option(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = e.talkPerson(level);
        if (town.isEmpty() || person.isEmpty() || !mayAsk(player, town.get(), person.get())) return Optional.empty();
        return Optional.of(new Talk.Option(MOVE, Component.translatable("exile_commons.talk.move_town")));
    }

    /**
     * Who may ask a specialist to move: one of their town's own (its charter holder or their house), or anyone they
     * count a friend. A keeper at a post stays with the post.
     */
    static boolean mayAsk(ServerPlayer player, SettlementData.Town town, Townsperson person) {
        if (!person.isSpecialist() || person.post != null) return false;
        return town.member(player) || person.relationship(Characters.id(player)) >= Relationship.Level.FRIENDLY.from;
    }

    /** The button pressed: their board of towns goes up. */
    static void press(ServerPlayer player, TownspersonEntity e) {
        e.listenTo(null);
        ServerLevel level = player.serverLevel();
        PacketDistributor.sendToPlayer(player, new LodgingNetwork.Board(e.getUUID(), e.blockPosition(),
                Lodgings.choices(level, e)));
    }

    /**
     * The player picked {@code townId} on the board of the specialist {@code who}: they leave the town they live in
     * and settle there. True when {@code who} is a specialist living in a town (moved or not), so the lodge's packet
     * knows it was ours.
     */
    public static boolean place(ServerPlayer player, UUID who, UUID townId) {
        ServerLevel level = player.serverLevel();
        if (!(level.getEntity(who) instanceof TownspersonEntity e)) return false;
        SettlementData.Town from = e.talkTown(level).orElse(null);
        Townsperson person = e.talkPerson(level).orElse(null);
        if (from == null || person == null || !person.isSpecialist()) return false;
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town to = data.town(townId).orElse(null);
        ResidentDefinition def = ResidentDefinitions.get(ResourceLocation.parse(person.specialist));
        if (to == null || to == from || e.distanceToSqr(player) > Lodgings.REACH * Lodgings.REACH
                || !mayAsk(player, from, person) || !Lodgings.lacks(to, def, person.specialist).isEmpty()) {
            Cue.no(player, e, Why.TURNED);
            return true;
        }
        e.setBed(null);   // frees their bed's point of interest
        if (!move(from, to, person)) {   // shut since the board went up: they stay where they were
            Cue.no(player, e, Why.TURNED);
            return true;
        }
        data.setDirty();
        Cue.say(e, Component.translatable("exile_commons.lodging.sets_out", to.settlement.name));
        e.discard();   // they turn up at the new town's centre, where the daily step spawns its newcomers
        return true;
    }

    /**
     * The ledger's side of a move: {@code person} leaves {@code from}, freeing their room and job, and settles in
     * {@code to} as the same record; {@code from} then waits {@link #AWAY_DAYS} for another of their kind. False,
     * with nothing changed, when {@code to} won't take a newcomer.
     */
    static boolean move(SettlementData.Town from, SettlementData.Town to, Townsperson person) {
        if (to.settlement.freeBedrooms <= 0) return false;
        from.settlement.release(person);
        from.settlement.remove(person.id);
        boolean housed = person.housed, owns = person.ownsBedroom;
        Long bed = person.bed;
        double value = person.homeValue;
        person.bed = null;
        person.housed = true;
        person.ownsBedroom = true;
        person.homeValue = 50;
        if (!to.settlement.settle(person)) {
            person.bed = bed;
            person.housed = housed;
            person.ownsBedroom = owns;
            person.homeValue = value;
            from.settlement.people.add(person);
            if (housed && owns) from.settlement.freeBedrooms = Math.max(0, from.settlement.freeBedrooms - 1);
            if (housed && person.post == null) from.settlement.freeBeds = Math.max(0, from.settlement.freeBeds - 1);
            return false;
        }
        from.specialistReturnDay.put(person.specialist, from.settlement.day + AWAY_DAYS);
        com.cybersicilian.exile_commons.law.Law.roomsChanged(from.settlement.id);
        return true;
    }
}
