package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.FieldSociety;
import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.core.computer.ComputerSide;
import dan200.computercraft.shared.computer.blocks.AbstractComputerBlockEntity;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The program must have opened since the curtain rose and changed this connected actor's real pose. */
final class ProgramStage {
    private static final String LAST = "exile_puppet_audience_day";
    private static final List<Audience> audiences = new ArrayList<>();
    private ProgramStage() {}

    record Take(String path, LineNotes file, long opens, ComputerSide side, WeakReference<BlockEntity> actor,
                CompoundTag pose, long until) {}

    static void init(IEventBus game) {
        game.addListener((ServerStoppedEvent event) -> audiences.clear());
        game.addListener((ServerTickEvent.Post event) -> {
            if (event.getServer().getTickCount() % 10 == 0) audiences.removeIf(Audience::finished);
        });
    }

    private static BlockEntity actor(IComputerSystem system, ServerPlayer p, ComputerSide side) {
        var level = system.getLevel();
        var pos = system.getPosition();
        if (p.level() != level || !level.isLoaded(pos)
                || !(level.getBlockEntity(pos) instanceof AbstractComputerBlockEntity computer)
                || computer.getComputerID() != system.getID()) return null;
        var running = computer.getServerComputer();
        if (running == null || !running.isOn()) return null;
        var peripheral = running.getPeripheral(side);
        if (peripheral == null || !peripheral.getType().equals("animatronic")
                || !(peripheral.getTarget() instanceof BlockEntity actor) || actor.isRemoved()
                || actor.getLevel() != level || actor.getBlockPos().distManhattan(pos) != 1
                || !level.isLoaded(actor.getBlockPos()) || level.getBlockEntity(actor.getBlockPos()) != actor
                || !BuiltInRegistries.BLOCK.getKey(actor.getBlockState().getBlock()).toString()
                        .equals("cccbridge:animatronic_block")) return null;
        return actor;
    }

    private static CompoundTag pose(BlockEntity actor) {
        var data = actor.saveWithoutMetadata(actor.getLevel().registryAccess());
        var result = new CompoundTag();
        for (String key : List.of("headPose", "bodyPose", "leftArmPose", "rightArmPose"))
            if (data.contains(key)) result.put(key, data.get(key).copy());
        return result;
    }

    static Take start(IComputerSystem system, ServerPlayer p, String path, LineNotes file) {
        for (var side : ComputerSide.values()) {
            BlockEntity actor = actor(system, p, side);
            if (actor != null) return new Take(path, file, file.opened(), side, new WeakReference<>(actor), pose(actor),
                    system.getLevel().getGameTime() + 2400);
        }
        return null;
    }

    static boolean finish(IComputerSystem system, ServerPlayer p, Take take, LineNotes file) {
        var level = system.getLevel();
        var actor = actor(system, p, take.side);
        if (actor == null || actor != take.actor.get() || take.file != file || file.opened() <= take.opens
                || level.getGameTime() > take.until || take.pose.isEmpty() || pose(actor).equals(take.pose))
            return false;
        var stage = actor.getBlockPos();
        if (audiences.stream().anyMatch(a -> a.actor == actor || a.performer.equals(Characters.id(p)))) return false;
        long day = level.getServer().overworld().getDayTime() / 24000;
        var invited = new ArrayList<Mob>();
        for (var mob : level.getEntitiesOfClass(Mob.class, new AABB(stage).inflate(12))) {
            if (!eligible(mob, day) || !mob.getNavigation().isDone() || !visible(mob, stage)) continue;
            if (!(mob instanceof Villager) && (FieldSociety.host == null
                    || FieldSociety.host.story(p, mob, "standing").isBlank())) continue;
            if (mob.distanceToSqr(stage.getCenter()) <= 16 || mob.getNavigation().moveTo(
                    stage.getX() + .5, stage.getY(), stage.getZ() + .5, .8)) invited.add(mob);
            if (invited.size() == 12) break;
        }
        if (invited.isEmpty()) return false;
        audiences.add(new Audience(level, actor, Characters.id(p), day, level.getGameTime() + 160, invited));
        return true;
    }

    private static boolean eligible(Mob mob, long day) {
        var data = mob.getPersistentData();
        return mob.isAlive() && !mob.isSleeping() && !(mob instanceof Enemy) && !mob.isPassenger()
                && !mob.isNoAi() && mob.getTarget() == null && !data.contains("exile_command.work_load")
                && (!(mob instanceof Villager v) || !v.isTrading())
                && (!data.contains(LAST) || data.getLong(LAST) < day);
    }

    private static boolean visible(Mob mob, BlockPos stage) {
        var hit = mob.level().clip(new ClipContext(mob.getEyePosition(), stage.getCenter(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(stage);
    }

    private record Audience(ServerLevel level, BlockEntity actor, UUID performer, long day, long until, List<Mob> group) {
        boolean finished() {
            var p = Characters.awake(level.getServer(), performer);
            var stage = actor.getBlockPos();
            if (level.getGameTime() > until || p == null || p.level() != level || actor.isRemoved()
                    || !level.isLoaded(stage) || level.getBlockEntity(stage) != actor
                    || level.getServer().overworld().getDayTime() / 24000 != day) return true;
            for (var mob : group) {
                if (mob.level() != level || !eligible(mob, day) || mob.distanceToSqr(stage.getCenter()) > 16
                        || !visible(mob, stage)) continue;
                boolean liked = FieldSociety.host != null && FieldSociety.host.favour(p, mob, 1);
                if (!liked && mob instanceof Villager v) {
                    v.getGossips().add(p.getUUID(), GossipType.MINOR_POSITIVE, 2);
                    liked = true;
                }
                if (!liked) continue;
                mob.getPersistentData().putLong(LAST, day);
                mob.getLookControl().setLookAt(stage.getCenter().x, stage.getCenter().y, stage.getCenter().z);
                level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getEyeY() + .35, mob.getZ(), 1, 0, 0, 0, 0);
            }
            return group.stream().noneMatch(m -> eligible(m, day));
        }
    }
}
