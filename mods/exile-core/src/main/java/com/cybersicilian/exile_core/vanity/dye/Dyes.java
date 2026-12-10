package com.cybersicilian.exile_core.vanity.dye;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import java.util.Comparator;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Wearable dyes (docs/dyes.md): five dye slots, one per worn row (head, chest, legs, feet, cape), kept with the vanity
 * attachment after the vanity places; the {@code exile_core:wearable_dye} vial with its kind or blend; the synced
 * {@code exile_core:dye_kind} registry; the blend recipe. A slot takes any plain dye ({@code #c:dyes}, drawn as a
 * tint) or a wearable dye, and the dye colours whatever that row draws. Drawing is client side ({@code client/}).
 */
public final class Dyes {
    private Dyes() {}

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    public static final DeferredItem<WearableDyeItem> WEARABLE_DYE =
            ITEMS.register("wearable_dye", () -> new WearableDyeItem(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Holder<DyeKind>>> KIND =
            COMPONENTS.registerComponentType("dye_kind", b -> b.persistent(DyeKind.HOLDER_CODEC).networkSynchronized(DyeKind.HOLDER_STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DyeBlend>> BLEND =
            COMPONENTS.registerComponentType("dye_blend", b -> b.persistent(DyeBlend.CODEC).networkSynchronized(DyeBlend.STREAM_CODEC));
    public static final Supplier<RecipeSerializer<BlendRecipe>> BLEND_RECIPE =
            SERIALIZERS.register("wearable_dye_blend", () -> new SimpleCraftingRecipeSerializer<>(BlendRecipe::new));

    public static final ResourceLocation EMPTY_DYE_SLOT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "item/empty_slot_dye");

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        modBus.addListener((DataPackRegistryEvent.NewRegistry e) -> e.dataPackRegistry(DyeKind.REGISTRY, DyeKind.CODEC, DyeKind.CODEC));
        modBus.addListener(Dyes::creativeTab);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(DyeGameTest.class));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Mordanting::onUseBlock);   // mordants on placed blocks (#985)
        CarriedDye.init(modBus);     // a dye on the paraglider and Accessories pieces (#1538)
        CompanionDye.init(modBus);   // a dye on tamed companions and saddled mounts (#1538)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.vanity.dye.client.DyeClient.init(modBus);
    }

    /** Whether {@code stack} may sit in a dye slot: a plain dye or a wearable dye. */
    public static boolean fits(ItemStack stack) {
        return stack.isEmpty() || stack.is(Tags.Items.DYES) || stack.is(WEARABLE_DYE.get());
    }

    /** The plain dye colour of {@code stack} (a dye item, or anything tagged {@code c:dyes/<colour>}), or null. */
    @Nullable
    public static DyeColor plainColour(ItemStack stack) {
        if (stack.getItem() instanceof DyeItem d) return d.getDyeColor();
        for (DyeColor c : DyeColor.values()) if (stack.is(c.getTag())) return c;
        return null;
    }

    /** The dye in {@code player}'s {@code row}, or empty. */
    public static ItemStack dye(Player player, Place row) { return player.getData(Vanity.ITEMS.get()).dye(row); }

    /** Every kind, in id order, in the ingredients tab (where the 16 dyes are). */
    private static void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
        e.getParameters().holders().lookup(DyeKind.REGISTRY).ifPresent(kinds -> kinds.listElements()
                .sorted(Comparator.comparing(h -> h.key().location()))
                .forEach(h -> e.accept(WearableDyeItem.of(h))));
    }
}
