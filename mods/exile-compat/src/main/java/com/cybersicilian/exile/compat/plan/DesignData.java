package com.cybersicilian.exile.compat.plan;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** The same bounded, registry-name representation on disk and over the wire. No NBT from clients. */
final class DesignData {
    // A full million sparse placements plus up to 4096 short canonical state strings.
    static final int MAX_BYTES = 10 * 1024 * 1024;
    private static final int VERSION = 1;

    static byte[] encode(Design design) {
        var b = new FriendlyByteBuf(Unpooled.buffer());
        try {
            b.writeByte(VERSION);
            b.writeUtf(design.name(), Design.NAME);
            b.writeVarInt(design.width());
            b.writeVarInt(design.height());
            b.writeVarInt(design.depth());
            b.writeVarInt(design.states().size());
            for (var state : design.states()) b.writeUtf(BlockStateParser.serialize(state), 1024);
            b.writeByteArray(design.places());
            byte[] result = new byte[b.readableBytes()];
            b.readBytes(result);
            return result;
        } finally {
            b.release();
        }
    }

    static Design decode(ResourceLocation id, byte[] bytes) {
        if (bytes.length > MAX_BYTES) return null;
        var b = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
        try {
            if (b.readUnsignedByte() != VERSION) return null;
            String name = b.readUtf(Design.NAME);
            int w = b.readVarInt(), h = b.readVarInt(), d = b.readVarInt(), n = b.readVarInt();
            if (!Design.fits(w, h, d) || n <= 0 || n > Design.COLORS) return null;
            var states = new ArrayList<BlockState>();
            for (int i = 0; i < n; i++) {
                String text = b.readUtf(1024);
                var state = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), text, false).blockState();
                if (!text.equals(BlockStateParser.serialize(state))) return null;
                states.add(state);
            }
            byte[] places = b.readByteArray(6 * Design.BLOCKS);
            return b.isReadable() ? null : Design.checked(id, name, w, h, d, places, states);
        } catch (RuntimeException | CommandSyntaxException invalid) {
            return null;
        } finally {
            b.release();
        }
    }

    private DesignData() {}
}
