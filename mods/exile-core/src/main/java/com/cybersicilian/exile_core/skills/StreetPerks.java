package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Small everyday perks (#2421), each on one event:
 * <ul>
 *   <li><b>Swimming's Breaststroke</b>: while you're in the water, drowned, guardians and fish don't take you as a mark.</li>
 *   <li><b>Last Legs' Bad Omen</b>: a creature whose blow leaves you under a quarter health backs off a few blocks and
 *       drops you as its mark for a moment.</li>
 *   <li><b>Vandalism's Brick Through the Window</b>: a thrown egg or stone ({@code #exile_core:pebbles}) shatters the
 *       glass it hits, loudly, and the hostiles near come to look.</li>
 *   <li><b>Petting's Scritches</b>: an animal you pet with an empty hand heals a little (once a minute each) and purrs,
 *       pants or shows hearts.</li>
 * </ul>
 */
public final class StreetPerks {
    public static final String BREASTSTROKE = "swimming.breaststroke", BAD_OMEN = "last_legs.bad_omen",
            BRICK = "vandalism.brick_through_the_window", SCRITCHES = "petting.scritches";
    static final TagKey<Item> PEBBLES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "pebbles"));
    /** Bad Omen: the health share it watches for, and how far the creature backs off. */
    static final float LOW = 0.25F;
    static final double BACK_OFF = 6;
    /** Brick: how far the crash carries to hostiles. */
    static final double CRASH_REACH = 16;
    /** Scritches: health healed, and the gap between scritches for one animal (ticks), kept on the animal. */
    static final float SCRITCH_HEAL = 2.0F;
    static final long SCRITCH_GAP = 1200;
    static final String SCRITCHED = "exile_scritched";

    private StreetPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(StreetPerks::onTarget);
        NeoForge.EVENT_BUS.addListener(StreetPerks::onHurt);
        NeoForge.EVENT_BUS.addListener(StreetPerks::onImpact);
        NeoForge.EVENT_BUS.addListener(StreetPerks::onPet);
    }

    /** Breaststroke: water hunters pass over a swimmer. */
    private static void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !p.isInWater()) return;
        if ((e.getEntity() instanceof Drowned || e.getEntity() instanceof Guardian || e.getEntity() instanceof AbstractFish)
                && ExileSkills.has(p, BREASTSTROKE)) e.setCanceled(true);
    }

    /** Bad Omen: the striker that saw you live through a near-killing blow steps back. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.getHealth() >= p.getMaxHealth() * LOW) return;
        if (!(e.getSource().getEntity() instanceof Mob m) || m.getType().is(Tags.EntityTypes.BOSSES) || !ExileSkills.has(p, BAD_OMEN)) return;
        Vec3 away = m.position().subtract(p.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0E-4) away = new Vec3(1, 0, 0);
        Vec3 to = m.position().add(away.normalize().scale(BACK_OFF));
        m.setTarget(null);
        m.getNavigation().moveTo(to.x, to.y, to.z, 1.2);
    }

    /** Brick Through the Window: glass struck by a thrown egg or stone breaks, and hostiles come to the sound. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof BlockHitResult hit) || !(e.getProjectile().level() instanceof ServerLevel level)) return;
        if (!(e.getProjectile().getOwner() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        boolean thrown = e.getProjectile() instanceof ThrownEgg
                || e.getProjectile() instanceof ThrowableItemProjectile t && t.getItem().is(PEBBLES);
        BlockPos at = hit.getBlockPos();
        if (!thrown || !(level.getBlockState(at).is(Tags.Blocks.GLASS_BLOCKS) || level.getBlockState(at).is(Tags.Blocks.GLASS_PANES))
                || !ExileSkills.has(p, BRICK)) return;
        level.destroyBlock(at, false, p);
        level.playSound(null, at, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0F, 0.9F);
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(at).inflate(CRASH_REACH), m -> m instanceof Enemy && m.getTarget() == null))
            m.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1.0);
    }

    /** Scritches: an empty-handed pet heals the animal a little. */
    private static void onPet(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()) return;
        if (!(e.getTarget() instanceof Animal a) || !NicheActs.real(p) || !ExileSkills.has(p, SCRITCHES)) return;
        long now = p.level().getGameTime();
        if (now - a.getPersistentData().getLong(SCRITCHED) < SCRITCH_GAP) return;
        a.getPersistentData().putLong(SCRITCHED, now);
        a.heal(SCRITCH_HEAL);
        if (a instanceof Cat) p.level().playSound(null, a.blockPosition(), SoundEvents.CAT_PURR, SoundSource.NEUTRAL, 1.0F, 1.0F);
        else if (a instanceof Wolf) p.level().playSound(null, a.blockPosition(), SoundEvents.WOLF_PANT, SoundSource.NEUTRAL, 1.0F, 1.0F);
        if (p.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY(1.0), a.getZ(), 3, 0.3, 0.2, 0.3, 0);
    }
}
