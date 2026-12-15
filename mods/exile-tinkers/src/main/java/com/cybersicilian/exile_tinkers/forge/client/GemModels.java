package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.lapidary.GemCut;
import com.cybersicilian.exile_tinkers.lapidary.Lapidary;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.jetbrains.annotations.Nullable;

/**
 * How a gem looks, rough and cut (#683, docs/gemcutting-and-jewelry.md § "Rough stones"). Every gem kind of the roster
 * has two drawn models, {@code apotheosis:item/gems/<mineral>_rough} and {@code <mineral>_cut}; the list of which gem
 * id is which mineral is the client asset {@code assets/exile_tinkers/lapidary/gem_models.json} (written by
 * tools/progression/gen_lapidary.py). Apotheosis's gem item model is wrapped: a gem without {@link GemCut} draws its
 * rough model, a cut one its cut model, less the cells its cutter ground away ({@link GemCut#lost}), the way a carved
 * part shows its tears ({@link PixelQuads}). A gem with no row keeps Apotheosis's own look.
 *
 * <p>It lives beside {@link MarkedModels} because it redraws with the same {@link PixelQuads}.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GemModels {
    private static final ResourceLocation LIST = ExileTinkers.id("lapidary/gem_models.json");
    private static final ModelResourceLocation GEM =
            ModelResourceLocation.inventory(ResourceLocation.fromNamespaceAndPath("apotheosis", "gem"));
    private static final int MAX_LOST_MODELS = 128;
    /** Gem id to its mineral's model name. */
    private static Map<String, String> minerals = Map.of();
    /** A cut model with cells lost, by model and cells. */
    private static final Map<Lost, BakedModel> LOST = new ConcurrentHashMap<>();

    private record Lost(BakedModel model, PixelMask cells) {
    }

    private GemModels() {
    }

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional event) {
        minerals = read();
        for (String mineral : new HashSet<>(minerals.values())) {
            event.register(model(mineral, "rough"));
            event.register(model(mineral, "cut"));
        }
    }

    @SubscribeEvent
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        LOST.clear();
        BakedModel gem = event.getModels().get(GEM);
        if (gem == null || minerals.isEmpty()) {
            return;
        }
        Map<String, BakedModel> rough = new HashMap<>();
        Map<String, BakedModel> cut = new HashMap<>();
        minerals.forEach((id, mineral) -> {
            BakedModel r = event.getModels().get(model(mineral, "rough"));
            BakedModel c = event.getModels().get(model(mineral, "cut"));
            if (r != null && c != null) {
                rough.put(id, r);
                cut.put(id, c);
            }
        });
        event.getModels().put(GEM, new Wrapped(gem, rough, cut));
        ExileTinkers.LOGGER.info("Gem looks: {} gem kinds drawn rough and cut", rough.size());
    }

    private static ModelResourceLocation model(String mineral, String state) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath("apotheosis", "item/gems/" + mineral + "_" + state));
    }

    private static Map<String, String> read() {
        Map<String, String> out = new HashMap<>();
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(LIST)) {
            JsonObject json = JsonParser.parseReader(in).getAsJsonObject();
            json.getAsJsonObject("models").entrySet().forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
        } catch (Exception e) {
            ExileTinkers.LOGGER.warn("Gem looks: no {} ({}); gems keep Apotheosis's own look", LIST, e.getMessage());
        }
        return Map.copyOf(out);
    }

    /** Apotheosis's gem model, whose overrides pick the mineral's rough or cut model. */
    private static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        Wrapped(BakedModel original, Map<String, BakedModel> rough, Map<String, BakedModel> cut) {
            super(original);
            this.overrides = new ItemOverrides() {
                @Override
                public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                                    @Nullable LivingEntity entity, int seed) {
                    String id = Lapidary.gemId(stack).orElse("");
                    GemCut done = stack.get(Lapidary.CUT.get());
                    BakedModel look = (done == null ? rough : cut).get(id);
                    if (look == null) {
                        return original.getOverrides().resolve(original, stack, level, entity, seed);
                    }
                    return done == null || done.lost().isEmpty() ? look : lost(look, done.lost());
                }
            };
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    private static BakedModel lost(BakedModel look, PixelMask cells) {
        if (LOST.size() > MAX_LOST_MODELS) {
            LOST.clear();
        }
        return LOST.computeIfAbsent(new Lost(look, cells), k -> {
            List<BakedQuad> quads = look.getQuads(null, null, RandomSource.create(42));
            if (quads.isEmpty()) {
                return look;
            }
            TextureAtlasSprite sprite = quads.getFirst().getSprite();
            int w = sprite.contents().width();
            int h = sprite.contents().height();
            Set<Long> drop = new HashSet<>();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    if (cells.has(x * PixelMask.SIZE / w, y * PixelMask.SIZE / h)) {
                        drop.add(PixelQuads.Marks.key(x, y));
                    }
                }
            }
            return new Chipped(look, List.copyOf(PixelQuads.rebuild(quads, sprite, new PixelQuads.Marks(drop, Set.of()))),
                    cells);
        });
    }

    /** A cut model less its lost cells; the transformed view is chipped the same way (see MarkedModels.Rebuilt). */
    private static final class Chipped extends BakedModelWrapper<BakedModel> {
        private final List<BakedQuad> quads;
        private final PixelMask cells;

        Chipped(BakedModel look, List<BakedQuad> quads, PixelMask cells) {
            super(look);
            this.quads = quads;
            this.cells = cells;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            BakedModel view = originalModel.applyTransform(context, pose, leftHand);
            return view == originalModel ? this : lost(view, cells);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
            return side == null ? quads : List.of();
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }
}
