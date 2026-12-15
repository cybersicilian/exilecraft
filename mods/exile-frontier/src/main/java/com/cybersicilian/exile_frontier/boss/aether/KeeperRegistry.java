package com.cybersicilian.exile_frontier.boss.aether;

import com.cybersicilian.exile_frontier.boss.layer.LayerFight;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The four Meridian Keepers' fights (docs/bosses/aether-side-bosses.md § The Keepers of the Meridian Observatory;
 * #734): their kinds, and the listener that lays each over Integrated Aether's tagged mob as its trial spawner makes
 * it ({@code integrated_aether.keeper_of_winds}, {@code _tides}, {@code _suns}, {@code _the_meridian}). Frontier
 * names no Aether or Integrated Aether class. {@code ExileFrontier} calls {@link #register}.
 */
public final class KeeperRegistry {
    private KeeperRegistry() {
    }

    public static void register(IEventBus modBus) {
        LayerFights.kind(WindKeeper.KIND, WindKeeper::new);
        LayerFights.kind(TideKeeper.KIND, TideKeeper::new);
        LayerFights.kind(SunKeeper.KIND, SunKeeper::new);
        LayerFights.kind(MeridianKeeper.KIND, MeridianKeeper::new);
        NeoForge.EVENT_BUS.register(KeeperRegistry.class);
    }

    /** Which Keeper a mob's scoreboard tags make it, as the fight to lay over it; null for any other mob. */
    static @Nullable Function<UUID, KeeperFight> keeper(Mob mob) {
        for (String tag : mob.getTags()) {
            if (!tag.startsWith(KeeperFight.TAG)) continue;
            String which = tag.substring(KeeperFight.TAG.length());
            if (which.equals("winds")) return WindKeeper::new;
            if (which.equals("tides")) return TideKeeper::new;
            if (which.equals("suns")) return SunKeeper::new;
            if (which.contains("meridian")) return MeridianKeeper::new;
        }
        return null;
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)) return;
        if (mob.getTags().isEmpty() || LayerFights.of(mob, LayerFight.class) != null) return;
        Function<UUID, KeeperFight> make = keeper(mob);
        if (make != null) KeeperFight.begin(level, mob, make.apply(mob.getUUID()));
    }
}
