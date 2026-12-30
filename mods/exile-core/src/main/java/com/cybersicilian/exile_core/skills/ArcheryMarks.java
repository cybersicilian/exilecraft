package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.company.Fellows;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Shared marks belong to the archer and their current party. */
public final class ArcheryMarks {
    public static final String HUNTERS_MARK = "archery.hunter_s_mark", SPLIT = "archery.split_shot", NET = "archery.net_arrows";
    static final int MARK = 200, GROUNDED = 60;
    static final double SPLIT_REACH = 32, AHEAD = 0.5;
    private static final String SPLIT_TWIN = "exile_split_twin";

    /** Net Arrows: who is grounded, and until when. */
    private static final Map<LivingEntity, Long> GROUND = new WeakHashMap<>();

    private static final Map<LivingEntity, Map<UUID, Long>> MARKS = new WeakHashMap<>();

    private static List<LivingEntity> visible(ServerPlayer viewer) {
        if (MARKS.isEmpty()) return List.of();
        var result = new ArrayList<LivingEntity>();
        long now = viewer.level().getGameTime();
        MARKS.forEach((target, times) -> {
            if (target.level() != viewer.level() || !target.isAlive() || target == viewer) return;
            for (var stamp : times.entrySet()) {
                if (stamp.getValue() <= now) continue;
                ServerPlayer owner = viewer.server.getPlayerList().getPlayer(stamp.getKey());
                if (owner == viewer || owner != null && Fellows.sameParty(owner, viewer)) {
                    result.add(target);
                    break;
                }
            }
        });
        return result;
    }

    private ArcheryMarks() {}

    public static void init() {
        CharacterVerbs.sight(ArcheryMarks::visible);
        NeoForge.EVENT_BUS.addListener(ArcheryMarks::onHit);
        NeoForge.EVENT_BUS.addListener(ArcheryMarks::onJoin);
        NeoForge.EVENT_BUS.addListener(ArcheryMarks::onServerTick);
        NeoForge.EVENT_BUS.addListener(ArcheryMarks::beforeFlight);
    }

    private static ServerPlayer archer(Entity direct) {
        if (!(direct instanceof Projectile shot) || !(shot.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p)) return null;
        return CombatEvents.shotSkill(shot, p) == Skill.ARCHERY ? p : null;
    }

    /** Hunter's Mark and Net Arrows. */
    private static void onHit(LivingDamageEvent.Post e) {
        Entity direct = e.getSource().getDirectEntity();
        ServerPlayer p = archer(direct);
        LivingEntity foe = e.getEntity();
        if (p == null || foe == p || e.getNewDamage() <= 0) return;
        if (direct instanceof AbstractArrow arrow && arrow.isCritArrow() && ExileSkills.has(p, HUNTERS_MARK)) {
            MARKS.computeIfAbsent(foe, ignored -> new HashMap<>())
                    .put(p.getUUID(), foe.level().getGameTime() + MARK);
        }
        boolean flyer = (foe instanceof FlyingMob || foe instanceof Bat || foe.isNoGravity()
                || foe instanceof FlyingAnimal animal && animal.isFlying() || foe.isFallFlying()
                || foe instanceof ServerPlayer player && player.getAbilities().flying && !player.isSpectator()) && !foe.onGround();
        if (flyer && !foe.getType().is(Tags.EntityTypes.BOSSES) && ExileSkills.has(p, NET)) GROUND.put(foe, foe.level().getGameTime() + GROUNDED);
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        if (!MARKS.isEmpty() && e.getServer().getTickCount() % 20 == 0) {
            MARKS.entrySet().removeIf(entry -> {
                var target = entry.getKey();
                if (!target.isAlive()) return true;
                entry.getValue().values().removeIf(end -> end <= target.level().getGameTime());
                return entry.getValue().isEmpty();
            });
        }
        if (GROUND.isEmpty()) return;
        for (Iterator<Map.Entry<LivingEntity, Long>> it = GROUND.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Long> g = it.next();
            LivingEntity foe = g.getKey();
            if (!foe.isAlive() || foe.onGround() || foe.level().getGameTime() > g.getValue()) {
                it.remove();
                continue;
            }
            if (foe instanceof ServerPlayer player) {
                if (player.isFallFlying()) player.stopFallFlying();
                if (player.getAbilities().flying) {
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                }
            }
            Vec3 v = foe.getDeltaMovement();
            foe.setDeltaMovement(v.x * 0.5, Math.min(v.y, -0.4), v.z * 0.5);
            foe.hurtMarked = true;
        }
    }

    private static final Map<AbstractArrow, LivingEntity[]> PAIRS = new WeakHashMap<>();

    /** Select both marks while the bow still points at them. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow arrow) || !(e.getLevel() instanceof ServerLevel level)
                || arrow.getPersistentData().getBoolean(SPLIT_TWIN) || !arrow.isCritArrow()) return;
        ServerPlayer p = archer(arrow);
        if (p == null || !ExileSkills.has(p, SPLIT)) return;
        Vec3 from = arrow.position(), look = arrow.getDeltaMovement().normalize();
        LivingEntity first = null, second = null;
        double best = AHEAD, next = AHEAD;
        for (var target : visible(p)) {
            if (p.isAlliedTo(target) || target instanceof ServerPlayer ally && (!p.canHarmPlayer(ally) || Fellows.sameParty(p, ally))
                    || target instanceof Mob mob && !FieldAnimals.ours(mob,p)) continue;
            Vec3 to = target.getBoundingBox().getCenter().subtract(from);
            double alignment = to.normalize().dot(look);
            if (to.lengthSqr() > SPLIT_REACH * SPLIT_REACH || alignment < next || !p.hasLineOfSight(target)) continue;
            if (alignment > best) {
                next = best;
                second = first;
                best = alignment;
                first = target;
            } else {
                next = alignment;
                second = target;
            }
        }
        if (first != null && second != null) PAIRS.put(arrow, new LivingEntity[]{first, second});
    }

    /** Spawn once at the start of flight. A cancelled spawn can never fire a second arrow. */
    private static void beforeFlight(EntityTickEvent.Pre e) {
        if (!(e.getEntity() instanceof AbstractArrow arrow) || !(arrow.level() instanceof ServerLevel level)
                || PAIRS.isEmpty()) return;
        var targets = PAIRS.remove(arrow);
        if (targets == null || !(arrow.getOwner() instanceof ServerPlayer p)
                || !targets[0].isAlive() || !targets[1].isAlive()
                || !(arrow.getType().create(level) instanceof AbstractArrow twin)) return;
        CompoundTag tag = arrow.saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        twin.load(tag);
        twin.setOwner(p);
        twin.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        twin.getPersistentData().putBoolean(SPLIT_TWIN, true);
        aim(twin, targets[1]);
        if (level.addFreshEntity(twin)) aim(arrow, targets[0]);
    }

    private static void aim(AbstractArrow arrow, LivingEntity mark) {
        Vec3 to = mark.getBoundingBox().getCenter().subtract(arrow.position());
        float speed = (float)arrow.getDeltaMovement().length();
        double ticks = to.length() / Math.max(0.1, speed);
        double drop = arrow.isNoGravity() ? 0 : .025 * ticks * Math.max(0, ticks - 1);
        arrow.shoot(to.x, to.y + drop, to.z, speed, 0);
    }
}
