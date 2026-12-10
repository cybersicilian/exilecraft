package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/** Something done in the world: a thing used on another, or two fluids meeting, and what comes of it. */
public final class WorldPage extends Page {
    public static final PageKind WORLD = PageKind.of(Paper.id("world"), Things.of(Items.GRASS_BLOCK));
    private static final int STEP = 18, SIGN = 18, ARROW = 30;

    private final List<Things> left, right;
    private final List<List<Component>> notes;
    private final boolean keep;

    private WorldPage(Builder b) {
        super(WORLD, b.id, 8 + STEP * (b.left.size() + b.right.size() + b.out.size()) + SIGN + ARROW, 26);
        left = b.left;
        right = b.right;
        notes = b.notes;
        keep = b.keep;
        if (b.keepLeft) catalysts.addAll(left);
        else inputs.addAll(left);
        if (keep) catalysts.addAll(right);
        else inputs.addAll(right);
        outputs.addAll(b.out);
    }

    public static Builder builder() { return new Builder(); }

    /** What is used, what it is used on (or with), and what comes of it. */
    public static final class Builder {
        private ResourceLocation id;
        private final List<Things> left = new ArrayList<>(), right = new ArrayList<>(), out = new ArrayList<>();
        private final List<List<Component>> notes = new ArrayList<>();
        private boolean keep, keepLeft;

        public Builder id(ResourceLocation id) {
            this.id = id;
            return this;
        }

        public Builder leftInput(Things t) {
            left.add(t);
            return this;
        }

        /** What is on the left is not used up either. */
        public Builder keepLeft() {
            keepLeft = true;
            return this;
        }

        /** {@code keep}: it is not used up. */
        public Builder rightInput(Things t, boolean keep, Component... say) {
            right.add(t);
            notes.add(List.of(say));
            this.keep = keep;
            return this;
        }

        public Builder output(Things t) {
            out.add(t);
            return this;
        }

        public WorldPage build() { return new WorldPage(this); }

        private boolean whole() { return !left.get(0).isEmpty() && !out.get(0).isEmpty(); }
    }

    @Override
    public boolean byHand() { return true; }

    @Override
    protected void draw(PageSheet w) {
        int x = 4;
        for (Things t : left) {
            w.addSlot(t, x, 4);
            x += STEP;
        }
        w.addTexture(Plate.PLUS, x + 2, 7);
        x += SIGN;
        for (int i = 0; i < right.size(); i++) {
            PageSheet.SlotMark s = w.addSlot(right.get(i), x, 4).catalyst(keep);
            notes.get(i).forEach(s::appendTooltip);
            x += STEP;
        }
        w.addTexture(Plate.EMPTY_ARROW, x + 3, 5);
        x += ARROW;
        for (Things t : outputs) {
            w.addSlot(t, x, 4);
            x += STEP;
        }
    }

    // ---- the pages every world has -----------------------------------------------------------------------------

    /** Tools on blocks, whichever mod's, read from what the tools themselves do; and the fluids and concrete. */
    public static void write(RecipeBook.Writer r) {
        Things axes = Things.of(ItemTags.AXES), shovels = Things.of(ItemTags.SHOVELS), hoes = Things.of(ItemTags.HOES), comb = Things.of(Items.HONEYCOMB);
        for (Block b : BuiltInRegistries.BLOCK) {
            BlockState s = b.defaultBlockState();
            tool(r, "strip", b, AxeItem.getAxeStrippingState(s), axes);
            tool(r, "path", b, ShovelItem.getShovelPathingState(s), shovels);
            tool(r, "scrape", b, WeatheringCopper.getPrevious(s).orElse(null), axes);
            tool(r, "unwax", b, Optional.ofNullable(HoneycombItem.WAX_OFF_BY_BLOCK.get().get(b)).map(Block::defaultBlockState).orElse(null), axes);
            Optional<BlockState> waxed = HoneycombItem.getWaxed(s);
            waxed.ifPresent(to -> add(r, "wax", b, to.getBlock(), comb, false));
            if (b instanceof ConcretePowderBlock) {
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
                BuiltInRegistries.BLOCK.getOptional(id.withPath(p -> p.replace("_powder", ""))).filter(to -> to != b)
                        .ifPresent(to -> add(r, "set", b, to, Things.of(Fluids.WATER, 1000), true));
            }
        }
        for (Block b : List.of(Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.DIRT_PATH)) add(r, "till", b, Blocks.FARMLAND, hoes, true);
        add(r, "till", Blocks.COARSE_DIRT, Blocks.DIRT, hoes, true);
        Builder rooted = builder().id(Paper.id("/world/till/minecraft/rooted_dirt")).leftInput(Things.of(Blocks.ROOTED_DIRT)).rightInput(hoes, true)
                .output(Things.of(Blocks.DIRT)).output(Things.of(Items.HANGING_ROOTS));
        r.page(rooted.build());
        Things water = Things.of(Fluids.WATER, 1000), lava = Things.of(Fluids.LAVA, 1000);
        meet(r, "cobblestone", Blocks.COBBLESTONE, water, lava);
        meet(r, "stone", Blocks.STONE, water, lava);
        meet(r, "basalt", Blocks.BASALT, Things.of(Blocks.BLUE_ICE), lava);
        Builder obsidian = builder().id(Paper.id("/world/meet/obsidian")).leftInput(lava).rightInput(water, true).output(Things.of(Blocks.OBSIDIAN));
        r.page(obsidian.build());
    }

    private static void meet(RecipeBook.Writer r, String id, ItemLike out, Things a, Things b) {
        r.page(builder().id(Paper.id("/world/meet/" + id)).leftInput(a).keepLeft().rightInput(b, true).output(Things.of(out)).build());
    }

    /** The page for a block worked so. */
    public static ResourceLocation id(String verb, Block from) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(from);
        return Paper.id("/world/" + verb + "/" + id.getNamespace() + "/" + id.getPath());
    }

    private static void tool(RecipeBook.Writer r, String verb, Block from, BlockState to, Things tool) {
        if (to != null && !to.is(from)) add(r, verb, from, to.getBlock(), tool, true);
    }

    private static void add(RecipeBook.Writer r, String verb, Block from, Block to, Things with, boolean keep) {
        Builder b = builder().id(id(verb, from)).leftInput(Things.of(from)).rightInput(with, keep).output(Things.of(to));
        if (b.whole() && !with.isEmpty()) r.page(b.build());
    }
}
