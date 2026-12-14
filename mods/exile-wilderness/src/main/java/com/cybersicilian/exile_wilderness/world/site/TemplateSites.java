package com.cybersicilian.exile_wilderness.world.site;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Template sites (docs/structures-from-models.md, #2262): hand-made or model-made structure templates
 * ({@code data/<ns>/structure/sites/<site>.nbt}, from tools/structures/mesh_to_blocks.py) placed whole on the land by a
 * data-only structure, {@code {"type": "exile_wilderness:template_site", "template": "<ns>:sites/<site>"}}. The type is
 * general: any template, any namespace, its ground, sinking, clearing and foundation set in the structure's JSON.
 */
public final class TemplateSites {
    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileWilderness.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileWilderness.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<TemplateSiteStructure>> STRUCTURE =
            STRUCTURES.register("template_site", () -> () -> TemplateSiteStructure.CODEC);
    static final DeferredHolder<StructureType<?>, StructureType<MarketQuarter>> MARKET =
            STRUCTURES.register("wayworks_market", () -> () -> MarketQuarter.CODEC);
    /** A freestanding site built by Wayworks: a tower, keep, camp, dungeon or natural feature (#3488). */
    static final DeferredHolder<StructureType<?>, StructureType<WayworksSiteStructure>> WAYWORKS_SITE =
            STRUCTURES.register("wayworks_site", () -> () -> WayworksSiteStructure.CODEC);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("template_site", () -> (StructurePieceType.StructureTemplateType) TemplateSitePiece::new);

    private TemplateSites() {
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
    }
}
