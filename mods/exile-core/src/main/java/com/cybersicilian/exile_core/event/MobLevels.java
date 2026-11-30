package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.LevelBands;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

import java.util.OptionalInt;

/**
 * A monster's Exile level (Content design spec: one level 1 to 100, from where it spawns), kept as the int tag
 * {@code exile_core:level} in the entity's persistent data, so it survives saves. It is written once: at spawn from
 * the bands in {@link MobLevelTable} (natural spawns, spawners and trial spawners alike), or, for creatures placed
 * by world generation (whose spawn runs off the server thread, where structure lookups aren't safe), the first time
 * a level is asked for. A creature no band names counts as level with the player's skill, so the gap factor is 1.
 */
public final class MobLevels {
    public static final String TAG = "exile_core:level";

    private MobLevels() {}

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(MobLevelTable.INSTANCE));
        game.addListener(MobLevels::onSpawn);
    }

    public static int of(Entity mob, ServerPlayer player, Skill skill) {
        OptionalInt level = levelOf(mob);
        return level.isPresent() ? level.getAsInt() : ExileXp.of(player).level(skill);
    }

    /** The creature's level: its tag, else a band's roll (then written), else empty. */
    public static OptionalInt levelOf(Entity mob) {
        if (mob.getPersistentData().contains(TAG)) return OptionalInt.of(mob.getPersistentData().getInt(TAG));
        if (!(mob.level() instanceof ServerLevel level)) return OptionalInt.empty();
        return assign(mob, level, mob.blockPosition());
    }

    private static OptionalInt assign(Entity mob, ServerLevel level, BlockPos pos) {
        return MobLevelTable.INSTANCE.bandFor(mob, level, pos)
                .map(band -> {
                    int lv = LevelBands.roll(band, mob.getRandom().nextDouble());
                    mob.getPersistentData().putInt(TAG, lv);
                    return OptionalInt.of(lv);
                })
                .orElse(OptionalInt.empty());
    }

    private static void onSpawn(FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (type == MobSpawnType.CHUNK_GENERATION || type == MobSpawnType.STRUCTURE) return; // lazily, on first ask
        if (event.getEntity().getPersistentData().contains(TAG)) return;
        assign(event.getEntity(), event.getLevel().getLevel(), BlockPos.containing(event.getX(), event.getY(), event.getZ()));
    }
}
