package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The roped-stockpile playtest (#228) as game tests ({@code ./gradlew :exile-core:runGameTestServer}). A survival
 * fake player goes through the real interaction path ({@code ServerPlayerGameMode.useItemOn} and
 * {@code destroyBlock}): plant four stick posts, rope them with too little cordage, then enough, pile blocks to 8 and
 * take them back one at a time, lower and raise the ceiling, cut the ropes, break a post, and load an old stake.
 *
 * <p>The template {@code stockpile_ground} is 7x4x6 of air. The ground is a 6x5 stone floor at relative y 0 with
 * posts at its corners on y 1, so the stockpile is the 4x3 strictly inside them. Rope lengths 5, 4, 5, 4 cost
 * 2, 1, 2, 1 cordage (4 blocks each, rounded up): 6 in all.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StockpileGameTest {
    private static final List<BlockPos> CORNERS = List.of(new BlockPos(0, 1, 0), new BlockPos(5, 1, 0),
            new BlockPos(5, 1, 4), new BlockPos(0, 1, 4));
    private static final int ROPE_COST = 6;

    private StockpileGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void ropedPostsFormAndCutDissolves(GameTestHelper h) {
        FakePlayer p = player(h);
        floor(h);
        plantPosts(h, p);
        // Short by one: the last rope is refused and nothing forms.
        hold(p, new ItemStack(Items.STRING, ROPE_COST - 1));
        for (BlockPos c : CORNERS) use(h, p, c);
        use(h, p, CORNERS.get(0));
        if (area(h) != null) throw new GameTestAssertException("a stockpile formed with too little cordage");
        StickPostBlockEntity last = post(h, CORNERS.get(3));
        if (last.ropeTo(h.absolutePos(CORNERS.get(0))) != null) throw new GameTestAssertException("a rope was strung without its cordage");
        if (!p.getMainHandItem().isEmpty()) throw new GameTestAssertException("expected all 5 cordage spent, " + p.getMainHandItem().getCount() + " left");
        // One more cordage closes the loop (the player still holds the rope from the last post).
        hold(p, new ItemStack(Items.STRING, 1));
        use(h, p, CORNERS.get(0));
        Stockpiles.Area a = area(h);
        if (a == null) throw new GameTestAssertException("closing the loop made no stockpile");
        if (a.maxX() - a.minX() + 1 != 4 || a.maxZ() - a.minZ() + 1 != 3 || a.height() != 2) {
            throw new GameTestAssertException("expected a 4x3 stockpile 2 high, got " + a);
        }
        BlockPos cell = new BlockPos(a.minX(), a.y(), a.minZ());
        var stores = StockpileService.INSTANCE;
        var data = StockpileData.get(h.getLevel());
        data.setOwner(a, p.getUUID());
        ItemStack log = new ItemStack(Items.OAK_LOG);
        for (boolean simulate : new boolean[] {true, false}) {
            h.assertTrue(!stores.putFixedNear(h.getLevel(), cell, 0, log, simulate).isEmpty(),
                    "public delivery into a privately roped yard");
        }
        data.setOwner(a, null);
        h.assertTrue(stores.putFixedNear(h.getLevel(), cell, 0, log, true).isEmpty(),
                "a free public yard could not store a log");
        h.assertTrue(stores.putFixedNear(h.getLevel(), cell, 0, log, false).isEmpty(), "public log was refused");
        h.assertTrue(stores.fixedAvailable(h.getLevel(), cell, 0).getOrDefault(Items.OAK_LOG, 0) == 1,
                "one visible public unit");
        h.assertTrue(stores.fixedContents(h.getLevel(), cell.below(), cell.above()).orElseThrow()
                .getOrDefault(net.minecraft.resources.ResourceLocation.withDefaultNamespace("oak_log"), 0L) == 1L,
                "the full-height census missed a fixed unit");
        data.setOwner(a, p.getUUID());
        for (boolean simulate : new boolean[] {true, false}) {
            h.assertTrue(stores.fixedAvailable(h.getLevel(), cell, 0).isEmpty(), "private goods reached a quote");
            h.assertTrue(stores.fixedContents(h.getLevel(), cell.below(), cell.above()).orElseThrow().isEmpty(),
                    "private goods reached the settlement census");
            h.assertTrue(stores.takeFixedNear(h.getLevel(), cell, 0, s -> s.is(Items.OAK_LOG), 1, simulate).isEmpty(),
                    "private log reached a public carrier");
        }
        data.setOwner(a, null);
        h.assertTrue(stores.takeFixedNear(h.getLevel(), cell, 0, s -> s.is(Items.OAK_LOG), 1, false).getCount() == 1,
                "public log was not issued once");
        h.assertTrue(stores.takeFixedNear(h.getLevel(), cell, 0, s -> true, 1, false).isEmpty(), "log issued twice");
        data.setOwner(a, p.getUUID());
        // Shears on a post cut both its ropes; the stockpile dissolves and their cordage (2 + 1) drops.
        hold(p, new ItemStack(Items.SHEARS));
        use(h, p, CORNERS.get(0));
        if (area(h) != null) throw new GameTestAssertException("cutting the ropes left the stockpile standing");
        if (!post(h, CORNERS.get(0)).ropes().isEmpty()) throw new GameTestAssertException("the cut post still has ropes");
        h.assertItemEntityCountIs(Items.STRING, CORNERS.get(0), 2.0, 3);
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void pilesFillToEightAndBreakBackOneAtATime(GameTestHelper h) {
        FakePlayer p = player(h);
        stockpile(h, p);
        int per = StockpileSizeTable.INSTANCE.perCell();
        BlockPos cell = new BlockPos(1, 1, 1);
        h.setBlock(cell, Blocks.COBBLESTONE);
        hold(p, new ItemStack(Items.COBBLESTONE, per));
        for (int n = 2; n <= per; n++) {
            use(h, p, cell);
            int count = pileCount(h, cell);
            if (count != n) throw new GameTestAssertException("pile should hold " + n + ", holds " + count);
        }
        // A full pile takes no more: the block is set down on top as usual.
        use(h, p, cell);
        if (pileCount(h, cell) != per) throw new GameTestAssertException("a full pile took another block");
        h.assertBlockPresent(Blocks.COBBLESTONE, cell.above());
        h.setBlock(cell.above(), Blocks.AIR);
        hold(p, ItemStack.EMPTY);
        for (int n = per - 1; n >= 1; n--) {
            p.gameMode.destroyBlock(h.absolutePos(cell));
            int count = pileCount(h, cell);
            if (count != n) throw new GameTestAssertException("breaking should leave " + n + ", left " + count);
        }
        p.gameMode.destroyBlock(h.absolutePos(cell));
        h.assertBlockNotPresent(StockpileRegistry.PILE.get(), cell);
        int back = p.getInventory().countItem(Items.COBBLESTONE);
        if (back < per - 1) throw new GameTestAssertException("expected " + (per - 1) + " cobblestone back in hand, got " + back);
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void ceilingLowersAndRaisesHeight(GameTestHelper h) {
        FakePlayer p = player(h);
        stockpile(h, p);
        BlockPos upper = new BlockPos(2, 2, 2);
        h.setBlock(upper.below(), Blocks.COBBLESTONE);
        h.setBlock(upper, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE));
        h.runAfterDelay(2, () -> {
            assertTally(h, 3, 2);
            // An unsupported block over a separate column lowers the live height to 1.
            BlockPos roof = new BlockPos(3, 2, 2);
            h.setBlock(roof, Blocks.OAK_PLANKS);
            h.runAfterDelay(2, () -> {
                Stockpiles.Area low = area(h);
                if (low == null || low.height() != 1) throw new GameTestAssertException("ceiling should lower the height to 1, got " + low);
                h.assertBlockPresent(Blocks.OAK_SLAB, upper);
                assertTally(h, 1, 0);
                h.setBlock(roof, Blocks.AIR);
                h.runAfterDelay(2, () -> {
                    Stockpiles.Area high = area(h);
                    if (high == null || high.height() != 2) throw new GameTestAssertException("height should return to its cap 2, got " + high);
                    assertTally(h, 3, 2);
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "stockpile_ground")
    public static void breakingAPostDissolvesAndDropsRopes(GameTestHelper h) {
        FakePlayer p = player(h);
        stockpile(h, p);
        hold(p, ItemStack.EMPTY);
        p.gameMode.destroyBlock(h.absolutePos(CORNERS.get(2)));
        h.assertBlockNotPresent(StockpileRegistry.STICK_POST.get(), CORNERS.get(2));
        if (area(h) != null) throw new GameTestAssertException("breaking a corner post left the stockpile standing");
        // Its two ropes (lengths 4 and 5) give back 1 + 2 cordage.
        h.assertItemEntityCountIs(Items.STRING, CORNERS.get(2), 2.0, 3);
        if (post(h, CORNERS.get(1)).ropeTo(h.absolutePos(CORNERS.get(2))) != null) {
            throw new GameTestAssertException("the neighbour post kept a rope to the broken one");
        }
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void oldStakeBecomesAPost(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at.below(), Blocks.STONE);
        h.setBlock(at, StorageRegistry.STAKE.get());
        h.succeedWhen(() -> h.assertBlockPresent(StockpileRegistry.STICK_POST.get(), at));
    }

    // --- helpers ----------------------------------------------------------------------------------------------

    private static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(id, "stockpile_" + id.toString().substring(0, 8)));
        Vec3 at = Vec3.atCenterOf(h.absolutePos(new BlockPos(2, 1, 2)));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x <= 5; x++) for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    private static void plantPosts(GameTestHelper h, FakePlayer p) {
        hold(p, new ItemStack(Items.STICK, CORNERS.size()));
        for (BlockPos c : CORNERS) {   // a plain use plants a post; a sneak-use lays the stick to whittle
            use(h, p, c.below());
            h.assertBlockPresent(StockpileRegistry.STICK_POST.get(), c);
        }
        if (!p.getMainHandItem().isEmpty()) throw new GameTestAssertException("planting should use one stick per post");
    }

    /** Floor, posts and a closed rope loop with exactly enough cordage. */
    private static void stockpile(GameTestHelper h, FakePlayer p) {
        floor(h);
        plantPosts(h, p);
        hold(p, new ItemStack(Items.STRING, ROPE_COST));
        for (BlockPos c : CORNERS) use(h, p, c);
        use(h, p, CORNERS.get(0));
        if (area(h) == null) throw new GameTestAssertException("the rope loop made no stockpile");
    }

    private static void hold(FakePlayer p, ItemStack s) { p.setItemInHand(InteractionHand.MAIN_HAND, s); }

    /** Uses the held item on the top face of the block at {@code rel}, as a right-click would. */
    private static void use(GameTestHelper h, FakePlayer p, BlockPos rel) {
        BlockPos abs = h.absolutePos(rel);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false);
        p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static StickPostBlockEntity post(GameTestHelper h, BlockPos rel) {
        if (h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof StickPostBlockEntity be) return be;
        throw new GameTestAssertException("no stick post at " + rel);
    }

    @Nullable
    private static Stockpiles.Area area(GameTestHelper h) {
        return StockpileData.get(h.getLevel()).containing(h.absolutePos(new BlockPos(2, 1, 2)));
    }

    private static void assertTally(GameTestHelper h, int used, int slabs) {
        Stockpiles.Area a = area(h);
        if (a == null || !(h.getLevel().getBlockEntity(StockpileData.block(a.stakeA())) instanceof StickPostBlockEntity post)) {
            throw new GameTestAssertException("the stockpile has no tally post");
        }
        int countedSlabs = post.lines().stream().filter(line -> line.item() == Items.OAK_SLAB)
                .mapToInt(StickPostBlockEntity.TallyLine::count).sum();
        if (post.used() != used || countedSlabs != slabs) {
            throw new GameTestAssertException("expected " + used + " total and " + slabs + " slabs, got "
                    + post.used() + " total and " + countedSlabs + " slabs");
        }
    }

    private static int pileCount(GameTestHelper h, BlockPos rel) {
        BlockPos abs = h.absolutePos(rel);
        if (h.getLevel().getBlockEntity(abs) instanceof StockpilePileBlockEntity pile) return pile.count();
        return h.getLevel().getBlockState(abs).is(Blocks.COBBLESTONE) ? 1 : 0;
    }
}
