package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.net.ToClient;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Full-cube bookcases have no facing or block entity. Keep the original block (including its
 * enchant power and drops) and save only occupied places in the chunk. On a chiseled shelf the middle book of each
 * group of three stays in the original inventory for hoppers and comparators.
 */
public final class Bookcases {
    public static final int PLAIN_COLUMNS = 8;
    public static final int CHISELED_COLUMNS = 9;
    public static final int PER_FACE = 2 * PLAIN_COLUMNS;
    public static final ModelProperty<byte[]> NATIVE_BINDINGS = new ModelProperty<>();
    static final TagKey<Block> CASES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bookcases"));
    private record Place(long pos, int slot) {}
    private record Volume(Place place, ItemStack book) {
        // Old saves numbered three columns per row. A distinct field keeps the upgrade one-way
        // and unambiguous, including saves made while only the first few places are occupied.
        private static final MapCodec<Integer> INDEX = Codec.mapEither(
                Codec.intRange(0, Long.SIZE - 1).fieldOf("index"), Codec.intRange(0, 23).fieldOf("slot"))
                .xmap(value -> value.map(i -> i, Bookcases::legacyIndex), Either::left);

        static final Codec<Volume> CODEC = RecordCodecBuilder.create(b -> b.group(
                Codec.LONG.fieldOf("pos").forGetter(v -> v.place.pos),
                INDEX.forGetter(v -> v.place.slot),
                ItemStack.SINGLE_ITEM_CODEC.fieldOf("book").forGetter(Volume::book)
        ).apply(b, (pos, slot, book) -> new Volume(new Place(pos, slot), book)));
    }

    static final Codec<Bookcases> CODEC = Volume.CODEC.listOf().xmap(Bookcases::new, Bookcases::volumes);
    private final Map<Place, ItemStack> books = new HashMap<>();
    private final Map<Long, Long> masks = new HashMap<>();

    private final Map<Long, byte[]> bindings = new HashMap<>();

    private Bookcases() {}

    private Bookcases(List<Volume> saved) {
        for (Volume v : saved) put(v.place, v.book);
    }

    private List<Volume> volumes() {
        return books.entrySet().stream().map(e -> new Volume(e.getKey(), e.getValue())).toList();
    }

    public static AttachmentType<Bookcases> type() {
        return AttachmentType.builder(() -> new Bookcases()).serialize(CODEC, c -> !c.books.isEmpty()).sync(SYNC).build();
    }

    static int legacyIndex(int old) {
        int column = switch (old % 3) { case 0 -> 1; case 1 -> 4; default -> 6; };
        return old / 3 * PLAIN_COLUMNS + column;
    }

    public static boolean nativeSlot(int index) { return index % 3 == 1; }

    // Coordinates match gen_bookcases.py. The outside rails select the nearest end book.
    private static double across(Direction face, Vec3 local) {
        return 16 * switch (face) {
            case NORTH -> 1 - local.x;
            case SOUTH -> local.x;
            case WEST -> local.z;
            case EAST -> 1 - local.z;
            default -> throw new IllegalArgumentException("Not a bookcase side");
        };
    }

    static int slot(Direction face, Vec3 local, boolean chiseled) {
        double u = across(face, local);
        int columns = chiseled ? CHISELED_COLUMNS : PLAIN_COLUMNS;
        double pitch = chiseled ? 1.5 : 1.25;
        int column = (int) Math.floor((u - 8) / pitch + columns * .5);
        int start = chiseled ? 0 : face.get2DDataValue() * PER_FACE;
        return start + (local.y >= .5 ? 0 : columns) + Math.clamp(column, 0, columns - 1);
    }

    /** The title and interaction use the same face, row and column. */
    public static int target(BlockState state, Direction face, Vec3 at) {
        if (!face.getAxis().isHorizontal()) return -1;
        boolean chiseled = state.is(Blocks.CHISELED_BOOKSHELF);
        if (chiseled) {
            if (state.getValue(HorizontalDirectionalBlock.FACING) != face) return -1;
        } else if (!state.is(CASES) || state.hasBlockEntity()) return -1;
        return slot(face, at, chiseled);
    }

    public static int target(BlockState state, BlockHitResult hit) {
        Vec3 at = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));
        int slot = target(state, hit.getDirection(), at);
        if (slot < 0) return -1;
        // Corner posts and board edges still make the end books easy to use, but carry no title.
        double y = at.y * 16;
        if (y < 1 || y >= 15 || (y >= 7.5 && y < 8.5)) return -1;
        double half = state.is(Blocks.CHISELED_BOOKSHELF) ? 6.75 : 5;
        return Math.abs(across(hit.getDirection(), at) - 8) < half ? slot : -1;
    }

    /** Server side only. Preserve native ownership of the hopper-accessible books. */
    public static ItemStack bookAt(Level level, BlockPos pos, int index) {
        if (index < 0 || index >= Long.SIZE || !level.isLoaded(pos)) return ItemStack.EMPTY;
        if (level.getBlockState(pos).is(Blocks.CHISELED_BOOKSHELF) && nativeSlot(index)) {
            return index < 2 * CHISELED_COLUMNS && level.getBlockEntity(pos) instanceof ChiseledBookShelfBlockEntity shelf
                    ? shelf.getItem(index / 3) : ItemStack.EMPTY;
        }
        Bookcases cases = level.getChunkAt(pos).getExistingDataOrNull(ExileAttachments.BOOKCASES.get());
        return cases == null ? ItemStack.EMPTY : cases.books.getOrDefault(new Place(pos.asLong(), index), ItemStack.EMPTY);
    }

    byte binding(BlockPos pos, int index) {
        byte[] row = bindings.get(pos.asLong());
        return row == null ? 0 : row[index];
    }

    private void put(Place p, ItemStack book) {
        bindings.computeIfAbsent(p.pos, ignored -> new byte[Long.SIZE])[p.slot] = BookBinding.style(book);
        books.put(p, book);
        masks.merge(p.pos, 1L << p.slot, (a, b) -> a | b);
    }

    private ItemStack take(Place p) {
        ItemStack book = books.remove(p);
        if (book != null) {
            long rest = masks.get(p.pos) & ~(1L << p.slot);
            if (rest == 0) {
                masks.remove(p.pos);
                bindings.remove(p.pos);
            } else {
                masks.put(p.pos, rest);
                bindings.get(p.pos)[p.slot] = 0;
            }
        }
        return book;
    }

    long mask(BlockPos pos) { return masks.getOrDefault(pos.asLong(), 0L); }

    static void use(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK || !event.getFace().getAxis().isHorizontal()) return;
        Player player = event.getPlayer();
        if (player == null || player.isSpectator()) return;
        // The BLOCK event's context holds a copy. Consume from the actual hand.
        ItemStack held = player.getItemInHand(event.getHand());
        var level = event.getLevel();
        BlockPos pos = event.getPos();
        var state = level.getBlockState(pos);
        boolean chiseled = state.is(Blocks.CHISELED_BOOKSHELF);
        Vec3 at = event.getUseOnContext().getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        int index = target(state, event.getFace(), at);
        if (index < 0) return;
        if (!Block.shouldRenderFace(state, level, pos, event.getFace(), pos.relative(event.getFace()))) {
            event.cancelWithResult(ItemInteractionResult.CONSUME);
            return;
        }
        if (chiseled && nativeSlot(index)) {
            // The native block normally ejects a book even when another book is held.
            if (!held.isEmpty() && held.is(ItemTags.BOOKSHELF_BOOKS)
                    && state.getValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(index / 3))) {
                event.cancelWithResult(ItemInteractionResult.sidedSuccess(level.isClientSide()));
            }
            return;
        }
        if (player.isSecondaryUseActive() || (!held.isEmpty() && !held.is(ItemTags.BOOKSHELF_BOOKS))) {
            if (chiseled) event.cancelWithResult(ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION);
            return;
        }

        Place p = new Place(pos.asLong(), index);
        LevelChunk chunk = level.getChunkAt(pos);
        Bookcases cases = chunk.getExistingDataOrNull(ExileAttachments.BOOKCASES.get());
        if (held.isEmpty() && (cases == null || (cases.mask(pos) & (1L << index)) == 0)) {
            // Never fall through to vanilla's much wider hit zones for a neighbouring volume.
            if (chiseled) event.cancelWithResult(ItemInteractionResult.CONSUME);
            return;
        }
        event.cancelWithResult(ItemInteractionResult.sidedSuccess(level.isClientSide()));
        if (level.isClientSide()) return;

        boolean taking = held.isEmpty();
        ItemStack book;
        if (taking) {
            book = cases.take(p);
            if (book == null) return;
        } else {
            if (cases == null) cases = chunk.getData(ExileAttachments.BOOKCASES.get());
            if (cases.books.containsKey(p)) return; // never overwrite or dislodge a volume
            book = held.consumeAndReturn(1, player);
            cases.put(p, book);
        }
        changed(chunk);
        boolean enchanted = book.is(Items.ENCHANTED_BOOK);
        if (taking) player.getInventory().placeItemBackInInventory(book);
        var sound = taking
                ? (enchanted ? SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED : SoundEvents.CHISELED_BOOKSHELF_PICKUP)
                : (enchanted ? SoundEvents.CHISELED_BOOKSHELF_INSERT_ENCHANTED : SoundEvents.CHISELED_BOOKSHELF_INSERT);
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1f, 1f);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
    }

    /** Snapshot positions because checking the last occupied face can remove the entry. */
    void forEachOccupied(Consumer<BlockPos> check) {
        for (long pos : List.copyOf(masks.keySet())) check.accept(BlockPos.of(pos));
    }

    /** Called when a different block takes this position, including a piston move or explosion. */
    public static void release(LevelChunk chunk, BlockPos pos) {
        release(chunk, pos, -1L, book -> Block.popResource(chunk.getLevel(), pos, book));
    }

    static void release(LevelChunk chunk, BlockPos pos, long selection, Consumer<ItemStack> drop) {
        Bookcases cases = chunk.getExistingDataOrNull(ExileAttachments.BOOKCASES.get());
        if (cases == null) return;
        long selected = cases.mask(pos) & selection;
        if (selected == 0) return;
        for (long bits = selected; bits != 0; bits &= bits - 1) {
            ItemStack book = cases.take(new Place(pos.asLong(), Long.numberOfTrailingZeros(bits)));
            if (book != null) drop.accept(book);
        }
        changed(chunk);
    }

    private static void changed(LevelChunk chunk) {
        chunk.setUnsaved(true);
        chunk.syncData(ExileAttachments.BOOKCASES.get());
    }

    /** One binding byte per occupied slot, in mask order. No titles, pages or other item data. */
    private static final AttachmentSyncHandler<Bookcases> SYNC = new AttachmentSyncHandler<>() {
        @Override public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
            return ToClient.canSync(to);
        }

        @Override public void write(RegistryFriendlyByteBuf buf, Bookcases cases, boolean initialSync) {
            if (initialSync && cases.masks.isEmpty()) return;
            buf.writeVarInt(cases.masks.size());
            cases.masks.forEach((pos, mask) -> {
                buf.writeLong(pos);
                buf.writeLong(mask);
                byte[] styles = cases.bindings.get(pos);
                for (long bits = mask; bits != 0; bits &= bits - 1) buf.writeByte(styles[Long.numberOfTrailingZeros(bits)]);
            });
        }

        @Override public Bookcases read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable Bookcases previous) {
            Bookcases cases = new Bookcases();
            for (int i = buf.readVarInt(); i > 0; i--) {
                long pos = buf.readLong(), mask = buf.readLong();
                byte[] styles = new byte[Long.SIZE];
                for (long bits = mask; bits != 0; bits &= bits - 1) styles[Long.numberOfTrailingZeros(bits)] = buf.readByte();
                cases.masks.put(pos, mask);
                cases.bindings.put(pos, styles);
            }
            if (holder instanceof LevelChunk chunk && chunk.getLevel().isClientSide()) {
                com.cybersicilian.exile_core.storage.client.BookcaseModel.replace(chunk.getPos(), cases.bindings);
            }
            return cases;
        }
    };
}
