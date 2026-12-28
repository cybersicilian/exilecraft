package com.cybersicilian.exile_legends.heirloom;

import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.delve.DelveGoods;
import com.cybersicilian.exile_legends.realm.RealmData;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Active verbs for found Regalia heirlooms ({@code exile_legends:heirloom}, #3287, part of #1425). Each of the six
 * regalia forms carries its own diegetic verb ({@link ArtifactForm.Verb}) with no chat or action-bar text:
 *
 * <ul>
 *   <li>{@code command} (Crown): nearby villagers, golems and allies answer the bearer's summons with Resistance I and
 *       Speed I while nearby foes stagger (Slowness I).</li>
 *   <li>{@code purify} (Chalice): strips harmful status effects from the bearer and nearby allies, restoring a draught
 *       of vitality.</li>
 *   <li>{@code hallow} (Idol): sanctifies the room — burns and weakens nearby undead and grants nearby allies brief
 *       Regeneration I.</li>
 *   <li>{@code steady} (Banner): rallies nearby players and allied levies with Resistance I and Absorption while
 *       clearing Slowness and Weakness.</li>
 *   <li>{@code recall} (Book): read aloud in a ruin, illuminates nearby inhabitants ({@link MobEffects#GLOWING}) and
 *       records the nearest ledger site in the Chronicle.</li>
 *   <li>{@code rally} (Horn): sounds a call that draws nearby tamed beasts, villagers and golems toward the bearer
 *       with Speed II and Regeneration I.</li>
 * </ul>
 */
public final class RegaliaVerbs {
    public static final int COOLDOWN_TICKS = 200;

    private RegaliaVerbs() {}

    /** Returns the regalia verb id stamped on {@code stack}, if any. */
    public static Optional<String> verbOf(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String verb = tag.getString(DelveGoods.HEIRLOOM_VERB);
        if (!verb.isBlank()) return Optional.of(verb);
        String form = tag.getString(DelveGoods.HEIRLOOM_FORM);
        if (!form.isBlank()) {
            try {
                ArtifactForm af = ArtifactForm.valueOf(form);
                if (af.kind == ArtifactForm.Kind.REGALIA) return Optional.of(af.verb.id());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return Optional.empty();
    }

    /** Stamps a regalia verb onto {@code stack} (used by DelveGoods and tests). */
    public static void stampVerb(ItemStack stack, ArtifactForm form) {
        if (stack.isEmpty() || form == null) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(DelveGoods.HEIRLOOM_FORM, form.name());
            if (form.kind == ArtifactForm.Kind.REGALIA) {
                tag.putString(DelveGoods.HEIRLOOM_VERB, form.verb.id());
            }
        });
    }

    /** Executes the regalia's verb on the server; returns true when a verb fired. */
    public static boolean activate(ServerLevel level, ServerPlayer player, ItemStack stack) {
        var power = com.cybersicilian.exile_core.artefact.HeirloomData.read(stack);
        if (power.isPresent()) return HeirloomPowers.activate(player, power.get());
        Optional<String> found = verbOf(stack);
        if (found.isEmpty()) return false;
        String verb = found.get();
        boolean ok = switch (verb) {
            case "command" -> command(level, player);
            case "purify" -> purify(level, player);
            case "hallow" -> hallow(level, player);
            case "steady" -> steady(level, player);
            case "recall" -> recall(level, player);
            case "rally" -> rally(level, player);
            default -> false;
        };
        if (ok) {
            player.getCooldowns().addCooldown(stack.getItem(), COOLDOWN_TICKS);
            Cue.done(level, player.blockPosition());
        }
        return ok;
    }

    /**
     * Who answers a regalia's bearer: the bearer, other players, the pack's townspeople, and tamed beasts. Commons
     * turns every villager and village golem into a {@link TownspersonEntity} as it joins the world
     * ({@code VillagerConversion}), so a rule that named only vanilla's villagers and golems reached nobody in a town
     * (2026-12-14); those two stay named for a pack that keeps them.
     */
    static boolean follows(LivingEntity e, ServerPlayer bearer) {
        return e == bearer || e instanceof Player || e instanceof TownspersonEntity || e instanceof AbstractVillager
                || e instanceof IronGolem || (e instanceof TamableAnimal t && t.isTame());
    }

    /** Crown ({@code command}): nearby vassals/allies gain Resistance + Speed and rally; foes briefly stagger. */
    static boolean command(ServerLevel level, ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(16.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            if (follows(e, player)) {
                e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 400, 0));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400, 0));
                if (e instanceof Mob mob && e != player) {
                    mob.getNavigation().moveTo(player, 1.1);
                }
            } else if (e instanceof Enemy) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.9f, 1.15f);
        ringParticles(level, player.position(), ParticleTypes.END_ROD, 16, 2.2);
        return true;
    }

    /** Chalice ({@code purify}): cleanses harmful effects from bearer and nearby allies and restores health. */
    static boolean purify(ServerLevel level, ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(6.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            if (e instanceof Enemy) continue;
            if (follows(e, player)) {
                List<MobEffectInstance> harmful = new ArrayList<>();
                for (MobEffectInstance inst : e.getActiveEffects()) {
                    if (!inst.getEffect().value().isBeneficial()) harmful.add(inst);
                }
                for (MobEffectInstance bad : harmful) {
                    e.removeEffect(bad.getEffect());
                }
                e.heal(4.0f);
                e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.8f, 1.3f);
        ringParticles(level, player.position(), ParticleTypes.HAPPY_VILLAGER, 14, 1.6);
        return true;
    }

    /** Idol ({@code hallow}): hallows the hall — sears and weakens undead, grants allies Regeneration. */
    static boolean hallow(ServerLevel level, ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(12.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            if (e.getType().is(EntityTypeTags.UNDEAD)) {
                e.igniteForSeconds(4.0f);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
                Vec3 push = e.position().subtract(player.position()).normalize().scale(0.5);
                e.push(push.x, 0.25, push.z);
            } else if (!(e instanceof Enemy)) {
                e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.85f);
        ringParticles(level, player.position(), ParticleTypes.SOUL_FIRE_FLAME, 18, 2.5);
        return true;
    }

    /** Banner ({@code steady}): steadies nearby levies — Resistance I, Absorption, strips Slowness and Weakness. */
    static boolean steady(ServerLevel level, ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(16.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            if (e instanceof Enemy) continue;
            if (follows(e, player)) {
                e.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                e.removeEffect(MobEffects.WEAKNESS);
                e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300, 0));
                e.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 0));
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9f, 0.9f);
        ringParticles(level, player.position(), ParticleTypes.CRIT, 16, 2.0);
        return true;
    }

    /** Book ({@code recall}): reveals nearby mobs/spirits with Glowing and records the nearest ruin site in the Chronicle. */
    static boolean recall(ServerLevel level, ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(24.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player && e.isAlive())) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
        }
        BlockPos at = player.blockPosition();
        Site nearest = null;
        double bestDist = Double.MAX_VALUE;
        for (Site site : RealmData.sites(level.getServer())) {
            Optional<LandSurvey.Spot> spot = RealmData.spot(level.getServer(), site);
            if (spot.isEmpty()) continue;
            double dx = spot.get().x() - at.getX();
            double dz = spot.get().z() - at.getZ();
            double d2 = dx * dx + dz * dz;
            if (d2 < bestDist) {
                bestDist = d2;
                nearest = site;
            }
        }
        if (nearest != null) {
            Site found = nearest;
            String line = RealmData.siteAccount(level.getServer(), found.id().v())
                    .map(acc -> "Recalled the ruins of " + acc.name() + ".")
                    .orElse("Recalled an ancient ruin of the realm.");
            long day = level.getDayTime() / 24000L;
            ChronicleData.recordOn(level.getServer(), day, "heirloom.recall",
                    Level.OVERWORLD.location().toString(), at, Map.of("line", line), List.of(player.getUUID()), false);
        }
        level.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.95f);
        ringParticles(level, player.position(), ParticleTypes.ENCHANT, 20, 1.8);
        return true;
    }

    /** Horn ({@code rally}): calls nearby tamed beasts, villagers and golems to the bearer with Speed II and Regeneration. */
    static boolean rally(ServerLevel level, ServerPlayer player) {
        AABB area = player.getBoundingBox().inflate(32.0);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            if (e instanceof Enemy) continue;
            if (follows(e, player)) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 240, 1));
                e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0));
                if (e instanceof Mob mob && e != player) {
                    mob.getNavigation().moveTo(player, 1.25);
                }
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.8f, 1.1f);
        ringParticles(level, player.position(), ParticleTypes.NOTE, 16, 2.4);
        return true;
    }

    private static void ringParticles(ServerLevel level, Vec3 center,
                                      net.minecraft.core.particles.ParticleOptions particle, int count, double radius) {
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            level.sendParticles(particle, x, center.y + 1.0, z, 1, 0.05, 0.1, 0.05, 0.01);
        }
    }
}
