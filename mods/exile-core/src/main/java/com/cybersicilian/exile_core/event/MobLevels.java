package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.LevelBands;
import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

import java.util.OptionalInt;

/**
 * A monster's Exile level (one level 1 to 999, from where it spawns, #1835), kept as the int tag
 * {@code exile_core:mob_level} in the entity's persistent data, so it survives saves. A creature saved under the old
 * 1-100 scale ({@code exile_core:level}) is read ten times over and rewritten under the new tag. It is written once: at spawn from
 * the bands in {@link MobLevelTable} (natural spawns, spawners and trial spawners alike), or, for creatures placed
 * by world generation (whose spawn runs off the server thread, where structure lookups aren't safe), the first time
 * a level is asked for. A creature no band names counts as level with the player's skill (the skill times ten, on
 * this scale), so the gap factor is 1. When the level is written, a creature with a role is set to its role's budget at
 * that level ({@link MobBudgets}, #2250).
 */
public final class MobLevels {
    public static final String TAG = "exile_core:mob_level";
    /** The 1-100 tag worlds saved before #1835. */
    static final String OLD_TAG = "exile_core:level";

    private MobLevels() {}

    public static void init(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> e.addListener(MobLevelTable.INSTANCE));
        game.addListener((AddReloadListenerEvent e) -> e.addListener(MobBudgets.INSTANCE));
        game.addListener(MobLevels::onSpawn);
        MobBudgets.init(game);
        BalanceDump.init(game);   // /exile balance dump (#2250)
    }

    public static int of(Entity mob, ServerPlayer player, Skill skill) {
        OptionalInt level = levelOf(mob);
        return level.isPresent() ? level.getAsInt() : Scaling.levelOfSkill(ExileXp.of(player).level(skill));
    }

    /** The creature's level: its tag, else a band's roll (then written), else empty. */
    public static OptionalInt levelOf(Entity mob) {
        var data = mob.getPersistentData();
        if (data.contains(TAG)) return OptionalInt.of(data.getInt(TAG));
        if (data.contains(OLD_TAG)) {
            int lv = Math.max(1, Math.min(Scaling.MAX_LEVEL, data.getInt(OLD_TAG) * Scaling.SKILL_SCALE));
            data.remove(OLD_TAG);
            data.putInt(TAG, lv);
            return OptionalInt.of(lv);
        }
        if (!(mob.level() instanceof ServerLevel level)) return OptionalInt.empty();
        return assign(mob, level, mob.blockPosition());
    }

    private static OptionalInt assign(Entity mob, ServerLevel level, BlockPos pos) {
        return MobLevelTable.INSTANCE.bandFor(mob, level, pos)
                .map(band -> {
                    int lv = LevelBands.roll(band, mob.getRandom().nextDouble());
                    mob.getPersistentData().putInt(TAG, lv);
                    if (mob instanceof LivingEntity living) MobBudgets.normalise(living, lv);   // its role's budget at the level (#2250)
                    return OptionalInt.of(lv);
                })
                .orElse(OptionalInt.empty());
    }

    private static void onSpawn(FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (type == MobSpawnType.CHUNK_GENERATION || type == MobSpawnType.STRUCTURE) return; // lazily, on first ask
        if (event.getEntity().getPersistentData().contains(TAG) || event.getEntity().getPersistentData().contains(OLD_TAG)) return;
        assign(event.getEntity(), event.getLevel().getLevel(), BlockPos.containing(event.getX(), event.getY(), event.getZ()));
    }
}
