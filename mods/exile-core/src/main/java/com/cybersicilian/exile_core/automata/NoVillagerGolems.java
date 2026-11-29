package com.cybersicilian.exile_core.automata;

import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Villagers never summon iron golems (progression hook "No villager-summoned golems", #127): golem farms would be
 * infinite iron before Act 7, and an iron golem is something a player builds and powers. A villager's summon is the
 * only {@link MobSpawnType#MOB_SUMMONED} iron golem in vanilla (a built golem skips finalizeSpawn; village houses use
 * STRUCTURE; {@code /summon} uses COMMAND). The spawn is cancelled, and marked so it never joins the level even where
 * a caller ignores the cancel.
 */
public final class NoVillagerGolems {
    static final String MARK = "exile_core:villager_summoned";

    @SubscribeEvent
    public void onFinalize(FinalizeSpawnEvent e) {
        if (e.getEntity() instanceof IronGolem g && e.getSpawnType() == MobSpawnType.MOB_SUMMONED) {
            e.setSpawnCancelled(true);
            g.getPersistentData().putBoolean(MARK, true);
        }
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof IronGolem g && !e.loadedFromDisk() && g.getPersistentData().getBoolean(MARK)) {
            e.setCanceled(true);
        }
    }
}
