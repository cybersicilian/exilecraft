package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * What an alchemy base looks like in a cauldron: the fluid it is poured from. Water is water; any other base is the
 * fluid in the first container of its {@code exile_core:alchemy_bases/<base>} item tag (tags reach the client, the
 * base maps don't), so a base added by data looks like its own fluid with no code. A base whose containers hold no
 * registered fluid (vanilla milk, unless a mod turns NeoForge's milk on) is water's texture in the base's colour.
 */
public final class BaseFluids {
    private static final ResourceLocation WATER_STILL = ResourceLocation.withDefaultNamespace("block/water_still");
    /** The base's fluid, or empty when its containers hold none. Cleared when tags change. */
    private static final Map<String, Optional<Fluid>> FLUIDS = new ConcurrentHashMap<>();

    /** A liquid surface to draw: its still texture and its tint (RGB). */
    public record Look(TextureAtlasSprite still, int tint) {}

    private BaseFluids() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> FLUIDS.clear());
    }

    /** The base's surface at this place (water takes the biome's water colour); {@code fallback} tints plain water. */
    public static Look look(String base, BlockAndTintGetter level, BlockPos pos, int fallback) {
        Optional<Fluid> fluid = FLUIDS.computeIfAbsent(base, BaseFluids::find);
        if (fluid.isPresent()) {
            FluidState state = fluid.get().defaultFluidState();
            IClientFluidTypeExtensions look = IClientFluidTypeExtensions.of(state);
            ResourceLocation still = look.getStillTexture(state, level, pos);
            if (still != null) return new Look(sprite(still), look.getTintColor(state, level, pos) & 0xFFFFFF);
        }
        return new Look(sprite(WATER_STILL), fallback & 0xFFFFFF);
    }

    private static Optional<Fluid> find(String base) {
        if ("water".equals(base)) return Optional.of(Fluids.WATER);
        if ("lava".equals(base)) return Optional.of(Fluids.LAVA);
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alchemy_bases/" + base));
        for (Holder<Item> item : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
            Optional<Fluid> held = FluidUtil.getFluidContained(new ItemStack(item)).filter(f -> !f.isEmpty()).map(FluidStack::getFluid);
            if (held.isPresent()) return held;
        }
        return Optional.empty();
    }

    private static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
    }
}
