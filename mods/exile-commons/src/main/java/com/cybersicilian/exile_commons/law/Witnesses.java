package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.LawRules;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.hints.ExileHints;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * What a crime sets going (#1427, docs/crime/law.md § A crime reported). The law only hears crimes against its own:
 * a town, or one of a town's people; a mob, a player or a stranger is not the law's to avenge, and a charter that
 * doesn't count the kind lets it pass. Any counted crime costs the town a little safety.
 * <ul>
 *   <li><b>Unseen</b> (no townsperson among the witnesses): the victim holds a grudge against "a thief"
 *       ({@link LawRules#A_THIEF}), nobody they can name.</li>
 *   <li><b>Seen</b>: each townsperson who saw it says so (a line and a burst of anger over them, the "!" from then
 *       on) and sets off to tell the law: one {@link Law.Pending} each, due a minute later, a guard's at once. The
 *       first to arrive turns the report into heat ({@link Heat#of} by the town's charter) and the others' copies
 *       drop. A witness who dies or is silenced first never arrives.</li>
 * </ul>
 */
final class Witnesses {
    /** The red "!" over a witness who is carrying a report against you. */
    private static final Marks.Mark ALARM = Marks.Mark.ALARM;

    private Witnesses() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Witnesses::onServerTick);
        NeoForge.EVENT_BUS.addListener(Witnesses::onDeath);
        Marks.register(Witnesses::mark);
    }

    /** Core's report: {@code seenBy} are whoever saw it (any entity; only townsfolk tell). */
    static void report(ServerLevel level, BlockPos pos, Crime crime, List<UUID> seenBy) {
        MinecraftServer server = level.getServer();
        SettlementData data = SettlementData.get(server);
        SettlementData.Town town = townOf(data, level, pos, crime.victim()).orElse(null);
        if (town == null) return;
        Charter charter = Law.charter(level, town.settlement.id);
        if (!charter.counts(crime.kind())) return;
        town.settlement.safety = Math.max(0, town.settlement.safety - LawRules.safetyDip(crime.kind()));
        Optional<Townsperson> victim = crime.victim().flatMap(town.settlement::person);
        List<Townsperson> witnesses = townsfolk(data, seenBy, crime.offender());
        ServerPlayer offender = Characters.awake(server, crime.offender());
        data.setDirty();
        if (witnesses.isEmpty()) {
            victim.ifPresent(v -> v.relationships.put(LawRules.A_THIEF,
                    Relationship.clamp(v.relationship(LawRules.A_THIEF) + Relationship.Event.THEFT.delta)));
            return;
        }
        LawData law = LawData.get(server);
        long now = Law.now(level);
        if (offender!=null && com.cybersicilian.exile_core.skills.ExileSkills.has(offender,CrimePerks.BOGEYMAN)
                && CrimePerks.rumour(level,town.settlement.id,crime.offender()).isPresent()) return;
        UUID report = UUID.randomUUID();
        Entity first = null;   // the card on talking a witness round stands by the first one
        List<Townsperson> telling = new ArrayList<>();
        boolean stranger = false;
        for (Townsperson w : witnesses) {   // Lying 40: a guard shows a trespasser the way out instead
            if(offender!=null)com.cybersicilian.exile_core.skills.FeatTown.saw(offender,w.id);
            if (CrimePerks.gone(level, w.id)) continue;   // Intimidation 70: scared off, they keep away and say nothing
            if (offender != null && w.relationship(crime.offender()) > 0
                    && (com.cybersicilian.exile_core.skills.ExileSkills.has(offender, "lying.straight_face")
                        || com.cybersicilian.exile_core.skills.FeatTown.believed(offender))
                    && com.cybersicilian.exile_core.skills.FieldSociety.hasStory(offender, w.id)) continue;
            if (LawPerks.wrongGuy(level.getEntity(w.id), offender)) {   // Lying 70: they name a stranger
                stranger = true;
                continue;
            }
            if (!LawPerks.lostMyWay(crime, w, level.getEntity(w.id), offender, pos)) telling.add(w);
        }
        if (telling.isEmpty() && stranger) {
            // Everyone who saw it names a stranger: the victim's grudge is against nobody they can name, as unseen.
            victim.ifPresent(v -> v.relationships.put(LawRules.A_THIEF,
                    Relationship.clamp(v.relationship(LawRules.A_THIEF) + Relationship.Event.THEFT.delta)));
            return;
        }
        boolean outweighed = LawPerks.wordOfHonour(offender, telling.size());   // Lying 90: one word against one
        for (Townsperson w : telling) {
            boolean firstTime = !law.carries(w.id, crime.offender());
            Entity seen = level.getEntity(w.id);
            double noticed = seen instanceof LivingEntity eyes && offender != null
                    ? Math.max(0.5, ExileServices.sight().noticed(eyes, offender)) : 1;
            long due = now + (Duties.GUARD.equals(w.profession) ? 0 : LawRules.CARRY_TICKS);
            if (!outweighed) law.add(new Law.Pending(UUID.randomUUID(), town.settlement.id, w.id, crime.offender(), crime, noticed, due), report);
            feel(w, victim, crime);
            if (firstTime && seen != null) notice(level, seen, crime.kind());
            if (first == null && seen != null) first = seen;
        }
        if (offender != null && !outweighed) ExileHints.fire(offender, Law.HINT, "seen",
                first == null ? com.cybersicilian.exile_core.hints.HintTip.Where.NOWHERE : com.cybersicilian.exile_core.hints.HintTip.Where.of(first));
        carry(server, now);   // a guard carries it at once
    }

    /** True when any of {@code seenBy} is one of a town's people (a crime they saw is no longer unseen). */
    static boolean seenByTownsfolk(MinecraftServer server, Collection<UUID> seenBy, UUID offender) {
        return !townsfolk(SettlementData.get(server), seenBy, offender).isEmpty();
    }

    /**
     * Carries every report due by {@code now}: the first copy of each report to arrive becomes heat with its town,
     * the rest of that report's copies drop.
     */
    static void carry(MinecraftServer server, long now) {
        LawData law = LawData.get(server);
        for (Law.Pending p : law.due(now)) {
            if (!law.carried(p)) continue;   // another witness of the same report got there first
            ServerLevel level = levelOf(server, p.town());
            ServerPlayer offender = Characters.awake(server, p.offender());
            int heat = LawPerks.seedsOfDoubt(offender, Heat.of(p.crime(), Law.charter(level, p.town())));
            Law.addHeat(level, p.town(), p.offender(), heat, Optional.of(p.crime()));
            if (offender != null && heat > 0) ExileHints.fire(offender, Law.HINT, "heat");
        }
    }

    // ---- who counts -------------------------------------------------------------------------------------------------

    /**
     * The town a crime is the law's business in: the victim's own (a settlement, or one of its people), else the town
     * it happened in when it has no victim (smuggling, fraud). A victim the law doesn't know makes it nobody's.
     */
    static Optional<SettlementData.Town> townOf(SettlementData data, ServerLevel level, BlockPos pos, Optional<UUID> victim) {
        if (victim.isEmpty()) return data.townAt(level, pos);
        UUID v = victim.get();
        Optional<SettlementData.Town> itself = data.town(v);
        if (itself.isPresent()) return itself;
        for (SettlementData.Town t : data.towns()) if (t.settlement.person(v).isPresent()) return Optional.of(t);
        return Optional.empty();
    }

    /** The townsfolk among {@code seenBy}, once each, never the offender. */
    private static List<Townsperson> townsfolk(SettlementData data, Collection<UUID> seenBy, UUID offender) {
        List<Townsperson> out = new ArrayList<>();
        for (UUID id : new LinkedHashSet<>(seenBy)) {
            if (id.equals(offender)) continue;
            for (SettlementData.Town t : data.towns()) {
                Optional<Townsperson> p = t.settlement.person(id);
                if (p.isPresent()) {
                    out.add(p.get());
                    break;
                }
            }
        }
        return out;
    }

    /** The victim thinks the worse of whoever wronged them, a bystander less so; a caught pickpocket's mark already has. */
    private static void feel(Townsperson witness, Optional<Townsperson> victim, Crime crime) {
        boolean wronged = victim.filter(v -> v.id.equals(witness.id)).isPresent();
        if (wronged && crime.kind() == CrimeKind.PICKPOCKET) return;   // Core's catch grudged them (PickpocketGrudge)
        int delta = wronged ? Relationship.Event.THEFT.delta : LawRules.witnessGrudge(crime.kind());
        UUID who = crime.offender();
        witness.relationships.put(who, Relationship.clamp(witness.relationship(who) + delta));
        // Told as word to their kin and friends (#1905), after the regard moved here so it doesn't move twice.
        boolean harm = crime.kind() == CrimeKind.ASSAULT || crime.kind() == CrimeKind.MURDER;
        Relationship.witness.felt(witness, who, harm ? Relationship.Event.HARMED : Relationship.Event.THEFT);
    }

    /** The moment a witness notices: they say so, with a burst of anger over their head. */
    private static void notice(ServerLevel level, Entity witness, CrimeKind kind) {
        Cue.say(witness, Component.translatable("exile_commons.law.saw." + kind.name().toLowerCase(Locale.ROOT)));
        Cue.motes(level, witness.getEyePosition().add(0, 0.6, 0), ParticleTypes.ANGRY_VILLAGER, 3, 0.2);
    }

    private static ServerLevel levelOf(MinecraftServer server, UUID town) {
        return SettlementData.get(server).town(town)
                .map(t -> server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.dimension))))
                .orElse(server.overworld());
    }

    // ---- upkeep -----------------------------------------------------------------------------------------------------

    private static void onServerTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % 20 != 0) return;
        carry(server, server.overworld().getGameTime());
    }

    /** A witness who dies never carries their reports. */
    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        UUID who = e.getEntity().getUUID();
        LawData.get(level.getServer()).drop(p -> p.witness().equals(who));
    }

    /** The "!" over a witness who still means to tell on this player. */
    private static Marks.Mark mark(ServerPlayer player, Entity who) {
        return LawData.get(player.server).carries(who.getUUID(), Characters.id(player)) ? ALARM : Marks.Mark.NONE;
    }
}
