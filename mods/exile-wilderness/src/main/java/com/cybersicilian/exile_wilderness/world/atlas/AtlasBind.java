package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A click on the open atlas's Bind strip (#2270): bind the filled map in this inventory slot, or every loose one
 * ({@link #ALL}), held and locked maps too, since the player chose them. The server checks the slot holds a map.
 */
public record AtlasBind(int slot) implements CustomPacketPayload {
    public static final int ALL = -1;
    public static final Type<AtlasBind> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "atlas_bind"));
    static final StreamCodec<ByteBuf, AtlasBind> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, AtlasBind::slot, AtlasBind::new);

    @Override
    public Type<AtlasBind> type() {
        return TYPE;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(TYPE, CODEC, AtlasBind::onBind);
    }

    private static void onBind(AtlasBind bind, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ItemStack atlas = AtlasFinder.find(player);
            Inventory inv = player.getInventory();
            if (atlas.isEmpty() || bind.slot() < ALL || bind.slot() >= inv.getContainerSize()) {
                return;
            }
            List<ItemStack> maps = new ArrayList<>();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if ((bind.slot() == ALL || bind.slot() == i) && s.getItem() instanceof MapItem) {
                    maps.add(s);
                }
            }
            if (AtlasItem.bind(atlas, maps, player.level())) {
                player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.0f);
            }
        });
    }
}
