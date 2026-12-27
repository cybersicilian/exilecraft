package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle.Rite;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle.Terms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Costs and durations come from the server. Only the altar and the chosen action travel back. */
public final class HeartbloodMessages {
    private HeartbloodMessages() {}

    private static void write(RegistryFriendlyByteBuf b, Terms terms) {
        b.writeEnum(terms.school());
        b.writeResourceLocation(BuiltInRegistries.ITEM.getKey(terms.offering()));
        b.writeVarInt(terms.seconds());
        b.writeVarInt(terms.radius());
    }

    private static Terms read(RegistryFriendlyByteBuf b) {
        return new Terms(b.readEnum(School.class), BuiltInRegistries.ITEM.get(b.readResourceLocation()),
                b.readVarInt(), b.readVarInt());
    }

    public record Panel(BlockPos pos, int act, Terms storm, Terms feather) implements CustomPacketPayload {
        public static final Type<Panel> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_panel"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Panel> CODEC = StreamCodec.of(
                (b, m) -> {
                    b.writeBlockPos(m.pos);
                    b.writeVarInt(m.act);
                    write(b, m.storm);
                    write(b, m.feather);
                }, b -> new Panel(b.readBlockPos(), b.readVarInt(), read(b), read(b)));
        @Override public Type<Panel> type() { return TYPE; }
    }

    public record Cast(BlockPos pos, Rite rite) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_cast"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC = StreamCodec.of(
                (b, m) -> { b.writeBlockPos(m.pos); b.writeEnum(m.rite); },
                b -> new Cast(b.readBlockPos(), b.readEnum(Rite.class)));
        @Override public Type<Cast> type() { return TYPE; }
    }
}
