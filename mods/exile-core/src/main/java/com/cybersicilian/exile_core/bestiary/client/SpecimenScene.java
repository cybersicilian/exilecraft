package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile.rules.bestiary.Specimen.Book;
import com.cybersicilian.exile.rules.bestiary.Specimen.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.bestiary.SpecimenView.Page;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.joml.Vector2f;
import org.joml.Vector3f;

/** What a page draws of a plant or a mineral: blocks as they stand in the world, or an item lying flat. */
final class SpecimenScene {
    private static final float TILT = 22f, TURN = 215f;
    private static final int STAGES = 4;
    private static final Pattern CONIFER = Pattern.compile("spruce|pine|fir|larch|cedar|redwood|sequoia|cypress|yew|juniper|hemlock");
    private static final Pattern TREE = Pattern.compile("(.+)_(log|stem|sapling|seed)");

    private record Voxel(BlockState state, int x, int y, int z) {}

    private final List<Voxel> blocks;
    private final ItemStack item;
    private List<Vector2f> points;

    private SpecimenScene(List<Voxel> blocks, ItemStack item) {
        this.blocks = blocks;
        this.item = item;
    }

    // ---- What a page shows -------------------------------------------------------------------------------------

    /** The page's large sketch: the tree, the plant in full growth, the outcrop or the crystal. */
    static Optional<SpecimenScene> plate(Page p) {
        List<SpecimenScene> tries = new ArrayList<>();
        if (p.kind() == Kind.TREE) p.look().forEach(id -> tree(id).ifPresent(tries::add));
        List<Block> blocks = p.look().stream().flatMap(id -> block(id).stream()).toList();
        if (p.kind().book() == Book.LAPIDARY) {
            blocks.stream().filter(b -> b instanceof AmethystClusterBlock).findFirst().ifPresent(c -> tries.add(crystal(c, blocks)));
            if (p.kind() == Kind.ROCK) blocks.stream().findFirst().ifPresent(b -> tries.add(outcrop(b)));
        }
        blocks.forEach(b -> tries.add(grown(b)));
        tries.addAll(items(p));
        return tries.stream().filter(SpecimenScene::drawn).findFirst();
    }

    /** Its other forms: a crop's stages, or each of its items, and the plant in a pot. */
    static List<SpecimenScene> forms(Page p) {
        List<SpecimenScene> out = new ArrayList<>();
        List<Block> blocks = p.look().stream().flatMap(id -> block(id).stream()).toList();
        Optional<Block> crop = blocks.stream().filter(b -> age(b).isPresent()).findFirst();
        if (crop.isPresent()) {
            IntegerProperty age = age(crop.get()).get();
            int most = most(age), n = Math.min(STAGES, most + 1);
            for (int i = 0; i < n; i++) out.add(stood(crop.get().defaultBlockState().setValue(age, i * most / (n - 1))));
        } else {
            for (String id : p.look()) block(id).map(b -> stood(b.defaultBlockState())).or(() -> flat(id)).ifPresent(out::add);
        }
        if (!p.gem().isEmpty()) out.add(new SpecimenScene(List.of(), GemStacks.stack(p.gem())));
        if (p.kind().book() == Book.HERBARIUM) blocks.stream().flatMap(b -> potted(b).stream()).findFirst().ifPresent(out::add);
        return out.stream().filter(SpecimenScene::drawn).toList();
    }

    private static List<SpecimenScene> items(Page p) {
        List<SpecimenScene> out = new ArrayList<>();
        if (!p.gem().isEmpty()) out.add(new SpecimenScene(List.of(), GemStacks.stack(p.gem())));
        p.look().forEach(id -> flat(id).ifPresent(out::add));
        return out;
    }

    /** A young tree of this log or sapling's own wood and leaves; none when the pack has not both. */
    private static Optional<SpecimenScene> tree(String id) {
        ResourceLocation at = ResourceLocation.parse(id);
        var m = TREE.matcher(at.getPath());
        if (!m.matches()) return Optional.empty();
        Optional<Block> log = named(at.withPath(m.group(1) + "_log")).or(() -> named(at.withPath(m.group(1) + "_stem")));
        Optional<Block> leaf = named(at.withPath(m.group(1) + "_leaves"));
        if (log.isEmpty() || leaf.isEmpty()) return Optional.empty();
        boolean conifer = CONIFER.matcher(m.group(1)).find();
        int[] reach = conifer ? new int[] {0, 3, 2, 3, 2, 1, 1} : new int[] {0, 0, 0, 3, 3, 2, 1};   // how far the leaves reach at each height
        List<Voxel> out = new ArrayList<>();
        for (int y = 0; y < reach.length; y++) {
            for (int x = 1 - reach[y]; x < reach[y]; x++) {
                for (int z = 1 - reach[y]; z < reach[y]; z++) {
                    boolean corner = reach[y] > 1 && Math.abs(x) == reach[y] - 1 && Math.abs(z) == reach[y] - 1;
                    if (!corner && (x != 0 || z != 0 || y == reach.length - 1)) out.add(new Voxel(leaf.get().defaultBlockState(), x, y, z));
                }
            }
            if (y < reach.length - 1) out.add(new Voxel(log.get().defaultBlockState(), 0, y, 0));
        }
        return Optional.of(new SpecimenScene(out, ItemStack.EMPTY));
    }

    private static SpecimenScene outcrop(Block b) {
        BlockState s = b.defaultBlockState();
        return new SpecimenScene(List.of(new Voxel(s, 0, 0, 0), new Voxel(s, 1, 0, 0), new Voxel(s, 0, 0, 1), new Voxel(s, 0, 1, 0)), ItemStack.EMPTY);
    }

    /** A crystal on the block it grows from, where the page has both. */
    private static SpecimenScene crystal(Block cluster, List<Block> blocks) {
        List<Voxel> out = new ArrayList<>();
        blocks.stream().filter(b -> b != cluster && b.defaultBlockState().canOcclude()).findFirst().ifPresent(b -> out.add(new Voxel(b.defaultBlockState(), 0, 0, 0)));
        out.add(new Voxel(cluster.defaultBlockState(), 0, out.size(), 0));
        return new SpecimenScene(out, ItemStack.EMPTY);
    }

    private static SpecimenScene grown(Block b) {
        BlockState s = b.defaultBlockState();
        return stood(age(b).map(age -> s.setValue(age, most(age))).orElse(s));
    }

    /** A block as it stands: both halves of a tall one, and a creeper on a wall. */
    private static SpecimenScene stood(BlockState s) {
        if (s.getBlock() instanceof VineBlock || s.getBlock() instanceof MultifaceBlock) s = s.setValue(BlockStateProperties.NORTH, true);
        List<Voxel> out = new ArrayList<>(List.of(new Voxel(s, 0, 0, 0)));
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            out.set(0, new Voxel(s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), 0, 0, 0));
            out.add(new Voxel(s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 0, 1, 0));
        }
        return new SpecimenScene(out, ItemStack.EMPTY);
    }

    private static Optional<SpecimenScene> potted(Block b) {
        Supplier<? extends Block> pot = ((FlowerPotBlock) Blocks.FLOWER_POT).getFullPotsView().get(BuiltInRegistries.BLOCK.getKey(b));
        return Optional.ofNullable(pot).map(full -> stood(full.get().defaultBlockState()));
    }

    private static Optional<SpecimenScene> flat(String id) { return item(id).map(i -> new SpecimenScene(List.of(), new ItemStack(i))); }

    private static Optional<Item> item(String id) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)); }

    private static Optional<Block> block(String id) {
        return item(id).filter(i -> i instanceof BlockItem).map(i -> ((BlockItem) i).getBlock());
    }

    private static Optional<Block> named(ResourceLocation id) { return BuiltInRegistries.BLOCK.getOptional(id); }

    /** A crop's age; a cane's or a kelp's, which runs past 7, only counts the days to its next block. */
    private static Optional<IntegerProperty> age(Block b) {
        return b.defaultBlockState().getProperties().stream().filter(p -> p instanceof IntegerProperty i && p.getName().equals("age") && most(i) > 1 && most(i) < 8)
                .map(p -> (IntegerProperty) p).findFirst();
    }

    private static int most(IntegerProperty p) { return p.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0); }

    // ---- Drawing it --------------------------------------------------------------------------------------------

    /** Whether a flat item's lighting suits it. */
    boolean flatLit() {
        Minecraft mc = Minecraft.getInstance();
        return blocks.isEmpty() && !mc.getItemRenderer().getModel(item, mc.level, null, 0).usesBlockLight();
    }

    /** Draws it one unit to a block, y up. */
    void render(PoseStack at, MultiBufferSource to) {
        Minecraft mc = Minecraft.getInstance();
        if (blocks.isEmpty()) {
            mc.getItemRenderer().render(item, ItemDisplayContext.GUI, false, at, to, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    mc.getItemRenderer().getModel(item, mc.level, null, 0));
            return;
        }
        at.mulPose(Axis.XP.rotationDegrees(TILT));
        at.mulPose(Axis.YP.rotationDegrees(TURN));
        for (Voxel v : blocks) {
            at.pushPose();
            at.translate(v.x - 0.5f, v.y, v.z - 0.5f);
            mc.getBlockRenderer().renderSingleBlock(v.state, at, to, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            at.popPose();
        }
    }

    /** Where its points fall, y down; none when it cannot be drawn. */
    List<Vector2f> points() {
        if (points != null) return points;
        points = List.of();
        if (blocks.isEmpty() && item.isEmpty()) return points;
        try {
            Shown pen = new Shown(blocks.size() > 4 ? 4 : 16);
            PoseStack at = new PoseStack();
            at.scale(1, -1, 1);
            render(at, type -> pen);
            points = List.copyOf(pen.at);
        } catch (RuntimeException undrawable) {
            ExileCore.LOGGER.debug("Cabinet: {} cannot be drawn: {}", blocks.isEmpty() ? item : blocks.get(0).state, undrawable.getMessage());
        }
        return points;
    }

    private boolean drawn() { return !points().isEmpty(); }

    /** A pen that notes each face where its texture shows, {@code grid} points a side: a cross of leaves is as wide as its leaves. */
    private static final class Shown extends PlateInk.Points {
        private static final int POSITION = 0, TEXTURE = 4, VERTEX = 8;
        private final int grid;

        Shown(int grid) {
            super(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY);
            this.grid = grid;
        }

        @Override
        public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] bright, float r, float g, float b, float a, int[] light, int overlay, boolean alpha) {
            TextureAtlasSprite at = quad.getSprite();
            SpriteContents texture = at.contents();
            int[] v = quad.getVertices();
            for (int i = 0; i < grid * grid; i++) {
                float s = 0.02f + 0.96f * (i % grid) / (grid - 1), t = 0.02f + 0.96f * (i / grid) / (grid - 1);
                int x = texel(on(v, TEXTURE, s, t), at.getU0(), at.getU1(), texture.width());
                int y = texel(on(v, TEXTURE + 1, s, t), at.getV0(), at.getV1(), texture.height());
                if (!texture.isTransparent(0, x, y)) {
                    addVertex(pose.pose().transformPosition(on(v, POSITION, s, t), on(v, POSITION + 1, s, t), on(v, POSITION + 2, s, t), new Vector3f()));
                }
            }
        }

        private static int texel(float at, float from, float to, int size) { return Mth.clamp((int) ((at - from) / (to - from) * size), 0, size - 1); }

        /** One of a face's values, part way across it and down it. */
        private static float on(int[] v, int value, float s, float t) {
            return Mth.lerp(t, Mth.lerp(s, corner(v, 0, value), corner(v, 3, value)), Mth.lerp(s, corner(v, 1, value), corner(v, 2, value)));
        }

        private static float corner(int[] v, int corner, int value) { return Float.intBitsToFloat(v[corner * VERTEX + value]); }
    }
}
