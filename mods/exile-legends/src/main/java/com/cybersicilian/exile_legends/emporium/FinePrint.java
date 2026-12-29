package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.character.Characters;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

final class FinePrint extends Item {
    private static final Map<ServerPlayer,Integer> LAST = new WeakHashMap<>();
    FinePrint() { super(new Properties().stacksTo(1).rarity(Rarity.EPIC)); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId()+".desc").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(getDescriptionId()+".quip").withStyle(ChatFormatting.GRAY,ChatFormatting.ITALIC));
    }

    static boolean worn(ServerPlayer p) {
        return AccessoryPool.worn(p).stream().anyMatch(i -> i.is(EmporiumInit.FINE_PRINT.get()));
    }

    record Read(UUID ticket,int leaf) implements CustomPacketPayload {
        static final Type<Read> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_legends","boul_read"));
        public Type<Read> type() { return TYPE; }
        static final StreamCodec<RegistryFriendlyByteBuf,Read> CODEC = StreamCodec.of((b,v) -> {
            b.writeUUID(v.ticket); b.writeInt(v.leaf);
        }, b -> new Read(b.readUUID(),b.readInt()));
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Read.TYPE,Read.CODEC,(msg,ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p) || !BoulMarket.readingAllowed(p,msg.ticket)) return;
            if (p.tickCount - LAST.getOrDefault(p,-100) < 12) return;
            var d = EmporiumData.get(p.server);
            BitSet read = d.pages.computeIfAbsent(Characters.id(p),k -> new BitSet());
            if (!BoulContract.record(read,msg.leaf)) return;
            LAST.put(p,p.tickCount);
            d.setDirty();
            if (!BoulContract.complete(read)) return;
            if (!p.getInventory().add(new ItemStack(EmporiumInit.FINE_PRINT.get()))) {
                read.clear(msg.leaf);
                p.sendSystemMessage(Component.literal("“Make room in your pack, then read that leaf again. I’ll keep your prize.”"));
                return;
            }
            p.sendSystemMessage(Component.literal("“You read the whole thing? Oh, you absolute nuisance. Here’s The Fine Print. Wear it in good health.”")
                    .withStyle(ChatFormatting.GOLD));
        }));
    }
}
