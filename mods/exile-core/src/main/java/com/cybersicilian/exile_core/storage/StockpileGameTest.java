package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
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
import net.neoforged.neoforge.network.connection.ConnectionType;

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
    public static void ownedFixedBayWithdrawsOnlyItsPhysicalStock(GameTestHelper h) {
        if (!StorageConfig.STORAGE_11) { h.succeed(); return; }
        floor(h);
        FakePlayer owner = player(h), stranger = player(h);
        var level = h.getLevel();
        var data = StockpileData.get(level);
        BlockPos controller = h.absolutePos(new BlockPos(0, 1, 0));
        BlockPos cell = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos neighbor = h.absolutePos(new BlockPos(2, 1, 1));
        var bay = data.addFixed(controller, cell.getX(), cell.getZ(), cell.getX(), cell.getZ(), cell.getY(), 1, 8);
        h.setBlock(new BlockPos(1, 1, 1), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(2, 1, 1), Blocks.OAK_LOG);
        var service = StockpileService.INSTANCE;
        ItemStack log = new ItemStack(Items.OAK_LOG);
        h.assertTrue(service.takeOwnedFixedBay(owner, controller, log, 2).isEmpty(), "unowned bay issued stock");
        data.setOwner(bay, com.cybersicilian.exile_core.character.Characters.id(owner));
        h.assertTrue(service.takeOwnedFixedBay(stranger, controller, log, 2).isEmpty(), "wrong character issued stock");
        h.assertTrue(service.takeOwnedFixedBay(owner, neighbor, log, 2).isEmpty(), "unregistered controller issued stock");
        h.assertTrue(service.takeOwnedFixedBay(owner, controller, log, 2).getCount() == 1, "owner did not receive exactly one log");
        h.assertTrue(service.takeOwnedFixedBay(owner, controller, log, 2).isEmpty(), "stock issued twice");
        h.assertTrue(level.getBlockState(neighbor).is(Blocks.OAK_LOG), "withdrawal touched neighboring stock");
        data.removeByStake(controller);
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void ropeLimitsIncludeTheOtherSides(GameTestHelper h) {
        FakePlayer p = player(h);
        floor(h);
        plantPosts(h, p);
        hold(p, new ItemStack(Items.STRING, ROPE_COST));
        for (BlockPos c : CORNERS) use(h, p, c);
        StickPostBlockEntity a = post(h, CORNERS.get(3)), b = post(h, CORNERS.get(0));
        RopeSpan shortSide = RopeSpan.between(h.getLevel(), a, b, 3);
        h.assertTrue(shortSide.refusal() == com.cybersicilian.exile_core.cue.Why.PLACE
                && shortSide.measure().equals(new RopeSpan.Measure(4, 3, 3)), "missed the longer side on closure");
        h.assertTrue(RopeSpan.between(h.getLevel(), a, b, 4).refusal() == null, "exact limit should fit");
        h.assertTrue(a.ropeTo(b.getBlockPos()) == null && p.getMainHandItem().getCount() == 1, "preview spent cordage");
        Ropes.release(p);
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void releaseOnlyTheLooseEnd(GameTestHelper h) {
        FakePlayer p = player(h);
        floor(h);
        plantPosts(h, p);
        BlockPos a = CORNERS.get(0), b = CORNERS.get(1);
        hold(p, new ItemStack(Items.STRING, 2));
        use(h, p, a);
        use(h, p, b);
        if (!p.getMainHandItem().isEmpty() || !Ropes.release(p) || Ropes.release(p))
            throw new GameTestAssertException("the last cordage should leave exactly one free end to release");
        if (post(h, a).ropeTo(h.absolutePos(b)) == null || post(h, b).ropeTo(h.absolutePos(a)) == null
                || Ropes.cordageIn(p.getInventory()) != 0)
            throw new GameTestAssertException("releasing cut or refunded an existing rope");

        hold(p, new ItemStack(Items.STRING, 1));
        use(h, p, b);
        hold(p, ItemStack.EMPTY);
        use(h, p, b);
        if (Ropes.release(p)) throw new GameTestAssertException("empty hand on the anchor did not release");
        hold(p, new ItemStack(Items.STRING, ROPE_COST - 2));
        for (int i = 1; i < CORNERS.size(); i++) use(h, p, CORNERS.get(i));
        use(h, p, a);
        if (area(h) == null || Ropes.release(p)) throw new GameTestAssertException("could not resume and finish");
        h.succeed();
    }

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
        if (a.maxX() - a.minX() + 1 != 4 || a.maxZ() - a.minZ() + 1 != 3 || a.height() != StockpileSizeTable.INSTANCE.limit().maxHeight()) {
            throw new GameTestAssertException("expected a 4x3 stockpile at full height, got " + a);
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
    public static void stockpileTallyBelongsToItsReader(GameTestHelper h) {
        FakePlayer builder = player(h), visitor = player(h);
        stockpile(h, builder);
        ExileSkills.progress(visitor).addXp(Skill.CONSTRUCTION, XpCurve.xpForLevel(15));
        var area = area(h);
        var service = StockpileService.INSTANCE;
        var mine = service.view(builder, h.absolutePos(CORNERS.get(0)), area).dimensions();
        var other = service.view(visitor, h.absolutePos(CORNERS.get(2)), area);
        var theirs = other.dimensions();
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            StockpilePayloads.View.CODEC.encode(buf, other);
            h.assertTrue(other.equals(StockpilePayloads.View.CODEC.decode(buf)) && !buf.isReadable(),
                    "empty stockpile lost the visitor's dimensions in transit");
        } finally {
            buf.release();
        }
        h.assertTrue(mine.own() && !theirs.own(), "the tally shared its owner's rebuilding advice");
        h.assertTrue(mine.width() == 4 && mine.depth() == 3 && mine.height() == mine.cap()
                && mine.cap() == StockpileSizeTable.INSTANCE.limit().maxHeight(),
                "the tally counted posts or lost height");
        h.assertTrue(theirs.width() == mine.width() && theirs.depth() == mine.depth()
                && theirs.height() == mine.height() && theirs.cap() == mine.cap(), "different measurements at opposite posts");
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void looseGoodsFillOneCratePerSquare(GameTestHelper h) {
        FakePlayer p = player(h);
        stockpile(h, p);
        BlockPos cell = new BlockPos(1, 1, 1);
        BlockPos abs = h.absolutePos(cell);
        var level = h.getLevel();
        var service = StockpileService.INSTANCE;
        ItemStack goods = new ItemStack(Items.IRON_INGOT, 6);
        goods.set(DataComponents.MAX_STACK_SIZE, 16);
        hold(p, goods.copyWithCount(1));
        use(h, p, cell.below());
        h.assertTrue(p.getMainHandItem().isEmpty() && pileCount(h, cell) == 1, "floor did not take one ingot");
        hold(p, goods.copy());
        use(h, p, cell);
        h.assertTrue(pileCount(h, cell) == 4 && p.getMainHandItem().getCount() == 3, "crate did not stop at four");
        h.assertTrue(level.getBlockEntity(abs) instanceof StockpilePileBlockEntity be && be.isCrate(),
                "loose goods did not produce a crate");
        h.assertTrue(service.put(level, abs, abs, goods, false).getCount() == 6, "overfilled a crate");
        use(h, p, cell);
        h.assertTrue(pileCount(h, cell.above()) == 3 && p.getMainHandItem().isEmpty(), "second layer missing");
        Stockpiles.Area a = StockpileWatcher.recompute(level, area(h));
        BlockPos post = StockpileData.block(a.stakeA());
        var board = service.view(p, post, a);
        int capacity = (a.capacity() - 2) * StockpileData.get(level).perCell(a) + 8;
        h.assertTrue(board.used() == 7 && board.capacity() == capacity && board.entries().size() == 1
                && ((StickPostBlockEntity) level.getBlockEntity(post)).capacity() == capacity, "wrong mixed capacity");
        ItemStack taken = service.takeFromTop(level, a, goods, 16);
        h.assertTrue(taken.getCount() == 7 && ItemStack.isSameItemSameComponents(goods, taken), "wrong board withdrawal");
        h.assertBlockPresent(Blocks.AIR, cell);
        h.assertBlockPresent(Blocks.AIR, cell.above());
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void cratesPreserveVariantsAndSimulateOverflow(GameTestHelper h) {
        FakePlayer p = player(h);
        stockpile(h, p);
        var level = h.getLevel();
        var service = StockpileService.INSTANCE;
        BlockPos rel = new BlockPos(1, 1, 1);
        BlockPos first = h.absolutePos(rel), last = h.absolutePos(rel.east());
        ItemStack named = new ItemStack(Items.PAPER, 10);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Manifest"));
        named.set(DataComponents.MAX_STACK_SIZE, 16);
        h.assertTrue(service.put(level, first, last, named, true).getCount() == 2, "wrong simulated remainder");
        h.assertBlockPresent(Blocks.AIR, rel);
        h.assertTrue(service.put(level, first, last, named, false).getCount() == 2 && named.getCount() == 10,
                "deposit disagrees with simulation or mutated the input");
        var be = (StockpilePileBlockEntity) level.getBlockEntity(first);
        var saved = be.saveWithoutMetadata(level.registryAccess());
        var reloaded = new StockpilePileBlockEntity(first, be.getBlockState());
        reloaded.loadWithComponents(saved, level.registryAccess());
        h.assertTrue(reloaded.isCrate() && reloaded.count() == 4 && reloaded.matches(named), "lost variant on reload");
        var cells = StockpileCells.in(level, first, first);
        h.assertTrue(ItemStack.isSameItemSameComponents(cells.extractItem(0, 1, true), named)
                && ItemStack.isSameItemSameComponents(cells.extractItem(0, 1, false), named)
                && be.count() == 3, "crafting extraction lost components or simulation took goods");
        ItemStack plain = new ItemStack(Items.PAPER);
        h.assertTrue(!service.put(level, first, first, plain, false).isEmpty(), "merged different variants");
        h.assertTrue(service.put(level, first, first, named, false).getCount() == 9, "did not fill matching crate");
        BlockPos third = h.absolutePos(rel.east(2));
        h.assertTrue(service.put(level, third, third, plain, false).isEmpty(), "no plain crate");
        var a = area(h);
        h.assertTrue(service.view(p, StockpileData.block(a.stakeA()), a).entries().size() == 2, "board merged variants");
        h.assertTrue(ItemStack.isSameItemSameComponents(service.takeFromTop(level, a, plain, 1), plain),
                "board took the wrong variant");
        ItemStack got = service.take(level, first, last, st -> ItemStack.isSameItemSameComponents(st, named), 16, false);
        h.assertTrue(got.getCount() == 8 && ItemStack.isSameItemSameComponents(got, named), "lost named paper");
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void unstackableGearBreaksBackIntact(GameTestHelper h) {
        FakePlayer p = player(h);
        stockpile(h, p);
        BlockPos cell = new BlockPos(1, 1, 1);
        ItemStack shears = new ItemStack(Items.SHEARS);
        shears.setDamageValue(7);
        hold(p, shears.copy());
        use(h, p, cell.below());
        h.assertTrue(pileCount(h, cell) == 1 && p.getMainHandItem().isEmpty(), "gear did not occupy one crate");
        p.gameMode.destroyBlock(h.absolutePos(cell));
        h.assertBlockPresent(Blocks.AIR, cell);
        h.assertTrue(p.getInventory().items.stream().anyMatch(st -> ItemStack.isSameItemSameComponents(st, shears)),
                "breaking the crate did not return the worn shears");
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
                h.assertTrue(StockpileService.INSTANCE.view(p, h.absolutePos(CORNERS.get(1)), low).dimensions().lowCeiling(),
                        "the opening player did not get a ceiling warning");
                h.assertBlockPresent(Blocks.OAK_SLAB, upper);
                assertTally(h, 1, 0);
                h.setBlock(roof, Blocks.AIR);
                h.runAfterDelay(2, () -> {
                    Stockpiles.Area high = area(h);
                    if (high == null || high.height() != StockpileSizeTable.INSTANCE.limit().maxHeight()) throw new GameTestAssertException("height should return to its cap, got " + high);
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
