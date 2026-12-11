package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Arrival vistas (#1257; {@code docs/score-and-scenes.md}, A): the first time a player steps into a dimension, its
 * vista plays when it is safe, anchored on them as they came through: {@code exile_wilderness:arrival_<ns>_<path>}
 * for the dimension {@code <ns>:<path>} (the Nether is {@code arrival_minecraft_the_nether}). A dimension with no
 * such scene has none; a new one (a Reach) gets its vista by adding the file. Once per player: the scene's own
 * {@code "seen": 0} skips it after.
 */
public final class Arrivals {
    private Arrivals() {}

    public static void changed(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation dim = e.getTo().location();
        ResourceLocation scene = ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID,
                "arrival_" + dim.getNamespace() + "_" + dim.getPath().replace('/', '_'));
        if (!Scenes.exists(scene) || Scenes.seen(player, scene)) return;
        Scenes.playWhenSafe(player, scene, Scenes.Anchor::of, (p, played) -> { });
    }
}
