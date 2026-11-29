package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The player's open main-inventory rows, sent on login, respawn, dimension change and when they change. */
public record InventoryRowsSync(int rows) implements CustomPacketPayload {
    public static final Type<InventoryRowsSync> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "inventory_rows"));

    public static final StreamCodec<FriendlyByteBuf, InventoryRowsSync> CODEC = StreamCodec.of(
            (buf, s) -> buf.writeVarInt(s.rows),
            buf -> new InventoryRowsSync(buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    /** Runs on the client thread; touches no client classes, so it is safe to register on both sides. */
    void apply() { InventoryLock.clientRows = rows; }
}
