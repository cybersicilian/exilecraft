package com.cybersicilian.exile_wilderness.world.olsyippius;

import static com.cybersicilian.exile_wilderness.world.olsyippius.OlsyippiusPlan.*;

import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.wonder.WonderBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The stack and the harbour (docs/places/olsyippius.md § The parts): the drum of rock the citadel stands on, raised
 * from under the sea bed; the quay round its foot with four piers, four lighthouses and the customs house; the four
 * ramps round the drum's face from the quay to the city's gates ({@link OlsyippiusPlan#ramp}); and, cut last, the sea
 * gate: a tunnel from the south quay to the lift under the spire, with the undercroft's two vaults off it.
 */
final class OlsyippiusStack {
    /** The city on the stack's top (exile/quarters/olsyippius.json). */
    static final String STYLE = "olsyippius";
    static final String UNDERCROFT_LOOT = "exile_wilderness:chests/olsyippius/undercroft";
    static final String CUSTOMS_LOOT = "exile_wilderness:chests/olsyippius/customs";
    private static final String ROCK = "minecraft:tuff|minecraft:tuff|minecraft:cobbled_deepslate|minecraft:stone|minecraft:tuff";
    private static final String WRACK = "minecraft:cobbled_deepslate|minecraft:dark_prismarine|minecraft:cobbled_deepslate|minecraft:tuff";
    private static final BlockState PAVING = OlsyippiusSpire.PAVING;
    private static final BlockState PALE = OlsyippiusSpire.PALE;
    private static final BlockState SLAB = Blocks.STONE_BRICK_SLAB.defaultBlockState();
    private static final BlockState TIMBER = Blocks.DARK_OAK_PLANKS.defaultBlockState();
    private static final BlockState PILE = Blocks.DARK_OAK_LOG.defaultBlockState();
    private static final BlockState COPPER = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
    private static final BlockState LIGHT = Blocks.SEA_LANTERN.defaultBlockState();
    /** The lighthouses stand on the quay's diagonals, this far along each axis; each is 5 by 5 and this high. */
    private static final int LIGHT_AT = 54;
    private static final int LIGHT_HIGH = 16;
    /** The customs house on the south quay, east of the sea gate. */
    private static final int CX0 = 6, CX1 = 14, CZ0 = 72, CZ1 = 80;
    /** The undercroft's vaults, either side of the sea gate's tunnel. */
    private static final int VAULT_NEAR = 4, VAULT_FAR = 14, VAULT_Z0 = 24, VAULT_Z1 = 40;

    /**
     * The gate toll (#3460): Exile Legends' toll post in the sea gate's west wall, {@link #TOLL_Z} south of the axis,
     * its boom across the tunnel's five open cells. The harbour council's law is fixed on it ({@code fixed}, the
     * post's own data): {@link #TOLL_PERMILLE} of what the goods you carry are worth, nothing for one who carries
     * none, as the toll ledger in the customs house says. The lift it guards is the quick way up; the four ramps are
     * the long one, and the stair is never shut.
     */
    static final String TOLL_POST = "exile_legends:toll_post[facing=east]";
    static final int TOLL_Z = DRUM - 5;
    static final int TOLL_PERMILLE = 50;

    private OlsyippiusStack() {
    }

    static void build(KeepCanvas c, WorldGenLevel level, BoundingBox box, BlockPos origin, int x0, int z0, long seed) {
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                double r = Math.hypot(x, z);
                if (r < DRUM) {
                    rock(c, x, z, CITY - 2);
                    c.set(x, CITY - 1, z, r >= CITY_RADIUS - 1 ? PAVING : WonderBlocks.vary(ROCK, x, CITY - 1, z));
                    // The drum's edge is kerbed except where a ramp's head meets it.
                    if (r >= DRUM - 1 && ramp(x, z) < 2 * CITY - 1) {
                        c.set(x, CITY, z, PALE);
                    }
                } else if (r < RIM && ramp(x, z) > 2 * QUAY + (r < SHELF ? 0 : 1)) {
                    int s = ramp(x, z);
                    if (r < SHELF) {
                        rock(c, x, z, (s >> 1) - 2);
                        c.set(x, (s >> 1) - 1, z, PAVING);
                        if ((s & 1) == 1) {
                            c.set(x, s >> 1, z, SLAB);
                        }
                    } else {
                        rock(c, x, z, (s + 1 >> 1) - 1);
                        c.set(x, s + 1 >> 1, z, PALE);
                    }
                } else if (r < QUAY_EDGE) {
                    rock(c, x, z, QUAY - 2);
                    c.set(x, QUAY - 1, z, r >= QUAY_EDGE - 1 ? PALE : PAVING);
                } else if (pier(x, z)) {
                    c.set(x, QUAY - 1, z, TIMBER);
                    int along = Math.max(Math.abs(x), Math.abs(z));
                    if (Math.min(Math.abs(x), Math.abs(z)) == PIER_HALF && Math.floorMod(along, 5) == 0) {
                        for (int y = BED; y < QUAY - 1; y++) {
                            c.set(x, y, z, PILE);
                        }
                        c.set(x, QUAY, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                    }
                }
                lighthouse(c, x, z);
            }
        }
        customs(c, level, box, origin, seed);
    }

    /** Rock from under the sea bed up to {@code top}: wrack-dark to just over the tide line, grey above. */
    private static void rock(KeepCanvas c, int x, int z, int top) {
        for (int y = BED; y <= top; y++) {
            c.set(x, y, z, WonderBlocks.vary(y <= WATER + 1 ? WRACK : ROCK, x, y, z));
        }
    }

    /** A lighthouse: a square tower of pale stone, a fire that never goes out on its top under a copper cap. */
    private static void lighthouse(KeepCanvas c, int x, int z) {
        int dx = Math.abs(Math.abs(x) - LIGHT_AT);
        int dz = Math.abs(Math.abs(z) - LIGHT_AT);
        if (dx > 2 || dz > 2) {
            return;
        }
        int top = QUAY + LIGHT_HIGH;
        for (int y = QUAY; y < top; y++) {
            c.set(x, y, z, Math.floorMod(y - QUAY, 6) == 5 ? COPPER : PALE);
        }
        if (dx == 0 && dz == 0) {
            c.brazier(x, top, z);
        } else if (dx == 2 && dz == 2) {
            for (int y = top; y < top + 3; y++) {
                c.set(x, y, z, Blocks.DIORITE_WALL.defaultBlockState());
            }
        }
        c.set(x, top + 3, z, COPPER);
    }

    /** The customs house: one room of stone under a copper roof, the toll ledger on its lectern, bonded goods in barrels. */
    private static void customs(KeepCanvas c, WorldGenLevel level, BoundingBox box, BlockPos origin, long seed) {
        for (int x = CX0; x <= CX1; x++) {
            for (int z = CZ0; z <= CZ1; z++) {
                boolean wall = x == CX0 || x == CX1 || z == CZ0 || z == CZ1;
                boolean door = x == CX0 && z == (CZ0 + CZ1) / 2;
                boolean window = (z == CZ0 || z == CZ1) && x == (CX0 + CX1) / 2;
                for (int y = QUAY; y < QUAY + 4; y++) {
                    BlockState s = !wall || door && y < QUAY + 2 ? KeepCanvas.AIR
                            : window && y == QUAY + 1 ? Blocks.GLASS.defaultBlockState() : PAVING;
                    c.set(x, y, z, s);
                }
                c.set(x, QUAY + 4, z, COPPER);
            }
        }
        int mid = (CZ0 + CZ1) / 2;
        c.lectern(CX1 - 1, QUAY, mid, Direction.WEST, OlsyippiusBooks.tollLedger());
        c.set(CX1 - 1, QUAY + 3, mid, LIGHT);
        for (int z : new int[] {CZ0 + 1, CZ1 - 1}) {
            WonderBlocks.loot(level, box, origin.offset(CX1 - 1, QUAY, z), Blocks.BARREL.defaultBlockState(), CUSTOMS_LOOT, seed);
        }
    }

    /**
     * The sea gate: a tunnel five wide from the south quay under the ramp's head and the city to the lift's landing
     * under the spire, lit from its walls, and the undercroft's two vaults off it, where the city keeps what the
     * ships bring. Cut after everything over it is laid.
     */
    static void seaGate(KeepCanvas c, WorldGenLevel level, BoundingBox box, BlockPos origin, long seed) {
        for (int z = 4; z <= RIM; z++) {
            for (int x = -3; x <= 3; x++) {
                c.set(x, QUAY - 1, z, PAVING);
                for (int y = QUAY; y < QUAY + 5; y++) {
                    boolean open = Math.abs(x) <= 2 && (y < QUAY + 3 || Math.abs(x) <= 1 && y == QUAY + 3);
                    boolean lamp = Math.abs(x) == 3 && y == QUAY + 2 && Math.floorMod(z, 8) == 0;
                    c.set(x, y, z, open ? KeepCanvas.AIR : lamp ? LIGHT : z >= DRUM - 1 ? PALE : PAVING);
                }
            }
        }
        int mid = (VAULT_Z0 + VAULT_Z1) / 2;
        for (int side = -1; side <= 1; side += 2) {
            for (int a = VAULT_NEAR; a <= VAULT_FAR; a++) {
                for (int z = VAULT_Z0; z <= VAULT_Z1; z++) {
                    int x = side * a;
                    boolean pillar = a == (VAULT_NEAR + VAULT_FAR) / 2 && (z == VAULT_Z0 + 4 || z == VAULT_Z1 - 4);
                    c.set(x, QUAY - 1, z, PAVING);
                    for (int y = QUAY; y < QUAY + 5; y++) {
                        c.set(x, y, z, pillar ? PALE : KeepCanvas.AIR);
                    }
                    if (a == (VAULT_NEAR + VAULT_FAR) / 2 && z == mid) {
                        c.set(x, QUAY + 5, z, LIGHT);
                    }
                    if (a == VAULT_FAR && Math.floorMod(z - VAULT_Z0, 4) == 2) {
                        WonderBlocks.loot(level, box, origin.offset(x, QUAY, z), Blocks.BARREL.defaultBlockState(),
                                UNDERCROFT_LOOT, seed);
                    }
                }
            }
            for (int y = QUAY; y < QUAY + 2; y++) {
                c.set(side * 3, y, mid, KeepCanvas.AIR);
            }
        }
        toll(level, box, origin);
    }

    /**
     * Stands the toll post in the tunnel's west wall with the council's share fixed on it; the post lays its own
     * boom once its chunk is live. Without Exile Legends there is no post and the gate stands open.
     */
    private static void toll(WorldGenLevel level, BoundingBox box, BlockPos origin) {
        BlockPos at = origin.offset(-3, QUAY, TOLL_Z);
        BlockState post = WonderBlocks.state(TOLL_POST, KeepCanvas.AIR);
        if (!box.isInside(at) || post.isAir()) {
            return;
        }
        level.setBlock(at, post, 2);
        level.setBlock(at.above(), KeepCanvas.AIR, 2); // the post and its board stand taller than one block
        if (level.getBlockEntity(at) instanceof BlockEntity be) {
            CompoundTag law = new CompoundTag();
            law.putInt("fixed", TOLL_PERMILLE);
            be.loadCustomOnly(law, level.registryAccess());
            be.setChanged();
        }
    }
}
