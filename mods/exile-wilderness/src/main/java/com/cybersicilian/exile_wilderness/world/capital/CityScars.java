package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_core.api.RealmSites;
import com.cybersicilian.exile_wilderness.city.CityHistory;
import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import com.cybersicilian.exile_wilderness.city.Rect;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import com.cybersicilian.exile_wilderness.world.GeneratedSign;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The set pieces a capital's history leaves in it (#3121): the ruined quarter, the memorial stone and the crypt that
 * {@link CityHistory} picks, laid over the finished city in each chunk's share. Vanilla blocks only. Every pick of a
 * block is by the spot's own random ({@link CityCanvas#rnd}), so the chunks agree.
 */
final class CityScars {
    /** How far above a building's top its roof is cleared. */
    private static final int ROOF = 16;
    /** The crypt: its floor this far under the plaza's first free block, its room this wide and long. */
    private static final int DEEP = 7, HALF = 2, LONG = 6;

    private CityScars() {}

    /** What a seat's site and account leave to show; {@link CityHistory#NONE} when they leave nothing. */
    static CityHistory history(RealmSites all, RealmSites.Placed seat) {
        Site s = seat.site();
        Optional<SiteAccount> told = seat.account();
        boolean razed = s.fell().filter(f -> f.how() == Site.How.RAZED).isPresent();
        boolean sacked = !razed && told.map(SiteAccount::lines).orElse(List.of()).stream()
                .map(l -> l.toLowerCase(Locale.ROOT))
                .anyMatch(l -> l.contains("sack") || l.contains("siege") || l.contains("besieg"));
        boolean crypt = s.house().isPresent() && all.sites().stream().anyMatch(p -> p.site().kind() == Site.Kind.TOMB
                && p.site().land().equals(s.land()) && p.site().house().equals(s.house()));
        return new CityHistory(razed ? CityHistory.Fate.RAZED : sacked ? CityHistory.Fate.SACKED : CityHistory.Fate.NONE,
                told.flatMap(SiteAccount::fell).map(SiteAccount.Fall::when).orElse(""),
                told.map(SiteAccount::dead).orElse(List.of()), told.flatMap(SiteAccount::house).orElse(""), crypt);
    }

    static void lay(CityCanvas c, CityPlan plan, CityHistory h) {
        if (h.none()) return;
        for (Building b : h.ruined(plan)) {
            if (c.touches(b.rect().grow(1))) ruin(c.lift(b.floorY()), b, h.fate() == CityHistory.Fate.RAZED);
        }
        h.memorial(plan).ifPresent(m -> {
            if (c.touches(new Rect(m[0] - 1, m[1] - 1, m[0] + 1, m[1] + 1))) {
                memorial(c.lift(plan.grid().height(m[0], m[1])), m[0], m[1], h);
            }
        });
        h.cryptDoor(plan).ifPresent(d -> {
            if (c.touches(new Rect(d[0] - HALF - 1, d[1] - 1, d[0] + HALF + 1, d[1] + LONG + 1))) {
                crypt(c.lift(plan.grid().height(d[0], d[1])), d[0], d[1], h);
            }
        });
    }

    /**
     * A building in ruin: everything above a ragged line is gone (a razed one keeps a few courses of wall, a sacked one
     * its ground floor), what would burn below it mostly is, and rubble lies on the floor.
     */
    private static void ruin(CityCanvas c, Building b, boolean razed) {
        Rect r = b.rect().grow(1);
        int[] cols = c.columns();
        int top = b.topY() + ROOF;
        for (int x = Math.max(r.x0(), cols[0]); x <= Math.min(r.x1(), cols[2]); x++) {
            for (int z = Math.max(r.z0(), cols[1]); z <= Math.min(r.z1(), cols[3]); z++) {
                int rag = Math.floorMod(CityCanvas.hash(x >> 1, z >> 1), 3) + Math.floorMod(CityCanvas.hash(x, z), 2);
                int cut = (razed ? 1 : b.height()) + rag;
                for (int y = cut; y <= top; y++) {
                    if (c.inside(x, y, z) && !c.get(x, y, z).isAir()) c.set(x, y, z, CityCanvas.AIR);
                }
                for (int y = 0; y < cut; y++) {
                    if (!c.inside(x, y, z)) continue;
                    BlockState s = c.get(x, y, z);
                    if (burns(s) && c.rnd(x, y, z).nextFloat() < (razed ? 0.8F : 0.4F)) c.set(x, y, z, CityCanvas.AIR);
                }
                if (b.rect().inset(1).contains(x, z) && c.inside(x, 0, z) && c.get(x, 0, z).isAir()) {
                    RandomSource rnd = c.rnd(x, -1, z);
                    float roll = rnd.nextFloat();
                    if (roll < 0.10F) c.set(x, 0, z, Blocks.GRAVEL.defaultBlockState());
                    else if (roll < 0.16F) c.set(x, 0, z, Blocks.COBBLESTONE.defaultBlockState());
                    else if (razed && roll < 0.20F) c.set(x, 0, z, Blocks.BASALT.defaultBlockState());
                }
            }
        }
    }

    private static boolean burns(BlockState s) {
        return s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS)
                || s.is(BlockTags.WOODEN_DOORS) || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(BlockTags.WOODEN_FENCES)
                || s.is(BlockTags.WOOL) || s.is(BlockTags.WOOL_CARPETS) || s.is(BlockTags.BEDS) || s.is(BlockTags.BANNERS);
    }

    /** The stone: a chiseled block, a course of brick and a cap, a sign on each face it has words for. */
    private static void memorial(CityCanvas c, int x, int z, CityHistory h) {
        c.set(x, 0, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        c.set(x, 1, z, Blocks.STONE_BRICKS.defaultBlockState());
        c.set(x, 2, z, Blocks.STONE_BRICK_SLAB.defaultBlockState());
        Direction[] faces = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        List<List<String>> words = h.inscription();
        for (int i = 0; i < Math.min(faces.length, words.size()); i++) {
            sign(c, x + faces[i].getStepX(), 1, z + faces[i].getStepZ(), faces[i], words.get(i));
        }
    }

    /**
     * The crypt: a trapdoor in the plaza's paving, a ladder down, and a brick vault under the square with two stone
     * coffins, a light, and the house's name on the far wall.
     */
    private static void crypt(CityCanvas c, int x, int z, CityHistory h) {
        BlockState brick = Blocks.STONE_BRICKS.defaultBlockState();
        int floor = -DEEP, roof = -3;
        for (int dx = -HALF - 1; dx <= HALF + 1; dx++) {
            for (int dz = -1; dz <= LONG; dz++) {
                for (int y = floor; y <= roof; y++) {
                    boolean shell = Math.abs(dx) == HALF + 1 || dz == -1 || dz == LONG || y == floor || y == roof;
                    c.set(x + dx, y, z + dz, shell ? brick : CityCanvas.AIR);
                }
            }
        }
        // the stair: a lid in the paving, the shaft through the fill and the vault's roof, the ladder on its north wall
        c.set(x, -1, z, CityCanvas.with(Blocks.SPRUCE_TRAPDOOR.defaultBlockState(), "half", "top"));
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = floor + 1; y <= -2; y++) {
            c.set(x, y, z - 1, brick);
            c.set(x, y, z, ladder);
        }
        BlockState coffin = Blocks.POLISHED_DEEPSLATE.defaultBlockState(), lid = Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState();
        for (int side : new int[] {-HALF, HALF}) {
            for (int dz = 2; dz <= 3; dz++) {
                c.set(x + side, floor + 1, z + dz, coffin);
                c.set(x + side, floor + 2, z + dz, lid);
            }
        }
        c.set(x, roof - 1, z + 3, CityCanvas.with(Blocks.SOUL_LANTERN.defaultBlockState(), "hanging", "true"));
        List<String> words = new ArrayList<>();
        words.add("Here lie");
        words.add("the dead of");
        words.add(h.house().isEmpty() ? "this house" : h.house());
        sign(c, x, floor + 2, z + LONG - 1, Direction.NORTH, words);
    }

    /** A waxed wall sign facing a side, hung on the block behind it. */
    private static void sign(CityCanvas c, int x, int y, int z, Direction facing, List<String> lines) {
        BlockPos p = c.world(x, y, z);
        if (!c.box.isInside(p)) return;
        c.level.setBlock(p, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing), 2);
        if (c.level.getBlockEntity(p) instanceof SignBlockEntity be) {
            SignText text = be.getFrontText();
            for (int i = 0; i < Math.min(4, lines.size()); i++) text = text.setMessage(i, Component.literal(lines.get(i)));
            GeneratedSign.write(be, text, c.level.registryAccess());
        }
    }

    static CompoundTag save(CityHistory h) {
        CompoundTag tag = new CompoundTag();
        tag.putString("fate", h.fate().name());
        tag.putString("when", h.when());
        tag.putString("house", h.house());
        tag.putBoolean("crypt", h.crypt());
        ListTag dead = new ListTag();
        for (String d : h.dead()) dead.add(StringTag.valueOf(d));
        tag.put("dead", dead);
        return tag;
    }

    /** A piece's history; none for a city laid before histories left set pieces. */
    static CityHistory load(CompoundTag tag) {
        if (!tag.contains("fate")) return CityHistory.NONE;
        CityHistory.Fate fate;
        try {
            fate = CityHistory.Fate.valueOf(tag.getString("fate"));
        } catch (IllegalArgumentException e) {
            fate = CityHistory.Fate.NONE;
        }
        List<String> dead = new ArrayList<>();
        ListTag list = tag.getList("dead", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) dead.add(list.getString(i));
        return new CityHistory(fate, tag.getString("when"), dead, tag.getString("house"), tag.getBoolean("crypt"));
    }
}
