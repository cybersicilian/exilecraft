package com.cybersicilian.exile_core.automata.client;

import com.cybersicilian.exile.rules.automata.Automaton;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.automata.Automata;
import com.cybersicilian.exile_core.automata.client.CellOnBackLayer.Placement;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Client side of the automata: the cell drawn on each golem's back, and the cell item's {@code exile_core:charge}
 * property (0 to 1), which picks its charged model. A golem missing from {@link #BACKS} still works; its cell just
 * isn't drawn.
 */
public final class AutomataClient {
    /**
     * Where the cell sits on each golem, in that model's pixels, +z the back. Vanilla-style models: y is down from the
     * part. GeckoLib models ({@link GeoCellOnBackLayer}): the last part is the bone, y is up in model space.
     */
    static final Map<String, Placement> BACKS = Map.of(
            "minecraft:iron_golem", new Placement(List.of("body"), 0f, 2f, 6f, 0.6f),
            "friendsandfoes:copper_golem", new Placement(List.of("body"), 0f, -2.5f, 2.6f, 0.35f),
            "friendsandfoes:tuff_golem", new Placement(List.of("body"), 0f, -8f, 4.6f, 0.45f),
            // Body cube spans y 6-15, back face z 2.5; the oar rides the back at x 3-5, so the cell sits on the centre line
            "dustydecorations:nautilus_golem", new Placement(List.of("Body"), 0f, 11f, 3.4f, 0.45f));

    private AutomataClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(AutomataClient::layers);
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(Automata.RESONANCE_CELL.get(),
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "charge"),
                (stack, level, entity, seed) -> (float) Automata.charge(stack) / Automaton.CAPACITY)));
    }

    private static void layers(EntityRenderersEvent.AddLayers e) {
        BACKS.forEach((id, at) -> BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(id))
                .ifPresent(type -> addTo(e, type, at)));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addTo(EntityRenderersEvent.AddLayers e, EntityType<?> type, Placement at) {
        if (e.getRenderer(type) instanceof LivingEntityRenderer r && r.getModel() instanceof HierarchicalModel<?>) {
            LivingEntityRenderer<LivingEntity, HierarchicalModel<LivingEntity>> lr = r;
            lr.addLayer(new CellOnBackLayer<>(lr, at));
        } else if (!(ModList.get().isLoaded("geckolib") && GeoCellOnBackLayer.addTo(e.getRenderer(type), at))) {
            ExileCore.LOGGER.warn("Automata: no model to hang a cell on for {}", BuiltInRegistries.ENTITY_TYPE.getKey(type));
        }
    }
}
