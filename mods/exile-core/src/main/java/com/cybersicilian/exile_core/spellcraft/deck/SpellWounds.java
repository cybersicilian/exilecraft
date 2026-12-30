package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.BodyPenalties;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;

/** Overtone remembers the point selected on release, even if the caster subsequently turns. */
final class SpellWounds {
    private SpellWounds() {}
    record Aim(int target, BodyPart part) {}
    private static final Map<Projectile,Aim> shots = new WeakHashMap<>();
    private static final Map<Mob,BodyHealth> injuries = new WeakHashMap<>();
    private static final ResourceLocation WOUND = ResourceLocation.parse("exile_core:overtone");
    private static Aim current;
    private static boolean hurting;

    static void init() {
        NeoForge.EVENT_BUS.addListener(SpellWounds::hit);
        NeoForge.EVENT_BUS.addListener(SpellWounds::heal);
    }

    static Aim begin(ServerPlayer p, Origin from) {
        Aim outer = current;
        current = null;
        if (!from.atCaster() || !ExileSkills.has(p,"channeling.overtone")) return outer;
        var origin = Follows.reach(p.serverLevel(),p,from,ClipContext.Fluid.NONE);
        if (!(origin.hit().orElse(null) instanceof EntityHitResult h)
                || !(h.getEntity() instanceof LivingEntity victim)) return outer;
        var box = victim.getBoundingBox();
        var point = box.clip(from.pos(),from.pos().add(from.dir().scale(Follows.REACH))).orElse(h.getLocation());
        double y = (point.y-box.minY)/Math.max(.01,box.getYsize());
        Vec3 right = Vec3.directionFromRotation(0,victim.yBodyRot+90);
        double side = right.dot(point.subtract(box.getCenter()))/Math.max(.01,victim.getBbWidth());
        BodyPart part = y>.8 ? BodyPart.HEAD : y<.45 ? (side<0 ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG)
                : Math.abs(side)<.24 ? BodyPart.TORSO : side<0 ? BodyPart.LEFT_ARM : BodyPart.RIGHT_ARM;
        current = new Aim(victim.getId(),part);
        return outer;
    }

    static void capture(Projectile bolt) { if (current!=null) shots.put(bolt,current); }
    static void restore(Aim outer) { current=outer; }

    private static void hit(LivingDamageEvent.Post event) {
        if (hurting || event.getNewDamage()<=0 || !(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        var target = event.getEntity();
        var direct = event.getSource().getDirectEntity();
        Aim aim = direct instanceof Projectile pr ? shots.get(pr) : DeckRuntime.casting()==p ? current : null;
        if (aim==null || target.getId()!=aim.target() || !target.isAlive() || p==target || p.isAlliedTo(target)) return;
        float amount = Math.min(event.getNewDamage(),Math.max(1,event.getNewDamage()*.25f));
        if (target instanceof ServerPlayer other && ExileBody.health(other)!=null) {
            hurting=true;
            try { ExileBody.hurt(other,aim.part(),amount,event.getSource()); }
            finally { hurting=false; }
        } else if (target instanceof Mob mob) {
            var body=injuries.computeIfAbsent(mob,m -> BodyHealth.full(0,ExileBody.cfg()));
            body.damage(aim.part(),amount);
            apply(mob,body);
        }
    }

    private static void heal(LivingHealEvent e) {
        if (!(e.getEntity() instanceof Mob mob) || e.getAmount()<=0 || e.getEntity().level().isClientSide) return;
        BodyHealth body=injuries.get(mob);
        if (body==null) return;
        double left=e.getAmount();
        boolean whole=true;
        for (BodyPart part: BodyPart.values()) {
            left-=body.heal(part,left);
            whole &= body.fraction(part)>=1;
        }
        apply(mob,body);
        if (whole) injuries.remove(mob);
    }

    private static void apply(Mob mob, BodyHealth body) {
        var effects=BodyPenalties.of(body,Set.of(),ExileBody.cfg());
        change(mob,Attributes.ATTACK_DAMAGE,effects.swing());
        change(mob,Attributes.MOVEMENT_SPEED,effects.moveSpeed());
        change(mob,Attributes.FOLLOW_RANGE,1-effects.visionBlur());
        change(mob,Attributes.KNOCKBACK_RESISTANCE,effects.stamina());
        if (!effects.sprint()) mob.setSprinting(false);
    }

    private static void change(Mob mob, Holder<Attribute> key, double factor) {
        var attribute=mob.getAttribute(key);
        if (attribute==null) return;
        if (factor==1) attribute.removeModifier(WOUND);
        else attribute.addOrUpdateTransientModifier(new AttributeModifier(WOUND, factor-1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
