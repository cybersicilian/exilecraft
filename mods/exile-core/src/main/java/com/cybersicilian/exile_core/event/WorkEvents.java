package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.carry.Carrying;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.data.SkillXpTable;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Work spends calories and earns skill XP. Eating, living and the hunger gauge moved to the food system
 * ({@code com.cybersicilian.exile_core.food.FoodEvents}).
 *
 * <p>RightClickHarvest (4.7.2, NeoForge) posts a {@code BlockEvent.BreakEvent} for the ripe crop before every
 * right-click harvest (for claim mods), so a right-click harvest pays Farming XP and calories here exactly like
 * breaking the crop (#101). Listening at the lowest priority means a break or harvest that a claim mod cancels pays
 * nothing.
 */
public final class WorkEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) return;
        if (Carrying.moving(player)) return; // a lift, not a break (#298)
        SkillXpTable.Award a = SkillXpTable.INSTANCE.forBlock(event.getState());
        PlayerData data = ExileXp.of(player);
        data.calories().drain(a == null ? SkillXpTable.BASE_WORK_CALORIES : a.calories());
        if (a != null) ExileXp.award(player, a.skill(), a.xp());
    }
}
