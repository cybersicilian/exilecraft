package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile.rules.weather.Forecast;
import com.cybersicilian.exile.rules.wild.WildVoices;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Frogs call before a storm (#1779), so a pond is a forecast: while one of the sky's storms is on course to reach them
 * within a day ({@link Forecast#next}, as the Weatherwise feat reads it), every frog by water near a player croaks
 * every few seconds. Otherwise they keep to their usual noises. {@link #FROGS} is the one list of frogs, for this and
 * for froglights (#1481).
 */
public final class FrogCalls {
    public static final TagKey<EntityType<?>> FROGS = TagKey.create(Registries.ENTITY_TYPE, ExileWilderness.id("frogs"));
    private static final int EVERY = 40, HEARD = 32, WATER = 4;
    private static final double SKY_REACH = 2048;

    private FrogCalls() {}

    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % EVERY != 0) return;
        ServerLevel level = player.serverLevel();
        for (Mob frog : calling(level, player.getBoundingBox().inflate(HEARD))) {
            if (frog.getRandom().nextInt(3) == 0) {
                boolean tree = frog instanceof TreeFrog;
                frog.playSound(tree ? WildSounds.TREE_FROG.get() : SoundEvents.FROG_AMBIENT, 0.8F, 0.9F + 0.2F * frog.getRandom().nextFloat());
            }
        }
    }

    /** The frogs in {@code box} that call now: by water, with a storm on its way to them. */
    public static List<Mob> calling(ServerLevel level, AABB box) {
        List<Mob> frogs = level.getEntitiesOfClass(Mob.class, box, m -> m.getType().is(FROGS) && m.isAlive());
        if (frogs.isEmpty()) return frogs;
        var storms = Sky.storms(level, BlockPos.containing(box.getCenter()), SKY_REACH);
        return frogs.stream().filter(f -> WildVoices.frogsCall(storms, f.getX(), f.getZ(), Forecast.DAY) && byWater(level, f.blockPosition())).toList();
    }

    private static boolean byWater(ServerLevel level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-WATER, -2, -WATER), pos.offset(WATER, 1, WATER))) {
            if (level.getFluidState(p).is(FluidTags.WATER)) return true;
        }
        return false;
    }
}
