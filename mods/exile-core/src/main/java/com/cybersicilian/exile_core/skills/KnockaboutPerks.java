package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd knocks (#2421):
 * <ul>
 *   <li><b>Lich's Drain</b>: a spell (magic damage) that hurts a living foe mends you by a quarter of the harm. The
 *       undead give nothing back.</li>
 *   <li><b>Digging's Mole</b>: at a sprint, dirt and sand break four times as fast.</li>
 *   <li><b>Cursed's Hexed Ground</b>: stand still two seconds and the block under you is hexed (one at a time); a foe
 *       that steps on it stumbles, slowed and weakened.</li>
 *   <li><b>Improvised Armour's Clang</b>: a small foe (under 1.2 blocks tall) that hits your junk armour is stunned by
 *       the noise for a second.</li>
 * </ul>
 */
public final class KnockaboutPerks {
    public static final String DRAIN = "lich.drain", MOLE = "digging.mole", HEXED_GROUND = "cursed.hexed_ground",
            CLANG = "improvised_armour.clang";
    static final float DRAIN_SHARE = 0.25F, MOLE_SPEED = 4F;
    static final double SMALL = 1.2, HEX_REACH = 32;
    static final int HEX_STILL = 40, STUMBLE = 40, STUN = 20;

    /** A hexed block: its dimension and place. */
    private record Hex(ResourceKey<Level> dim, BlockPos pos, net.minecraft.world.level.block.Block block) {}

    private static final Map<UUID, Hex> HEXES = new ConcurrentHashMap<>();

    private KnockaboutPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(KnockaboutPerks::onHit);
        NeoForge.EVENT_BUS.addListener(KnockaboutPerks::onBreakSpeed);
        ServerPerkTicks.add(KnockaboutPerks::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, KnockaboutPerks::onTaken);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> HEXES.remove(e.getEntity().getUUID()));
    }

    /** Drain. */
    private static void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || e.getNewDamage() <= 0
                || !e.getSource().is(Tags.DamageTypes.IS_MAGIC) || e.getEntity().getType().is(EntityTypeTags.UNDEAD)
                || !NicheActs.real(p) || !ExileSkills.has(p, DRAIN)) return;
        p.heal(e.getNewDamage() * DRAIN_SHARE);
    }

    /** Mole. The server decides the break. */
    private static void onBreakSpeed(PlayerEvent.BreakSpeed e) {
        BlockState state = e.getState();
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isSprinting() || !(state.is(BlockTags.DIRT) || state.is(BlockTags.SAND))
                || !ExileSkills.has(p, MOLE)) return;
        e.setNewSpeed(e.getNewSpeed() * MOLE_SPEED);
    }

    /** Hexed Ground: lay the hex once you've stood still, and trip whatever walks onto it. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0 || !NicheActs.real(p)) return;
        if (!ExileSkills.has(p, HEXED_GROUND)) {
            HEXES.remove(p.getUUID());
            return;
        }
        if (StillnessPerks.stillTicks(p) >= HEX_STILL && p.onGround()) {
            var at=p.getOnPos();
            Hex laid = new Hex(p.level().dimension(), at, p.level().getBlockState(at).getBlock());
            if (!laid.equals(HEXES.put(p.getUUID(), laid))) {
                p.serverLevel().sendParticles(ParticleTypes.WITCH, p.getX(), p.getY() + 0.1, p.getZ(), 8, 0.3, 0.05, 0.3, 0);
            }
        }
        Hex hex = HEXES.get(p.getUUID());
        if (hex == null || hex.dim() != p.level().dimension() || !hex.pos().closerToCenterThan(p.position(), HEX_REACH)) return;
        if (!p.level().hasChunkAt(hex.pos()) || !p.level().getBlockState(hex.pos()).is(hex.block())) {
            HEXES.remove(p.getUUID());
            return;
        }
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, new AABB(hex.pos()).expandTowards(0,1,0),
                m -> m instanceof Enemy && m.isAlive() && m.onGround() && m.getOnPos().equals(hex.pos())
                        && !m.isAlliedTo(p) && !m.getType().is(Tags.EntityTypes.BOSSES))) {
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STUMBLE, 3), p);
            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STUMBLE, 0), p);
        }
    }

    /** Clang. */
    private static void onTaken(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getDirectEntity() instanceof Mob foe)
                || foe.getBbHeight() >= SMALL || foe.getType().is(Tags.EntityTypes.BOSSES) || !NicheActs.real(p)
                || !NicheActs.wears(p, NicheActs.JUNK) || !ExileSkills.has(p, CLANG)) return;
        stun(foe, p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    private static void stun(Mob foe, LivingEntity by) {
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STUN, 9), by);
        foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STUN, 2), by);
        foe.getNavigation().stop();
    }
}
