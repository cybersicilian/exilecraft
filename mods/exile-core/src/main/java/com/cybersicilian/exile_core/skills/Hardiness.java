package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/** Resilience (harm you take) and Recovery (health you get back): docs/progression/skills-niche-9.md. */
public final class Hardiness {
    public static final String RESILIENCE = "resilience", RECOVERY = "recovery";
    public static final ResourceLocation HARM = act("take_harm"), HEAL = act("get_better");
    static final int THICK_SKIN = 20, PLANTED = 45, SEEN_IT = 70, UNBREAKABLE = 99;
    static final int COMFORT_FOOD = 20, SLEEP_IT_OFF = 45, FRESH_START = 70, SECOND_HEART = 99;
    static final int FRESH = 10, SEEN_TICKS = 60, DAY = 24_000;
    static final float SCRATCH = 1, HEART = 2, EXTRA = 4, HEAL_STEP = 10;
    private static final String FOE = "seen_foe", SEEN_AT = "seen_at", BROKE = "unbreakable", HEALED = "healed";
    private static final List<Holder<MobEffect>> SLEPT_OFF =
            List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.WEAKNESS, MobEffects.MOVEMENT_SLOWDOWN);

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    private static boolean at(Entity e, String skill, int level) {
        return NicheActs.real(e) && Skill.byId(skill).map(s -> ExileSkills.level((ServerPlayer) e, s) >= level).orElse(false);
    }

    // ---- Resilience ------------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onHarm(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || e.getEntity().level().isClientSide()
                || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        double reduction = Math.min(0.9, ExileSkills.bonus(e.getEntity(), "resilience.harm"));
        if (reduction > 0) e.setAmount((float) (e.getAmount() * (1 - reduction)));
        if (!NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        if (e.getAmount() < SCRATCH && at(p, RESILIENCE, THICK_SKIN)) e.setCanceled(true);
        else if (seen(p, e.getSource().getEntity())) e.setAmount(e.getAmount() * 0.75F);
    }

    /** Seen It Before: whether this foe hit the player within three seconds. Remembers the hit. */
    private static boolean seen(ServerPlayer p, Entity foe) {
        if (foe == null || foe == p || p.invulnerableTime > FRESH || !at(p, RESILIENCE, SEEN_IT)) return false;
        CompoundTag memo = NicheActs.memo(p);
        long now = p.level().getGameTime();
        boolean again = memo.getInt(FOE) == foe.getId() && memo.contains(SEEN_AT) && now - memo.getLong(SEEN_AT) < SEEN_TICKS;
        memo.putInt(FOE, foe.getId());
        memo.putLong(SEEN_AT, now);
        return again;
    }

    /** Any harm lived through trains. First Aid ends the vanilla hurt, so the hit is read before armour. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivedThrough(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        if (p.invulnerableTime <= FRESH && p.getHealth() - e.getAmount() > 0) NicheActs.credit(p, HARM, null, (int) e.getAmount());
    }

    @SubscribeEvent
    public void onKnockBack(LivingKnockBackEvent e) {
        if (at(e.getEntity(), RESILIENCE, PLANTED)) e.setStrength(e.getStrength() / 2);
    }

    /** Unbreakable: once a day, what would kill leaves one heart. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onDeath(LivingDeathEvent e) {
        if (e.isCanceled() || !at(e.getEntity(), RESILIENCE, UNBREAKABLE) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        if (!NicheActs.rationed(p, BROKE, DAY)) return;
        e.setCanceled(true);
        ExileBody.keepAlive(p, HEART);
    }

    // ---- Recovery --------------------------------------------------------------------------------------------------

    /** Before First Aid shares the healing out among the parts. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onHeal(LivingHealEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || e.getEntity().level().isClientSide()) return;
        double healing = ExileSkills.bonus(e.getEntity(), "recovery.healing");
        if (healing > 0) e.setAmount((float) (e.getAmount() * (1 + healing)));
        if (!NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        float missing = Math.max(0, p.getMaxHealth() - p.getHealth()), over = e.getAmount() - missing;
        if (over > 0 && at(p, RECOVERY, SECOND_HEART) && p.getAbsorptionAmount() < EXTRA) {
            p.setAbsorptionAmount(Math.min(EXTRA, p.getAbsorptionAmount() + over));
        }
        got(p, Math.min(missing, e.getAmount()));
    }

    /** Pays every five hearts got back, keeping the rest. */
    private static void got(ServerPlayer p, float healed) {
        CompoundTag memo = NicheActs.memo(p);
        float sum = memo.getFloat(HEALED) + healed;
        for (; sum >= HEAL_STEP; sum -= HEAL_STEP) NicheActs.credit(p, HEAL, null, 0);
        memo.putFloat(HEALED, sum);
    }

    @SubscribeEvent
    public void onAte(LivingEntityUseItemEvent.Finish e) {
        if (!e.getItem().has(DataComponents.FOOD) || !at(e.getEntity(), RECOVERY, COMFORT_FOOD)) return;
        if (e.getEntity().getHealth() < e.getEntity().getMaxHealth() / 2) e.getEntity().heal(HEART);
    }

    /** A night slept through, for those who slept it. */
    @SubscribeEvent
    public void onNightSlept(SleepFinishedTimeEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer p : level.players()) {
            if (!p.isSleepingLongEnough()) continue;
            if (at(p, RECOVERY, SLEEP_IT_OFF)) ExileBody.mendWounds(p);
            if (at(p, RECOVERY, FRESH_START)) SLEPT_OFF.forEach(p::removeEffect);
        }
    }
}
