package com.cybersicilian.exile_commons.world;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * World flags for bosses players have killed, for any mod's boss: a {@code #c:bosses} creature killed by a player sets
 * {@code killed/<mod>} and {@code killed/<mod>:<creature>} (for example {@code killed/goety} and
 * {@code killed/goety:vizier}). Specialists and wares read them as arrival and {@code after} flags, beside the flags a
 * content mod answers itself (Frontier's {@code boss/...}).
 */
public final class BossKills {
    private BossKills() {
    }

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (!event.getEntity().getType().is(Tags.EntityTypes.BOSSES)) return;
        if (!(event.getSource().getEntity() instanceof Player)) return;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        SettlementData data = SettlementData.get(level.getServer());
        data.setFlag("killed/" + id.getNamespace());
        data.setFlag("killed/" + id);
    }

    /** Is a Commons flag set in this world? */
    public static boolean flag(ServerLevel level, String flag) {
        return SettlementData.get(level.getServer()).hasFlag(flag);
    }
}
