package com.cybersicilian.exile.compat.electricity;

import com.cybersicilian.exile.compat.mixin.electricity.BlockTextureSamplerAccess;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.BlockTextures;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.network.BlockTexturesPacket;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client half of {@link CameraTextures}: samples the blocks the server asks for, a few per tick, with the mod's own
 * per-face sampler, and uploads them in the mod's table format ({@code BlockTextures.MAGIC}, then per block its id and
 * the 16x16 colours of its top and north faces). Only the asked blocks' models are baked, so ModernFix's dynamic
 * resources stay lazy.
 */
public final class CameraTextureSampler {
    private static final int PER_TICK = 16;
    private static final int TEXELS = BlockTextures.TEXELS * BlockTextures.TEXELS;
    private static final Direction[] FACES = {Direction.UP, Direction.NORTH};
    private static final ArrayDeque<Integer> QUEUE = new ArrayDeque<>();
    private static final List<Sample> DONE = new ArrayList<>();

    private record Sample(int id, int[] colors) {
    }

    private CameraTextureSampler() {
    }

    static void install() {
        NeoForge.EVENT_BUS.addListener(CameraTextureSampler::onTick);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            QUEUE.clear();
            DONE.clear();
        });
    }

    static void onRequest(TextureRequest request, IPayloadContext context) {
        context.enqueueWork(() -> {
            for (int id : request.blockIds()) if (QUEUE.size() < CameraTextures.CAP) QUEUE.add(id);
        });
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.getConnection() == null || (QUEUE.isEmpty() && DONE.isEmpty())) return;
        RandomSource random = RandomSource.create(42L);
        for (int i = 0; i < PER_TICK && !QUEUE.isEmpty(); i++) DONE.add(sample(mc, QUEUE.poll(), random));
        if (QUEUE.isEmpty() || DONE.size() >= CameraTextures.BATCH) upload();
    }

    private static Sample sample(Minecraft mc, int id, RandomSource random) {
        BlockState state = BuiltInRegistries.BLOCK.byId(id).defaultBlockState();
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        int[] colors = new int[TEXELS * FACES.length];
        for (int f = 0; f < FACES.length; f++) {
            int[] face;
            try {
                face = BlockTextureSamplerAccess.exile_compat$face(mc, model, state, FACES[f], random);
            } catch (RuntimeException e) {
                face = new int[TEXELS];
                Arrays.fill(face, 0xFF000000 | state.getMapColor(null, null).col);
            }
            System.arraycopy(face, 0, colors, f * TEXELS, TEXELS);
        }
        return new Sample(id, colors);
    }

    private static void upload() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(DONE.size() * (4 + colorsBytes()) + 8);
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(BlockTextures.MAGIC);
            out.writeInt(DONE.size());
            for (Sample s : DONE) {
                out.writeInt(s.id());
                for (int c : s.colors()) out.writeInt(c);  // a, r, g, b: the bytes the mod writes one by one
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        DONE.clear();
        byte[] packed = BlockTextureSamplerAccess.exile_compat$deflate(bytes.toByteArray());
        int total = (packed.length + BlockTexturesPacket.CHUNK - 1) / BlockTexturesPacket.CHUNK;
        for (int i = 0; i < total; i++) {
            int from = i * BlockTexturesPacket.CHUNK;
            byte[] part = Arrays.copyOfRange(packed, from, Math.min(packed.length, from + BlockTexturesPacket.CHUNK));
            PacketDistributor.sendToServer(new BlockTexturesPacket(i, total, part));
        }
    }

    private static int colorsBytes() {
        return TEXELS * FACES.length * 4;
    }
}
