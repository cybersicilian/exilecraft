package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Kind;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Theme;
import java.util.Arrays;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * What a room in the Foundry was for, as the furniture that stands along its walls, hangs on them and from its
 * ceiling, and the piece in its middle. Every name is a role in the suite's decor palette
 * ({@code data/exile_frontier/exile/decor_palettes/}), so which blocks fill it is data. A floor or middle piece reads
 * {@code base/on it/in front of it}: {@code table/lamp_table/chair}.
 */
enum FoundrySuite {
    GUARDROOM(Palette.PRISON, "table/lamp_table/chair table/tableware/chair bench cabinet/instrument desk/books/chair barrel",
            "weapon tool_wall lamp_wall trophy", "lamp_hanging chain", "table/tableware"),
    MESS(Palette.PRISON, "table/tableware/chair table/tableware/chair bench barrel cabinet/tableware shelf pot",
            "lamp_wall tool_wall trophy", "lamp_hanging", "table/tableware"),
    STOREROOM(Palette.PRISON, "barrel barrel crate crate pot cabinet shelf", "tool_wall lamp_wall", "chain cage", "crate"),
    IRONS(Palette.PRISON, "brazier chair bench table/books barrel", "tool_wall cell_wall lamp_wall", "chain cage chain", "chair"),
    CHAPEL(Palette.PRISON, "bench bench statue brazier throne pot", "lamp_wall", "lamp_hanging bell", "altar/lamp_table"),
    CRYPT(Palette.PRISON, "coffin coffin grave statue skull pot", "lamp_wall", "chain", "altar/lamp_table"),
    SCRIPTORIUM(Palette.ARCHIVE, "desk/papers/chair desk/lamp_table/chair cabinet/books table/instrument/chair shelf",
            "lamp_wall banner_wall", "lamp_hanging", "table/papers"),

    // No casting tables or bell moulds on the smithy's floor: a mould makes the room a Smeltery (#3198).
    SMITHY(Palette.FORGE, "anvil anvil table/shot cask", "tool_wall lamp_wall gauge", "hook lamp_hanging ladle", "anvil"),
    BOILERS(Palette.FORGE, "boiler/pipe boiler/pipe cask gear lamp_floor", "gauge gauge lamp_wall", "hook lamp_hanging", "boiler"),
    PATTERNS(Palette.FORGE, "desk/papers/chair shelf cabinet/instrument table/papers/chair gear", "tool_wall lamp_wall",
            "lamp_hanging", "table/papers"),
    SCRAPHEAP(Palette.FORGE, "scrap scrap casing/scrap casing gear shot", "gauge lamp_wall", "hook", "casing/gear"),
    // The crew slept here: three bunks make it a Bunkroom, and the lab's chemist's bench a Laboratory (#3212).
    QUARTERS(Palette.FORGE, "bunk bunk bunk table/tableware/chair cabinet/lamp_table barrel", "lamp_wall tool_wall", "lamp_hanging",
            "table/tableware"),

    ARCANUM(Palette.DEEP, "bookcase/books desk/papers/chair desk/lamp_table/chair table/lab/chair cabinet/relic crystal_lamp", "lamp_wall wall_relic",
            "lamp_hanging", "altar/relic"),
    GROTTO(Palette.DEEP, "crystal crystal crystal_lamp growth bones", "lamp_wall", "chain", "crystal_lamp/crystal"),
    RELIQUARY(Palette.DEEP, "coffin statue urn altar/relic brazier", "lamp_wall wall_relic", "lamp_hanging cage", "altar/relic"),
    LABORATORY(Palette.DEEP, "lab_station table/lab/chair table/lab cabinet/lab shelf", "lamp_wall wall_relic", "cage lamp_hanging",
            "table/lab"),
    VIGIL(Palette.DEEP, "bench throne brazier statue urn", "lamp_wall", "lamp_hanging chain", "brazier"),

    ARCHIVE(Palette.ARCHIVE, "desk/papers/chair cabinet/instrument books pot statue", "lamp_wall banner_wall", "lamp_hanging",
            "table/books");

    /** The Foundry's decor palettes, by the ids of their files. */
    static final class Palette {
        static final String ARCHIVE = "foundry_archive";
        static final String PRISON = "foundry_prison";
        static final String FORGE = "foundry_forge";
        static final String DEEP = "foundry_deep";

        private Palette() {
        }
    }

    /** A floor piece: a role, what stands on it and what stands in front of it (either may be null). */
    record Piece(String base, String on, String front) {
        static Piece of(String text) {
            String[] p = text.split("/");
            return new Piece(p[0], p.length > 1 ? p[1] : null, p.length > 2 ? p[2] : null);
        }
    }

    private static final FoundrySuite[] PRISONS = {GUARDROOM, MESS, STOREROOM, IRONS, CHAPEL};
    private static final FoundrySuite[] FORGES = {SMITHY, BOILERS, PATTERNS, SCRAPHEAP, QUARTERS};
    private static final FoundrySuite[] DEEPS = {ARCANUM, GROTTO, RELIQUARY, LABORATORY, VIGIL};

    final ResourceLocation palette;
    final List<Piece> floor;
    final List<String> wall;
    final List<String> ceiling;
    final Piece middle;

    FoundrySuite(String palette, String floor, String wall, String ceiling, String middle) {
        this.palette = ExileFrontier.id(palette);
        this.floor = Arrays.stream(floor.split(" ")).map(Piece::of).toList();
        this.wall = List.of(wall.split(" "));
        this.ceiling = List.of(ceiling.split(" "));
        this.middle = Piece.of(middle);
    }

    /** A room's suite, by its layer's theme, its kind, and a hashed pick. */
    static FoundrySuite of(Theme theme, Kind kind, int roll) {
        if (kind == Kind.OSSUARY) {
            return CRYPT;
        }
        if (kind == Kind.STACKS) {
            return SCRIPTORIUM;
        }
        FoundrySuite[] all = switch (theme) {
            case PRISON -> PRISONS;
            case FORGE -> FORGES;
            case DEEP -> DEEPS;
        };
        return all[Math.floorMod(roll, all.length)];
    }
}
