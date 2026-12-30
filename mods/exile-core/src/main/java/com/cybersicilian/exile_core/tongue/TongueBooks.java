package com.cybersicilian.exile_core.tongue;

import com.cybersicilian.exile_core.cue.Words;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Written books in another tongue (#1725, docs/languages.md): a vanilla written book whose custom data names a tongue
 * ({@link #write}) opens through {@link Words#read} with {@link Hearing#page}, as a lore book with a tongue does, so it
 * reads as far as the reader knows the tongue and its first reading teaches it. The pages marked plain (those that point
 * to a place) read in the common tongue for everyone. In the hand or on a lectern; sneaking with an empty hand takes it
 * off the lectern. Listeners run last, so a book's other readers (charting, Read Aloud) have had it first.
 */
public final class TongueBooks {
    /** In a written book's custom data: the tongue's id, and the pages (from 0) kept in the common tongue. */
    public static final String TONGUE = "exile_tongue", PLAIN = "exile_plain_pages";
    /** Lines before the pages in the parchment: the title and its author, read in any tongue. */
    private static final int HEAD = 2;

    private TongueBooks() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TongueBooks::onUseItem);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TongueBooks::onUseLectern);
    }

    /** Writes {@code book} in {@code tongue}, keeping the pages at {@code plain} (from 0) in the common one. */
    public static ItemStack write(ItemStack book, String tongue, int... plain) {
        CustomData.update(DataComponents.CUSTOM_DATA, book, tag -> {
            tag.putString(TONGUE, tongue);
            tag.putIntArray(PLAIN, plain);
        });
        return book;
    }

    /** The tongue a written book is in; "" for the common one. */
    public static String tongue(ItemStack book) {
        CustomData d = book.get(DataComponents.CUSTOM_DATA);
        return d == null ? "" : d.copyTag().getString(TONGUE);
    }

    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (e.getEntity() instanceof ServerPlayer p && read(p, e.getItemStack())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static void onUseLectern(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof LecternBlockEntity lectern) || tongue(lectern.getBook()).isEmpty()) return;
        if (p.isShiftKeyDown()) {   // take it, as the lectern's own button would
            if (!p.getMainHandItem().isEmpty()) return;
            ItemStack book = lectern.getBook().copy();
            lectern.setBook(ItemStack.EMPTY);
            BlockState state = e.getLevel().getBlockState(e.getPos());
            if (state.hasProperty(LecternBlock.HAS_BOOK)) {
                e.getLevel().setBlock(e.getPos(), state.setValue(LecternBlock.HAS_BOOK, false).setValue(LecternBlock.POWERED, false), 3);
            }
            if (!p.getInventory().add(book)) p.drop(book, false);
            e.getLevel().playSound(null, e.getPos(), SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0f, 1.0f);
        } else if (!read(p, lectern.getBook())) {
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Opens a written book in a tongue as this player reads it; false when it is not one. */
    public static boolean read(ServerPlayer p, ItemStack book) {
        String tongue = tongue(book);
        if (book.is(Items.BOOK) && !tongue.isEmpty() && tongue.equals(book.getOrDefault(
                DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("exile_phrases"))) {
            var language = Tongues.get(tongue).orElse(null);
            if (language == null) return false;
            String phrase = language.word(p.isShiftKeyDown() ? "thanks" : "hello");
            Words.say(p, Component.literal(phrase));
            p.displayClientMessage(Component.literal(phrase), true);
            return true;
        }
        WrittenBookContent content = book.is(Items.WRITTEN_BOOK) ? book.get(DataComponents.WRITTEN_BOOK_CONTENT) : null;
        if (tongue.isEmpty() || content == null) return false;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(content.title().raw()));
        lines.add(Component.literal("by " + content.author()));
        List<String> said = new ArrayList<>();
        for (Filterable<Component> page : content.pages()) {
            lines.add(page.raw());
            said.add(page.raw().getString());
        }
        long plain = 0;
        CompoundTag tag = book.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        for (int i : tag.getIntArray(PLAIN)) if (i >= 0 && i + HEAD < Long.SIZE) plain |= 1L << (i + HEAD);
        String what = "written:" + Integer.toHexString(Objects.hash(content.title().raw(), content.author(), said));
        Words.read(p, lines, Hearing.page(p, tongue, what), HEAD, false, plain);
        return true;
    }
}
