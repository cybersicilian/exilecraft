package com.cybersicilian.exile_wilderness.world.keep;

import static com.cybersicilian.exile_wilderness.world.keep.KeepPlan.*;
import static com.cybersicilian.exile_wilderness.world.keep.KeepPalette.*;

import com.cybersicilian.exile_core.lore.LoreBooks;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The inner ward: the Pit Hall, open to the cavern, its sheer walls running from the lava to the battlements; the
 * Great Span of five oak bays on four stone piers across the Pit; the throne dais and the throne of bell-frame oak; the
 * donjon behind it with its banners, its postern onto the dais and Einhar's tally inside; lava falling from the hall
 * walls and fire cages hung on chains from the roof.
 */
final class KeepHall {
    private KeepHall() {
    }

    static void build(KeepCanvas c) {
        hallWalls(c);
        pit(c);
        span(c);
        dais(c);
        throne(c);
        donjon(c);
        lavafalls(c);
        cages(c);
    }

    private static void hallWalls(KeepCanvas c) {
        for (int s : new int[] {-1, 1}) {
            Rect wall = new Rect(Math.min(s * HALL_WALL_IN, s * HALL_WALL_OUT), Math.max(s * HALL_WALL_IN, s * HALL_WALL_OUT),
                    DAIS.minZ(), INNER_WALL.minZ() - 1);
            if (!c.touches(new Rect(wall.minX() - 3, wall.maxX() + 3, wall.minZ(), wall.maxZ()))) {
                continue;
            }
            KeepWards.wallBox(c, wall, HALL_TOP);
            // Buttresses stepping down the outer face, every 12 blocks.
            for (int z = wall.maxZ() - 6; z >= wall.minZ() + 4; z -= 12) {
                for (int k = 1; k <= 3; k++) {
                    int x = s * (HALL_WALL_OUT + k);
                    c.fill(x, 0, z - 1, x, HALL_TOP - 12 * k, z + 1, KeepPalette::wall);
                }
            }
            // Lamps set in the inner face.
            int face = s * HALL_WALL_IN;
            for (int z = wall.maxZ() - 6; z >= wall.minZ() + 4; z -= 12) {
                for (int y : new int[] {20, 36}) {
                    c.set(face, y, z, GLOW);
                    c.set(face, y + 1, z, GLOW);
                }
            }
        }
    }

    /** Faces the Pit's rock sides in masonry from the lava to the floor, and lays the landing inside the Pit Gate. */
    private static void pit(KeepCanvas c) {
        Rect clad = new Rect(PIT.minX() - 1, PIT.maxX() + 1, PIT.minZ() - 1, PIT.maxZ() + 1);
        if (c.touches(clad)) {
            c.fill(clad.minX(), LAVA_TOP, clad.minZ(), clad.maxX(), FLOOR, clad.maxZ(), (x, y, z) -> {
                boolean side = x == clad.minX() || x == clad.maxX() || z == clad.minZ() || z == clad.maxZ();
                return side ? (KeepCanvas.roll(x, y, z) < 6 ? MAGMA : KeepPalette.wall(x, y, z)) : null;
            });
        }
        if (c.touches(LANDING)) {
            c.fill(LANDING.minX(), FLOOR, LANDING.minZ(), LANDING.maxX(), FLOOR, LANDING.maxZ(), KeepPalette::paving);
            c.fill(-SPAN_HALF, FLOOR, LANDING.minZ(), SPAN_HALF, FLOOR, LANDING.minZ(), CHISELED);
        }
    }

    /** The Great Span: stone piers from the lava's bed, oak bays between them, lanterns on the piers' corners. */
    private static void span(KeepCanvas c) {
        if (!c.touches(new Rect(-SPAN_HALF, SPAN_HALF, PIT.minZ(), PIT.maxZ()))) {
            return;
        }
        for (int x : BEARERS) {
            c.set(x, FLOOR - 1, PIT.maxZ() + 1, log(BEARER, Direction.Axis.Z));
            c.set(x, FLOOR - 1, PIT.minZ() - 1, log(BEARER, Direction.Axis.Z));
        }
        for (int z = PIT.minZ(); z <= PIT.maxZ(); z++) {
            int pier = KeepPlan.pierAt(z);
            int bay = KeepPlan.bayAt(z);
            if (pier >= 0) {
                c.fill(-SPAN_HALF, BED, z, SPAN_HALF, FLOOR - 1, z, KeepPalette::wall);
                c.fill(-SPAN_HALF, FLOOR, z, SPAN_HALF, FLOOR, z, BRICKS);
                // The bearers of the bays either side sit in the pier's top course.
                for (int x : BEARERS) {
                    c.set(x, FLOOR - 1, z, log(BEARER, Direction.Axis.Z));
                }
                if (z == bayNorth(pier) - 2) {
                    for (int side : new int[] {-SPAN_HALF, SPAN_HALF}) {
                        c.set(side, 0, z, POST);
                        c.set(side, 1, z, POST);
                        c.set(side, 2, z, LANTERN);
                    }
                }
            } else if (bay >= 0) {
                boolean sill = z == baySouth(bay) || z == bayNorth(bay);
                c.fill(-SPAN_HALF, FLOOR, z, SPAN_HALF, FLOOR, z, sill ? log(SILL, Direction.Axis.X) : DECK);
                for (int x : BEARERS) {
                    c.set(x, FLOOR - 1, z, log(BEARER, Direction.Axis.Z));
                }
            }
        }
    }

    /** The dais north of the Pit, rising in four steps to the throne's platform. */
    private static void dais(KeepCanvas c) {
        if (!c.touches(DAIS)) {
            return;
        }
        c.fill(DAIS.minX(), FLOOR, DAIS.minZ(), DAIS.maxX(), FLOOR, DAIS.maxZ(), KeepPalette::paving);
        for (int step = 0; step < 4; step++) {
            int z1 = DAIS.maxZ() - 6 - 2 * step;
            int tread = step;
            c.fill(-16, 0, DAIS.minZ(), 16, tread, z1, (x, y, z) -> y == tread && z >= z1 - 1 ? CHISELED : BRICKS);
        }
        for (int s : new int[] {-1, 1}) {
            c.fill(s * 18, 0, DAIS.maxZ() - 2, s * 18, 3, DAIS.maxZ() - 2, BRICKS);
            c.brazier(s * 18, 4, DAIS.maxZ() - 2);
        }
    }

    /**
     * A seat nine blocks high, made for a giant and outgrown by 38-block Kaplan, its back of bell-frame oak bound in
     * iron and crowned with oak spikes.
     */
    private static void throne(KeepCanvas c) {
        int z0 = THRONE_Z;
        int back = DAIS.minZ();
        if (!c.touches(new Rect(-9, 9, back, z0))) {
            return;
        }
        c.fill(-7, 4, back, 7, 8, z0 - 2, (x, y, z) -> y == 8 ? POLISHED : BRICKS);
        for (int s : new int[] {-1, 1}) {
            c.fill(Math.min(s * 7, s * 9), 4, z0 - 6, Math.max(s * 7, s * 9), 12, z0, (x, y, z) -> y == 12 ? GILDED : BRICKS);
        }
        c.fill(-8, 9, back, 8, THRONE_BACK_TOP, back + 1, (x, y, z) -> y % 6 == 3 ? CHAIN_BAND : log(OAK_LOG, Direction.Axis.Y));
        for (int x = -8; x <= 8; x += 2) {
            int crown = THRONE_BACK_TOP + 1 + (8 - Math.abs(x)) / 2;
            c.fill(x, THRONE_BACK_TOP + 1, back, x, crown, back, log(OAK_LOG, Direction.Axis.Y));
            c.set(x, crown + 1, back, SPIKE);
        }
    }

    /** The donjon: a shell three blocks thick behind the throne, turrets at its corners, banners and lit windows. */
    private static void donjon(KeepCanvas c) {
        Rect d = DONJON;
        if (c.touches(new Rect(d.minX() - TURRET_R, d.maxX() + TURRET_R, d.minZ() - TURRET_R, d.maxZ() + TURRET_R))) {
            Rect in = new Rect(d.minX() + DONJON_WALL, d.maxX() - DONJON_WALL, d.minZ() + DONJON_WALL, d.maxZ() - DONJON_WALL);
            c.fill(d.minX(), 0, d.minZ(), d.maxX(), DONJON_TOP, d.maxZ(),
                    (x, y, z) -> in.holds(x, z) ? null : KeepPalette.wall(x, y, z));
            c.fill(in.minX(), FLOOR, in.minZ(), in.maxX(), FLOOR, in.maxZ(), POLISHED);
            for (int x = d.minX(); x <= d.maxX(); x++) {
                for (int z = d.minZ(); z <= d.maxZ(); z++) {
                    c.found(x, 0, z, 16, BLACKSTONE);
                }
            }
            c.crenels(d, DONJON_TOP + 1, KeepPalette::wall, x -> false);
            // Windows lit from within on the face over the throne, in rows.
            for (int y = 40; y <= DONJON_TOP - 8; y += 14) {
                for (int x = -24; x <= 24; x += 12) {
                    c.fill(x, y, d.maxZ(), x, y + 3, d.maxZ(), BARS);
                    c.fill(x, y, d.maxZ() - 1, x, y + 3, d.maxZ() - 1, GLOW);
                }
            }
            for (int xs : new int[] {d.minX(), d.maxX()}) {
                for (int zs : new int[] {d.minZ(), d.maxZ()}) {
                    KeepWards.tower(c, xs, zs, TURRET_R, TURRET_TOP);
                }
            }
            postern(c, d);
        }
        banners(c, d.maxZ() + 1);
    }

    /**
     * The postern: a round-headed door through the south face onto the dais, east of the throne's steps, and inside it
     * the lectern with Einhar's tally, continued past year 59 in his own hand, between two braziers. Nothing says what
     * it means; the keep shows it (docs/bosses/23-kaplan.md, "Who it is").
     */
    private static void postern(KeepCanvas c, Rect d) {
        c.fill(POSTERN_X - 1, 0, d.maxZ() - DONJON_WALL + 1, POSTERN_X + 1, POSTERN_TOP, d.maxZ(),
                (x, y, z) -> y == POSTERN_TOP && x != POSTERN_X ? null : KeepCanvas.AIR);
        c.lectern(POSTERN_X, 0, TALLY_Z, Direction.SOUTH, tally());
        for (int s : new int[] {-2, 2}) {
            c.brazier(POSTERN_X + s, 0, TALLY_Z);
        }
    }

    /** Einhar's tally, continued: a lore book (exile_core/exile/books/einhar_tally_continued.json). */
    private static ItemStack tally() {
        ItemStack book = new ItemStack(LoreBooks.BOOK.get());
        CompoundTag tag = new CompoundTag();
        tag.putString("book", TALLY_BOOK);
        book.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        book.set(DataComponents.ITEM_NAME, Component.literal("Einhar's Tally, Continued"));
        return book;
    }

    /** Two great hangings on the donjon's face: black cloth, an ember border, his axe in red. */
    private static void banners(KeepCanvas c, int z) {
        if (!c.touches(new Rect(-18, 18, z, z))) {
            return;
        }
        for (int s : new int[] {-1, 1}) {
            int cx = s * 15;
            c.fill(cx - 2, 22, z, cx + 2, 48, z, (x, y, zz) -> {
                int dx = x - cx;
                if (Math.abs(dx) == 2 || y == 48) {
                    return EDGE;
                }
                if (y == 22 && dx != 0) {
                    return null; // a forked foot
                }
                boolean haft = dx == 0 && y >= 28 && y <= 42;
                boolean blade = y >= 39 && y <= 44 && dx >= -1 && dx <= 1 && !(dx == 1 && y == 44);
                return haft || blade ? EMBLEM : CLOTH;
            });
        }
    }

    /** Lava pours from niches high in the hall walls into the Pit's side gaps, nine blocks clear of the oak. */
    private static void lavafalls(KeepCanvas c) {
        for (int s : new int[] {-1, 1}) {
            for (int z : LAVAFALL_Z) {
                if (!c.touches(s * HALL_WALL_IN, z, 2)) {
                    continue;
                }
                int x = s * HALL_WALL_IN;
                c.set(x, LAVAFALL_Y + 1, z, MAGMA);
                c.lavaSource(x, LAVAFALL_Y, z);
                c.set(x, LAVAFALL_Y - 1, z, MAGMA);
            }
        }
    }

    /** Fire cages hung on chains from the cavern's roof over the side gaps. */
    private static void cages(KeepCanvas c) {
        for (int s : new int[] {-1, 1}) {
            for (int z : CAGE_Z) {
                int x = s * CAGE_X;
                if (!c.touches(x, z, 1)) {
                    continue;
                }
                c.fill(x - 1, CAGE_Y, z - 1, x + 1, CAGE_Y + 1, z + 1, (xx, y, zz) -> xx == x && zz == z ? null : BARS);
                c.set(x, CAGE_Y - 1, z, BARS);
                c.brazier(x, CAGE_Y, z);
                c.chainUp(x, CAGE_Y + 2, z, TOP);
            }
        }
    }
}
