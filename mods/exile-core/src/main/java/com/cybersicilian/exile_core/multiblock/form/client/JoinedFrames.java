package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.MachineFrame;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** End struts and bolts belong on the perimeter. Extend the recessed web and parallel
 * rails to meet at a joint. Cache only immutable geometry, never positions or levels. */
public final class JoinedFrames extends BakedModelWrapper<BakedModel> {
    private static final Direction[] FACES=Direction.values();
    private static final ModelProperty<Integer> JOINTS=new ModelProperty<>();
    private record Variant(List<BakedQuad> input, @Nullable RenderType layer, List<BakedQuad> output) {}
    // One entry per adjacency mask. A dynamic resource pack may change layer or input.
    private final ConcurrentHashMap<Integer,Variant> variants=new ConcurrentHashMap<>();

    private JoinedFrames(BakedModel model) { super(model); }

    static void init(IEventBus bus) {
        bus.addListener((ModelEvent.ModifyBakingResult event)-> {
            var models=event.getModels();
            // SwingModelsOnDemand handles the pack's lazy model bakery.
            if (models.getClass().getName().startsWith("org.embeddedt.modernfix.")) return;
            for (var block:BuiltInRegistries.BLOCK) if (block instanceof MachineFrame)
                for (var state:block.getStateDefinition().getPossibleStates())
                    models.computeIfPresent(BlockModelShaper.stateToModelLocation(state),JoinedFrames::wrap);
        });
    }

    public static BakedModel wrap(ModelResourceLocation key,BakedModel model) {
        if (model==null || model instanceof JoinedFrames || !key.id().getNamespace().equals(ExileCore.MODID)
                || !key.id().getPath().endsWith("_machine_frame")
                || ModelResourceLocation.INVENTORY_VARIANT.equals(key.variant())
                || ModelResourceLocation.STANDALONE_VARIANT.equals(key.variant())
                || !(BuiltInRegistries.BLOCK.get(key.id()) instanceof MachineFrame)) return model;
        return new JoinedFrames(model);
    }

    @Override public ModelData getModelData(BlockAndTintGetter world,BlockPos pos,BlockState state,ModelData data) {
        var base=super.getModelData(world,pos,state,data);
        var next=new BlockPos.MutableBlockPos();
        int mask=0;
        for (Direction face:FACES)
            if (MachineFrame.joins(state,world.getBlockState(next.setWithOffset(pos,face))))
                mask|=1<<face.get3DDataValue();
        return base.derive().with(JOINTS,mask).build();
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state,@Nullable Direction side,
            RandomSource random,ModelData data,@Nullable RenderType layer) {
        var original=super.getQuads(state,side,random,data,layer);
        Integer mask=data.get(JOINTS);
        if (mask==null || mask==0 || side!=null || original.isEmpty()) return original;
        var saved=variants.get(mask);
        if (saved!=null && saved.input==original && saved.layer==layer) return saved.output;
        var joined=join(original,mask);
        variants.put(mask,new Variant(original,layer,joined));
        return joined;
    }

    private static List<BakedQuad> join(List<BakedQuad> source,int mask) {
        List<BakedQuad> joined=new ArrayList<>();
        for (var quad:source) {
            // A resource pack that supplies a different model owns its own seams.
            var id=quad.getSprite().contents().name();
            if (!id.getNamespace().equals(ExileCore.MODID) || !id.getPath().startsWith("formed/mill/stock_"))
                return source;
            var vertices=quad.getVertices().clone();
            if (stretch(vertices,mask)) joined.add(new BakedQuad(vertices,quad.getTintIndex(),quad.getDirection(),
                    quad.getSprite(),quad.isShade(),quad.hasAmbientOcclusion()));
        }
        return List.copyOf(joined);
    }

    /** frame_model in machine_frames.py reserves four texels for each rail, bolt and
     * end cap. A quad confined to that band disappears. A crossing member keeps its
     * original UVs and reaches the shared boundary. Handle both ends independently. */
    static boolean stretch(int[] vertices,int mask) {
        for (var side:FACES) {
            if ((mask&(1<<side.get3DDataValue()))==0) continue;
            int axis=side.getAxis().ordinal();
            boolean high=side.getAxisDirection()==Direction.AxisDirection.POSITIVE;
            int ends=0;
            for (int i=IQuadTransformer.POSITION+axis;i<vertices.length;i+=IQuadTransformer.STRIDE) {
                float value=Float.intBitsToFloat(vertices[i]);
                if ((high?1-value:value)<=.25001f) {
                    vertices[i]=Float.floatToRawIntBits(high?1:0);
                    ends++;
                }
            }
            if (ends==4) return false;
        }
        return true;
    }
}
