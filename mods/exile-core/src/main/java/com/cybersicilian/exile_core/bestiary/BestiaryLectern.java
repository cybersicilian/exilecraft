package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Artificer's Bestiary on a lectern (#242). It goes on like any book ({@code #minecraft:lectern_books}); using the
 * lectern opens the Bestiary rather than vanilla's blank book screen, and each reader sees their own pages (the
 * studies are kept on the player, not in the book). Sneaking with an empty hand takes the book back.
 */
public final class BestiaryLectern {
    private BestiaryLectern() {}

    /** Server to client: open the Ledger on its Bestiary spread. */
    public record Open() implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bestiary_open"));
        public static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.unit(new Open());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Open.TYPE, Open.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> BestiaryInit.openBook.run())));
        NeoForge.EVENT_BUS.addListener(BestiaryLectern::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer player)) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof LecternBlockEntity lectern)
                || !lectern.getBook().is(BestiaryInit.ARTIFICERS_BESTIARY.get())) return;
        if (player.isShiftKeyDown()) {
            if (!player.getMainHandItem().isEmpty()) return;
            ItemStack book = lectern.getBook().copy();
            lectern.setBook(ItemStack.EMPTY);
            BlockState state = e.getLevel().getBlockState(e.getPos());
            if (state.hasProperty(LecternBlock.HAS_BOOK)) {
                e.getLevel().setBlock(e.getPos(), state.setValue(LecternBlock.HAS_BOOK, false).setValue(LecternBlock.POWERED, false), 3);
            }
            if (!player.getInventory().add(book)) player.drop(book, false);
            e.getLevel().playSound(null, e.getPos(), SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1.0f, 1.0f);
        } else {
            PacketDistributor.sendToPlayer(player, new Open());
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
