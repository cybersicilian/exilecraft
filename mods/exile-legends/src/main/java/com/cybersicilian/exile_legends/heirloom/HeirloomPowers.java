package com.cybersicilian.exile_legends.heirloom;

import com.cybersicilian.exile.rules.artifact.ArtifactCard;
import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.artifact.HeirloomPower;
import com.cybersicilian.exile_core.artefact.HeirloomData;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import static net.minecraft.world.effect.MobEffects.*;

/** A shared cooldown across hands and equipment. Crouch-use leaves native equipment actions available. */
final class HeirloomPowers {
    private HeirloomPowers() {}

    static void tooltip(ItemTooltipEvent event) {
        HeirloomData.read(event.getItemStack()).ifPresent(roll -> {
            var lines = event.getToolTip();
            String action = event.getItemStack().is(HeirloomInit.HEIRLOOM.get()) ? "Use" : "Sneak + use";
            lines.add(Component.literal(roll.power().title + " • " + action + " in air • 10s").withStyle(ChatFormatting.AQUA));
            for (String line : ArtifactCard.wrap(roll.power().effect, ArtifactCard.LORE_WIDTH))
                lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            roll.echo().ifPresent(text -> lines.add(Component.literal(text).withStyle(ChatFormatting.GOLD)));
            if (com.cybersicilian.exile_core.artefact.Artefacts.mark(event.getItemStack()).isPresent()) {
                lines.add(Component.literal("Unique • Bound permanently").withStyle(ChatFormatting.GOLD));
                return;
            }
            lines.add(Component.literal("Sneak-use on a bench, then add gear.").withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.literal("Binding consumes this heirloom.").withStyle(ChatFormatting.DARK_GRAY));
        });
    }

    static void use(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        var stack = event.getItemStack();
        if (player.isSpectator() || (!player.isShiftKeyDown() && !stack.is(HeirloomInit.HEIRLOOM.get()))) return;
        HeirloomData.read(stack).ifPresent(roll -> {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (player instanceof ServerPlayer server) activate(server, roll);
        });
    }

    static boolean activate(ServerPlayer player, HeirloomPower.Roll roll) {
        var cooldowns = player.getCooldowns();
        var token = HeirloomInit.HEIRLOOM.get();
        if (cooldowns.isOnCooldown(token)) return false;
        ServerLevel level = player.serverLevel();
        var nearby = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(9),
                e -> e.isAlive() && !e.isSpectator());
        List<LivingEntity> allies = nearby.stream().filter(e -> RegaliaVerbs.follows(e, player)).toList();
        List<LivingEntity> foes = nearby.stream().filter(e -> e instanceof Enemy && !player.isAlliedTo(e)).toList();
        Optional<LivingEntity> closest = foes.stream().min(Comparator.comparingDouble(e -> player.distanceToSqr(e)));
        switch (roll.power()) {
            case COMMAND -> RegaliaVerbs.command(level, player);
            case PURIFY -> RegaliaVerbs.purify(level, player);
            case HALLOW -> RegaliaVerbs.hallow(level, player);
            case STEADY -> RegaliaVerbs.steady(level, player);
            case RECALL -> RegaliaVerbs.recall(level, player);
            case RALLY -> RegaliaVerbs.rally(level, player);
            case RIPOSTE -> {
                foes.forEach(e -> grant(e, WEAKNESS, 6, 1));
                grant(player, DAMAGE_BOOST, 6, 0);
            }
            case SUNDER -> foes.stream().filter(e -> ahead(player, e)).forEach(e -> e.igniteForSeconds(5));
            case FEINT -> {
                forget(foes, player);
                grant(player, MOVEMENT_SPEED, 5, 2);
            }
            case CLEAVE -> foes.stream().filter(e -> ahead(player, e)).forEach(e -> {
                e.hurt(player.damageSources().playerAttack(player), 4);
                move(player, e, 1.1);
            });
            case WOODSMAN -> {
                player.removeEffect(DIG_SLOWDOWN);
                grant(player, DIG_SPEED, 8, 2);
            }
            case HOOK -> closest.ifPresent(e -> {
                move(player, e, -1.25);
                grant(e, MOVEMENT_SLOWDOWN, 4, 2);
            });
            case VISOR -> {
                grant(player, NIGHT_VISION, 30, 0);
                foes.forEach(e -> grant(e, GLOWING, 8, 0));
            }
            case BULWARK -> {
                grant(player, MOVEMENT_SLOWDOWN, 4, 3);
                grant(player, DAMAGE_RESISTANCE, 4, 2);
            }
            case DIVER -> {
                player.setAirSupply(player.getMaxAirSupply());
                grant(player, DOLPHINS_GRACE, 8, 0);
            }
            case LEAP -> jump(player, 3);
            case VEIL -> {
                forget(foes, player);
                grant(player, INVISIBILITY, 8, 0);
            }
            case PROSPECT -> {
                grant(player, DIG_SPEED, 8, 1);
                grant(player, LUCK, 8, 1);
            }
            case ANCHOR -> {
                player.removeEffect(LEVITATION);
                grant(player, SLOW_FALLING, 10, 0);
            }
            case ANTIDOTE -> {
                player.removeEffect(POISON);
                player.removeEffect(WITHER);
                grant(player, REGENERATION, 6, 1);
            }
            case COALS -> {
                player.clearFire();
                grant(player, FIRE_RESISTANCE, 8, 0);
            }
            case TRUCE -> {
                forget(foes, player);
                foes.forEach(e -> grant(e, WEAKNESS, 8, 2));
            }
            case KNEEL -> foes.forEach(e -> grant(e, MOVEMENT_SLOWDOWN, 5, 6));
            case TIDE -> allies.forEach(e -> {
                e.clearFire();
                grant(e, WATER_BREATHING, 20, 0);
            });
            case FEAST -> allies.forEach(e -> {
                if (e instanceof Player p) {
                    p.removeEffect(HUNGER);
                    p.getFoodData().eat(4, 0.4f);
                }
            });
            case PETRIFY -> foes.stream().filter(e -> ahead(player, e)).forEach(e -> {
                grant(e, MOVEMENT_SLOWDOWN, 4, 6);
                grant(e, WEAKNESS, 4, 2);
            });
            case EMBERS -> {
                foes.forEach(e -> e.igniteForSeconds(3));
                allies.forEach(e -> grant(e, FIRE_RESISTANCE, 8, 0));
            }
            case WIND -> allies.forEach(e -> jump(e, 1));
            case CHARGE -> allies.forEach(e -> {
                grant(e, MOVEMENT_SPEED, 7, 1);
                grant(e, DAMAGE_BOOST, 7, 0);
            });
            case NIGHT -> allies.forEach(e -> {
                e.removeEffect(BLINDNESS);
                e.removeEffect(DARKNESS);
                grant(e, NIGHT_VISION, 30, 0);
            });
            case SILENCE -> level.getEntitiesOfClass(AbstractArrow.class, player.getBoundingBox().inflate(12))
                    .forEach(a -> {
                        a.setDeltaMovement(Vec3.ZERO);
                        a.hurtMarked = true;
                    });
            case THUNDER -> foes.forEach(e -> move(player, e, 1.6));
            case DIRGE -> foes.forEach(e -> {
                grant(e, MOVEMENT_SLOWDOWN, 7, 2);
                grant(e, WEAKNESS, 7, 1);
                e.setTicksFrozen(Math.max(e.getTicksFrozen(), e.getTicksRequiredToFreeze()));
            });
        }
        roll.memory().ifPresent(deed -> {
            switch (deed) {
                case TREASURED -> grant(player, ABSORPTION, 8, 0);
                case WED -> allies.forEach(e -> e.heal(3));
                case WAR -> grant(player, DAMAGE_BOOST, 4, 1);
                case PLUNDERED -> closest.ifPresent(e -> e.hurt(player.damageSources().playerAttack(player), 3));
                case LOST -> foes.forEach(e -> grant(e, GLOWING, 6, 0));
                case STOLEN -> grant(player, INVISIBILITY, 5, 0);
                case RECOVERED -> player.heal(4);
            }
        });
        if (roll.power().form == ArtifactForm.INSTRUMENT && roll.power() != HeirloomPower.RALLY) {
            level.playSound(null, player.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS,
                    0.8f, roll.power() == HeirloomPower.DIRGE ? 0.55f : 1.4f);
        }
        cooldowns.addCooldown(token, RegaliaVerbs.COOLDOWN_TICKS);
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1, player.getZ(), 18, 1, 1, 1, 0.2);
        Cue.done(level, player.blockPosition());
        return true;
    }

    private static boolean ahead(Player player, LivingEntity e) {
        return player.hasLineOfSight(e) && player.getLookAngle().dot(e.position().subtract(player.position()).normalize()) > 0.4;
    }

    private static void forget(List<LivingEntity> foes, Player player) {
        for (LivingEntity e : foes) if (e instanceof Mob mob && mob.getTarget() == player) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
    }

    private static void jump(LivingEntity e, int amplifier) {
        grant(e, JUMP, 6, amplifier);
        grant(e, SLOW_FALLING, 10, 0);
    }

    private static void move(Player player, LivingEntity e, double strength) {
        Vec3 direction = e.position().subtract(player.position()).normalize().scale(strength);
        e.push(direction.x, 0.35, direction.z);
    }

    private static void grant(LivingEntity e, Holder<MobEffect> effect, int seconds, int amplifier) {
        e.addEffect(new MobEffectInstance(effect, seconds * 20, amplifier));
    }
}
