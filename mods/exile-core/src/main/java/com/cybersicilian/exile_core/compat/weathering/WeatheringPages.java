package com.cybersicilian.exile_core.compat.weathering;

import com.cybersicilian.exile_core.recipes.RecipeBook.Writer;
import com.cybersicilian.exile_core.recipes.Things;
import com.cybersicilian.exile_core.recipes.page.WorldPage;
import com.ordana.immersive_weathering.blocks.cracked.Crackable;
import com.ordana.immersive_weathering.blocks.frosted.Frosty;
import com.ordana.immersive_weathering.blocks.mossy.Mossable;
import com.ordana.immersive_weathering.blocks.rusty.Rustable;
import com.ordana.immersive_weathering.blocks.sandy.Sandy;
import com.ordana.immersive_weathering.blocks.snowy.Snowy;
import com.ordana.immersive_weathering.reg.ModBlocks;
import com.ordana.immersive_weathering.configs.CommonConfigs;
import com.ordana.immersive_weathering.reg.ModItems;
import com.ordana.immersive_weathering.reg.ModTags;
import com.ordana.immersive_weathering.util.WeatheringHelper;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

/** Immersive Weathering's work in the world, which it tells no recipe library but EMI: bark, moss, cracks, frost, sand, snow, rust and the stones lava makes. */
public final class WeatheringPages {
    private static final Things AXES = Things.of(ItemTags.AXES), PICKAXES = Things.of(ItemTags.PICKAXES), SHOVELS = Things.of(ItemTags.SHOVELS),
            HOES = Things.of(ItemTags.HOES), SHEARS = Things.of(Items.SHEARS), FLINT = Things.of(Items.FLINT_AND_STEEL),
            LAVA = Things.of(Fluids.LAVA, 1000), WATER = Things.of(Fluids.WATER, 1000);

    private final Writer w;

    private WeatheringPages(Writer w) { this.w = w; }

    public static void write(Writer w) { new WeatheringPages(w).all(); }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("immersive_weathering", "/" + path); }

    private static ResourceLocation id(String verb, Block of) {
        ResourceLocation b = BuiltInRegistries.BLOCK.getKey(of);
        return id(verb + "/" + b.getNamespace() + "/" + b.getPath());
    }

    /** {@code on} worked with {@code with} gives {@code out}. */
    private void use(ResourceLocation id, Things on, Things with, boolean keep, Things... out) {
        if (on.isEmpty() || with.isEmpty() || out.length == 0 || out[out.length - 1].isEmpty()) return;
        WorldPage.Builder b = WorldPage.builder().id(id).leftInput(on).rightInput(with, keep);
        for (Things o : out) if (!o.isEmpty()) b.output(o);
        w.page(b.build());
    }

    private void use(String verb, Block from, Block to, Things with, boolean keep, Things also) {
        use(id(verb, from), Things.of(from), with, keep, also, Things.of(to));
    }

    private void all() {
        use(id("rooted_grass_uprooting"), Things.of(ModBlocks.ROOTED_GRASS_BLOCK.get()), HOES, true, Things.of(Items.HANGING_ROOTS), Things.of(Items.GRASS_BLOCK));
        use(id("campfire_extinguishing"), Things.of(Blocks.CAMPFIRE), SHOVELS, true, Things.of(ModBlocks.SOOT.get()));
        till("clay", ModBlocks.EARTHEN_CLAY_FARMLAND.get(), ModBlocks.EARTHEN_CLAY.get(), ModBlocks.GRASSY_EARTHEN_CLAY.get());
        till("sandy", ModBlocks.SANDY_FARMLAND.get(), ModBlocks.SANDY_DIRT.get(), ModBlocks.GRASSY_SANDY_DIRT.get());
        till("silt", ModBlocks.SILTY_FARMLAND.get(), ModBlocks.SILT.get(), ModBlocks.GRASSY_SILT.get());
        till("loam", ModBlocks.LOAMY_FARMLAND.get(), ModBlocks.LOAM.get());
        Things azalea = Things.of(ModItems.AZALEA_FLOWERS.get()), frost = Things.of(ModItems.FROST_ITEM.get()), moss = Things.of(ModItems.MOSS_CLUMP.get()),
                gold = Things.of(ModItems.ENCHANTED_GOLDEN_MOSS_CLUMP.get()), mortar = Things.of(ModItems.MORTAR.get()), none = Things.EMPTY;
        WeatheringHelper.FLOWERY_BLOCKS.get().forEach((flowery, bare) -> {
            use("flowering", bare, flowery, azalea, false, none);
            use("shearing", flowery, bare, SHEARS, true, azalea);
        });
        Frosty.UNFROSTY_TO_FROSTY.get().forEach((bare, frosted) -> {
            if (!bare.defaultBlockState().isAir()) use("thawing", frosted, bare, FLINT, true, none);
            if (!frosted.defaultBlockState().is(ModBlocks.FROST.get())) use("block_frosting", bare, frosted, frost, false, none);
        });
        if (CommonConfigs.FIRE_CHARS_WOOD_CHANCE.get() > 0) {
            WeatheringHelper.WOOD_TO_CHARRED.get().forEach((wood, charred) -> use(id("block_charring/" + wood.location().getNamespace() + "/" + wood.location().getPath()),
                    Things.blocks(wood), Things.of(ModItems.FIRE.get()), true, Things.of(charred)));
        }
        Crackable.CRACK_LEVEL_INCREASES.get().forEach((whole, cracked) -> {
            if (cracked instanceof Crackable c) use("brick_cracking", whole, cracked, PICKAXES, true, Things.of(c.getRepairItem(cracked.defaultBlockState())));
            if (!(whole instanceof Crackable c)) return;
            use("brick_repair", cracked, whole, Things.any(List.of(Things.of(c.getRepairItem(whole.defaultBlockState())), mortar)), false, none);
        });
        Mossable.MOSS_LEVEL_INCREASES.get().forEach((bare, mossy) -> {
            use("moss_shear", mossy, bare, SHEARS, true, moss);
            use("moss_burn", mossy, bare, FLINT, true, none);
            use("mossing", bare, mossy, moss, false, none);
            use("gold_mossing", bare, mossy, gold, true, none);
        });
        Sandy.NORMAL_TO_SANDY.get().forEach((bare, sandy) -> cover("sanding", bare, sandy, Things.of(ModBlocks.SAND_LAYER_BLOCK.get())));
        Snowy.NORMAL_TO_SNOWY.get().forEach((bare, snowy) -> cover("snowing", bare, snowy, Things.of(Items.SNOWBALL)));
        Rustable.RUST_LEVEL_INCREASES.get().forEach((bare, rusty) -> use("sponge_rusting", bare, rusty, Things.of(Items.WET_SPONGE), true, none));
        WeatheringHelper.RAW_TO_STRIPPED.get().forEach((log, stripped) -> {
            Item bark = WeatheringHelper.getBarkToStrip(log.defaultBlockState());
            if (bark == null) return;
            w.without(WorldPage.id("strip", log));   // stripping gives bark here
            use("block_stripping", log, stripped, AXES, true, Things.of(bark));
            use("block_unstripping", stripped, log, Things.of(bark), false, none);
        });
        stones();
    }

    private void till(String what, Block to, Block... from) {
        use(id(what + "_tilling"), Things.any(java.util.Arrays.stream(from).map(b -> Things.of(b)).toList()), HOES, true, Things.of(to));
    }

    private void cover(String verb, Block bare, Block covered, Things with) {
        use("un" + verb, covered, bare, SHOVELS, true, with);
        use("block_" + verb, bare, covered, with, false, Things.EMPTY);
    }

    private static Component note(String key) { return Component.translatable("tooltip.immersive_weathering." + key); }

    private void stones() {
        Component beside = note("adjacent"), below = note("below");
        Things quartz = Things.blocks(ModTags.QUARTZ_BLOCKS), magma = Things.of(Blocks.MAGMA_BLOCK), ice = Things.of(Blocks.BLUE_ICE), diorite = Things.of(Blocks.DIORITE);
        stone("andesite", Blocks.ANDESITE, WATER).rightInput(LAVA, true).rightInput(diorite, true, beside);
        stone("diorite", Blocks.DIORITE, WATER).rightInput(LAVA, true).rightInput(quartz, true, beside);
        stone("granite", Blocks.GRANITE, WATER).rightInput(LAVA, true).rightInput(diorite, true, beside).rightInput(quartz, true, beside);
        stone("basalt_below", Blocks.BASALT, LAVA).rightInput(Things.of(Blocks.BASALT), true, below);
        stone("blackstone", Blocks.BLACKSTONE, LAVA).rightInput(magma, true, beside).rightInput(ice, true, beside);
        stone("calcite", Blocks.CALCITE, LAVA).rightInput(magma, true, beside).rightInput(ice, true, beside).rightInput(Things.of(Blocks.BONE_BLOCK), true, below);
        stone("crying_obsidian", Blocks.CRYING_OBSIDIAN, LAVA).rightInput(WATER, true, Blocks.SOUL_FIRE.getName(), beside);
        stone("magma_block", Blocks.MAGMA_BLOCK, LAVA).rightInput(WATER, true, below, note("rising"));
        stone("tuff", Blocks.TUFF, LAVA).rightInput(WATER, true, below, note("sinking"));
        stone("smooth_basalt", Blocks.SMOOTH_BASALT, LAVA).rightInput(ice, true, beside).rightInput(Things.of(Blocks.SOUL_SOIL), true, below);
    }

    /** What a lava flow makes beside these; the page is written once they are all named. */
    private WorldPage.Builder stone(String id, ItemLike out, Things flow) {
        WorldPage.Builder b = WorldPage.builder().id(id(id)).leftInput(flow).keepLeft().output(Things.of(out));
        w.later(b::build);
        return b;
    }
}
