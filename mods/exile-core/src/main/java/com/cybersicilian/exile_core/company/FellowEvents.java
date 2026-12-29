package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile_core.alchemy.ReagentBrews;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.SkillActs;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What a party and a house share in play (docs/companies.md): no harm between party members, a share of a kill for
 * members nearby, where members stand on the compass bar, and progress: a criterion of the act and trade tabs earned by
 * one member is earned by all of a party and of a house (#262), those away on their return.
 */
final class FellowEvents {
    /** The share of a foe's health in combat XP each party member near the kill earns. */
    static final double KILL_SHARE = 0.5;
    /** Set while handing a criterion to a member, so their award doesn't hand it round again. */
    private static boolean spreading;
    /** Players who were last sent party marks, so they hear once when they have none. */
    private record Viewer(ServerPlayer player, MarkFeed feed) {}
    private static final Map<UUID, Viewer> MARKED = new HashMap<>();

    private FellowEvents() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, FellowEvents::onIncoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, FellowEvents::onDeath);
        NeoForge.EVENT_BUS.addListener(FellowEvents::onProgress);
        NeoForge.EVENT_BUS.addListener(FellowEvents::onTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> MARKED.clear());
    }

    /** The player behind a hit: the attacker, a projectile's shooter, or the owner of a minion or a pet. */
    static @Nullable ServerPlayer behind(DamageSource source) {
        Entity e = source.getEntity();
        if (e instanceof ServerPlayer p) return p;
        ServerPlayer minion = SkillActs.minionOwner(e);
        if (minion != null) return minion;
        return e instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner ? owner : null;
    }

    /** No friendly fire: a party member's hit, shot, minion or pet does a member no harm. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer victim)) return;
        ServerPlayer by = behind(e.getSource());
        if (by != null && by != victim && Fellows.sameParty(victim, by)) e.setCanceled(true);
    }

    /** A foe killed by a member pays every other member near it a share ({@link #KILL_SHARE}). */
    private static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (e.isCanceled() || dead instanceof Player || dead.level().isClientSide()) return;
        ServerPlayer killer = behind(e.getSource());
        if (killer == null || Fellows.party(killer).isEmpty()) return;
        for (ServerPlayer m : Fellows.partyNear(killer, dead.position(), CompanyConfig.shareRange())) {
            if (m != killer && m.isAlive()) CombatEvents.shareKill(m, dead, KILL_SHARE);
        }
    }

    // ---- Shared progress -------------------------------------------------------------------------------------------

    /** Whether a criterion of this advancement is shared: the act and trade tabs' nodes and roots. */
    private static boolean shared(ResourceLocation id) {
        return ProgressTabs.INSTANCE.byNode(id) != null || ProgressTabs.INSTANCE.byRoot(id) != null;
    }

    private static void onProgress(AdvancementEvent.AdvancementProgressEvent e) {
        if (spreading || e.getProgressType() != AdvancementEvent.AdvancementProgressEvent.ProgressType.GRANT
                || !(e.getEntity() instanceof ServerPlayer p) || !shared(e.getAdvancement().id())) return;
        String key = e.getAdvancement().id() + "#" + e.getCriterionName();
        for (Company c : companies(p)) {
            if (!c.earn(key)) continue;
            CompanyRegister.get(p.server).setDirty();
            for (ServerPlayer o : Fellows.awake(p.server, c)) if (o != p) grant(o, e.getAdvancement(), e.getCriterionName());
        }
    }

    private static List<Company> companies(ServerPlayer p) {
        List<Company> out = new ArrayList<>(2);
        for (Kind k : Kind.values()) Fellows.all(p.server).of(k, Characters.id(p)).ifPresent(out::add);
        return out;
    }

    private static void grant(ServerPlayer p, AdvancementHolder adv, String criterion) {
        var progress = p.getAdvancements().getOrStartProgress(adv).getCriterion(criterion);
        if (progress == null || progress.isDone()) return;
        boolean wasSpreading = spreading;
        spreading = true;
        try {
            p.getAdvancements().award(adv, criterion);
        } finally {
            spreading = wasSpreading;
        }
    }

    /** Gives {@code p} every criterion its companies have earned while it was away. */
    static void catchUp(ServerPlayer p) {
        for (Company c : companies(p)) replay(p.server, c, List.of(p));
    }

    /** Resolve each saved key once for the group. A removed tab no longer authorizes sharing. */
    private static void replay(MinecraftServer server, Company c, List<ServerPlayer> members) {
        for (String key : c.earned()) {
            int hash = key.indexOf('#');
            ResourceLocation id = hash < 0 ? null : ResourceLocation.tryParse(key.substring(0, hash));
            if (id == null || !shared(id)) continue;
            AdvancementHolder adv = server.getAdvancements().get(id);
            if (adv == null) continue;
            String criterion = key.substring(hash + 1);
            for (ServerPlayer member : members) grant(member, adv, criterion);
        }
    }

    /** Someone joined {@code c}: what each awake member has earned in the shared tabs becomes everyone's. */
    static void merge(MinecraftServer server, Company c) {
        List<ServerPlayer> members = Fellows.awake(server, c);
        for (ResourceLocation id : ProgressTabs.INSTANCE.sharedIds()) {
            AdvancementHolder adv = server.getAdvancements().get(id);
            if (adv == null) continue;
            for (ServerPlayer m : members) {
                AdvancementProgress progress = m.getAdvancements().getOrStartProgress(adv);
                for (String criterion : progress.getCompletedCriteria()) c.earn(adv.id() + "#" + criterion);
            }
        }
        CompanyRegister.get(server).setDirty();
        replay(server, c, members);
    }

    // ---- Where members are -----------------------------------------------------------------------------------------

    /** Lives for one broadcast only. Visibility and health permissions stay per viewer. */
    private record Broadcast(List<ServerPlayer> awake, Map<ResourceKey<Level>, List<CompanyNet.Mark>> signals) {
        static Broadcast gather(MinecraftServer server, Company party, Map<UUID, List<ReagentBrews.Flare>> flares) {
            var awake = Fellows.awake(server, party);
            if (flares.isEmpty()) return new Broadcast(awake, Map.of());
            Map<ResourceKey<Level>, List<CompanyNet.Mark>> signals = new HashMap<>();
            for (ServerPlayer member : awake) {
                var owned = flares.get(member.getUUID());
                if (owned == null) continue;
                String name = CompanyNet.Mark.FLARE + Characters.name(member);
                String label = name.substring(0, Math.min(64, name.length()));
                for (var f : owned) {
                    var group = signals.computeIfAbsent(f.dimension(), key -> new ArrayList<>());
                    if (group.size() < CompanyNet.Marks.LIMIT)
                        group.add(new CompanyNet.Mark(label, f.x(), f.z(), CompanyNet.Mark.NO_HEALTH));
                }
            }
            return new Broadcast(awake, signals);
        }
    }

    /** Each second, every awake party member hears where the others in its dimension stand. */
    private static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % 20 != 0) return;
        var flares = ReagentBrews.liveFlares(server.overworld().getGameTime());
        Map<UUID, Broadcast> groups = new HashMap<>();
        Map<UUID, Viewer> sent = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Optional<Company> party = Fellows.party(p);
            var viewer = MARKED.get(p.getUUID());
            // A respawn may retain the connection. Replace its baseline, even for an empty roster.
            MarkFeed feed = viewer == null ? null : viewer.player() == p ? viewer.feed() : new MarkFeed();
            if (party.isEmpty() && feed == null) continue;
            List<CompanyNet.Mark> marks = new ArrayList<>();
            if (party.isPresent()) {
                var group = groups.computeIfAbsent(party.get().id(), key -> Broadcast.gather(server, party.get(), flares));
                boolean headcount = com.cybersicilian.exile_core.skills.Social.headcount(p);
                for (ServerPlayer o : group.awake()) {
                    if (marks.size() == CompanyNet.Marks.LIMIT) break;
                    if (o != p && o.level() == p.level() && !o.isSpectator()) marks.add(new CompanyNet.Mark(Characters.name(o), o.getX(), o.getZ(),
                            headcount ? o.getHealth() / Math.max(1, o.getMaxHealth()) : CompanyNet.Mark.NO_HEALTH));
                }
                // People always fit first. Spend only remaining slots on live flares, newest first per thrower.
                var signals = group.signals().get(p.level().dimension());
                if (signals != null) {
                    int count = Math.min(signals.size(), CompanyNet.Marks.LIMIT - marks.size());
                    marks.addAll(signals.subList(0, count));
                }
            }
            if (marks.isEmpty() && feed == null) continue;
            if (feed == null) feed = new MarkFeed();
            boolean delivered = feed.update(party.map(Company::id).orElse(null), p.level().dimension(), marks,
                    server.getTickCount(), message -> ToClient.send(p, message));
            if (!marks.isEmpty() || !delivered) sent.put(p.getUUID(), new Viewer(p, feed));
        }
        MARKED.clear();
        MARKED.putAll(sent);
    }
}
