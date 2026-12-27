package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.progress.Acts;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

/**
 * The plan's page picker (#2429): use in air sends the player every page a plan can show ({@link Rows}); a row's click
 * sends {@link Choose} back and the held plan turns to it.
 */
public final class PlanNetwork {
    private PlanNetwork() {}

    /** One page: its definition, name, first act, size and block count, and its blueprint for the preview. */
    public record Row(ResourceLocation id, Component name, int act, int sizeX, int sizeY, int sizeZ, int blocks, CompoundTag page) {
        static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.of((buf, r) -> {
            ResourceLocation.STREAM_CODEC.encode(buf, r.id);
            ComponentSerialization.STREAM_CODEC.encode(buf, r.name);
            ByteBufCodecs.VAR_INT.encode(buf, r.act);
            ByteBufCodecs.VAR_INT.encode(buf, r.sizeX);
            ByteBufCodecs.VAR_INT.encode(buf, r.sizeY);
            ByteBufCodecs.VAR_INT.encode(buf, r.sizeZ);
            ByteBufCodecs.VAR_INT.encode(buf, r.blocks);
            ByteBufCodecs.COMPOUND_TAG.encode(buf, r.page);
        }, buf -> new Row(ResourceLocation.STREAM_CODEC.decode(buf), ComponentSerialization.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.COMPOUND_TAG.decode(buf)));
    }

    public record Rows(List<Row> rows, Optional<ResourceLocation> current) implements CustomPacketPayload {
        public static final Type<Rows> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "plan_rows"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Rows> CODEC = StreamCodec.composite(
                Row.CODEC.apply(ByteBufCodecs.list(512)), Rows::rows,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Rows::current, Rows::new);

        @Override
        public Type<Rows> type() { return TYPE; }
    }

    public record Choose(ResourceLocation id) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, "plan_choose"));
        public static final StreamCodec<ByteBuf, Choose> CODEC = ResourceLocation.STREAM_CODEC.map(Choose::new, Choose::id);

        @Override
        public Type<Choose> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        IPayloadHandler<Rows> open = FMLEnvironment.dist == Dist.CLIENT
                ? (msg, ctx) -> ctx.enqueueWork(() -> com.cybersicilian.exile.compat.plan.client.PlanPicker.open(msg))
                : (msg, ctx) -> { };
        event.registrar("1").optional()
                .playToClient(Rows.TYPE, Rows.CODEC, open)
                .playToServer(Choose.TYPE, Choose.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) choose(p, msg.id());
                }));
    }

    /** Sends the picker its rows, with the page {@code stack} shows now. */
    static void open(ServerPlayer player, ItemStack stack) {
        List<Row> rows = new ArrayList<>();
        int reached = Acts.of(player);
        for (ResourceLocation id : PlanBlueprints.offered(reached)) {
            int act = MultiblockTable.INSTANCE.get(id).orElseThrow().act();
            Optional<BlockPlan> plan = PlanBlueprints.plan(id, b -> 0);
            Optional<CompoundTag> page = PlanBlueprints.blueprint(id, PlanItem.multiblockName(id).getString(), b -> 0);
            if (plan.isEmpty() || page.isEmpty()) continue;
            BlockPlan p = plan.get();
            rows.add(new Row(id, PlanItem.multiblockName(id), act, p.sizeX(), p.sizeY(), p.sizeZ(), p.cells().size(), page.get()));
        }
        PacketDistributor.sendToPlayer(player, new Rows(rows, PlanItem.planOf(stack)));
    }

    /** Turns the plan in the player's hand to {@code id}. */
    static void choose(ServerPlayer player, ResourceLocation id) {
        if (MultiblockTable.INSTANCE.get(id).filter(d -> d.act() <= Acts.of(player)).isEmpty()) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof PlanItem)) continue;
            if (PlanItem.turnTo(stack, id)) player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.0f);
            return;
        }
    }
}
