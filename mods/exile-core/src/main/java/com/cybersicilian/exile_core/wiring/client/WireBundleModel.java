package com.cybersicilian.exile_core.wiring.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.wiring.WireBundleBlock;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireGeometry;
import com.cybersicilian.exile_core.wiring.WireLook;
import com.cybersicilian.exile_core.wiring.WireMode;
import com.cybersicilian.exile_core.wiring.WireReveal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Draws a wire tile from its {@link WireLook}: the strands, baked once per shape into chunk geometry (no per-frame
 * renderer), and the facade as its paint's own model. While the player reveals wires ({@link WireReveal}) the facade
 * goes and the strands show. A signal tile's strands are drawn a pixel thinner than an energy tile's (2 px square,
 * #3387), so the two read apart in the wall; its shape and the wrench's aim keep the full strand.
 */
final class WireBundleModel extends BakedModelWrapper<BakedModel> {
    private static final Map<WireLook, List<BakedQuad>> STRANDS = new ConcurrentHashMap<>();
    private static final Map<WireLook, List<BakedQuad>> SIGNAL_STRANDS = new ConcurrentHashMap<>();
    /** How much a signal strand is drawn in from each side of an energy strand's 3 px. */
    private static final float THIN = 0.5f;
    private static final FaceBakery BAKERY = new FaceBakery();
    private static final ChunkRenderTypeSet SOLID = ChunkRenderTypeSet.of(RenderType.solid());

    WireBundleModel(BakedModel original) {
        super(original);
    }

    /** Sprites changed (a resource reload): bake the strands again. */
    static void clear() {
        STRANDS.clear();
        SIGNAL_STRANDS.clear();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType renderType) {
        WireLook look = data.get(WireBundleBlockEntity.LOOK);
        if (look == null) return List.of();
        boolean revealed = WireReveal.shown();
        List<BakedQuad> out = new ArrayList<>();
        if (look.showsFacade(revealed)) {
            BakedModel paint = paint(look.facade());
            if (renderType == null || paint.getRenderTypes(look.facade(), rand, ModelData.EMPTY).contains(renderType)) {
                out.addAll(paint.getQuads(look.facade(), side, rand, ModelData.EMPTY, renderType));
            }
        }
        if (side == null && look.showsWires(revealed) && (renderType == null || renderType == RenderType.solid())) {
            boolean signal = state != null && state.getBlock() instanceof WireBundleBlock tile && tile.signal;
            out.addAll(signal ? SIGNAL_STRANDS.computeIfAbsent(look.strands(), l -> bake(l, true))
                    : STRANDS.computeIfAbsent(look.strands(), l -> bake(l, false)));
        }
        return out;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        WireLook look = data.get(WireBundleBlockEntity.LOOK);
        if (look == null || !look.showsFacade(WireReveal.shown())) return SOLID;
        return ChunkRenderTypeSet.union(SOLID, paint(look.facade()).getRenderTypes(look.facade(), rand, ModelData.EMPTY));
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        WireLook look = data.get(WireBundleBlockEntity.LOOK);
        return look != null && look.hasFacade() ? paint(look.facade()).getParticleIcon(ModelData.EMPTY) : super.getParticleIcon(data);
    }

    private static BakedModel paint(BlockState facade) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(facade);
    }

    private static List<BakedQuad> bake(WireLook look, boolean signal) {
        List<BakedQuad> out = new ArrayList<>();
        for (WireGeometry.Part p : WireGeometry.parts(look)) {
            TextureAtlasSprite sprite = sprite(p.socket() == null ? p.colour().id() : socketSprite(p.socket()));
            float[] a = signal && p.socket() == null ? thin(p) : p.box().at();
            Vector3f from = new Vector3f(a[0], a[1], a[2]);
            Vector3f to = new Vector3f(a[3], a[4], a[5]);
            for (Direction f : Direction.values()) {
                BlockElementFace face = new BlockElementFace(null, -1, "", new BlockFaceUV(uv(f, a), 0));
                out.add(BAKERY.bakeQuad(from, to, face, sprite, f, BlockModelRotation.X0_Y0, null, true));
            }
        }
        return List.copyOf(out);
    }

    /**
     * A signal strand's box: a core or arm drawn {@link #THIN} in on every side across its run. An arm also reaches
     * that much further back toward its core, so it still meets the thinner core; its far end (the face, or the
     * socket plates) stays where it is.
     */
    private static float[] thin(WireGeometry.Part p) {
        float[] a = p.box().at().clone();
        Direction side = p.side();
        for (int i = 0; i < 3; i++) {
            if (side == null || side.getAxis().ordinal() != i) {
                a[i] += THIN;
                a[i + 3] -= THIN;
            } else if (side.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
                a[i] -= THIN;
            } else {
                a[i + 3] += THIN;
            }
        }
        return a;
    }

    /** A socket's plates by its mode: brass for both ways, copper giving energy in, steel taking it out (#1301). */
    private static String socketSprite(WireMode m) {
        return switch (m) { case INSERT -> "socket_insert"; case EXTRACT -> "socket_extract"; default -> "socket"; };
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "block/wire/" + name));
    }

    /** Vanilla's default UVs for a face of a box: the texture as if projected onto the block's face. */
    private static float[] uv(Direction f, float[] a) {
        return switch (f) {
            case DOWN -> new float[] {a[0], 16 - a[5], a[3], 16 - a[2]};
            case UP -> new float[] {a[0], a[2], a[3], a[5]};
            case NORTH -> new float[] {16 - a[3], 16 - a[4], 16 - a[0], 16 - a[1]};
            case SOUTH -> new float[] {a[0], 16 - a[4], a[3], 16 - a[1]};
            case WEST -> new float[] {a[2], 16 - a[4], a[5], 16 - a[1]};
            case EAST -> new float[] {16 - a[5], 16 - a[4], 16 - a[2], 16 - a[1]};
        };
    }
}
