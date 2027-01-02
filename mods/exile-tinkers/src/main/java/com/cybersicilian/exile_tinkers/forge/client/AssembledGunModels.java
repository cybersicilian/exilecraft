package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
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
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;

/** Cut a joined silhouette from the three real material sprites. Use the same material layers in both hands and on display. */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AssembledGunModels {
    @SubscribeEvent
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        for (var item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals("irons_artifice") && !id.getNamespace().equals("cgs")) continue;
            if (Gunsmith.adapter(new ItemStack(item)).isEmpty()) continue;
            event.getModels().computeIfPresent(ModelResourceLocation.inventory(id),
                    (key, base) -> new Shell(base, id.getPath()));
        }
    }

    private static final class Shell extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        Shell(BakedModel base, String kind) {
            super(base);
            // One bounded cache per item and atlas generation. Never retain a player's stack.
            Map<GunBuild, BakedModel> cache = new LinkedHashMap<>(16, .75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<GunBuild, BakedModel> eldest) {
                    return size() > 32;
                }
            };
            overrides = new ItemOverrides() {
                @Override public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel world,
                                                     @Nullable LivingEntity owner, int seed) {
                    BakedModel nativeView = base.getOverrides().resolve(base, stack, world, owner, seed);
                    GunBuild build = stack.get(Gunsmith.GUN_BUILD.get());
                    if (build == null || nativeView == null) return nativeView;
                    BakedModel joined = cache.computeIfAbsent(build, b -> assemble(kind, b));
                    if (joined == null) return nativeView;
                    return new BakedModelWrapper<BakedModel>(nativeView) {
                        @Override public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
                            if (context == ItemDisplayContext.NONE)
                                return nativeView.applyTransform(context, pose, left);
                            if (context.firstPerson()) {
                                // Keep the gun's hand offsets while drawing the assembled geometry.
                                nativeView.applyTransform(context, pose, left);
                            } else {
                                joined.getTransforms().getTransform(context).apply(left, pose);
                            }
                            return joined;
                        }
                    };
                }
            };
        }
        @Override public ItemOverrides getOverrides() { return overrides; }
    }

    private static BakedModel assemble(String kind, GunBuild build) {
        List<BakedQuad> output = new ArrayList<>();
        int[] mask = outline(kind);
        BakedModel barrel = layer(output, mask, 1, Gunsmith.BARREL.get(), build.barrel());
        if (barrel == null || layer(output, mask, 2, Gunsmith.LOCK.get(), build.lock()) == null
                || layer(output, mask, 3, Gunsmith.STOCK.get(), build.stock()) == null) return null;
        var faces = List.copyOf(output);
        return new BakedModelWrapper<BakedModel>(barrel) {
            @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
                return side == null ? faces : List.of();
            }
            @Override public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }
        };
    }

    // Draw along the rising diagonal. Cross sections vary at the muzzle, cylinder and butt.
    private static int[] outline(String kind) {
        boolean pistol = kind.equals("flintlock") || kind.contains("revolver") || kind.equals("six_shooter");
        int[] mask = new int[256];
        int joint = pistol ? 8 : 6;
        for (int x = pistol ? 4 : 1; x <= (pistol ? 13 : 14); x++) {
            int width = switch (kind) {
                case "blunderbuss" -> x >= 12 ? x - 10 : 1;
                case "gatling", "launcher" -> 3;
                case "blazegun", "nailgun" -> 2;
                default -> 1;
            };
            int part = x < joint - 1 ? 3 : x <= joint + 1 ? 2 : 1;
            int half = part == 3 ? (x < 4 ? 2 : 1) : part == 2 ? (kind.contains("revolver") ? 3 : 2) : width;
            int center = 15 - x + (part == 3 ? 1 : 0);
            for (int y = Math.max(0, center - half); y <= Math.min(15, center + half); y++)
                mask[y * 16 + x] = part;
        }
        if (pistol) for (int y = 10; y <= 14; y++) {
            mask[y * 16 + 6] = 3;
            mask[y * 16 + 7] = 3;
        }
        mask[(12 - joint) * 16 + joint - 1] = 2;
        mask[(18 - joint) * 16 + joint + 1] = 2;
        if (kind.equals("clockwork_rifle") || kind.equals("arquebus"))
            for (int x = 6; x <= 10; x++) mask[(12 - x) * 16 + x] = 2;
        return mask;
    }

    private static BakedModel layer(List<BakedQuad> output, int[] mask, int part, ToolPartItem item, GunBuild.Piece piece) {
        var material = MaterialVariantId.tryParse(piece.material());
        if (material == null) return null;
        ItemStack stack = item.withMaterialForDisplay(material);
        piece.form().ifPresent(form -> stack.set(Gunsmith.GUN_FORM.get(), form));
        var model = Minecraft.getInstance().getItemRenderer().getModel(stack, null, null, 0);
        var quads = model.getQuads(null, null, RandomSource.create(42));
        for (var face : quads) {
            if (face.getDirection() != Direction.SOUTH) continue;
            var sprite = face.getSprite();
            int w = sprite.contents().width(), h = sprite.contents().height();
            List<Integer> ink = new ArrayList<>();
            for (int i = 0; i < w * h; i++)
                if (!sprite.contents().isTransparent(0, i % w, i / w)) ink.add(i);
            if (ink.isEmpty()) continue;
            boolean[] kept = new boolean[256];
            float[] shade = new float[256];
            int[] u = new int[256], v = new int[256];
            for (int i = 0; i < mask.length; i++) {
                if (mask[i] != part) continue;
                kept[i] = true;
                int pixel = ink.get((i * 7 + i / 16) % ink.size());
                u[i] = pixel % w;
                v[i] = pixel / w;
                shade[i] = i >= 240 || mask[i + 16] == 0 ? .64f : 1;
            }
            var source = quads.stream().filter(q -> q.getSprite() == sprite).toList();
            var shaped = PixelQuads.reshape(source, sprite, new PixelQuads.Shape(16, kept, shade, u, v));
            if (shaped == source) continue;
            output.addAll(shaped);
            return model;
        }
        return null;
    }
}
