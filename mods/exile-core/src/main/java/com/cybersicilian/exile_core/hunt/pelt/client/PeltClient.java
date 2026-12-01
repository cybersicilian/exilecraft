package com.cybersicilian.exile_core.hunt.pelt.client;

import com.cybersicilian.exile_core.hunt.HuntBanners;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.hunt.pelt.PeltRugBlock;
import java.util.Optional;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Client side of pelts: the pelt and the tinted rug take their species' spawn-egg colours (tint 0 the background,
 * 1 the markings; anything else, and the big five's own rugs, untinted), and the rug item shows its species' drawing.
 */
public final class PeltClient {
    private PeltClient() {}

    private static final int WHITE = 0xFFFFFFFF;

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> {
            e.register((stack, tint) -> colour(Optional.ofNullable(stack.get(Pelts.SPECIES.get())), tint, true), Pelts.PELT.get());
            e.register((stack, tint) -> colour(HuntTrophies.species(stack), tint, false), Pelts.RUG_ITEM.get());
        });
        modBus.addListener((RegisterColorHandlersEvent.Block e) -> e.register((state, level, pos, tint) -> {
            if (level == null || pos == null || !state.getValue(PeltRugBlock.PATTERN).tinted()) return WHITE;
            BlockEntity be = level.getBlockEntity(pos);
            return colour(HuntTrophies.species(be), tint, true);
        }, Pelts.RUG.get()));
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(Pelts.RUG_ITEM.get(),
                ResourceLocation.fromNamespaceAndPath("exile_core", "rug_pattern"),
                (stack, level, entity, seed) -> HuntTrophies.species(stack).map(Pelts::patternOf).map(Enum::ordinal).orElse(0))));
    }

    /** The egg colour for tint 0 or 1 of a tinted species' pelt or rug; white otherwise. */
    private static int colour(Optional<ResourceLocation> species, int tint, boolean tinted) {
        if (tint > 1 || species.isEmpty()) return WHITE;
        if (!tinted && !Pelts.patternOf(species.get()).tinted()) return WHITE;
        return Pelts.type(species.get()).map(t -> HuntBanners.eggColour(t, tint)).orElse(WHITE);
    }
}
