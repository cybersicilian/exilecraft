package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Jumping, Sneaking and Sprinting (docs/progression/skills-niche-9.md). What moves a player is a synced attribute, so
 * the client predicts it; {@link #second} sets them once a second, from {@link com.cybersicilian.exile_core.event.NicheTicks}.
 */
public final class Footing {
    public static final String JUMPING = "jumping", SNEAKING = "sneaking", SPRINTING = "sprinting";
    public static final ResourceLocation JUMP = id("jump_far"), SNEAK = id("sneak_past"), SPRINT = id("sprint");
    static final int BENT_KNEES = 20, STEP_UP = 45, HANG_TIME = 70, HIGH_JUMP = 99;
    static final int DUCK_WALK = 20, DARK_CORNER = 45, FROM_BEHIND = 70, FURNITURE = 99;
    static final int SHAKE_OFF = 20, SURE_FOOTED = 45, MOVING_TARGET = 70, BLUR = 99;
    static final double CLEARS = 3, RISES = 0.9, STEP = 0.4, SLOWER_FALL = -0.15, DUCK = 0.5, TWICE = Math.sqrt(2) - 1;
    static final double UNSEEN_RANGE = 16;
    static final int DARK = 7, JUMPS_PAID = 10;
    static final float FIRST_HIT = 1.5F, MISSED = 0.75F;

    /** Where a player last left the ground by a jump. */
    private static final Map<UUID, Vec3> LEAPS = new ConcurrentHashMap<>();

    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    private static boolean at(Entity e, String skill, int level) {
        return NicheActs.real(e) && Skill.byId(skill).map(s -> ExileSkills.level((ServerPlayer) e, s) >= level).orElse(false);
    }

    private static boolean still(ServerPlayer p) { return p.getKnownMovement().lengthSqr() < 1.0E-4; }

    /** One second of a player's footing. */
    public static void second(ServerPlayer p) {
        boolean sprint = p.isSprinting(), coiled = p.isCrouching() && still(p) && at(p, JUMPING, HIGH_JUMP);
        double higher = Math.sqrt(1 + ExileSkills.bonus(p, "jumping.jump_height")) - 1;
        set(p, Attributes.JUMP_STRENGTH, "jump_height", coiled ? higher + TWICE : higher, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.SAFE_FALL_DISTANCE, "bent_knees", at(p, JUMPING, BENT_KNEES) ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.STEP_HEIGHT, "step_up", sprint && at(p, JUMPING, STEP_UP) ? STEP : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.GRAVITY, "hang_time", sprint && at(p, JUMPING, HANG_TIME) ? SLOWER_FALL : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.SNEAKING_SPEED, "duck_walk", at(p, SNEAKING, DUCK_WALK) ? DUCK : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.MOVEMENT_EFFICIENCY, "sure_footed", sprint && at(p, SPRINTING, SURE_FOOTED) ? 1 : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void set(ServerPlayer p, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attribute);
        if (inst == null) return;
        ResourceLocation id = id("footing_" + name);
        AttributeModifier old = inst.getModifier(id);
        if (amount == 0) {
            if (old != null) inst.removeModifier(id);
        } else if (old == null || old.amount() != amount) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
        }
    }

    // ---- Jumping ---------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onJump(LivingEvent.LivingJumpEvent e) {
        if (NicheActs.real(e.getEntity())) LEAPS.put(e.getEntity().getUUID(), e.getEntity().position());
    }

    @SubscribeEvent
    public void onLand(LivingFallEvent e) {
        Vec3 from = LEAPS.remove(e.getEntity().getUUID());
        if (from != null && NicheActs.real(e.getEntity())) landed((ServerPlayer) e.getEntity(), from);
    }

    /** Ten jumps that clear three blocks or land a block higher pay once. Public so GameTests can jump. */
    public static void landed(ServerPlayer p, Vec3 from) {
        Vec3 d = p.position().subtract(from);
        if (d.horizontalDistance() < CLEARS && d.y < RISES) return;
        var memo = NicheActs.memo(p);
        int jumps = memo.getInt("jumps") + 1;
        memo.putInt("jumps", jumps % JUMPS_PAID);
        if (jumps >= JUMPS_PAID) NicheActs.credit(p, JUMP, null, 0);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { LEAPS.remove(e.getEntity().getUUID()); }

    // ---- Sneaking --------------------------------------------------------------------------------------------------

    /** Crouched among hostiles that could see the player and aren't after them. */
    public static boolean unseen(ServerPlayer p) {
        if (!p.isCrouching()) return false;
        List<Mob> near = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(UNSEEN_RANGE),
                m -> m instanceof Enemy && m.isAlive());
        return near.stream().noneMatch(m -> m.getTarget() == p) && near.stream().anyMatch(m -> m.hasLineOfSight(p));
    }

    @SubscribeEvent
    public void onSeen(LivingEvent.LivingVisibilityEvent e) {
        if (!NicheActs.real(e.getEntity()) || !e.getEntity().isCrouching()) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        e.modifyVisibility(1 - ExileSkills.bonus(p, "sneaking.sight_range_hostiles"));
        if (at(p, SNEAKING, DARK_CORNER) && p.level().getMaxLocalRawBrightness(p.blockPosition()) <= DARK) e.modifyVisibility(0.5);
        if (at(p, SNEAKING, FURNITURE) && still(p)) e.modifyVisibility(0);
    }

    // ---- hits: From Behind, Moving Target, Blur --------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onHit(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0) return;
        Entity by = e.getSource().getEntity();
        if (by != null && by.isCrouching() && by == e.getSource().getDirectEntity() && e.getEntity() instanceof Mob m
                && m.getTarget() == null && at(by, SNEAKING, FROM_BEHIND)) e.setAmount(e.getAmount() * FIRST_HIT);
        if (!e.getEntity().isSprinting() || by == null) return;
        boolean shot = e.getSource().is(DamageTypeTags.IS_PROJECTILE);
        if (shot ? at(e.getEntity(), SPRINTING, MOVING_TARGET) : by == e.getSource().getDirectEntity() && at(e.getEntity(), SPRINTING, BLUR)) {
            e.setAmount(e.getAmount() * MISSED);
        }
    }

    // ---- Sprinting -------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        if (e.getEffectInstance() != null && e.getEffectInstance().is(MobEffects.MOVEMENT_SLOWDOWN) && e.getEntity().isSprinting()
                && at(e.getEntity(), SPRINTING, SHAKE_OFF)) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }
}
