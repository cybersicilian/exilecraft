package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.Houses;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Manners, good and bad (#2421):
 * <ul>
 *   <li><b>Carousing's Belch</b>: finishing a drink clears your nausea, and the chickens within 6 blocks run.</li>
 *   <li><b>Hats' Doff</b>: take your hat off with a boss within 16 blocks and it stops to look, three seconds (once a
 *       minute).</li>
 *   <li><b>Hosting's Doorbell</b>: when another player walks into your home, a bell rings for you wherever you are in
 *       its world.</li>
 *   <li><b>Construction's Creaky Boards</b>: the board floors of your home creak under any foot but yours: a creak
 *       only you hear, from where someone (or something) walks, wherever you are in its world.</li>
 * </ul>
 */
public final class MannersPerks {
    public static final String BELCH = "carousing.belch", DOFF = "hats.doff", DOORBELL = "hosting.doorbell",
            CREAKY = "construction.creaky_boards";
    static final double CHICKENS = 6, BOSS_RANGE = 16, CREAK_NEAR = 48;
    static final int LOOK = 60, DOFF_EVERY = 1200;

    /** Doorbell: for each host, who was inside their home at the last check. */
    private static final Map<UUID, Set<UUID>> INSIDE = new ConcurrentHashMap<>();
    /** Creaky Boards: for each host, where each walker last stood. */
    private static final Map<UUID, Map<UUID, BlockPos>> STEPS = new ConcurrentHashMap<>();

    private MannersPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MannersPerks::onDrink);
        NeoForge.EVENT_BUS.addListener(MannersPerks::onEquip);
        NeoForge.EVENT_BUS.addListener(MannersPerks::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            INSIDE.remove(e.getEntity().getUUID());
            STEPS.remove(e.getEntity().getUUID());
        });
    }

    /** Belch. */
    private static void onDrink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getItem().getUseAnimation() != UseAnim.DRINK || !NicheActs.real(p)
                || !ExileSkills.has(p, BELCH)) return;
        p.removeEffect(MobEffects.CONFUSION);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.0F, 0.7F);
        for (Chicken c : p.level().getEntitiesOfClass(Chicken.class, p.getBoundingBox().inflate(CHICKENS))) {
            var away = DefaultRandomPos.getPosAway(c, 10, 4, p.position());
            if (away != null) c.getNavigation().moveTo(away.x, away.y, away.z, 1.6);
        }
    }

    /** Doff: the hat comes off. */
    private static void onEquip(LivingEquipmentChangeEvent e) {
        if (e.getSlot() != EquipmentSlot.HEAD || e.getFrom().isEmpty() || !e.getTo().isEmpty()
                || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !ExileSkills.has(p, DOFF)) return;
        var bosses = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(BOSS_RANGE),
                m -> m.isAlive() && m.getType().is(Tags.EntityTypes.BOSSES) && m.hasLineOfSight(p));
        if (bosses.isEmpty() || !NicheActs.rationed(p, "doff", DOFF_EVERY)) return;
        for (Mob boss : bosses) {
            boss.getNavigation().stop();
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, LOOK, 9), p);
            boss.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, LOOK, 9), p);
            boss.getLookControl().setLookAt(p, 30F, 30F);
        }
    }

    /** Doorbell: a host's check, every two seconds; Creaky Boards, every second. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer host) || host.tickCount % 20 != 0 || !NicheActs.real(host) || !Houses.homeHere(host)) return;
        if (ExileSkills.has(host, CREAKY)) creak(host);
        if (host.tickCount % 40 != 0 || !ExileSkills.has(host, DOORBELL)) return;
        Set<UUID> was = INSIDE.computeIfAbsent(host.getUUID(), k -> ConcurrentHashMap.newKeySet());
        Set<UUID> now = ConcurrentHashMap.newKeySet();
        for (Player other : host.level().players()) {
            if (other == host || other.isSpectator() || !Houses.inHome(host, other.blockPosition())) continue;
            now.add(other.getUUID());
            if (!was.contains(other.getUUID())) {
                host.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
            }
        }
        INSIDE.put(host.getUUID(), now);
    }

    /** Creaky Boards: anyone else walking on boards inside the home (players anywhere in the world, creatures near). */
    private static void creak(ServerPlayer host) {
        Map<UUID, BlockPos> steps = STEPS.computeIfAbsent(host.getUUID(), k -> new ConcurrentHashMap<>());
        if (steps.size() > 256) steps.clear();
        List<LivingEntity> walkers = new ArrayList<>(host.level().players());
        walkers.addAll(host.level().getEntitiesOfClass(Mob.class, host.getBoundingBox().inflate(CREAK_NEAR)));
        for (LivingEntity w : walkers) {
            if (w == host || w.isSpectator() || !w.onGround()) continue;
            BlockPos under = w.getBlockPosBelowThatAffectsMyMovement();
            BlockPos was = steps.put(w.getUUID(), under.immutable());
            if (under.equals(was) || was == null) continue;
            if (!host.level().getBlockState(under).is(BlockTags.PLANKS) || !Houses.inHome(host, under)) continue;
            host.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.WOOD_STEP), SoundSource.BLOCKS,
                    w.getX(), w.getY(), w.getZ(), 0.7F, 0.6F, host.getRandom().nextLong()));
        }
    }
}
