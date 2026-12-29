package com.cybersicilian.exile_core.budget;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.mixin.StructureTemplateManagerAccess;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Lets structure templates go once world generation stops using them (#1047). Vanilla keeps every template it loads
 * for the life of the server; ModernFix turns that cache's values soft, but G1 keeps a soft reference for a second per
 * free megabyte of heap since it was last touched, so on a tight 8 GB heap every template from the last several minutes
 * survives each full collection. A measured singleplayer run (30 Nov) held 3.08 million template block entries that way,
 * across the full-collection storm at world creation. This swaps the server's template map, before any level loads,
 * for one that also drops a template two minutes after it was last asked for (keeping the soft values as a backstop),
 * and sweeps it every thirty seconds so an idle server lets go too. A template asked for again is read back from its
 * jar, which costs world generation a few milliseconds.
 */
public final class TemplateExpiry {
    /** How long a template may sit unused before it goes. */
    private static final long IDLE_SECONDS = 120;
    /** Thirty seconds of server ticks between sweeps. */
    private static final int SWEEP_TICKS = 20 * 30;

    private static Cache<ResourceLocation, Optional<StructureTemplate>> templates;
    private static int ticks;

    private TemplateExpiry() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> install(e.getServer().getStructureManager()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (templates != null && ++ticks >= SWEEP_TICKS) {
                ticks = 0;
                templates.cleanUp();
                TemplatePositions.clearBlocks();
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            templates = null;
            TemplatePositions.clearBlocks();
        });
    }

    private static void install(StructureTemplateManager manager) {
        StructureTemplateManagerAccess access = (StructureTemplateManagerAccess) manager;
        Cache<ResourceLocation, Optional<StructureTemplate>> cache = CacheBuilder.newBuilder()
                .expireAfterAccess(IDLE_SECONDS, TimeUnit.SECONDS)
                .softValues()
                .build();
        cache.putAll(access.exile$repository());
        access.exile$setRepository(cache.asMap());
        templates = cache;
        ExileCore.LOGGER.info("Exile budget: structure templates unused for {} s are let go (#1047)", IDLE_SECONDS);
    }
}
