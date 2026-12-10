package com.cybersicilian.exile_core.reading;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Reading's perks (#2421; docs/reading.md). The client's half lives in {@code reading/client}: Squint and Bookmark
 * are known there through {@code skills/FightSync}'s client perk list.
 * <ul>
 *   <li><b>Bookmark</b>: close a held book on a page and it opens there next time ({@link Mark}; the page is kept on
 *       the book).</li>
 *   <li><b>Read Aloud</b>: while you read a sign, a book on a lectern, or for half a minute after opening a held book,
 *       players within 8 blocks read it at your Reading level ({@link Lend}).</li>
 *   <li><b>Squint</b>: sneaking, a sign reads as if you stood half as far (client, {@code LegibleText}).</li>
 *   <li><b>Photographic Memory</b>: a written book you read, held or on a lectern, is kept in the Ledger's library,
 *       which opens it again without the book ({@code lore.LoreBooks#remember}).</li>
 *   <li><b>Fine Hand</b>: a book you write and sign is marked with your hand, and reads whole to everyone.</li>
 * </ul>
 */
public final class ReadingPerks {
    public static final String BOOKMARK = "reading.bookmark", READ_ALOUD = "reading.read_aloud", SQUINT = "reading.squint",
            FINE_HAND = "reading.fine_hand", PHOTOGRAPHIC_MEMORY = "reading.photographic_memory";
    /** Keys on a book's custom data: the bookmarked page, and the Fine Hand mark. */
    public static final String BOOKMARK_KEY = "exile_bookmark", FINE_HAND_KEY = "exile_fine_hand";
    static final double ALOUD = 8, SIGN_REACH = 24;
    static final int EVERY = 20, SIGN_LEND = 40, LECTERN_LEND = 40, BOOK_LEND = 600, MAX_PAGE = 100;

    /** Server to client: read at {@code level} for {@code ticks}, the sign at {@code sign} or (none) any book. */
    public record Lend(int level, Optional<BlockPos> sign, int ticks) implements CustomPacketPayload {
        public static final Type<Lend> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "read_aloud"));
        public static final StreamCodec<FriendlyByteBuf, Lend> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Lend::level, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Lend::sign,
                ByteBufCodecs.VAR_INT, Lend::ticks, Lend::new).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client to server: the held book (main hand, or off hand) was closed on {@code page}. */
    public record Mark(boolean offhand, int page) implements CustomPacketPayload {
        public static final Type<Mark> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bookmark"));
        public static final StreamCodec<FriendlyByteBuf, Mark> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Mark::offhand, ByteBufCodecs.VAR_INT, Mark::page, Mark::new).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** What the local player was last lent (plain data, safe on either side): a level, where, until when (ms). */
    private static volatile int lentLevel;
    private static volatile BlockPos lentSign;
    private static volatile long lentUntil;

    private ReadingPerks() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Lend.TYPE, Lend.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> lent(msg)))
                .playToServer(Mark.TYPE, Mark.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) mark(p, msg);
                })));
        NeoForge.EVENT_BUS.addListener(ReadingPerks::onTick);
        NeoForge.EVENT_BUS.addListener(ReadingPerks::onUseItem);
    }

    // ---- Read Aloud ------------------------------------------------------------------------------------------------

    private static void lent(Lend msg) {
        lentLevel = msg.level();
        lentSign = msg.sign().orElse(null);
        lentUntil = System.currentTimeMillis() + msg.ticks() * 50L;
    }

    /**
     * The Reading level lent to the local player for writing at {@code sign} (null: a book), 0 when none is. Client side.
     */
    public static int lentLevel(BlockPos sign) {
        if (System.currentTimeMillis() > lentUntil) return 0;
        BlockPos at = lentSign;
        return (sign == null ? at == null : sign.equals(at)) ? lentLevel : 0;
    }

    /** Sends every other player within 8 blocks this reader's level, for the sign at {@code sign} or (null) a book. */
    static void lend(ServerPlayer reader, BlockPos sign, int ticks) {
        Lend msg = new Lend(Reading.level(reader), Optional.ofNullable(sign), ticks);
        for (Player near : reader.level().players()) {
            if (near != reader && near instanceof ServerPlayer sp && near.distanceToSqr(reader) <= ALOUD * ALOUD) ToClient.send(sp, msg);
        }
    }

    /** Read Aloud and Photographic Memory: a held book opened. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getItemStack().is(Items.WRITTEN_BOOK) || !NicheActs.real(p)) return;
        if (ExileSkills.has(p, READ_ALOUD)) lend(p, null, BOOK_LEND);
        remember(p, e.getItemStack());
    }

    /** Photographic Memory: the library keeps this written book; one in another tongue is not kept in ours (#1725). */
    static void remember(ServerPlayer p, ItemStack book) {
        WrittenBookContent content = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (content != null && com.cybersicilian.exile_core.tongue.TongueBooks.tongue(book).isEmpty()
                && ExileSkills.has(p, PHOTOGRAPHIC_MEMORY)) com.cybersicilian.exile_core.lore.LoreBooks.remember(p, content);
    }

    /** Once a second: Read Aloud for a sign looked at or a lectern read; Fine Hand marks books just signed. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || !NicheActs.real(p)) return;
        if (ExileSkills.has(p, READ_ALOUD)) {
            if (p.containerMenu instanceof LecternMenu) lend(p, null, LECTERN_LEND);
            else {
                BlockPos sign = signLookedAt(p);
                if (sign != null) lend(p, sign, SIGN_LEND);
            }
        }
        if (ExileSkills.has(p, FINE_HAND)) markOwnBooks(p);
        if (p.containerMenu instanceof LecternMenu lectern) remember(p, lectern.getBook());
    }

    /** The sign this player looks at within {@link #SIGN_REACH}, or null. */
    static BlockPos signLookedAt(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1F).scale(SIGN_REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK && p.level().getBlockEntity(hit.getBlockPos()) instanceof SignBlockEntity
                ? hit.getBlockPos() : null;
    }

    // ---- Fine Hand -------------------------------------------------------------------------------------------------

    /** Marks each original this player wrote and signed that is not marked yet. Copies made from it keep the mark. */
    static void markOwnBooks(ServerPlayer p) {
        String character = Characters.name(p), account = p.getGameProfile().getName();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            WrittenBookContent book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (book == null || book.generation() != 0 || fineHand(s)
                    || !(book.author().equals(character) || book.author().equals(account))) continue;
            CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> tag.putBoolean(FINE_HAND_KEY, true));
        }
    }

    /** Whether a book carries a Fine Hand's mark: it reads whole to everyone. */
    public static boolean fineHand(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.contains(FINE_HAND_KEY);
    }

    // ---- Bookmark --------------------------------------------------------------------------------------------------

    /** The page a book is bookmarked at; 0 when none. */
    public static int bookmark(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d == null ? 0 : d.copyTag().getInt(BOOKMARK_KEY);
    }

    static void mark(ServerPlayer p, Mark msg) {
        ItemStack s = p.getItemInHand(msg.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!s.is(Items.WRITTEN_BOOK) || !ExileSkills.has(p, BOOKMARK)) return;
        int page = Math.max(0, Math.min(MAX_PAGE, msg.page()));
        if (page == bookmark(s)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> tag.putInt(BOOKMARK_KEY, page));
    }
}
