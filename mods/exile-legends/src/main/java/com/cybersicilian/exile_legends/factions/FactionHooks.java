package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.invasion.InvasionManager;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Faction standing in the world (#1239, docs/mob-uses-and-factions.md § 4). A gift of the faction's wants handed to a
 * member raises the nearest town's standing; a member killed by a player on or near a town's land lowers it (more for
 * a resident or recruit, marked {@link #ROLE}); a {@code lifted_by} boss's death lifts every town to wary. Members near a
 * town that isn't hostile leave its people be until struck. Friendly and allied towns are spared the faction's bands
 * and invasions ({@link #spares}). The town's Chronicle notes each step between tiers.
 */
public final class FactionHooks {
    /** How far past a town's ground still counts as "near" it. */
    public static final int NEAR = 32;
    /** Persistent-data key naming a member's place in a town: {@code resident} or {@code recruit} (envoys, squads). */
    public static final String ROLE = "exile_legends.faction_role";

    private FactionHooks() {
    }

    /** Ticks a kin player who struck one of their own people stays a foe to the rest (30 s). */
    public static final int KIN_GRUDGE = 600;

    public static void register(IEventBus game) {
        // Prejudice (docs/characters.md): an envoy judges a player as its faction's people do, not as townsfolk.
        com.cybersicilian.exile_commons.town.Relationship.people = person -> Envoys.faction(person).map(Faction::id)
                .orElse(com.cybersicilian.exile.rules.character.Species.TOWNSFOLK);
        game.addListener(FactionHooks::onInteract);
        game.addListener(FactionHooks::onDeath);
        game.addListener(FactionHooks::onChangeTarget);
        Envoys.register();
        Enlistment.register(game);
        Delvers.register(game);   // #1283: digs the town's real ore
        AfflictionSightings.register(game);   // #3058: townsfolk who see an affliction think the worse of you
        CoreFactionHooks.register(game);   // #2112: core factions, standing per character, the Hollowed oath
        AdherentConfession.register(game);   // #2266: a Penitent confesses to a cleric and is pardoned
        AdherentPowers.register(game);   // #3335: sanctuary in a chapel; Grand Aester's whole city for the Lens
        VigilHooks.register(game);   // #2119: the Vigil's letter, its first member found, marks shown to the Vigil
        VigilMeetings.register(game);   // #3346: a cell meets by night; a Vigil character there is told a secret
        ArchonOffer.register(game);   // #3346: the Archon's letter to one who charged the Cannon
    }

    /** Whether the town is friendly or allied with the faction whose bands are {@code force}. */
    public static boolean spares(MinecraftServer server, UUID town, String force) {
        return Factions.INSTANCE.ofForce(force).map(f -> FactionStandings.get(server).tier(town, f).spares()).orElse(false);
    }

    /** Whether the town is friendly or allied with the faction that musters {@code invasion}. */
    public static boolean sparesInvasion(MinecraftServer server, UUID town, String invasion) {
        return Factions.INSTANCE.ofInvasion(invasion).map(f -> FactionStandings.get(server).tier(town, f).spares()).orElse(false);
    }

    /** One event's step at a town, remembered, with the Chronicle's line when it crosses a tier. */
    public static FactionStanding.Change step(ServerLevel level, SettlementData.Town town, Faction f,
                                              FactionStanding.Event e, List<UUID> people) {
        FactionStanding.Change c = FactionStandings.get(level.getServer()).apply(town.settlement.id, f, e,
                ChronicleData.day(level.getServer()));
        note(level, town, f, c, people);
        return c;
    }

    private static void note(ServerLevel level, SettlementData.Town town, Faction f, FactionStanding.Change c, List<UUID> people) {
        if (!c.crossed()) return;
        String kind = "faction_" + c.to().name().toLowerCase(Locale.ROOT) + (c.to().compareTo(c.from()) < 0 ? "_fell" : "");
        ChronicleData.record(level, kind, town.center, Map.of("faction", f.name(), "town", town.settlement.name), people, true);
    }

    // --- events ---

    /** A member handed one of its faction's wants takes it, and the nearest town in this dimension stands better. */
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof LivingEntity member) || !(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND || !(member.level() instanceof ServerLevel level)) return;
        Optional<Faction> faction = open(member);
        ItemStack gift = event.getItemStack();
        if (faction.isEmpty() || !wanted(faction.get(), gift)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (Enlistment.asks(player, member, faction.get(), gift)) {
            Enlistment.enlist(level, player, (PathfinderMob) member, faction.get(), gift);
            return;
        }
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).nearest(level, member.blockPosition(), Double.MAX_VALUE);
        if (town.isEmpty() || !step(level, town.get(), faction.get(), FactionStanding.Event.GIFT, List.of(Characters.id(player))).moved()) {
            Cue.no(player, member, Why.TURNED);   // no town to stand for, or enough gifts for today
            return;
        }
        if (kin(player, faction.get()) || CoreFactionHooks.has(player, CoreFactionHooks.ENVOY)) {   // a gift from kin or a Starwatch Envoy counts twice (#3306)
            step(level, town.get(), faction.get(), FactionStanding.Event.GIFT, List.of(Characters.id(player)));
        }
        gift.consume(1, player);
        Cue.done(level, member.blockPosition());
    }

    /**
     * A member's barter went through (Alex's Caves' Deep Ones at an altar, mixin/compat/alexscaves, #1285): a trade,
     * so the nearest town in this dimension stands better, as for a gift. {@code player} may be null (unknown placer).
     */
    public static void onBarter(ServerLevel level, Entity member, UUID player) {
        Optional<Faction> faction = open(member);
        if (faction.isEmpty()) return;
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).nearest(level, member.blockPosition(), Double.MAX_VALUE);
        town.ifPresent(t -> step(level, t, faction.get(), FactionStanding.Event.TRADE, player == null ? List.of() : List.of(player)));
    }

    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) return;
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
        for (Faction f : Factions.INSTANCE.all()) {
            if (!type.equals(f.liftedBy())) continue;
            for (SettlementData.Town t : SettlementData.get(level.getServer()).towns()) {
                note(level, t, f, FactionStandings.get(level.getServer()).lift(t.settlement.id, f, 0), List.of());
            }
        }
        Optional<Faction> faction = open(dead);
        if (faction.isEmpty() || !(event.getSource().getEntity() instanceof Player killer) || fighting(dead)) return;
        Optional<SettlementData.Town> town = near(level, dead.blockPosition());
        if (town.isEmpty()) return;
        String role = dead.getPersistentData().getString(ROLE);
        FactionStanding.Event e = switch (role) {
            case "resident" -> FactionStanding.Event.RESIDENT_KILLED;
            case "recruit" -> FactionStanding.Event.RECRUIT_KILLED;
            default -> FactionStanding.Event.MEMBER_KILLED;
        };
        Faction f = faction.get();
        FactionStanding.Change c = step(level, town.get(), f, e, List.of(Characters.id(killer)));
        // One player's kill costs the whole town (co-op shares towns), and the herald says so once a day.
        if (c.moved() && FactionStandings.get(level.getServer()).herald(town.get().settlement.id, f, ChronicleData.day(level.getServer()))) {
            ChronicleData.record(level, "faction_remembers", dead.blockPosition(), Map.of("faction", f.name(),
                    "town", town.get().settlement.name, "by", Characters.name(killer)), List.of(killer.getUUID()), false);
        }
    }

    /**
     * A member near a town that isn't hostile leaves its people be, unless one of them struck it. A housed resident
     * (an envoy) or an enlisted recruit never turns on them unprovoked, even after the town falls to hostile, and the
     * town's own (its golems, its guards) don't take one for a foe though it is a monster. Any faction's members,
     * locked ones too and even on a raid, leave their own kin (a player of their race, docs/characters.md § Prejudice)
     * and the characters sworn to them ({@link CoreFactionHooks#sworn}) be until that player strikes one of them.
     */
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (target != null && !(event.getEntity() instanceof Enemy) && placed(target)
                && event.getEntity().getLastHurtByMob() != target) {
            event.setCanceled(true);
            return;
        }
        if (target instanceof Player player && event.getEntity() instanceof Mob member && sparesKin(member, player)) {
            event.setCanceled(true);
            return;
        }
        if (target == null || target instanceof Enemy || !(event.getEntity() instanceof Mob mob)
                || !(mob.level() instanceof ServerLevel level) || mob.getLastHurtByMob() == target || fighting(mob)) return;
        Optional<Faction> faction = open(mob);
        if (faction.isEmpty()) return;
        if (placed(mob)) {
            event.setCanceled(true);
            return;
        }
        Optional<SettlementData.Town> town = near(level, mob.blockPosition());
        if (town.isPresent() && FactionStandings.get(level.getServer()).tier(town.get().settlement.id, faction.get()).ignores()) {
            event.setCanceled(true);
        }
    }

    // --- helpers ---

    /** A member with a place in a town: its resident (envoy) or a recruit. */
    private static boolean placed(Entity e) {
        return !e.getPersistentData().getString(ROLE).isEmpty();
    }

    /** The faction an entity belongs to, open or locked. */
    private static Optional<Faction> member(Entity e) {
        return Factions.INSTANCE.ofMember(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
    }

    /** The open (not locked) faction an entity belongs to. */
    private static Optional<Faction> open(Entity e) {
        return member(e).filter(f -> !f.locked());
    }

    /**
     * Whether the player's character is of the faction's race (its species' {@code kin}), or bears one of the
     * faction's {@code kin_forms}: a vampire is kin of the Blood Courts, a werewolf of the Moon Packs (#3058).
     */
    static boolean kin(Player player, Faction f) {
        if (f.id().equals(Characters.kin(player))) return true;
        return player instanceof ServerPlayer sp && f.kinForms().stream().anyMatch(form -> Forms.has(sp, form));
    }

    /**
     * Whether a member leaves a kin player, or one sworn to the core faction fronting its people (#2112), be: not
     * when the player struck it, nor for {@link #KIN_GRUDGE} ticks after
     * the player struck any of its faction.
     */
    private static boolean sparesKin(Mob mob, Player player) {
        Optional<Faction> f = member(mob);
        if (f.isEmpty() || !(kin(player, f.get()) || CoreFactionHooks.sworn(player, f.get()))
                || mob.getLastHurtByMob() == player) return false;
        LivingEntity struck = player.getLastHurtMob();
        return struck == null || player.tickCount - player.getLastHurtMobTimestamp() >= KIN_GRUDGE
                || !member(struck).map(f.get()::equals).orElse(false);
    }

    /** Raiders and invaders came against the town: their deaths are war, and they don't stand down. */
    private static boolean fighting(Entity e) {
        return RaidManager.raider(e) || InvasionManager.invader(e);
    }

    /** The town whose ground (or {@link #NEAR} past it) {@code pos} is on. */
    static Optional<SettlementData.Town> near(ServerLevel level, BlockPos pos) {
        return SettlementData.get(level.getServer()).nearest(level, pos, TownGround.RADIUS + NEAR);
    }

    static boolean wanted(Faction f, ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (String w : f.wants()) {
            if (w.startsWith("#")) {
                ResourceLocation rl = ResourceLocation.tryParse(w.substring(1));
                if (rl != null && stack.is(TagKey.create(Registries.ITEM, rl))) return true;
            } else if (BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(w)) {
                return true;
            }
        }
        return false;
    }
}
