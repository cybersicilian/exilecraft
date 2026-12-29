package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.net.ToClient;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Full-cube bookcases have no facing or block entity. Keep the original block (including its
 * enchant power and drops) and save only occupied places in the chunk. Chiseled cases already
 * have their own inventory and comparator, so they share only the book tag and geometry.
 */
public final class Bookcases {
    private static final TagKey<Block> CASES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bookcases"));
    private record Place(long pos, int slot) {}
    private record Volume(Place place, ItemStack book) {
        static final Codec<Volume> CODEC = RecordCodecBuilder.create(b -> b.group(
                Codec.LONG.fieldOf("pos").forGetter(v -> v.place.pos),
                Codec.intRange(0, 23).fieldOf("slot").forGetter(v -> v.place.slot),
                ItemStack.SINGLE_ITEM_CODEC.fieldOf("book").forGetter(Volume::book)
        ).apply(b, (pos, slot, book) -> new Volume(new Place(pos, slot), book)));
    }

    static final Codec<Bookcases> CODEC = Volume.CODEC.listOf().xmap(Bookcases::new, Bookcases::volumes);
    private final Map<Place, ItemStack> books = new HashMap<>();
    private final Map<Long, Integer> masks = new HashMap<>();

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

    // South, west, north, east in get2DDataValue order. Upper row first, left to right as seen.
    static int slot(Direction face, Vec3 local) {
        double u = switch (face) {
            case NORTH -> 1 - local.x;
            case SOUTH -> local.x;
            case WEST -> local.z;
            case EAST -> 1 - local.z;
            default -> throw new IllegalArgumentException("Not a bookcase side");
        };
        return 6 * face.get2DDataValue() + (local.y >= .5 ? 0 : 3) + (u < 6.0 / 16 ? 0 : u < 10.0 / 16 ? 1 : 2);
    }

    private void put(Place p, ItemStack book) {
        books.put(p, book);
        masks.merge(p.pos, 1 << p.slot, (a, b) -> a | b);
    }

    private ItemStack take(Place p) {
        ItemStack book = books.remove(p);
        if (book != null) {
            int rest = masks.get(p.pos) & ~(1 << p.slot);
            if (rest == 0) masks.remove(p.pos);
            else masks.put(p.pos, rest);
        }
        return book;
    }

    int mask(BlockPos pos) { return masks.getOrDefault(pos.asLong(), 0); }

    static void use(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK || !event.getFace().getAxis().isHorizontal()) return;
        Player player = event.getPlayer();
        if (player == null || player.isSecondaryUseActive() || player.isSpectator()) return;
        // The BLOCK event's context holds a copy. Consume from the actual hand.
        ItemStack held = player.getItemInHand(event.getHand());
        if (!held.isEmpty() && !held.is(ItemTags.BOOKSHELF_BOOKS)) return;
        var level = event.getLevel();
        BlockPos pos = event.getPos();
        var state = level.getBlockState(pos);
        if (!state.is(CASES) || state.hasBlockEntity()) return;
        Vec3 at = event.getUseOnContext().getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        Place p = new Place(pos.asLong(), slot(event.getFace(), at));
        LevelChunk chunk = level.getChunkAt(pos);
        Bookcases cases = chunk.getExistingDataOrNull(ExileAttachments.BOOKCASES.get());
        if (held.isEmpty() && (cases == null || (cases.mask(pos) & (1 << p.slot)) == 0)) return;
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

    /** Called when a different block takes this position, including a piston move or explosion. */
    public static void release(LevelChunk chunk, BlockPos pos) {
        Bookcases cases = chunk.getExistingDataOrNull(ExileAttachments.BOOKCASES.get());
        if (cases == null || cases.mask(pos) == 0) return;
        for (int bits = cases.mask(pos); bits != 0; bits &= bits - 1) {
            ItemStack book = cases.take(new Place(pos.asLong(), Integer.numberOfTrailingZeros(bits)));
            if (book != null) Block.popResource(chunk.getLevel(), pos, book);
        }
        changed(chunk);
    }

    private static void changed(LevelChunk chunk) {
        chunk.setUnsaved(true);
        chunk.syncData(ExileAttachments.BOOKCASES.get());
    }

    /** Only occupancy crosses the wire. Written pages and item components stay on the server. */
    private static final AttachmentSyncHandler<Bookcases> SYNC = new AttachmentSyncHandler<>() {
        @Override public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
            return ToClient.canSync(to);
        }

        @Override public void write(RegistryFriendlyByteBuf buf, Bookcases cases, boolean initialSync) {
            if (initialSync && cases.masks.isEmpty()) return;
            buf.writeVarInt(cases.masks.size());
            cases.masks.forEach((pos, mask) -> { buf.writeLong(pos); buf.writeInt(mask); });
        }

        @Override public Bookcases read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable Bookcases previous) {
            Bookcases cases = new Bookcases();
            for (int i = buf.readVarInt(); i > 0; i--) cases.masks.put(buf.readLong(), buf.readInt());
            if (holder instanceof LevelChunk chunk && chunk.getLevel().isClientSide()) {
                com.cybersicilian.exile_core.storage.client.BookcaseModel.replace(chunk.getPos(), cases.masks);
            }
            return cases;
        }
    };
}
