package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Warding's wards on a doorway (#2421). To ward one, sneak and use an empty hand on a door (one ward each; a new one
 * moves it).
 * <ul>
 *   <li><b>Threshold</b>: while you stay within {@link #HOLD} blocks of it, no hostile passes the doorway: any that
 *       comes within {@link #BAR} blocks of it is thrown back.</li>
 *   <li><b>Warded Rest</b>: for a day the ward also keeps the room behind it: an ally of yours (or you) who sleeps the
 *       night within {@link #ROOM} blocks of the door wakes with their worst injury healed.</li>
 * </ul>
 */
public final class WardThreshold {
    public static final String THRESHOLD = "warding.threshold", WARDED_REST = "warding.warded_rest";
    static final double HOLD = 8, BAR = 1.8, ROOM = 12, THROW = 0.6;
    static final int DAY = 24000, EVERY = 2, FULL_SLEEP = 100;

    /** A ward: its door's lower half, its level, when it was set, and whether the warder still holds it. */
    record Ward(ResourceKey<Level> level, BlockPos door, long set, boolean held) {}

    private static final Map<UUID, Ward> WARDS = new ConcurrentHashMap<>();

    private WardThreshold() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WardThreshold::onUse);
        NeoForge.EVENT_BUS.addListener(WardThreshold::onTick);
        NeoForge.EVENT_BUS.addListener(WardThreshold::onWake);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> WARDS.remove(e.getEntity().getUUID()));
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !p.getMainHandItem().isEmpty() || !NicheActs.real(p)) return;
        BlockState s = p.level().getBlockState(e.getPos());
        if (!s.is(BlockTags.DOORS) || !(ExileSkills.has(p, THRESHOLD) || ExileSkills.has(p, WARDED_REST))) return;
        BlockPos door = s.hasProperty(DoorBlock.HALF) && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? e.getPos().below() : e.getPos().immutable();
        WARDS.put(p.getUUID(), new Ward(p.level().dimension(), door, p.level().getGameTime(), ExileSkills.has(p, THRESHOLD)));
        p.serverLevel().sendParticles(ParticleTypes.ENCHANT, door.getX() + 0.5, door.getY() + 1, door.getZ() + 0.5, 30, 0.3, 0.8, 0.3, 0.5);
        p.level().playSound(null, door, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.2F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Threshold: held wards bar their doorway; a warder who walks off lets it go. */
    private static void onTick(ServerTickEvent.Post e) {
        if (WARDS.isEmpty() || e.getServer().getTickCount() % EVERY != 0) return;
        for (Iterator<Map.Entry<UUID, Ward>> it = WARDS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Ward> entry = it.next();
            Ward w = entry.getValue();
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(entry.getKey());
            ServerLevel level = e.getServer().getLevel(w.level());
            if (p == null || level == null || level.getGameTime() - w.set() > DAY) {
                it.remove();
                continue;
            }
            if (!w.held()) continue;
            Vec3 c = Vec3.atBottomCenterOf(w.door());
            if (!p.isAlive() || p.level() != level || p.position().distanceToSqr(c) > HOLD * HOLD || !level.getBlockState(w.door()).is(BlockTags.DOORS)
                    || !ExileSkills.has(p, THRESHOLD)) {
                entry.setValue(new Ward(w.level(), w.door(), w.set(), false));
                continue;
            }
            for (Mob m : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(w.door()).inflate(BAR), m -> m.isAlive() && m instanceof Enemy)) {
                Vec3 away = m.position().subtract(c).multiply(1, 0, 1);
                if (away.lengthSqr() < 1.0E-4) away = p.position().subtract(c).multiply(-1, 0, -1);
                away = away.normalize().scale(THROW);
                m.setDeltaMovement(away.x, Math.max(m.getDeltaMovement().y, 0.1), away.z);
                m.hurtMarked = true;
                m.getNavigation().stop();
                level.sendParticles(ParticleTypes.ENCHANT, m.getX(), m.getY(0.5), m.getZ(), 4, 0.2, 0.3, 0.2, 0.3);
            }
        }
    }

    /** Warded Rest: a full night's sleep in a warded room heals the sleeper's worst injury. */
    private static void onWake(PlayerWakeUpEvent e) {
        if (e.wakeImmediately() || !(e.getEntity() instanceof ServerPlayer sleeper) || sleeper.getSleepTimer() < FULL_SLEEP) return;
        long now = sleeper.level().getGameTime();
        for (Map.Entry<UUID, Ward> entry : WARDS.entrySet()) {
            Ward w = entry.getValue();
            if (!w.level().equals(sleeper.level().dimension()) || now - w.set() > DAY
                    || sleeper.position().distanceToSqr(Vec3.atBottomCenterOf(w.door())) > ROOM * ROOM) continue;
            ServerPlayer warder = sleeper.getServer().getPlayerList().getPlayer(entry.getKey());
            if (warder == null || (warder != sleeper && !SentinelPerks.ally(warder, sleeper)) || !ExileSkills.has(warder, WARDED_REST)) continue;
            heal(sleeper);
            return;
        }
    }

    /** The sleeper's most hurt part healed in full (their health topped up by a heart's worth without part health). */
    static void heal(ServerPlayer p) {
        BodyHealth body = ExileBody.health(p);
        if (body == null) {
            p.heal(2);
            return;
        }
        Optional<BodyPart> worst = Treatments.target(Treatments.Treatment.FLASK, body, ExileBody.data(p).wounds());
        if (worst.isEmpty()) return;
        BodyPart part = worst.get();
        ExileBody.treat(p, Treatments.Treatment.FLASK, part, body.max(part) - body.health(part));
        p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY(1.0), p.getZ(), 3, 0.3, 0.2, 0.3, 0);
    }
}
