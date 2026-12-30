package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Field perks (#2421), out among animals, piglins, snow and fields:
 * <ul>
 *   <li><b>Bartering's Hoglin Calm</b>: trading partners keep nearby hoglins off you.</li>
 *   <li><b>Bartering's Brute Respect</b>: brutes let you pass through a bastion you have traded with.</li>
 *   <li><b>Rustling's Hide in the Herd</b>: crouched among animals (three or more within 4 blocks), nothing takes you
 *       as its mark.</li>
 *   <li><b>Rustling's Hush</b>: an animal on your lead makes no noise.</li>
 *   <li><b>Clumsiness's Disaster Magnet</b>: harm you do yourself is shared, in full, by every foe within 4 blocks.</li>
 *   <li><b>Clumsiness's Trip</b>: sprint into a foe and you both go down: it slowed hard for two seconds, you for one
 *       (once every five seconds; not a boss).</li>
 *   <li><b>Skating's Packed Snow</b>: snow blocks you sprint over pack into ice.</li>
 *   <li><b>Hydrology's Dew Trap</b>: at dawn, every cauldron under open sky within 16 blocks of you gathers a level of
 *       water, even in a dry place.</li>
 * </ul>
 */
public final class FieldPerks {
    public static final String HOGLIN_CALM = "bartering.hoglin_calm", BRUTE_RESPECT = "bartering.brute_respect",
            HERD = "rustling.hide_in_the_herd", HUSH = "rustling.hush", MAGNET = "clumsiness.disaster_magnet", TRIP = "clumsiness.trip",
            PACKED_SNOW = "skating.packed_snow", DEW_TRAP = "hydrology.dew_trap";
    static final double HERD_REACH = 4, MAGNET_REACH = 4, TRIP_REACH = 0.9;
    static final int HERD_SIZE = 3, TRIP_EVERY = 100, DEW_REACH = 16;
    static final long DAY = 24000L;
    private static final String HUSHED = "exile_hushed_by";
    /** Disaster Magnet's own share, so it never shares again. */
    private static boolean sharing;
    /** Dew Trap: the day each player last saw dawn. */
    private static final Map<ServerPlayer, Long> DAWN = new WeakHashMap<>();

    private FieldPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FieldPerks::onTarget);
        NeoForge.EVENT_BUS.addListener(FieldPerks::onHurt);
        NeoForge.EVENT_BUS.addListener(FieldPerks::onTick);
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static String bastion(Entity e) {
        if (!(e.level() instanceof net.minecraft.server.level.ServerLevel level)) return null;
        var registry = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var structure = registry.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace("bastion_remnant"));
        if (structure == null) return null;
        var start = level.structureManager().getStructureAt(e.blockPosition(), structure);
        if (!start.isValid()) return null;
        return "bastion:" + level.dimension().location() + ":" + start.getChunkPos().toLong();
    }

    public static void bartered(ServerPlayer p, net.minecraft.world.entity.monster.piglin.Piglin keeper) {
        PerkAction.state(keeper).putBoolean("partner:" + com.cybersicilian.exile_core.character.Characters.id(p), true);
        String key = bastion(keeper);
        if (key != null) PerkAction.state(p).putBoolean(key, true);
    }

    private static boolean respected(ServerPlayer p, Entity guard) {
        String key = bastion(guard);
        return key != null && PerkAction.state(p).getBoolean(key);
    }

    private static boolean protectedHerd(ServerPlayer p, Hoglin hog) {
        String partner = "partner:" + com.cybersicilian.exile_core.character.Characters.id(p);
        return !hog.level().getEntitiesOfClass(net.minecraft.world.entity.monster.piglin.Piglin.class,
                hog.getBoundingBox().inflate(16), keeper -> keeper.isAlive() && keeper.distanceToSqr(hog) <= 256
                        && keeper.getTarget() != p && keeper.getPersistentData().getCompound("exile_actions").getBoolean(partner)).isEmpty();
    }

    private static void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || e.getEntity().getType().is(Tags.EntityTypes.BOSSES)) return;
        LivingEntity mob = e.getEntity();
        boolean calm = mob instanceof Hoglin hog && has(p, HOGLIN_CALM) && protectedHerd(p, hog)
                || mob instanceof PiglinBrute && has(p, BRUTE_RESPECT) && respected(p, mob)
                || p.isCrouching() && has(p, HERD) && p.level().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(HERD_REACH)).size() >= HERD_SIZE;
        if (calm) e.setCanceled(true);
    }

    /** Disaster Magnet. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (sharing || e.getNewDamage() <= 0 || !(e.getEntity() instanceof ServerPlayer p)
                || !has(p, MAGNET) || !MishapPerks.isMishap(e.getSource(), p)) return;
        sharing = true;
        try {
            for (Mob m : PerkAction.near(p, Mob.class, MAGNET_REACH)) {
                if (MishapPerks.foe(p, m)) m.hurt(e.getSource(), e.getNewDamage());
            }
        } finally {
            sharing = false;
        }
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level().isClientSide() || !NicheActs.real(p)) return;
        if (p.isSprinting() && p.tickCount % 2 == 0) {
            if (ExileSkills.has(p, TRIP)) trip(p);
            if (ExileSkills.has(p, PACKED_SNOW)) {
                BlockPos under = p.getBlockPosBelowThatAffectsMyMovement();
                if (p.level().getBlockState(under).is(Blocks.SNOW_BLOCK)) p.level().setBlockAndUpdate(under, Blocks.ICE.defaultBlockState());
            }
        }
        if (p.tickCount % 20 != 0) return;
        if (ExileSkills.has(p, HUSH)) hush(p);
        long day = p.level().getDayTime() / DAY;
        Long seen = DAWN.put(p, day);
        if (seen != null && day > seen && ExileSkills.has(p, DEW_TRAP)) dew(p);
    }

    private static void trip(ServerPlayer p) {
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TRIP_REACH),
                m -> m instanceof Enemy && m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES))) {
            Vec3 to = m.position().subtract(p.position()).multiply(1, 0, 1);
            if (!MishapPerks.foe(p, m) || to.lengthSqr() < 1e-4 || to.normalize().dot(look) < 0.5 || !NicheActs.rationed(p, "trip", TRIP_EVERY)) continue;
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 6), p);
            Knockdown.topple(m,40);
            Knockdown.topple(p,20);
            m.knockback(0.6, -look.x, -look.z);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3));
            p.setSprinting(false);
            p.level().playSound(null, m.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 0.8F);
            return;
        }
    }

    /** Hush: the animals on your lead go quiet, and speak again once they're off it. */
    private static void hush(ServerPlayer p) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12), m -> m.isLeashed() || m.getPersistentData().hasUUID(HUSHED))) {
            boolean onMine = m.isLeashed() && m.getLeashHolder() == p;
            var d = m.getPersistentData();
            if (onMine && !m.isSilent()) {
                m.setSilent(true);
                d.putUUID(HUSHED, p.getUUID());
            } else if (!onMine && d.hasUUID(HUSHED) && d.getUUID(HUSHED).equals(p.getUUID())) {
                m.setSilent(false);
                d.remove(HUSHED);
            }
        }
    }

    /** Dew Trap: the night's dew, at dawn. */
    private static void dew(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) return;
        BlockPos at = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-DEW_REACH, -4, -DEW_REACH), at.offset(DEW_REACH, 4, DEW_REACH))) {
            BlockState s = level.getBlockState(q);
            if (!s.is(Blocks.CAULDRON) && !s.is(Blocks.WATER_CAULDRON) || !level.canSeeSky(q.above())) continue;
            if (s.is(Blocks.CAULDRON)) {
                level.setBlockAndUpdate(q, Blocks.WATER_CAULDRON.defaultBlockState());
            } else if (s.is(Blocks.WATER_CAULDRON) && s.getValue(LayeredCauldronBlock.LEVEL) < LayeredCauldronBlock.MAX_FILL_LEVEL) {
                level.setBlockAndUpdate(q, s.setValue(LayeredCauldronBlock.LEVEL, s.getValue(LayeredCauldronBlock.LEVEL) + 1));
            }
        }
    }
}
