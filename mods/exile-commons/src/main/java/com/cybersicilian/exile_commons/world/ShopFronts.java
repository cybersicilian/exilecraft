package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_commons.economy.ShopRank;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Every trader's own shop, standing in the world (Ian, 2026-12-17: "anyone who is selling things should have a shop
 * block"). What a trader's work and sales bring in is their turnover ({@link Townsperson#turnover}), and it sets their
 * {@link ShopRank}: a table in the lowest room of their house, then a stall, a shop and, in a town with a market
 * building, an emporium in it. When the rank moves the old shop is taken down and the new one put up.
 *
 * <p>The town puts its shops up itself, a couple a pass, the best earners first, only where they leave room to walk all
 * round; a trader with no room for the size they have earned keeps the one they have. A shop somebody breaks gives
 * nothing back and is put up again later. Where each stands is saved with the town.
 */
public final class ShopFronts {
    /** Searches for a place, in one pass over a town, and ticks until a trader who found none looks again. */
    static final int PLACED_A_PASS = 2, LOOK_AGAIN = 6000;
    /** How far from the square, and from the middle of a market building, a place is looked for. */
    static final int SQUARE_REACH = 20, MARKET_REACH = 8;
    /** A trader's house, from their bed: how far out, down and up, and the most floor looked over. */
    static final int HOME_REACH = 12, HOME_DOWN = 8, HOME_UP = 4, HOME_CELLS = 600;
    /** Ground the town works or walks, where no shop is set. */
    private static final Set<DistrictKind> WORKED = EnumSet.of(DistrictKind.FIELD, DistrictKind.MINE, DistrictKind.WOODLOT,
            DistrictKind.PASTURE, DistrictKind.ROAD, DistrictKind.FISHERY, DistrictKind.GARDEN, DistrictKind.HUNTING_GROUND);

    /** A standing shop: its rank, the block at its keeper's right hand, which way it faces, and where its keeper stands. */
    public record Front(ShopRank rank, BlockPos pos, Direction facing, BlockPos stand) {
        /** Every block of it. */
        public List<BlockPos> cells() {
            List<BlockPos> out = new ArrayList<>();
            for (int i = 0; i < rank.width; i++) out.add(pos.relative(facing.getCounterClockWise(), i));
            return out;
        }
    }

    /** Whether a town's builders have put up, or will put up, something on {@code x0..x1, z0..z1} (Exile Command's sites). */
    @FunctionalInterface
    public interface Ground {
        boolean taken(ServerLevel level, SettlementData.Town town, int x0, int z0, int x1, int z1);
    }

    public static volatile Ground ground = (level, town, x0, z0, x1, z1) -> false;
    /** A spot in a market building the town has raised, if it has (Exile Command's blueprints). */
    public static volatile Function<SettlementData.Town, Optional<BlockPos>> marketBuilding = town -> Optional.empty();

    private ShopFronts() {}

    static Block block(ShopRank rank) {
        return switch (rank) {
            case CELLAR -> CommonsRegistries.CELLAR_COUNTER.get();
            case STALL -> CommonsRegistries.MARKET_STALL.get();
            case SHOP -> CommonsRegistries.SHOP_COUNTER.get();
            case EMPORIUM -> CommonsRegistries.EMPORIUM_COUNTER.get();
        };
    }

    /** Whether a person sells anything: a calling, a trade, or a basket of the town's spare goods; no child, no watch. */
    static boolean sells(Settlement s, Townsperson p) {
        if (p.isChild(s.day) || Duties.is(p.profession)) return false;
        return p.isSpecialist() || p.profession != null && DailyTick.professions.containsKey(p.profession) || TownShop.hawks(s, p);
    }

    /** The day's trade: what each one's work was worth, and a little for a calling or one of the town's named shops. */
    static void day(ServerLevel level, SettlementData.Town town) {
        Settlement s = town.settlement;
        if (town.charteredBy != null && (town.guildMerchant == null || s.person(town.guildMerchant).isEmpty())) {
            var leader = com.cybersicilian.exile_core.character.Characters.awake(level.getServer(), town.charteredBy);
            if (leader != null && com.cybersicilian.exile_core.skills.TradePerks.extraMerchants(leader) > 0) {
                Townsperson newcomer = new Townsperson(UUID.randomUUID(), null);
                if (s.settle(newcomer)) {
                    town.guildMerchant = newcomer.id;
                    SettlementData.get(level.getServer()).setDirty();
                }
            }
        }
        Set<UUID> named = TownShops.keepers(level, town).keySet();
        double prices = Math.max(1e-6, s.market.level());
        for (Townsperson p : s.people) {
            Profession job = p.profession == null || p.isChild(s.day) ? null : DailyTick.professions.get(p.profession);
            double earned = job == null ? 0 : Math.max(0, s.pay(p, job, DailyTick.goods)) / prices;
            if (p.isSpecialist() || named.contains(p.id)) earned += ShopRank.CALLING;
            p.turnover = ShopRank.day(p.turnover, earned);
        }
    }

    /** A sale to a customer, on top of the day's trade. */
    static void sold(Settlement s, Townsperson p, long copper) {
        s.retailReceipt.accept(p.id,copper);
        p.turnover += copper / Math.max(1e-6, s.market.level());
    }

    public static Optional<Front> of(SettlementData.Town town, UUID person) {
        return Optional.ofNullable(town.shops.get(person));
    }

    /** Kinds of goods this person's shop carries beyond their own line. */
    static int extras(SettlementData.Town town, UUID person) {
        return of(town, person).map(f -> f.rank.extras).orElse(0);
    }

    /** Takes down the shops of those gone, then puts up, or moves up, a couple of those whose trade has earned it. */
    static void tend(ServerLevel level, SettlementData.Town town) {
        Settlement s = town.settlement;
        for (Iterator<Map.Entry<UUID, Front>> it = town.shops.entrySet().iterator(); it.hasNext();) {
            Map.Entry<UUID, Front> e = it.next();
            if (s.person(e.getKey()).filter(p -> sells(s, p)).isPresent() || !loaded(level, e.getValue())) continue;
            clear(level, e.getKey(), e.getValue());
            it.remove();
        }
        town.shopLooked.keySet().removeIf(id -> s.person(id).isEmpty());
        Optional<BlockPos> market = Optional.ofNullable(town.marketHall).or(() -> marketBuilding.apply(town));
        List<Townsperson> sellers = new ArrayList<>(s.people.stream().filter(p -> sells(s, p)).toList());
        sellers.sort(Comparator.comparingDouble((Townsperson p) -> -p.turnover).thenComparing(p -> p.id));
        int looked = 0;
        for (Townsperson p : sellers) {
            Front now = town.shops.get(p.id);
            if (now != null && !loaded(level, now)) continue;
            boolean stands = now != null && stands(level, p.id, now);
            ShopRank rank = ShopRank.of(p.turnover, now == null ? null : now.rank, market.isPresent());
            if (stands && now.rank == rank) continue;
            if (level.getGameTime() - town.shopLooked.getOrDefault(p.id, -(long) LOOK_AGAIN) < LOOK_AGAIN) continue;
            town.shopLooked.put(p.id, level.getGameTime());
            place(level, town, p, rank, stands ? now : null, market).ifPresent(next -> {
                if (now != null) clear(level, p.id, now);
                lay(level, p.id, next);
                town.shops.put(p.id, next);
            });
            if (++looked >= PLACED_A_PASS) return;
        }
    }

    /**
     * Where the shop goes: the biggest size up to {@code rank} there is room for, or empty to leave things as they are.
     * Someone stepping down never takes a size under the one they fall to while their old shop stands.
     */
    private static Optional<Front> place(ServerLevel level, SettlementData.Town town, Townsperson p, ShopRank rank,
                                         Front standing, Optional<BlockPos> market) {
        for (int i = rank.ordinal(); i >= 0; i--) {
            ShopRank r = ShopRank.values()[i];
            if (standing != null && (r == standing.rank || r != rank && r.ordinal() < standing.rank.ordinal())) return Optional.empty();
            Optional<Front> at = r == ShopRank.CELLAR ? atHome(level, town, p)
                    : p.post != null ? Optional.empty()
                    : market.flatMap(m -> about(level, town, r, m, MARKET_REACH, true))
                            .or(() -> r == ShopRank.EMPORIUM ? Optional.empty() : about(level, town, r, town.square(), SQUARE_REACH, false));
            if (at.isPresent()) return at;
        }
        return Optional.empty();
    }

    // ---- the cellar: in the trader's own house, as low as it goes ----

    private static Optional<Front> atHome(ServerLevel level, SettlementData.Town town, Townsperson p) {
        SettlementData.Town.PlacedRoom shop = town.workrooms.get(p.id);
        BlockPos from = p.bed != null ? BlockPos.of(p.bed) : shop != null ? shop.min() : null;
        if (from == null || !level.isLoaded(from)) return Optional.empty();
        Set<BlockPos> floor = floor(level, from);
        List<BlockPos> low = new ArrayList<>(floor);
        low.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingDouble(c -> c.distSqr(from)).thenComparing(BlockPos::asLong));
        for (boolean open : new boolean[] {true, false}) {   // in the open floor first, so nobody is walled in; else along a wall
            for (BlockPos c : low) {
                Front f = open ? inOpen(level, floor, c) : byWall(level, floor, c);
                if (f != null) return Optional.of(f);
            }
        }
        return Optional.empty();
    }

    /** With floor all round it: it faces the way the room runs longest, its keeper behind. */
    private static Front inOpen(ServerLevel level, Set<BlockPos> floor, BlockPos c) {
        if (!level.getBlockState(c).isAir()) return null;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (!floor.contains(c.offset(dx, 0, dz))) return null;
        Direction best = Direction.NORTH;
        int most = -1;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int run = 0;
            while (run < 5 && floor.contains(c.relative(d, run + 1))) run++;
            if (run > most) {
                most = run;
                best = d;
            }
        }
        return new Front(ShopRank.CELLAR, c, best, c.relative(best.getOpposite()));
    }

    /** Against a wall, with the way past it left open: its keeper stands at its side. */
    private static Front byWall(ServerLevel level, Set<BlockPos> floor, BlockPos c) {
        if (!level.getBlockState(c).isAir()) return null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos wall = c.relative(d.getOpposite()), front = c.relative(d);
            if (!level.getBlockState(wall).isFaceSturdy(level, wall, d)) continue;
            BlockPos a = front.relative(d.getClockWise()), b = front.relative(d.getCounterClockWise());
            if (floor.contains(front) && floor.contains(a) && floor.contains(b)) return new Front(ShopRank.CELLAR, c, d, a);
        }
        return null;
    }

    /** The floor of a house that can be walked to, under its roof, from beside {@code bed}: stairs and ladders too. */
    private static Set<BlockPos> floor(ServerLevel level, BlockPos bed) {
        Set<BlockPos> seen = new HashSet<>();
        java.util.ArrayDeque<BlockPos> next = new java.util.ArrayDeque<>();
        for (BlockPos p : BlockPos.betweenClosed(bed.offset(-2, -1, -2), bed.offset(2, 1, 2))) {
            if (indoors(level, p) && seen.add(p.immutable())) next.add(p.immutable());
        }
        Set<BlockPos> out = new HashSet<>();
        while (!next.isEmpty() && out.size() < HOME_CELLS) {
            BlockPos at = next.poll();
            if (walkable(level, at)) out.add(at);
            boolean ladder = level.getBlockState(at).is(net.minecraft.tags.BlockTags.CLIMBABLE);
            List<BlockPos> steps = new ArrayList<>();
            for (Direction d : Direction.Plane.HORIZONTAL) for (int dy = -1; dy <= 1; dy++) steps.add(at.relative(d).above(dy));
            if (ladder) steps.add(at.above());
            steps.add(at.below());
            for (BlockPos p : steps) {
                if (Math.abs(p.getX() - bed.getX()) > HOME_REACH || Math.abs(p.getZ() - bed.getZ()) > HOME_REACH
                        || p.getY() < bed.getY() - HOME_DOWN || p.getY() > bed.getY() + HOME_UP) continue;
                if (!seen.contains(p) && indoors(level, p)) {
                    seen.add(p);
                    next.add(p);
                }
            }
        }
        return out;
    }

    /** A cell a person fits in, under a roof: floor, stair or ladder. */
    private static boolean indoors(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p) || level.canSeeSky(p)) return false;
        boolean ladder = level.getBlockState(p).is(net.minecraft.tags.BlockTags.CLIMBABLE)
                || level.getBlockState(p.below()).is(net.minecraft.tags.BlockTags.CLIMBABLE);
        return ladder || walkable(level, p);
    }

    /** Somewhere to stand: something underfoot, and nothing in the way of feet or head. */
    private static boolean walkable(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockPos under = p.below(), head = p.above();
        return !level.getBlockState(under).getCollisionShape(level, under).isEmpty()
                && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty()
                && level.getBlockState(head).getCollisionShape(level, head).isEmpty() && level.getFluidState(head).isEmpty();
    }

    // ---- stalls and bigger: by the market, else by the square ----

    /** The nearest place to {@code middle} a shop of {@code rank} fits with room to walk all round it, facing the middle. */
    private static Optional<Front> about(ServerLevel level, SettlementData.Town town, ShopRank rank, BlockPos middle, int reach,
                                         boolean market) {
        for (int r = 2; r <= reach; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos column = middle.offset(dx, 0, dz);
                    if (!level.isLoaded(column)) continue;
                    Direction facing = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST)
                            : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
                    List<Integer> levels = new ArrayList<>();
                    if (market) levels.addAll(List.of(middle.getY(), middle.getY() - 1, middle.getY() + 1));
                    else if (town.below() > 0) levels.add(town.center.getY());   // a cavern town's floor, not the ground over it
                    else levels.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()));
                    for (int y : levels) {
                        Front f = new Front(rank, column.atY(y), facing, stand(rank, column.atY(y), facing));
                        if (fits(level, town, f, market)) return Optional.of(f);
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static BlockPos stand(ShopRank rank, BlockPos pos, Direction facing) {
        return pos.relative(facing.getCounterClockWise(), rank.width / 2).relative(facing.getOpposite());
    }

    private static boolean fits(ServerLevel level, SettlementData.Town town, Front f, boolean market) {
        Direction side = f.facing.getCounterClockWise();
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (int i = -1; i <= f.rank.width; i++) {
            for (int j = -1; j <= 1; j++) {
                BlockPos c = f.pos.relative(side, i).relative(f.facing, j);
                if (!walkable(level, c)) return false;
                x0 = Math.min(x0, c.getX());
                z0 = Math.min(z0, c.getZ());
                x1 = Math.max(x1, c.getX() + 1);
                z1 = Math.max(z1, c.getZ() + 1);
            }
        }
        for (BlockPos c : f.cells()) {
            var under = level.getBlockState(c.below());
            if (!level.getBlockState(c).canBeReplaced() || !level.getBlockState(c.above()).canBeReplaced()
                    || !under.isFaceSturdy(level, c.below(), Direction.UP) || under.is(Blocks.DIRT_PATH)
                    || under.getBlock() instanceof FarmBlock) return false;
            if (!market && town.districts.at(c.getX(), c.getZ()).stream().anyMatch(d -> WORKED.contains(d.kind))) return false;
        }
        return market || !ground.taken(level, town, x0, z0, x1, z1);
    }

    // ---- putting up and taking down ----

    private static boolean loaded(ServerLevel level, Front f) {
        return f.cells().stream().allMatch(level::isLoaded);
    }

    private static boolean stands(ServerLevel level, UUID keeper, Front f) {
        return f.cells().stream().allMatch(c -> level.getBlockState(c).is(block(f.rank))
                && level.getBlockEntity(c) instanceof MarketStallBlockEntity b && keeper.equals(b.keeper()));
    }

    static void lay(ServerLevel level, UUID keeper, Front f) {
        for (BlockPos c : f.cells()) {
            if (!level.getBlockState(c.above()).isAir()) level.removeBlock(c.above(), false);   // tall grass, snow
            level.setBlock(c, block(f.rank).defaultBlockState().setValue(MarketStallBlock.FACING, f.facing), Block.UPDATE_ALL);
            if (level.getBlockEntity(c) instanceof MarketStallBlockEntity b) b.keeper(keeper);
        }
    }

    /** Takes down what stands of a shop: only the blocks put up for this keeper. */
    private static void clear(ServerLevel level, UUID keeper, Front f) {
        for (BlockPos c : f.cells()) {
            if (level.getBlockEntity(c) instanceof MarketStallBlockEntity b && keeper.equals(b.keeper())) level.removeBlock(c, false);
        }
    }

    // ---- saving ----

    static ListTag save(Map<UUID, Front> shops) {
        ListTag out = new ListTag();
        shops.forEach((id, f) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("keeper", id);
            t.putString("rank", f.rank.name());
            t.putLong("pos", f.pos.asLong());
            t.putInt("facing", f.facing.get2DDataValue());
            t.putLong("stand", f.stand.asLong());
            out.add(t);
        });
        return out;
    }

    static void load(ListTag list, Map<UUID, Front> into) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            for (ShopRank r : ShopRank.values()) {
                if (r.name().equals(t.getString("rank"))) into.put(t.getUUID("keeper"), new Front(r, BlockPos.of(t.getLong("pos")),
                        Direction.from2DDataValue(t.getInt("facing")), BlockPos.of(t.getLong("stand"))));
            }
        }
    }

    /** The tag a town's shops are saved as. */
    static ListTag read(CompoundTag town) { return town.getList("shops", Tag.TAG_COMPOUND); }
}
