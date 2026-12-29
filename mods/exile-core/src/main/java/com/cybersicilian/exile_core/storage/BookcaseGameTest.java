package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileAttachments;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BookcaseGameTest {
    private BookcaseGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "content_trials")
    public static void bookcaseKeepsEachVolume(GameTestHelper h) {
        var player = MockPlayers.join(h, "bookcase");
        MockPlayers.check(h, List.of(player), () -> {
            var level = h.getLevel();
            BlockPos relative = new BlockPos(2, 1, 2);
            h.setBlock(relative, Blocks.BOOKSHELF);
            BlockPos pos = h.absolutePos(relative);
            var chunk = level.getChunkAt(pos);
            var type = ExileAttachments.BOOKCASES.get();
            var held = new ItemStack(Items.BOOK, 64);
            held.set(DataComponents.CUSTOM_NAME, Component.literal("A Map of Winter"));
            var original = held.copyWithCount(1);
            var hand = InteractionHand.MAIN_HAND;
            player.setItemInHand(hand, new ItemStack(Items.STICK));
            h.assertFalse(click(player, pos, Direction.NORTH, 0), "Tools pass through");
            player.setItemInHand(hand, held);
            player.setShiftKeyDown(true);
            h.assertFalse(click(player, pos, Direction.NORTH, 0), "Sneak placement stays available");
            player.setShiftKeyDown(false);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int i = 0; i < 16; i++) {
                    h.assertTrue(click(player, pos, side, i), "Use " + side + " place " + i);
                    long bit = 1L << (16 * side.get2DDataValue() + i);
                    h.assertTrue((chunk.getData(type).mask(pos) & bit) != 0, "Correct visible spine");
                }
            }
            h.assertTrue(held.isEmpty(), "Used the full stack");
            var spare = new ItemStack(Items.BOOK);
            player.setItemInHand(hand, spare);
            click(player, pos, Direction.NORTH, 0);
            h.assertTrue(spare.getCount() == 1 && chunk.getData(type).mask(pos) == -1L, "Exactly one book per place");
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var saved = Bookcases.CODEC.encodeStart(ops, chunk.getData(type)).getOrThrow();
            chunk.setData(type, Bookcases.CODEC.parse(ops, saved).getOrThrow());
            player.setItemInHand(hand, ItemStack.EMPTY);
            h.assertTrue(click(player, pos, Direction.EAST, 15), "Retrieve from the lower right");
            h.assertTrue(player.getInventory().contains(original), "Named book survives serialization");
            h.assertTrue(chunk.getData(type).mask(pos) == Long.MAX_VALUE, "One gap on just one side");
            h.assertTrue(level.getBlockState(pos).is(Blocks.BOOKSHELF), "Same shelf for Arcana");
            h.setBlock(relative, Blocks.AIR);
            h.assertTrue(chunk.getData(type).mask(pos) == 0, "No books left at the old location");
            h.assertItemEntityPresent(Items.BOOK, relative, 2.0);
            h.assertTrue(new ItemStack(Items.WRITTEN_BOOK).is(ItemTags.BOOKSHELF_BOOKS), "Native book tag retained");
            // Load the old NBT field for every original slot. No two volumes may collide.
            ListTag legacy = new ListTag();
            for (int i = 0; i < 24; i++) {
                var record = new CompoundTag();
                record.putLong("pos", pos.asLong());
                record.putInt("slot", i);
                record.put("book", original.save(level.registryAccess()));
                legacy.add(record);
            }
            var migrated = Bookcases.CODEC.parse(ops, legacy).getOrThrow();
            h.assertTrue(migrated.mask(pos) == 0x5252525252525252L, "Legacy slots keep their row and side");
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "content_trials")
    public static void chiseledBooksStayIndependent(GameTestHelper h) {
        var player = MockPlayers.join(h, "thin_books");
        MockPlayers.check(h, List.of(player), () -> {
            var level = h.getLevel();
            var pos = h.absolutePos(new BlockPos(2, 1, 2));
            var chunk = level.getChunkAt(pos);
            var type = ExileAttachments.BOOKCASES.get();
            for (Direction face : Direction.Plane.HORIZONTAL) {
                level.setBlockAndUpdate(pos, Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, face));
                var shelf = (ChiseledBookShelfBlockEntity) level.getBlockEntity(pos);
                var stack = new ItemStack(Items.BOOK, 18);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                h.assertFalse(click(player, pos, face.getOpposite(), 0), "Closed back");
                for (int index = 0; index < 18; index++) {
                    h.assertTrue(click(player, pos, face, index), "Insert " + index);
                }
                h.assertTrue(stack.isEmpty() && shelf.count() == 6 && shelf.getLastInteractedSlot() == 5,
                        "Six native places still work");
                h.assertTrue(Long.bitCount(chunk.getData(type).mask(pos)) == 12, "Twelve additional books");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                click(player, pos, face, 0);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                click(player, pos, face, 0);
                h.assertTrue(shelf.count() == 6 && Long.bitCount(chunk.getData(type).mask(pos)) == 11,
                        "Empty neighbour never pulls a native book");
                click(player, pos, face, 1);
                h.assertTrue(shelf.count() == 5 && shelf.getItem(0).isEmpty(), "Remove exactly the native centre");
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                h.assertTrue(chunk.getData(type).mask(pos) == 0, "Replacement releases all extra places");
            }
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "content_trials")
    public static void bindingFollowsTheBook(GameTestHelper h) {
        var player = MockPlayers.join(h, "binding");
        MockPlayers.check(h, List.of(player), () -> {
            var level = h.getLevel();
            var pos = h.absolutePos(new BlockPos(2, 1, 2));
            var hand = InteractionHand.MAIN_HAND;
            var book = new ItemStack(Items.WRITTEN_BOOK);
            book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                    new Filterable<>("A Map of Winter", Optional.of("Filtered")), "Ada", 0,
                    List.of(Filterable.passThrough(Component.literal("Private text"))), true));
            byte style = BookBinding.style(book);
            h.assertTrue(style > 0 && BookBinding.title(book, true).getString().equals("Filtered"), "Filtered title");
            level.setBlockAndUpdate(pos, Blocks.BOOKSHELF.defaultBlockState());
            var corner = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(.05, .75, 0), Direction.NORTH, pos, false);
            h.assertTrue(Bookcases.target(level.getBlockState(pos), corner) < 0, "No title on the wooden post");
            for (Direction face : Direction.Plane.HORIZONTAL) {
                int slot = face.get2DDataValue() * 4 + 3;
                int index = face.get2DDataValue() * 16 + slot;
                player.setItemInHand(hand, book.copy());
                click(player, pos, face, slot);
                var stored = Bookcases.bookAt(level, pos, index);
                var cases = level.getChunkAt(pos).getData(ExileAttachments.BOOKCASES.get());
                h.assertTrue(cases.binding(pos, index) == style && BookBinding.title(stored, false).getString()
                        .equals("A Map of Winter"), "Same binding and title on " + face);
                var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                var saved = Bookcases.CODEC.encodeStart(ops, cases).getOrThrow();
                h.assertTrue(Bookcases.CODEC.parse(ops, saved).getOrThrow().binding(pos, index) == style, "Reload");
                click(player, pos, face, slot);
                h.assertTrue(Bookcases.bookAt(level, pos, index).isEmpty(), "No stale title after pickup");
            }
            level.setBlockAndUpdate(pos, Blocks.CHISELED_BOOKSHELF.defaultBlockState());
            var shelf = (ChiseledBookShelfBlockEntity) level.getBlockEntity(pos);
            shelf.setItem(0, book.copy());
            var tag = shelf.getUpdateTag(level.registryAccess());
            h.assertTrue(tag.getByteArray("ExileBindings")[0] == style && !tag.contains("Items"), "Native binding only");
            h.assertTrue(BookBinding.title(Bookcases.bookAt(level, pos, 1), false).getString().equals("A Map of Winter"),
                    "Original chiseled position");
            player.setItemInHand(hand, book.copy());
            click(player, pos, Direction.NORTH, 0);
            h.assertTrue(level.getChunkAt(pos).getData(ExileAttachments.BOOKCASES.get()).binding(pos, 0) == style,
                    "Hand-filled position beside a native one");
            var other = new ItemStack(Items.BOOK);
            other.set(DataComponents.CUSTOM_NAME, Component.literal("Salt Roads"));
            shelf.setItem(0, other);
            h.assertTrue(BookBinding.style(other) != style && BookBinding.title(Bookcases.bookAt(level, pos, 1), false)
                    .getString().equals("Salt Roads"), "A different title replaces the old one");
            h.assertTrue(shelf.getUpdateTag(level.registryAccess()).getByteArray("ExileBindings")[0] == BookBinding.style(other),
                    "Occupied-to-occupied change");
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "content_trials")
    public static void coveredBooksPopOutOnce(GameTestHelper h) {
        var player = MockPlayers.join(h, "covered");
        MockPlayers.check(h, List.of(player), () -> {
            var level = h.getLevel();
            var pos = h.absolutePos(new BlockPos(2, 1, 2));
            var chunk = level.getChunkAt(pos);
            var type = ExileAttachments.BOOKCASES.get();
            var original = new ItemStack(Items.BOOK);
            original.set(DataComponents.CUSTOM_NAME, Component.literal("Tides"));
            java.util.function.IntSupplier drops = () -> level.getEntitiesOfClass(ItemEntity.class,
                    new AABB(pos).inflate(1.5)).stream().map(ItemEntity::getItem)
                    .filter(stack -> ItemStack.isSameItemSameComponents(stack, original)).mapToInt(ItemStack::getCount).sum();
            level.setBlockAndUpdate(pos, Blocks.BOOKSHELF.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, original.copyWithCount(64));
            for (Direction face : Direction.Plane.HORIZONTAL) {
                for (int i = 0; i < 16; i++) click(player, pos, face, i);
            }
            var cases = chunk.getData(type);
            h.assertTrue(cases.mask(pos) == -1L, "Full on all sides");
            level.setBlockAndUpdate(pos.north(), Blocks.GLASS.defaultBlockState());
            level.setBlockAndUpdate(pos.west(), Blocks.OAK_SLAB.defaultBlockState());
            level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
            h.assertTrue(cases.mask(pos) == -1L && drops.getAsInt() == 0, "Glass, partial and top leave every face");
            level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            long remaining = -1L;
            int count = 0;
            for (Direction face : Direction.Plane.HORIZONTAL) {
                level.setBlock(pos.relative(face), Blocks.STONE.defaultBlockState(), 2);
                remaining &= ~(0xFFFFL << (16 * face.get2DDataValue()));
                count += 16;
                h.assertTrue(cases.mask(pos) == remaining && drops.getAsInt() == count, "Only " + face + " drops");
                level.setBlockAndUpdate(pos.relative(face), Blocks.DIRT.defaultBlockState());
                h.assertTrue(drops.getAsInt() == count, "Cover replacement cannot duplicate books");
                level.setBlockAndUpdate(pos.relative(face), Blocks.AIR.defaultBlockState());
            }
            // Simulate loading data written before covered faces emptied themselves.
            player.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
            click(player, pos, Direction.NORTH, 0);
            var saved = Bookcases.CODEC.encodeStart(level.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                    cases).getOrThrow();
            level.setBlockAndUpdate(pos.north(), Blocks.STONE.defaultBlockState());
            h.assertTrue(drops.getAsInt() == 65, "Single covered book released");
            cases = Bookcases.CODEC.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                    saved).getOrThrow();
            chunk.setData(type, cases);
            BookcaseOcclusion.loaded(chunk);
            BookcaseOcclusion.loaded(chunk);
            h.assertTrue(cases.mask(pos) == 0 && drops.getAsInt() == 66, "Saved hidden book released just once");
            level.setBlockAndUpdate(pos, Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                    .setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
            var shelf = (ChiseledBookShelfBlockEntity) level.getBlockEntity(pos);
            player.setItemInHand(InteractionHand.MAIN_HAND, original.copyWithCount(18));
            for (int i = 0; i < 18; i++) click(player, pos, Direction.EAST, i);
            level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
            h.assertTrue(shelf.count() == 6 && Long.bitCount(cases.mask(pos)) == 12, "Closed back keeps all 18");
            level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
            h.assertTrue(shelf.isEmpty() && cases.mask(pos) == 0 && drops.getAsInt() == 84, "Both inventories empty");
            shelf.setItem(2, original.copy());
            h.assertTrue(shelf.isEmpty() && drops.getAsInt() == 85, "No hidden automation insert");
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            h.assertTrue(drops.getAsInt() == 85, "No second drop on break");
            return null;
        });
    }

    private static boolean click(ServerPlayer player, BlockPos pos, Direction side, int slot) {
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        boolean chiseled = state.is(Blocks.CHISELED_BOOKSHELF);
        int columns = chiseled ? 9 : 8;
        double offset = ((columns - 1) * .5 - slot % columns) * (chiseled ? 1.5 : 1.25) / 16;
        Vec3 at = pos.getCenter().relative(side, .5).relative(side.getClockWise(), offset)
                .add(0, slot < columns ? .25 : -.25, 0);
        var hit = new BlockHitResult(at, side, pos, false);
        var result = state.useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
        if (result == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            return state.useWithoutItem(level, player, hit).consumesAction();
        }
        return result.consumesAction();
    }
}
