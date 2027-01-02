package com.cybersicilian.exile_tinkers.infinity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class InfinityCombat {
    private record Moment(ServerLevel level, long tick, Vec3 position, float health) {}
    private record Echo(ServerLevel level, UUID player, long due, Vec3 origin, Vec3 strike, float damage) {}
    private static final Map<ServerPlayer, ArrayDeque<Moment>> HISTORY = new WeakHashMap<>();
    private static final List<Echo> ECHOES = new ArrayList<>();
    private static final String COOLDOWN = "exileReversalReady";
    private static boolean replaying;

    private InfinityCombat() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(InfinityCombat::remember);
        NeoForge.EVENT_BUS.addListener(InfinityCombat::attack);
        NeoForge.EVENT_BUS.addListener(InfinityCombat::replay);
    }

    private static void remember(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!player.isAlive() || player.isPassenger() || player.isSpectator()) {
            HISTORY.remove(player);
            return;
        }
        var level = player.serverLevel();
        var history = HISTORY.computeIfAbsent(player, ignored -> new ArrayDeque<>());
        long now = level.getGameTime();
        if (!history.isEmpty() && (history.getLast().level() != level || history.getLast().tick() != now - 1))
            history.clear();
        history.addLast(new Moment(level, now, player.position(), player.getHealth()));
        while (history.size() > 201) history.removeFirst();
    }

    static void rewind(ServerPlayer player) {
        var history = HISTORY.get(player);
        var level = player.serverLevel();
        long now = level.getGameTime();
        if (history == null || player.getPersistentData().getLong(COOLDOWN) > now || player.isPassenger()) return;
        if (history.isEmpty()) return;
        var past = history.getFirst();
        if (past.tick() != now - 200 || past.level() != level) return;
        var pos = BlockPos.containing(past.position());
        var box = player.getBoundingBox().move(past.position().subtract(player.position()));
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.noCollision(player, box)) return;
        player.teleportTo(past.position().x, past.position().y, past.position().z);
        player.setHealth(Math.min(past.health(), player.getMaxHealth()));
        player.fallDistance = 0;
        player.setDeltaMovement(Vec3.ZERO);
        player.getPersistentData().putLong(COOLDOWN, now + 1_200);
        history.clear();
    }

    private static void attack(LivingDamageEvent.Post event) {
        if (replaying || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)
                || player instanceof FakePlayer || event.getNewDamage() <= 0
                || InfinityTools.mode(player.getMainHandItem()) != InfinityTools.Mode.AFTERIMAGE) return;
        var level = player.serverLevel();
        var mark = event.getEntity().getBoundingBox().getCenter();
        ECHOES.add(new Echo(level, player.getUUID(), level.getGameTime() + 60,
                player.getEyePosition(), mark, event.getNewDamage()));
        level.sendParticles(ParticleTypes.END_ROD, mark.x, mark.y, mark.z, 12, 0.2, 0.3, 0.2, 0);
    }

    private static void replay(ServerTickEvent.Post event) {
        if (ECHOES.isEmpty()) return;
        var expired = new ArrayList<Echo>();
        for (var echo : ECHOES) {
            if (echo.level().getServer() != event.getServer() || echo.level().getGameTime() >= echo.due())
                expired.add(echo);
        }
        ECHOES.removeAll(expired);
        for (var echo : expired) {
            if (echo.level().getServer() != event.getServer()) continue;
            var level = echo.level();
            var player = level.getServer().getPlayerList().getPlayer(echo.player());
            if (player == null || !player.isAlive() || player.serverLevel() != level
                    || !level.hasChunkAt(BlockPos.containing(echo.strike()))) continue;
            var box = new AABB(echo.strike(), echo.strike()).inflate(0.75);
            var targets = level.getEntitiesOfClass(LivingEntity.class, box, target -> target instanceof Enemy
                    && target.isAlive() && !target.isAlliedTo(player));
            if (targets.isEmpty()) continue;
            var target = targets.getFirst();
            var ray = new net.minecraft.world.level.ClipContext(echo.origin(), target.getBoundingBox().getCenter(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player);
            if (level.clip(ray).getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
            replaying = true;
            try {
                target.hurt(level.damageSources().playerAttack(player), echo.damage());
            } finally {
                replaying = false;
            }
        }
    }
}
