package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks set off by how the body moves (#3461), read from {@link Stance}'s edges:
 * <ul>
 *   <li><b>Tuck</b> ({@code falling.tuck}): fall while crouched and the landing hurts less, but the legs take it
 *       (a short slow).</li>
 *   <li><b>Duck</b> ({@code dodging.duck}): crouch just before an arrow or bolt reaches you and it flies on.</li>
 *   <li><b>Set Your Feet</b> ({@code resilience.set_your_feet}): crouch just before a blow and it does not move you.</li>
 *   <li><b>Duck Dive</b> ({@code swimming.duck_dive}): crouch at the surface and you go straight down.</li>
 *   <li><b>Off the Blocks</b> ({@code sprinting.off_the_blocks}): stand from a crouch straight into a sprint and you
 *       are at full pace at once.</li>
 *   <li><b>Ground Tie</b> ({@code riding.ground_tie}): get off a mount by crouching and it stands where you left it
 *       until someone mounts it again.</li>
 *   <li><b>Flare Out</b> ({@code gliding.flare_out}): pull your nose up as a glide meets the ground or a wall and you
 *       land unhurt.</li>
 *   <li><b>Kick Over</b> ({@code vandalism.kick_over}): sprint into a flower pot, a lantern or a sign and it goes over.</li>
 *   <li><b>Slam the Door</b> ({@code running_away.slam_the_door}): run through an open wooden door and it shuts
 *       behind you.</li>
 * </ul>
 */
public final class StancePerks {
    public static final String TUCK = "falling.tuck", DUCK = "dodging.duck", SET_YOUR_FEET = "resilience.set_your_feet",
            DUCK_DIVE = "swimming.duck_dive", OFF_THE_BLOCKS = "sprinting.off_the_blocks",
            GROUND_TIE = "riding.ground_tie", FLARE_OUT = "gliding.flare_out", KICK_OVER = "vandalism.kick_over",
            SLAM_THE_DOOR = "running_away.slam_the_door";

    /** How long before the hit a crouch still counts as "just before" (half a second). */
    static final int JUST_BEFORE = 10;
    /** Tuck: the share of fall damage that still lands, and how long the legs are slow. */
    static final float TUCK_SHARE = 0.6f;
    static final int TUCK_LIMP = 100;
    /** Flare Out: the pitch (degrees, negative is up) that counts as pulling the nose up. */
    static final float FLARE_PITCH = -15f;
    /** Off the Blocks: how soon after standing the sprint must start, and how long the burst lasts. */
    static final int BLOCKS_GAP = 6, BLOCKS_BURST = 30;
    static final ResourceLocation GROUND_TIED = ResourceLocation.fromNamespaceAndPath("exile_core", "ground_tied");

    private StancePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(StancePerks::onFall);
        NeoForge.EVENT_BUS.addListener(StancePerks::onImpact);
        NeoForge.EVENT_BUS.addListener(StancePerks::onKnockBack);
        NeoForge.EVENT_BUS.addListener(StancePerks::onDamage);
        NeoForge.EVENT_BUS.addListener(StancePerks::onMount);
        NeoForge.EVENT_BUS.addListener(StancePerks::onTick);
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getDistance() <= 3.5f) return;
        if (p.isShiftKeyDown() && ExileSkills.has(p, TUCK)) {
            e.setDamageMultiplier(e.getDamageMultiplier() * TUCK_SHARE);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, TUCK_LIMP, 0, false, false, true));
            ExileXp.awardFirst(p, Skill.named("falling"), 4.0, "tuck");
        }
        if (p.getXRot() <= FLARE_PITCH && wasGliding(p) && ExileSkills.has(p, FLARE_OUT)) {
            e.setDamageMultiplier(0f);
            Cue.motes(p.serverLevel(), p.position(), ParticleTypes.CLOUD, 6, 0.4);
            ExileXp.awardFirst(p, Skill.named("gliding"), 4.0, "flare_out");
        }
    }

    /** Flare Out also takes the sting out of flying into a wall nose-up. */
    private static void onDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (e.getSource().is(DamageTypes.FLY_INTO_WALL) && p.getXRot() <= FLARE_PITCH && ExileSkills.has(p, FLARE_OUT)) {
            e.setCanceled(true);
        }
    }

    /** Whether the player is gliding or has just stopped (the landing tick clears the flag first). */
    private static boolean wasGliding(ServerPlayer p) {
        return p.isFallFlying() || p.getFallFlyingTicks() > 0;
    }

    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || !Stance.crouchedWithin(p, JUST_BEFORE) || !ExileSkills.has(p, DUCK)) return;
        if (e.getProjectile().getType().is(EntityTypeTags.IMPACT_PROJECTILES)
                || e.getProjectile() instanceof AbstractArrow) {
            e.setCanceled(true);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.3f, 1.8f);
            ExileXp.awardFirst(p, Skill.named("dodging"), 5.0, "duck");
        }
    }

    private static void onKnockBack(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && NicheActs.real(p) && Stance.crouchedWithin(p, JUST_BEFORE)
                && ExileSkills.has(p, SET_YOUR_FEET)) {
            e.setCanceled(true);
            ExileXp.awardFirst(p, Skill.named("resilience"), 4.0, "set_your_feet");
        }
    }

    /** Ground Tie: a crouched dismount pins the mount's pace to nothing; the next rider frees it. */
    private static void onMount(EntityMountEvent e) {
        if (!(e.getEntityBeingMounted() instanceof AbstractHorse horse) || horse.level().isClientSide()) return;
        AttributeInstance speed = horse.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (e.isMounting()) {
            speed.removeModifier(GROUND_TIED);
            return;
        }
        if (e.getEntityMounting() instanceof ServerPlayer p && NicheActs.real(p) && p.isShiftKeyDown()
                && ExileSkills.has(p, GROUND_TIE) && !speed.hasModifier(GROUND_TIED)) {
            speed.addPermanentModifier(new AttributeModifier(GROUND_TIED, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            horse.getNavigation().stop();
            ExileXp.awardFirst(p, Skill.named("riding"), 4.0, "ground_tie");
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        // Duck Dive: the crouch's first tick at the surface sends you down.
        if (p.isInWater() && !p.isUnderWater() && Stance.crouchedWithin(p, 0) && ExileSkills.has(p, DUCK_DIVE)) {
            p.setDeltaMovement(p.getDeltaMovement().multiply(0.2, 0, 0.2).add(0, -0.8, 0));
            p.hurtMarked = true;
            level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 0.5, p.getZ(), 10, 0.3, 0.1, 0.3, 0.05);
            ExileXp.awardFirst(p, Skill.named("swimming"), 3.0, "duck_dive");
        }
        // Off the Blocks: a sprint begun as you stand is at full pace from the first stride.
        if (Stance.sprintStartedNow(p) && Stance.stoodWithin(p, BLOCKS_GAP) && ExileSkills.has(p, OFF_THE_BLOCKS)) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, BLOCKS_BURST, 1, false, false, true));
            ExileXp.awardFirst(p, Skill.named("sprinting"), 3.0, "off_the_blocks");
        }
        if (!p.isSprinting() || p.tickCount % 2 != 0) return;
        Direction ahead = p.getDirection();
        BlockPos feet = p.blockPosition();
        if (ExileSkills.has(p, KICK_OVER)) kickOver(p, level, feet.relative(ahead));
        if (ExileSkills.has(p, SLAM_THE_DOOR)) slamBehind(p, level, feet, ahead.getOpposite());
    }

    /** Kick Over: a pot, a standing lantern or a standing sign in your path goes over and breaks. */
    private static void kickOver(ServerPlayer p, ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        boolean pot = s.getBlock() instanceof FlowerPotBlock;
        boolean lantern = s.getBlock() instanceof LanternBlock && !s.getValue(LanternBlock.HANGING);
        if (!pot && !lantern && !s.is(BlockTags.STANDING_SIGNS)) return;
        if (!level.mayInteract(p, pos)) return;
        level.destroyBlock(pos, true, p);
        ExileXp.awardFirst(p, Skill.named("vandalism"), 3.0, "kick_over:" + pos.asLong());
    }

    /** Slam the Door: the open wooden door you just ran through shuts with a bang. */
    private static void slamBehind(ServerPlayer p, ServerLevel level, BlockPos feet, Direction behind) {
        for (BlockPos pos : new BlockPos[] {feet.relative(behind), feet.relative(behind, 2)}) {
            BlockState s = level.getBlockState(pos);
            if (!(s.getBlock() instanceof DoorBlock door) || !s.is(BlockTags.WOODEN_DOORS) || !door.isOpen(s)) continue;
            if (p.getBoundingBox().intersects(new AABB(pos))) continue;
            door.setOpen(p, level, s, pos, false);
            level.playSound(null, pos, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1.0f, 0.7f);
            ExileXp.awardFirst(p, Skill.named("running_away"), 3.0, "slam_the_door");
            return;
        }
    }
}
