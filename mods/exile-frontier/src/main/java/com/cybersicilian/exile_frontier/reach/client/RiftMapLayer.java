package com.cybersicilian.exile_frontier.reach.client;

import com.cybersicilian.exile.rules.survey.SurveyRules;
import com.cybersicilian.exile_core.map.MapLayers;
import com.cybersicilian.exile_core.survey.SurveySync;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.reach.Reach;
import com.cybersicilian.exile_frontier.reach.ReachRegistry;
import com.cybersicilian.exile_frontier.reach.RiftFindsNet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * The Reaches' entrances on the map (#3352): each rift the player has found ({@code reach.RiftFinds}) that still
 * stands, marked with an ender eye ringed in its Reach's colour and named on hover ("Rift to the Stillwork"). Only with
 * the star chart's survey layer ({@link SurveyRules.Layer#SKY}, Exploration 70); without it the layer shows nothing.
 * On the open atlas and the minimap alike, overworld only (rifts open nowhere else).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RiftMapLayer implements MapLayers.Layer {
    private static volatile List<RiftFindsNet.Entry> held = List.of();

    private RiftMapLayer() {}

    @SubscribeEvent
    static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            RiftFindsNet.onShown = s -> held = List.copyOf(s.rifts());
            RiftFindsNet.onSky = s -> BrokenSkyRenderer.setBroken(s.broken());
            MapLayers.register(new RiftMapLayer());
            RiftDetune.install();
        });
    }

    /** The rifts this player has found that still stand (overworld), as the server last sent them. */
    static List<RiftFindsNet.Entry> held() {
        return held;
    }

    @Override
    public List<MapLayers.Mark> marks(MapLayers.View view) {
        if (view.dimension() != Level.OVERWORLD || !SurveySync.client().contains(SurveyRules.Layer.SKY)) return List.of();
        List<MapLayers.Mark> out = new ArrayList<>();
        for (RiftFindsNet.Entry e : held) {
            Reach reach = e.reachOrNull();
            double x = e.pos().getX() + 0.5, z = e.pos().getZ() + 0.5;
            if (reach == null || !view.contains(x, z)) continue;
            out.add(new MapLayers.Mark(x, z, ring(reach), new ItemStack(Items.ENDER_EYE),
                    Component.translatable(ReachRegistry.rift(reach).getDescriptionId())));
        }
        return out;
    }

    /** Each Reach's ring: the hour's brass, the hearth's ember, the word's spark blue, the way's noon gold. */
    static int ring(Reach reach) {
        return switch (reach) {
            case STILLWORK -> 0xFFB8935A;
            case GLASSMELT -> 0xFFE0642A;
            case STRIKEFIELDS -> 0xFF5AA8F0;
            case LONG_NOON -> 0xFFF2D25A;
        };
    }
}
