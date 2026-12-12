package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Cybernetics' remaining perks (#1821; Signal Boost lives in {@link com.cybersicilian.exile_core.skills.NoticePerks}):
 * <ul>
 *   <li><b>Phantom Feel</b> ({@code cybernetics.phantom_feel}): when any implanted limb drops to 35% health or below
 *       (about to fail), you feel an immediate diegetic pulse and brief surge absorption.</li>
 *   <li><b>Interface</b> ({@code cybernetics.interface}): work a terminal, computer, monitor, or console by bare-hand
 *       neural touch (or sneak-touch from up to 8 blocks away), without a keyboard.</li>
 *   <li><b>Hardened</b> ({@code cybernetics.hardened}): lightning and electric shocks deal half damage and cannot
 *       knock your implants out (keeping full implant output for 10 seconds after a shock).</li>
 *   <li><b>Uplink</b> ({@code cybernetics.uplink}): allies with implants within 16 blocks see every hostile your head
 *       optic implant detects, walls or not.</li>
 * </ul>
 */
public final class CyberneticsPerks {
    public static final String PHANTOM_FEEL = "cybernetics.phantom_feel", INTERFACE = "cybernetics.interface",
            HARDENED = "cybernetics.hardened", UPLINK = "cybernetics.uplink";
    static final double UPLINK_REACH = 16.0, INTERFACE_REACH = 8.0, FAIL_THRESHOLD = 0.35;
    static final long HARDENED_SHIELD_TICKS = 200L;
    private static final Map<UUID, Long> HARDENED_UNTIL = new ConcurrentHashMap<>();

    private CyberneticsPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CyberneticsPerks::onTick);
        NeoForge.EVENT_BUS.addListener(CyberneticsPerks::onIncoming);
        NeoForge.EVENT_BUS.addListener(CyberneticsPerks::onTouchTerminal);
        NeoForge.EVENT_BUS.addListener(CyberneticsPerks::onRemoteInterface);
    }

    /** Whether {@code p}'s implants are currently shock-hardened against limb-damage attenuation. */
    public static boolean isHardenedShielded(ServerPlayer p) {
        Long until = HARDENED_UNTIL.get(p.getUUID());
        return until != null && p.level().getGameTime() <= until;
    }

    /** Hardened: halve lightning/electric shock damage and shield implants from power drop. */
    private static void onIncoming(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || Implants.count(p) <= 0
                || !ExileSkills.has(p, HARDENED)) return;
        if (!isElectric(e.getSource())) return;
        e.setAmount(e.getAmount() * 0.5F);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        HARDENED_UNTIL.put(p.getUUID(), p.level().getGameTime() + HARDENED_SHIELD_TICKS);
        Implants.used(p);
        Implants.apply(p);
        p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY(0.8), p.getZ(), 8, 0.3, 0.5, 0.3, 0.05);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    static boolean isElectric(DamageSource source) {
        if (source.is(DamageTypeTags.IS_LIGHTNING)) return true;
        String id = source.getMsgId().toLowerCase(Locale.ROOT);
        return id.contains("lightning") || id.contains("electric") || id.contains("shock")
                || id.contains("tesla") || id.contains("volt");
    }

    /** Phantom Feel (every 2s) and Uplink (every 1s). */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        if (p.tickCount % 40 == 7 && ExileSkills.has(p, PHANTOM_FEEL) && Implants.count(p) > 0) {
            checkFailingImplant(p);
        }
        if (p.tickCount % 20 == 9 && ExileSkills.has(p, UPLINK) && Implants.inHead(p)) {
            shareOptic(p);
        }
    }

    /** Phantom Feel: warn privately when an implanted limb is nearing failure, plus emergency surge cushion. */
    static boolean checkFailingImplant(ServerPlayer p) {
        BodyHealth body = ExileBody.health(p);
        boolean failing = false;
        if (body != null) {
            ImplantData d = Implants.data(p);
            for (BodyPart part : BodyPart.values()) {
                if (!d.loadout.at(part).isEmpty() && body.fraction(part) <= FAIL_THRESHOLD) {
                    failing = true;
                    break;
                }
            }
        }
        if (!failing && p.getHealth() / Math.max(1.0F, p.getMaxHealth()) <= FAIL_THRESHOLD) failing = true;
        if (!failing || !NicheActs.rationed(p, "phantom_feel", 100)) return false;
        p.serverLevel().sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true, p.getX(), p.getEyeY() - 0.2, p.getZ(),
                6, 0.25, 0.25, 0.25, 0.02);
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.6F, 0.55F);
        if (NicheActs.rationed(p, "phantom_feel_surge", 400)) {
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 80, 0, true, false));
        }
        return true;
    }

    /** Uplink: allies with implants within 16 blocks see the hostiles your head optic detects. */
    static int shareOptic(ServerPlayer p) {
        var allies = p.serverLevel().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(UPLINK_REACH),
                a -> a != p && a.isAlive() && Implants.count(a) > 0
                        && (Fellows.sameParty(p, a) || Fellows.housemate(p, Characters.id(a))));
        if (allies.isEmpty()) return 0;
        var foes = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(UPLINK_REACH),
                m -> m instanceof Enemy && m.isAlive() && m.distanceToSqr(p) <= UPLINK_REACH * UPLINK_REACH);
        if (foes.isEmpty()) return 0;
        int sent = 0;
        for (ServerPlayer ally : allies) {
            for (Mob m : foes) {
                p.serverLevel().sendParticles(ally, ParticleTypes.ELECTRIC_SPARK, true, m.getX(), m.getEyeY(), m.getZ(),
                        2, 0.15, 0.15, 0.15, 0);
                sent++;
            }
        }
        return sent;
    }

    /** Interface: bare-hand touch on a terminal or computer links directly via your implant. */
    private static void onTouchTerminal(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !p.getMainHandItem().isEmpty() || !NicheActs.real(p) || Implants.count(p) <= 0
                || !ExileSkills.has(p, INTERFACE)) return;
        BlockState state = p.level().getBlockState(e.getPos());
        if (!isTerminal(state)) return;
        Implants.used(p);
        p.serverLevel().sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true,
                e.getPos().getX() + 0.5, e.getPos().getY() + 0.6, e.getPos().getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.01);
        p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.7F);
    }

    /** Interface: sneak-use an empty hand in the air to open/touch a terminal within 8 blocks remotely. */
    private static void onRemoteInterface(PlayerInteractEvent.RightClickEmpty e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND
                || !p.isShiftKeyDown() || !NicheActs.real(p) || Implants.count(p) <= 0
                || !ExileSkills.has(p, INTERFACE)) return;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(INTERFACE_REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        BlockState state = p.level().getBlockState(pos);
        if (!isTerminal(state)) return;
        InteractionResult res = state.useWithoutItem(p.level(), p, hit);
        if (res.consumesAction()) {
            Implants.used(p);
            p.serverLevel().sendParticles(p, ParticleTypes.ELECTRIC_SPARK, true,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 5, 0.2, 0.2, 0.2, 0.02);
            p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.7F);
        }
    }

    public static boolean isTerminal(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String ns = id.getNamespace(), path = id.getPath();
        return ns.equals("computercraft") || path.contains("terminal") || path.contains("computer")
                || path.contains("monitor") || path.contains("console");
    }
}
