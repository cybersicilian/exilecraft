package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.core.SectionPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A strike target picked on the atlas (#3413): holding the port's target designator, a right-click on the open atlas
 * ({@code compat.client.HbmDesignatorLayer}) sends {@link Pick}, and the server writes the mark on the held designator
 * as the port reads it: custom data {@link #TARGET}, a packed {@link BlockPos} ({@code com.hbm.ntm.missile.Designator}).
 * The height is the ground's where that chunk is loaded, else 0: a pad uses only x and z, and the impact finds the
 * ground. Names no port class, so it loads without the port; the channel is always registered so both sides agree.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class HbmDesignatorMap {
    public static final ResourceLocation DESIGNATOR = ResourceLocation.fromNamespaceAndPath("hbm", "designator");
    /** The port's key (Designator.TARGET). */
    public static final String TARGET = "hbm_target";

    /** Client to server: mark block column ({@code x, z}) on the held designator. */
    public record Pick(int x, int z) implements CustomPacketPayload {
        public static final Type<Pick> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "designator_pick"));
        public static final StreamCodec<FriendlyByteBuf, Pick> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Pick::x, ByteBufCodecs.VAR_INT, Pick::z, Pick::new);

        @Override
        public Type<Pick> type() { return TYPE; }
    }

    private HbmDesignatorMap() {}

    @SubscribeEvent
    public static void payloads(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToServer(Pick.TYPE, Pick.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) pick(p, msg);
        }));
    }

    public static boolean isDesignator(ItemStack s) {
        return !s.isEmpty() && DESIGNATOR.equals(BuiltInRegistries.ITEM.getKey(s.getItem()));
    }

    /** The held designator, main hand first, or empty. */
    public static ItemStack held(net.minecraft.world.entity.player.Player p) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (isDesignator(s)) return s;
        }
        return ItemStack.EMPTY;
    }

    /** The block {@code stack} marks, or null (the port's Designator.target, without the port). */
    public static @Nullable BlockPos target(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(TARGET) ? BlockPos.of(tag.getLong(TARGET)) : null;
    }

    static void pick(ServerPlayer p, Pick msg) {
        ItemStack s = held(p);
        if (s.isEmpty()) return;
        var level = p.serverLevel();
        boolean loaded = level.hasChunk(SectionPos.blockToSectionCoord(msg.x()), SectionPos.blockToSectionCoord(msg.z()));
        int y = loaded ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, msg.x(), msg.z()) - 1 : 0;
        BlockPos pos = new BlockPos(msg.x(), y, msg.z());
        CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> tag.putLong(TARGET, pos.asLong()));
        // no text: the atlas shows the new mark at once (HbmDesignatorLayer) and the tooltip names it
        p.playNotifySound(net.minecraft.sounds.SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.2f);
    }
}
