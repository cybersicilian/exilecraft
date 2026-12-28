package com.cybersicilian.exile_core.client.bloom;

import com.cybersicilian.exile.rules.growth.BloomStage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.bloom.Blooms;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A wildflower's model by the season where it stands (#1781): the mesh builders (vanilla's and Sodium's) ask
 * {@link #getModelData} per block with its position, where the stage is read ({@link Blooms#stage}); out of bloom,
 * {@link #getQuads} answers with the bud or seed-head model's quads. No block state changes, and no rebuild of its
 * own: Serene Seasons already rebuilds the world on the first tick of a month, and a place's stage changes only then.
 * The wrapped model is the bloom, so items, pots and anything passing {@link ModelData#EMPTY} see the flower as ever.
 */
public final class SeasonalFlowers extends BakedModelWrapper<BakedModel> {
    static final ModelProperty<BloomStage> STAGE = new ModelProperty<>();
    private static final ModelData[] STAGE_ONLY;
    static {
        BloomStage[] stages = BloomStage.values();
        STAGE_ONLY = new ModelData[stages.length];
        for (BloomStage stage : stages)
            STAGE_ONLY[stage.ordinal()] = ModelData.EMPTY.derive().with(STAGE, stage).build();
    }

    private final BloomStage.Window window;
    private final ModelResourceLocation bud, seed;

    private SeasonalFlowers(BakedModel bloom, ResourceLocation flower, BloomStage.Window window) {
        super(bloom);
        this.window = window;
        this.bud = standalone(flower, "bud");
        this.seed = standalone(flower, "seed");
    }

    private static ModelResourceLocation standalone(ResourceLocation flower, String stage) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "block/bloom/" + flower.getPath() + "_" + stage));
    }

    /** Called once on the client from {@code MotionClient.init}. */
    public static void init(IEventBus modBus) {
        modBus.addListener((ModelEvent.RegisterAdditional e) -> Blooms.windows().keySet().forEach(flower -> {
            e.register(standalone(flower, "bud"));
            e.register(standalone(flower, "seed"));
        }));
        modBus.addListener(SeasonalFlowers::wrap);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) return base;
        BloomStage stage = Blooms.stage(world, pos, window);
        if (stage == BloomStage.BLOOM) return base;
        return base == ModelData.EMPTY ? STAGE_ONLY[stage.ordinal()] : base.derive().with(STAGE, stage).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
            @Nullable RenderType renderType) {
        BloomStage stage = data.get(STAGE);
        if (stage == null || stage == BloomStage.BLOOM) return super.getQuads(state, side, rand, data, renderType);
        BakedModel shown = Minecraft.getInstance().getModelManager().getModel(stage == BloomStage.BUD ? bud : seed);
        if (shown == Minecraft.getInstance().getModelManager().getMissingModel()) return super.getQuads(state, side, rand, data, renderType);
        return shown.getQuads(state, side, rand, ModelData.EMPTY, renderType);
    }

    /** One model as it is baked (ModernFix's dynamic resources, through {@code SwingModelsOnDemand}): wrapped when it is a staged flower's. */
    public static BakedModel wrapIfFlower(ModelResourceLocation key, BakedModel model) {
        if (model == null || model instanceof SeasonalFlowers || ModelResourceLocation.INVENTORY_VARIANT.equals(key.variant())
                || ModelResourceLocation.STANDALONE_VARIANT.equals(key.variant())) return model;
        BloomStage.Window w = Blooms.windows().get(key.id());
        return w == null ? model : new SeasonalFlowers(model, key.id(), w);
    }

    /** The eager path, for a game that bakes everything; under ModernFix's dynamic resources each is wrapped as it is baked. */
    private static void wrap(ModelEvent.ModifyBakingResult e) {
        Map<ModelResourceLocation, BakedModel> models = e.getModels();
        if (models.getClass().getName().startsWith("org.embeddedt.modernfix.")) return;
        for (Map.Entry<ResourceLocation, BloomStage.Window> flower : Blooms.windows().entrySet()) {
            Block block = BuiltInRegistries.BLOCK.getOptional(flower.getKey()).orElse(null);
            if (block == null) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ModelResourceLocation key = BlockModelShaper.stateToModelLocation(state);
                BakedModel model = models.get(key);
                if (model != null && !(model instanceof SeasonalFlowers)) models.put(key, new SeasonalFlowers(model, flower.getKey(), flower.getValue()));
            }
        }
    }
}
