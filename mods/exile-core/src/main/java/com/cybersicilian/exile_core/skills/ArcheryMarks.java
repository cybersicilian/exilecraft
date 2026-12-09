package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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

/**
 * Archery's marks (#2421), on your arrows (shots {@link CombatEvents#shotSkill} names Archery):
 * <ul>
 *   <li><b>Hunter's Mark</b>: a fully drawn arrow's hit marks the creature: it glows for ten seconds, seen through
 *       walls by everyone in your group (and anyone else).</li>
 *   <li><b>Split Shot</b>: a fully drawn arrow loosed with a marked (glowing) creature within 32 blocks ahead of you
 *       splits: a second arrow flies at it. The second can't be picked up.</li>
 *   <li><b>Net Arrows</b>: an arrow that hits a flyer (a flying mob or a bat, off the ground) grounds it: it drops and
 *       can't climb for three seconds (not a boss).</li>
 * </ul>
 */
public final class ArcheryMarks {
    public static final String HUNTERS_MARK = "archery.hunter_s_mark", SPLIT = "archery.split_shot", NET = "archery.net_arrows";
    static final int MARK = 200, GROUNDED = 60;
    static final double SPLIT_REACH = 32, AHEAD = 0.5;
    private static final String SPLIT_TWIN = "exile_split_twin";

    /** Net Arrows: who is grounded, and until when. */
    private static final Map<LivingEntity, Long> GROUND = new WeakHashMap<>();

    private ArcheryMarks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ArcheryMarks::onHit);
        NeoForge.EVENT_BUS.addListener(ArcheryMarks::onJoin);
        NeoForge.EVENT_BUS.addListener(ArcheryMarks::onServerTick);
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
        if (p == null || foe == p) return;
        if (direct instanceof AbstractArrow arrow && arrow.isCritArrow() && ExileSkills.has(p, HUNTERS_MARK)) {
            foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK, 0, false, false), p);
        }
        boolean flyer = (foe instanceof FlyingMob || foe instanceof Bat || foe.isNoGravity()) && !foe.onGround();
        if (flyer && !foe.getType().is(Tags.EntityTypes.BOSSES) && ExileSkills.has(p, NET)) GROUND.put(foe, foe.level().getGameTime() + GROUNDED);
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        if (GROUND.isEmpty()) return;
        for (Iterator<Map.Entry<LivingEntity, Long>> it = GROUND.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Long> g = it.next();
            LivingEntity foe = g.getKey();
            if (!foe.isAlive() || foe.onGround() || foe.level().getGameTime() > g.getValue()) {
                it.remove();
                continue;
            }
            Vec3 v = foe.getDeltaMovement();
            foe.setDeltaMovement(v.x * 0.5, Math.min(v.y, -0.4), v.z * 0.5);
            foe.hurtMarked = true;
        }
    }

    /** Split Shot: a fresh, fully drawn arrow gets its twin a tick later. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof AbstractArrow arrow) || !(e.getLevel() instanceof ServerLevel level)
                || arrow.getPersistentData().getBoolean(SPLIT_TWIN) || !arrow.isCritArrow()) return;
        ServerPlayer p = archer(arrow);
        if (p == null || !ExileSkills.has(p, SPLIT)) return;
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount() + 1, () -> split(level, p, arrow)));
    }

    private static void split(ServerLevel level, ServerPlayer p, AbstractArrow arrow) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Mob mark = null;
        double best = Double.MAX_VALUE;
        for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(SPLIT_REACH), m -> m.isAlive() && m.hasEffect(MobEffects.GLOWING))) {
            Vec3 to = m.getEyePosition().subtract(eye);
            double d = to.lengthSqr();
            if (d > SPLIT_REACH * SPLIT_REACH || to.normalize().dot(look) < AHEAD || !p.hasLineOfSight(m) || d >= best) continue;
            best = d;
            mark = m;
        }
        if (mark == null || !(arrow.getType().create(level) instanceof AbstractArrow twin)) return;
        CompoundTag tag = arrow.saveWithoutId(new CompoundTag());
        tag.remove("UUID");
        twin.load(tag);
        twin.setUUID(UUID.randomUUID());
        twin.setOwner(p);
        twin.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        twin.getPersistentData().putBoolean(SPLIT_TWIN, true);
        Vec3 from = eye.add(look.scale(0.5));
        twin.setPos(from.x, from.y, from.z);
        Vec3 to = mark.getEyePosition().subtract(from);
        twin.shoot(to.x, to.y + to.horizontalDistance() * 0.08, to.z, (float) arrow.getDeltaMovement().length(), 0.5F);
        level.addFreshEntity(twin);
    }
}
