package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.RescuePolicy;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.forms.Werewolf;
import com.cybersicilian.exile_core.forms.Forms;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The beast's own perks (#2421), all in beast shape only ({@link Werewolf#beast}: a full-moon night in the Overworld):
 * <ul>
 *   <li><b>Claws</b>: a bare-handed blow cuts like a blade, 5 more damage.</li>
 *   <li><b>Shrug It Off</b>: poison and bleeding run down three times as fast.</li>
 *   <li><b>Moonlit Mending</b>: under the open sky, a heart mends every two seconds.</li>
 *   <li><b>Pack Tactics</b>: each wolf fighting beside you (wolves and werewolves within 8 blocks) makes
 *       your bites land a tenth harder.</li>
 *   <li><b>Alpha's Call</b>: a foe you bite is marked, and every wolf you've tamed within 24 blocks goes for it.</li>
 *   <li><b>Apex</b>: a creature below your Werewolf level won't take you as its mark; it backs away instead.</li>
 *   <li><b>Undying Beast</b>: once a night, a killing blow leaves you standing on 1 health.</li>
 * </ul>
 */
public final class WerewolfPerks {
    public static final String CLAWS = "werewolf.claws", SHRUG_OFF = "werewolf.shrug_off",
            MOONLIT_MENDING = "werewolf.moonlit_mending", UNDYING_BEAST = "werewolf.undying_beast",
            PACK_TACTICS = "werewolf.pack_tactics", ALPHAS_CALL = "werewolf.alphas_call", APEX = "werewolf.apex";
    /** Pack Tactics: each active packmate within 8 blocks, adds a tenth to a blow. Alpha's Call: how far your wolves hear it. */
    static final double PACK = 8, CALL = 24, PACK_SHARE = 0.1;
    static final float CLAW_DAMAGE = 5F, MEND = 2F;
    /** Shrug It Off: each second, two more seconds of a lasting harm wear off. */
    static final int SHRUG = 40;
    private static final String NIGHT_KEY = "exile_undying_night";

    private static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> WEREWOLVES =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                    net.minecraft.resources.ResourceLocation.parse("werewolves:werewolf"));

    private WerewolfPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WerewolfPerks::onHit);
        ServerPerkTicks.add(WerewolfPerks::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WerewolfPerks::onDeath);
        NeoForge.EVENT_BUS.addListener(WerewolfPerks::onTarget);
    }

    /** Claws, Pack Tactics, Alpha's Call: a beast's own blow. Before the beast's own damage share, which multiplies it. */
    private static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p || !Werewolf.beast(p)) return;
        if (p.getMainHandItem().isEmpty() && ExileSkills.has(p, CLAWS)) e.setAmount(e.getAmount() + CLAW_DAMAGE);
        if (!bite(p, e.getSource()) || e.getEntity() == p || SentinelPerks.ally(p, e.getEntity())
                || Servants.servantOf(e.getEntity(), p) || p.isAlliedTo(e.getEntity())) return;
        if (ExileSkills.has(p, PACK_TACTICS)) {
            int pack = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(PACK),
                    other -> fighting(p, other, e.getEntity())).size();
            if (pack > 0) e.setAmount(e.getAmount() * (float) (1 + PACK_SHARE * pack));
        }
        if (ExileSkills.has(p, ALPHAS_CALL) && e.getEntity() != p) {
            for (var w : p.level().getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class, p.getBoundingBox().inflate(CALL),
                    w -> w.isAlive() && w.isTame() && w.isOwnedBy(p) && w != e.getEntity())) {
                w.setOrderedToSit(false);
                w.setTarget(e.getEntity());
            }
        }
    }

    /** Werewolves exposes an actual bite type. In the native form crouch and strike unarmed to bite. */
    static boolean bite(ServerPlayer p, net.minecraft.world.damagesource.DamageSource source) {
        if (source.getDirectEntity() != p || !Werewolf.beast(p)) return false;
        return bite(source.typeHolder().unwrapKey().map(k -> k.location().toString().equals("werewolves:bite")).orElse(false),
                Forms.bridged(Werewolf.FORM), source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK),
                p.isShiftKeyDown(), p.getMainHandItem().isEmpty());
    }

    static boolean bite(boolean tagged, boolean bridged, boolean attack, boolean crouched, boolean empty) {
        return tagged || !bridged && attack && crouched && empty;
    }

    static boolean fighting(ServerPlayer p, LivingEntity other, LivingEntity foe) {
        if (other == p || other == foe || !other.isAlive() || other.distanceToSqr(p) > PACK * PACK) return false;
        if (other instanceof ServerPlayer q) {
            if (!Forms.has(q, Werewolf.FORM)) return false;
        } else if (!(other instanceof Wolf) && !other.getType().is(WEREWOLVES)) return false;
        if (other instanceof Mob mob && mob.getTarget() != null) return mob.getTarget() == foe;
        return other.getLastHurtMob() == foe && other.tickCount - other.getLastHurtMobTimestamp() < 100;
    }

    /** Shrug It Off and Moonlit Mending, once a second. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !NicheActs.real(p) || !Werewolf.beast(p)) return;
        if (ExileSkills.has(p, APEX)) {
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12),
                    m -> m.isAlive() && m.getTarget() == p)) retreat(m, p);
        }
        if (ExileSkills.has(p, SHRUG_OFF)) {
            List<MobEffectInstance> lasting = new ArrayList<>();
            for (MobEffectInstance fx : p.getActiveEffects()) if (shrugged(fx.getEffect())) lasting.add(fx);
            for (MobEffectInstance fx : lasting) {
                p.removeEffect(fx.getEffect());
                int left = fx.getDuration() - SHRUG;
                if (left > 0) p.addEffect(new MobEffectInstance(fx.getEffect(), left, fx.getAmplifier(), fx.isAmbient(), fx.isVisible(), fx.showIcon()));
            }
        }
        if (p.tickCount % 40 == 0 && p.getHealth() < p.getMaxHealth()
                && ExileSkills.has(p, MOONLIT_MENDING)
                && moonlit(com.cybersicilian.exile_core.sky.LocalSky.isNightAt(p.level(), p.blockPosition()),
                        p.level().getMoonBrightness(), p.level().isRainingAt(p.blockPosition()),
                        p.level().canSeeSky(BlockPos.containing(p.getX(), p.getEyeY(), p.getZ())))) {
            p.heal(MEND);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY(1.0), p.getZ(), 2, 0.3, 0.3, 0.3, 0.01);
        }
    }

    static boolean moonlit(boolean night, float brightness, boolean raining, boolean sky) {
        return night && brightness > 0 && !raining && sky;
    }

    /** Poison, and the Monster Expansion bleeding (any effect whose id ends in "bleeding"). */
    private static boolean shrugged(Holder<MobEffect> effect) {
        return effect.value() == MobEffects.POISON.value() || effect.unwrapKey().map(k -> k.location().getPath().endsWith("bleeding")).orElse(false);
    }

    /** Undying Beast. Before Last Legs' Not Today, so a beast keeps Not Today for its human days. */
    private static void onDeath(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !Werewolf.beast(p)
                || !ExileSkills.has(p, UNDYING_BEAST) || !RescuePolicy.available(e, p)) return;
        long night = p.level().getDayTime() / 24000L;
        var data = p.getPersistentData();
        if (data.contains(NIGHT_KEY) && data.getLong(NIGHT_KEY) == night) return;
        data.putLong(NIGHT_KEY, night);
        RescuePolicy.save(e, p, 1.0F, RescuePolicy.Source.BEAST);
        p.level().playSound(null, p.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    /** Apex: the lesser creature backs off rather than fight. */
    private static void onTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && e.getEntity() instanceof Mob m
                && ExileSkills.has(p, APEX) && Werewolf.beast(p) && retreat(m, p))
            e.setNewAboutToBeSetTarget(null);
    }

    private static boolean retreat(Mob m, ServerPlayer p) {
        if (m.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) return false;
        var skill = com.cybersicilian.exile.rules.Skill.byId("werewolf").orElse(null);
        if (skill == null || com.cybersicilian.exile_core.event.MobLevels.of(m, p, skill)
                >= com.cybersicilian.exile.rules.Scaling.levelOfSkill(ExileSkills.level(p, skill))) return false;
        if (m instanceof net.minecraft.world.entity.PathfinderMob walker) {
            var away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(walker, 12, 4, p.position());
            if (away != null) {
                if (m.getTarget() == p) m.setTarget(null);
                m.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
                return true;
            }
        }
        FeatKit.flee(m, p);
        return true;
    }
}
