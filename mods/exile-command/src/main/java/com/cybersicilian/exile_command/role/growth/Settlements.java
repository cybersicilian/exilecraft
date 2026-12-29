package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Settlements standing in the world from the start (#131 on the Millénaire layouts, #2508): a structure that lays out a
 * town layout's hall and first buildings at generation ({@link SettlementStructure}, {@link TownPlan}), one piece per
 * building ({@link SettlementPiece}), and the founding that turns it into a Commons town whose growth goes on from what
 * stands ({@link SettlementFounding}). Design: docs/worldgen.md § Villages, "Settlements on the town layouts".
 */
public final class Settlements {
    static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, ExileCommand.MODID);
    static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, ExileCommand.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<SettlementStructure>> STRUCTURE =
            STRUCTURES.register("settlement", () -> () -> SettlementStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE =
            PIECES.register("settlement_building", () -> SettlementPiece::new);
    /** A cavern settlement's chamber and mouth (#2661). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CAVERN =
            PIECES.register("settlement_cavern", () -> CavernPiece::new);
    /** A cavern town's kit: wall rooms and ledges, shelf farms, bridges (#2759). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CAVERN_KIT =
            PIECES.register("settlement_cavern_kit", () -> CavernKitPiece::new);
    /** A sky settlement's isle and dock (#3589). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> SKY_ISLE =
            PIECES.register("settlement_sky_isle", () -> SkyIslePiece::new);
    /** A sky bridge between two of a sky settlement's isles (#3589). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> SKY_BRIDGE =
            PIECES.register("settlement_sky_bridge", () -> SkyBridgePiece::new);
    /** A sea hold and its households (#3675). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> SEA_HOLD =
            PIECES.register("settlement_sea_hold", () -> SeaHoldPiece::new);
    /** A generated settlement's streets, worn to a dirt path as they generate (#2808). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> STREET =
            PIECES.register("settlement_street", () -> StreetPiece::new);

    /** A whole Wayworks town on ground Wayworks levelled for it (#3488). */
    public static final DeferredHolder<StructurePieceType, StructurePieceType> WAYWORKS_TOWN =
            PIECES.register("wayworks_town", () -> (StructurePieceType.StructureTemplateType) WayworksTownPiece::new);

    private static final DeferredRegister<StructureProcessorType<?>> PROCESSORS =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, ExileCommand.MODID);
    static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<VillageFurnishings>> FURNISHINGS =
            PROCESSORS.register("humble_furnishings", () -> () -> VillageFurnishings.CODEC);

    private Settlements() {
    }

    public static void register(IEventBus modBus) {
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        PROCESSORS.register(modBus);
    }

    /**
     * Where a settlement's site is (docs/cavern-towns.md, #2661): on the ground, in a hollow in the deepslate
     * ({@link CavernPiece}), or on a floating isle of its own in a sky layer ({@link SkyIslePiece}, docs/sky-cities.md,
     * #3589). Everything else about the town is the same every way.
     */
    public enum Site implements StringRepresentable {
        SURFACE, CAVERN, SKY, SEA;

        public static final Codec<Site> CODEC = StringRepresentable.fromEnum(Site::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * How big a settlement starts (Ian, 2026-11-29: "primitive, almost-post-apocalyptic settlement patterns; though I'd
     * like a few larger than others to act as naturally growing hubs"). One builder, sized: a steading is one homestead
     * from the layout's first buildings; a hamlet is the hall and a couple of them; a hub is the hall, every first
     * building and a few of the core ones. {@code settlers} caps the people it starts with (its beds set the rest).
     */
    public enum Size implements StringRepresentable {
        STEADING(false, 1, 0, 2),
        HAMLET(true, 2, 0, 5),
        HUB(true, 99, 3, 10);

        public static final StringRepresentable.EnumCodec<Size> CODEC = StringRepresentable.fromEnum(Size::values);

        /** Whether it starts with the layout's hall (its {@code centre} slot). */
        final boolean hall;
        /** How many of the layout's {@code start} buildings, and of its {@code core} ones, it starts with. */
        final int starts, cores;
        final int settlers;

        Size(boolean hall, int starts, int cores, int settlers) {
            this.hall = hall;
            this.starts = starts;
            this.cores = cores;
            this.settlers = settlers;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
