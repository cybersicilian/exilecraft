package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.SkillActs;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
    private static final Set<UUID> MARKED = new HashSet<>();

    private FellowEvents() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, FellowEvents::onIncoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, FellowEvents::onDeath);
        NeoForge.EVENT_BUS.addListener(FellowEvents::onProgress);
        NeoForge.EVENT_BUS.addListener(FellowEvents::onTick);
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
        if (p.getAdvancements().getOrStartProgress(adv).getCriterion(criterion) == null) return;
        spreading = true;
        try {
            p.getAdvancements().award(adv, criterion);
        } finally {
            spreading = false;
        }
    }

    /** Gives {@code p} every criterion its companies have earned while it was away. */
    static void catchUp(ServerPlayer p) {
        for (Company c : companies(p)) {
            for (String key : c.earned()) {
                int hash = key.lastIndexOf('#');
                ResourceLocation id = hash < 0 ? null : ResourceLocation.tryParse(key.substring(0, hash));
                AdvancementHolder adv = id == null ? null : p.server.getAdvancements().get(id);
                if (adv != null) grant(p, adv, key.substring(hash + 1));
            }
        }
    }

    /** Someone joined {@code c}: what each awake member has earned in the shared tabs becomes everyone's. */
    static void merge(MinecraftServer server, Company c) {
        List<ServerPlayer> members = Fellows.awake(server, c);
        for (ServerPlayer m : members) {
            for (AdvancementHolder adv : server.getAdvancements().getAllAdvancements()) {
                if (!shared(adv.id())) continue;
                AdvancementProgress progress = m.getAdvancements().getOrStartProgress(adv);
                for (String criterion : progress.getCompletedCriteria()) c.earn(adv.id() + "#" + criterion);
            }
        }
        CompanyRegister.get(server).setDirty();
        members.forEach(FellowEvents::catchUp);
    }

    // ---- Where members are -----------------------------------------------------------------------------------------

    /** Each second, every awake party member hears where the others in its dimension stand. */
    private static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % 20 != 0) return;
        Set<UUID> sent = new HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Optional<Company> party = Fellows.party(p);
            List<CompanyNet.Mark> marks = new ArrayList<>();
            boolean headcount = com.cybersicilian.exile_core.skills.Social.headcount(p);   // Social 20: their health too (#2104)
            party.ifPresent(c -> {
                for (ServerPlayer o : Fellows.awake(server, c)) {
                    if (o != p && o.level() == p.level() && !o.isSpectator()) marks.add(new CompanyNet.Mark(Characters.name(o), o.getX(), o.getZ(),
                            headcount ? o.getHealth() / Math.max(1, o.getMaxHealth()) : CompanyNet.Mark.NO_HEALTH));
                    // a member's flare (the alchemy Flare, #2190) stands on everyone's bar for two minutes, the thrower's own too
                    for (var f : com.cybersicilian.exile_core.alchemy.ReagentBrews.flares(p.serverLevel(), o.getUUID())) {
                        marks.add(new CompanyNet.Mark("\u2726 " + Characters.name(o), f.x(), f.z(), CompanyNet.Mark.NO_HEALTH));
                    }
                }
            });
            if (marks.isEmpty() && !MARKED.contains(p.getUUID())) continue;
            ToClient.send(p, new CompanyNet.Marks(marks));
            if (!marks.isEmpty()) sent.add(p.getUUID());
        }
        MARKED.clear();
        MARKED.addAll(sent);
    }
}
