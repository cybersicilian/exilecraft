package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.BookBinding;
import com.cybersicilian.exile_core.storage.Bookcases;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

/** Read just the pointed title. Discard a late answer when the crosshair moves along a row. */
@WailaPlugin
public final class BookcaseJade implements IWailaPlugin {
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "book_title");

    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Spine.INSTANCE, Block.class);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Spine.INSTANCE, Block.class);
        registration.registerBlockIcon(Spine.INSTANCE, ChiseledBookShelfBlock.class);
    }

    record Title(BlockPos pos, int slot, Component name) {
        static final StreamCodec<RegistryFriendlyByteBuf, Title> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Title::pos, ByteBufCodecs.VAR_INT, Title::slot,
                ComponentSerialization.STREAM_CODEC, Title::name, Title::new);
    }

    enum Spine implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, Title> {
        INSTANCE;

        private static int target(BlockAccessor a) {
            if (a.getHitResult() == null) return -1;
            return Bookcases.target(a.getBlockState(), a.getHitResult());
        }

        @Override public boolean shouldRequestData(BlockAccessor a) { return target(a) >= 0; }

        @Override @Nullable public Title streamData(BlockAccessor a) {
            if (!(a.getPlayer() instanceof ServerPlayer viewer)) return null;
            int index = target(a);
            if (index < 0) return null;
            ItemStack book = Bookcases.bookAt(a.getLevel(), a.getPosition(), index);
            return book.isEmpty() ? null : new Title(a.getPosition(), index,
                    BookBinding.title(book, viewer.isTextFilteringEnabled()));
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor a, IPluginConfig config) {
            // Jade's built-in provider treats three of our adjacent positions as one book.
            if (a.getBlockState().is(Blocks.CHISELED_BOOKSHELF)) tooltip.remove(JadeIds.MC_CHISELED_BOOKSHELF);
            int index = target(a);
            if (index < 0) return;
            decodeFromData(a).filter(t -> t.pos.equals(a.getPosition()) && t.slot == index)
                    .ifPresent(t -> com.cybersicilian.exile_core.storage.client.BookTitle.show(
                            t.pos, a.getHitResult().getDirection(), t.slot, t.name));
        }

        @Override public IElement getIcon(BlockAccessor a, IPluginConfig config, IElement current) {
            if (!a.getBlockState().is(Blocks.CHISELED_BOOKSHELF)) return null;
            return IElementHelper.get().item(new ItemStack(Items.CHISELED_BOOKSHELF));
        }

        @Override public StreamCodec<RegistryFriendlyByteBuf, Title> streamCodec() { return Title.CODEC; }
        @Override public ResourceLocation getUid() { return UID; }
        @Override public int getDefaultPriority() { return LookAtMask.PRIORITY + 1; }
        @Override public boolean isRequired() { return true; }
    }
}
