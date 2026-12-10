package com.cybersicilian.exile_tinkers.gunsmith.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.jetbrains.annotations.Nullable;

/**
 * The pattern is the sprite (#728): a gun part forged or carved to a form ({@link Gunsmith#GUN_FORM}) shows that
 * form's own shape. A form {@code <ns>:<path>} draws with the Tinkers material model
 * {@code <ns>:item/gun_form/<path>} when one exists (written by {@code tools/gen_gun_forms.py}, recoloured per
 * material by {@code gen_part_sprites.py}); a part with no form, or a form with no model (the relics), keeps the plain
 * part's model. Another mod adds a form's sprite with a model file alone.
 *
 * <p>Runs before {@code forge/client/MarkedModels} wraps every part, so carved marks are drawn on the form's sprite.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GunFormModels {
    private static final String FOLDER = "models/item/gun_form";
    private static final String PREFIX = "item/gun_form/";
    /** The form models found at the last model load, by model id. */
    private static final List<ResourceLocation> FOUND = new ArrayList<>();

    private GunFormModels() {
    }

    @SubscribeEvent
    public static void register(ModelEvent.RegisterAdditional event) {
        FOUND.clear();
        Minecraft.getInstance().getResourceManager()
                .listResources(FOLDER, file -> file.getPath().endsWith(".json")).keySet()
                .forEach(file -> FOUND.add(model(file)));
        FOUND.forEach(id -> event.register(ModelResourceLocation.standalone(id)));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void wrap(ModelEvent.ModifyBakingResult event) {
        Map<ResourceLocation, BakedModel> forms = new HashMap<>();
        for (ResourceLocation id : FOUND) {
            BakedModel model = event.getModels().get(ModelResourceLocation.standalone(id));
            if (model != null) {
                forms.put(id.withPath(id.getPath().substring(PREFIX.length())), model);
            }
        }
        if (forms.isEmpty()) {
            return;
        }
        for (Item part : new Item[]{Gunsmith.BARREL.get(), Gunsmith.LOCK.get(), Gunsmith.STOCK.get()}) {
            ModelResourceLocation key = ModelResourceLocation.inventory(BuiltInRegistries.ITEM.getKey(part));
            BakedModel plain = event.getModels().get(key);
            if (plain != null) {
                event.getModels().put(key, new Wrapped(plain, forms));
            }
        }
        ExileTinkers.LOGGER.info("Gun forms: {} form sprites on the gun parts", forms.size());
    }

    /** {@code <ns>:models/item/gun_form/<path>.json} to its model id, {@code <ns>:item/gun_form/<path>}. */
    private static ResourceLocation model(ResourceLocation file) {
        String path = file.getPath();
        return file.withPath(path.substring("models/".length(), path.length() - ".json".length()));
    }

    /** The plain part's model; its overrides hand a stamped part to its form's model, which picks the material. */
    private static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        Wrapped(BakedModel plain, Map<ResourceLocation, BakedModel> forms) {
            super(plain);
            this.overrides = new ItemOverrides() {
                @Override
                public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                                    @Nullable LivingEntity entity, int seed) {
                    ResourceLocation form = stack.get(Gunsmith.GUN_FORM.get());
                    BakedModel shaped = form == null ? null : forms.get(form);
                    BakedModel use = shaped == null ? plain : shaped;
                    return use.getOverrides().resolve(use, stack, level, entity, seed);
                }
            };
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }
}
