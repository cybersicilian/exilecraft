package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.lumber.Sawing;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Logging's hand perks (#2421, #1818): Bark Stripper, Timber!, Limbing, Thinning, Sawdust, Seed Pocket, plus
 * <ul>
 *   <li><b>Froe Work</b> ({@link #FROE_WORK}): sneak-use an axe on a placed log to rive it into shingles (slabs) and
 *       fence rails without a saw.</li>
 *   <li><b>Fine Grain</b> ({@link #FINE_GRAIN}): hand-sawn planks on a sawhorse carry a fine-grain mark for finer
 *       furniture work.</li>
 *   <li><b>Quarter-Sawing</b> ({@link #QUARTER_SAWING}): sneak while finishing a log on a sawhorse to buck it
 *       quarter-sawn (marked grain plus an extra plank).</li>
 *   <li><b>Pitch Kiln</b> ({@link #PITCH_KILN}): sneak-use resinous logs, saplings, or charcoal on a lit campfire or
 *       furnace to distil Pitch.</li>
 *   <li><b>Coppicing</b> ({@link #COPPICING}): sneak-felling a base log rooted on dirt sprouts a matching sapling
 *       shoot from the stump.</li>
 *   <li><b>Windbreak</b> ({@link #WINDBREAK}): a row of 3+ aligned logs or leaves shelters crops within 8 blocks from
 *       wind and storm.</li>
 * </ul>
 * Domino, Stump Puller and Lumberlord live in {@link TreeFellPerks}.
 */
public final class LoggingPerks {
    public static final String BARK_STRIPPER = "logging.bark_stripper", TIMBER = "logging.timber", LIMBING = "logging.limbing",
            THINNING = "logging.thinning", SAWDUST = "logging.sawdust", SEED_POCKET = "logging.seed_pocket",
            FROE_WORK = "logging.froe_work", FINE_GRAIN = "logging.fine_grain", QUARTER_SAWING = "logging.quarter_sawing",
            PITCH_KILN = "logging.pitch_kiln", COPPICING = "logging.coppicing", WINDBREAK = "logging.windbreak";
    static final String FINE_GRAIN_KEY = "exile_fine_grain", QUARTER_SAWN_KEY = "exile_quarter_sawn",
            PITCH_KEY = "exile_pitch";
    /** Sawdust: how much a hand-sawn log gives. Seed Pocket: the chance a broken leaf block holds a foreign seed. */
    static final int SAWDUST_COUNT = 2, WINDBREAK_EVERY = 200, WINDBREAK_RANGE = 8;
    static final float SEED_CHANCE = 0.04F;
    private static final TagKey<Item> SEEDS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("dynamictrees", "seeds"));
    /** Thinning: how far round the stump the grove is quickened, and how many growth ticks each young tree gets. */
    static final int GROVE = 8, GROVE_HEIGHT = 4, QUICKEN = 3;
    /** Branch blocks above the cut that make a felling a tree coming down, not a twig. */
    static final int TREE = 3;
    static final int CLEAR_RADIUS = 8, BRANCHES_PER_STICK = 3, MAX_STICKS = 16;
    private static final TagKey<Item> BARK_STRIPS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bark_strips"));

    private LoggingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LoggingPerks::onStrip);
        NeoForge.EVENT_BUS.addListener(LoggingPerks::onLeafDrops);
        NeoForge.EVENT_BUS.addListener(LoggingPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(LoggingPerks::onCoppiceBreak);
        NeoForge.EVENT_BUS.addListener(LoggingPerks::onWindbreakTick);
        TreeFellPerks.init();
    }

    /** Sawdust: {@code p} finished sawing a log on the sawhorse at {@code pos}; the dust falls with the planks. */
    public static void sawn(ServerPlayer p, ServerLevel level, BlockPos pos) {
        sawn(p, level, pos, ItemStack.EMPTY);
    }

    /**
     * Sawdust, Fine Grain, and Quarter-Sawing: called when {@code p} finishes sawing a log on a sawhorse into
     * {@code planks}. Stamps fine/quarter-sawn grain onto {@code planks} before they drop.
     */
    public static void sawn(ServerPlayer p, ServerLevel level, BlockPos pos, ItemStack planks) {
        if (ExileSkills.has(p, SAWDUST)) Block.popResource(level, pos, Sawing.sawdust(SAWDUST_COUNT));
        if (planks.isEmpty() || !NicheActs.real(p)) return;
        if (ExileSkills.has(p, FINE_GRAIN)) {
            CustomData.update(DataComponents.CUSTOM_DATA, planks, tag -> tag.putBoolean(FINE_GRAIN_KEY, true));
            appendLore(planks, Component.translatable("exile_core.logging.fine_grain").withStyle(ChatFormatting.GOLD));
        }
        if (p.isSecondaryUseActive() && ExileSkills.has(p, QUARTER_SAWING)) {
            CustomData.update(DataComponents.CUSTOM_DATA, planks, tag -> tag.putBoolean(QUARTER_SAWN_KEY, true));
            appendLore(planks, Component.translatable("exile_core.logging.quarter_sawn").withStyle(ChatFormatting.AQUA));
            planks.grow(1);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5F, 1.3F);
            ExileXp.awardFirst(p, Skill.LOGGING, 3.0, "quarter_saw:" + BuiltInRegistries.ITEM.getKey(planks.getItem()));
        }
    }

    /** Whether {@code stack} was hand-sawn with Fine Grain ({@link #FINE_GRAIN}). */
    public static boolean isFineGrain(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(FINE_GRAIN_KEY);
    }

    /** Whether {@code stack} was bucked with Quarter-Sawing ({@link #QUARTER_SAWING}). */
    public static boolean isQuarterSawn(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(QUARTER_SAWN_KEY);
    }

    /** Builds a ball of wood Pitch distilled at a kiln ({@link #PITCH_KILN}). */
    public static ItemStack makePitch() {
        ItemStack pitch = new ItemStack(Items.SLIME_BALL);
        pitch.set(DataComponents.ITEM_NAME, Component.translatable("item.exile_core.pitch"));
        CustomData.update(DataComponents.CUSTOM_DATA, pitch, tag -> tag.putBoolean(PITCH_KEY, true));
        return pitch;
    }

    /** Whether {@code stack} is distilled Pitch ({@link #PITCH_KILN}). */
    public static boolean isPitch(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PITCH_KEY);
    }

    /** Froe Work (sneak-axe on log -> shingles & fence rails) and Pitch Kiln (sneak-resin/charcoal on lit fire). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) return;

        // 1. Froe Work: sneak-use an axe on a placed log to rive it into shingles (slabs) and rails (fences)
        if (state.is(BlockTags.LOGS) && !held.is(Sawing.SAWS)
                && (held.is(ItemTags.AXES) || held.canPerformAction(ItemAbilities.AXE_STRIP))
                && ExileSkills.has(p, FROE_WORK)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            ItemStack[] riven = riveLog(level, state);
            level.removeBlock(pos, false);
            for (ItemStack drop : riven) {
                if (!drop.isEmpty()) Block.popResource(level, pos, drop);
            }
            if (!p.getAbilities().instabuild) held.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.9F, 1.15F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.05);
            ExileXp.awardFirst(p, Skill.LOGGING, 3.0, "froe:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            return;
        }

        // 2. Pitch Kiln: sneak-use resinous log, sapling, or charcoal on a lit campfire or lit furnace to distil Pitch
        if (isPitchSource(held) && isLitKiln(state) && ExileSkills.has(p, PITCH_KILN)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            ItemStack pitch = makePitch();
            if (!p.getInventory().add(pitch)) p.drop(pitch, false);
            level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.7F, 0.85F);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    5, 0.15, 0.2, 0.15, 0.02);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.LOGGING, 4.0, "pitch:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
        }
    }

    /** Resolves shingles (slabs) and fence rails for a riven log, falling back to planks and sticks. */
    static ItemStack[] riveLog(ServerLevel level, BlockState logState) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(logState.getBlock());
        String wood = woodName(id.getPath());
        Item slab = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), wood + "_slab")).orElse(null);
        Item fence = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), wood + "_fence")).orElse(null);
        if (slab != null && fence != null) {
            return new ItemStack[]{new ItemStack(slab, 3), new ItemStack(fence, 2)};
        }
        ItemStack planks = Sawing.handPlanks(level, new ItemStack(logState.getBlock().asItem()));
        if (!planks.isEmpty()) {
            return new ItemStack[]{planks.copyWithCount(Math.max(2, planks.getCount())), new ItemStack(Items.STICK, 2)};
        }
        return new ItemStack[]{new ItemStack(Items.OAK_SLAB, 3), new ItemStack(Items.OAK_FENCE, 2)};
    }

    /** Coppicing: sneak-breaking a base log rooted on dirt sprouts a matching sapling shoot in its place. */
    private static void onCoppiceBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        BlockState state = e.getState();
        if (!state.is(BlockTags.LOGS) || !ExileSkills.has(p, COPPICING)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        if (!level.getBlockState(pos.below()).is(BlockTags.DIRT)) return;
        Block sapling = saplingFor(state);
        if (sapling == null) return;
        e.setCanceled(true);
        Block.popResource(level, pos, new ItemStack(state.getBlock().asItem()));
        level.setBlockAndUpdate(pos, sapling.defaultBlockState());
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 5, 0.25, 0.2, 0.25, 0);
        level.playSound(null, pos, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.8F, 1.1F);
        ExileXp.awardFirst(p, Skill.LOGGING, 3.0, "coppice:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** Finds the matching sapling block for a log block, falling back to oak sapling for unrecognized woods. */
    static Block saplingFor(BlockState logState) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(logState.getBlock());
        String wood = woodName(id.getPath());
        Block found = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), wood + "_sapling")).orElse(null);
        if (found != null) return found;
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(wood + "_sapling")).orElse(Blocks.OAK_SAPLING);
    }

    /** Windbreak: during rain or thunder, crops sheltered behind a row of 3+ trees get a protective growth pulse. */
    private static void onWindbreakTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % WINDBREAK_EVERY != 13
                || !NicheActs.real(p) || !ExileSkills.has(p, WINDBREAK)) return;
        ServerLevel level = p.serverLevel();
        if (!level.isRaining()) return;
        BlockPos center = p.blockPosition();
        int quickened = 0;
        for (int i = 0; i < 10 && quickened < 4; i++) {
            BlockPos at = center.offset(level.random.nextInt(17) - 8, level.random.nextInt(5) - 2, level.random.nextInt(17) - 8);
            BlockState s = level.getBlockState(at);
            if (!(s.getBlock() instanceof CropBlock c) || c.isMaxAge(s)) continue;
            if (!shelteredByWindbreak(level, at)) continue;
            s.randomTick(level, at, level.random);
            level.sendParticles(ParticleTypes.COMPOSTER, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0);
            quickened++;
        }
    }

    /**
     * Windbreak ({@link #WINDBREAK}): true when a row of at least 3 aligned log or leaf blocks stands within
     * {@value #WINDBREAK_RANGE} blocks horizontally, sheltering {@code pos} from wind and storm.
     */
    public static boolean shelteredByWindbreak(ServerLevel level, BlockPos pos) {
        for (int dist = 1; dist <= WINDBREAK_RANGE; dist++) {
            // North/south windbreak walls (trees aligned along X)
            if (isTreeRow(level, pos.offset(0, 0, -dist), 1, 0) || isTreeRow(level, pos.offset(0, 0, dist), 1, 0)) return true;
            // East/west windbreak walls (trees aligned along Z)
            if (isTreeRow(level, pos.offset(-dist, 0, 0), 0, 1) || isTreeRow(level, pos.offset(dist, 0, 0), 0, 1)) return true;
        }
        return false;
    }

    private static boolean isTreeRow(ServerLevel level, BlockPos mid, int stepX, int stepZ) {
        int count = 0;
        for (int i = -2; i <= 2; i++) {
            BlockPos probe = mid.offset(stepX * i, 0, stepZ * i);
            if (isWoodOrCanopy(level, probe) || isWoodOrCanopy(level, probe.above())) {
                if (++count >= 3) return true;
            }
        }
        return false;
    }

    private static boolean isWoodOrCanopy(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        BlockState s = level.getBlockState(pos);
        return s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES);
    }

    private static boolean isPitchSource(ItemStack stack) {
        return stack.is(Items.CHARCOAL) || stack.is(ItemTags.LOGS) || stack.is(ItemTags.SAPLINGS);
    }

    private static boolean isLitKiln(BlockState state) {
        if (state.getBlock() instanceof CampfireBlock && state.hasProperty(CampfireBlock.LIT)) {
            return state.getValue(CampfireBlock.LIT);
        }
        if (state.getBlock() instanceof AbstractFurnaceBlock && state.hasProperty(AbstractFurnaceBlock.LIT)) {
            return state.getValue(AbstractFurnaceBlock.LIT);
        }
        return false;
    }

    private static String woodName(String path) {
        if (path.startsWith("stripped_")) path = path.substring("stripped_".length());
        for (String suffix : new String[]{"_log", "_wood", "_stem", "_hyphae"}) {
            if (path.endsWith(suffix)) return path.substring(0, path.length() - suffix.length());
        }
        return path;
    }

    private static void appendLore(ItemStack stack, Component line) {
        ItemLore existing = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        List<Component> lines = new java.util.ArrayList<>(existing.lines());
        lines.add(line);
        stack.set(DataComponents.LORE, new ItemLore(lines));
    }

    /** Seed Pocket: a broken leaf block now and then gives up a seed of a tree from somewhere else. */
    private static void onLeafDrops(BlockDropsEvent e) {
        if (!e.getState().is(BlockTags.LEAVES) || !(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = e.getLevel();
        if (level.random.nextFloat() >= SEED_CHANCE || !ExileSkills.has(p, SEED_POCKET)) return;
        BlockPos at = e.getPos();
        BuiltInRegistries.ITEM.getTag(SEEDS).flatMap(set -> set.getRandomElement(level.random)).ifPresent(seed ->
                e.getDrops().add(new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, new ItemStack(seed.value()))));
    }

    /** Bark Stripper: the bark comes away whole, for tannin and cork work. */
    private static void onStrip(BlockEvent.BlockToolModificationEvent e) {
        if (e.isSimulated() || e.getItemAbility() != ItemAbilities.AXE_STRIP || !(e.getPlayer() instanceof ServerPlayer p)
                || !NicheActs.real(p) || e.getState().getToolModifiedState(e.getContext(), ItemAbilities.AXE_STRIP, true) == null
                || !ExileSkills.has(p, BARK_STRIPPER)) return;
        BuiltInRegistries.ITEM.getTag(BARK_STRIPS).flatMap(tag -> tag.stream().findFirst())
                .ifPresent(bark -> Block.popResourceFromFace(p.serverLevel(), e.getPos(), e.getContext().getClickedFace(),
                        new ItemStack(bark.value(), 2)));
    }

    /** A tree of {@code branches} blocks is coming down at {@code cut}, felled by {@code p}. */
    public static void felled(ServerPlayer p, BlockPos cut, int branches) {
        if (branches < TREE) return;
        ServerLevel level = p.serverLevel();
        if (ExileSkills.has(p, TIMBER)) timber(level, cut);
        if (ExileSkills.has(p, LIMBING)) {
            Block.popResource(level, cut, new ItemStack(Items.STICK, Math.min(MAX_STICKS, branches / BRANCHES_PER_STICK)));
        }
        if (ExileSkills.has(p, THINNING)) thin(level, cut);
        TreeFellPerks.domino(p, cut);
    }

    /**
     * Thinning: with one tree out of the grove, the young trees round it (vanilla saplings, and Dynamic Trees' rooty soil,
     * which is what grows a DT tree) take a few growth ticks at once.
     */
    private static void thin(ServerLevel level, BlockPos cut) {
        for (BlockPos at : BlockPos.betweenClosed(cut.offset(-GROVE, -GROVE_HEIGHT, -GROVE), cut.offset(GROVE, GROVE_HEIGHT, GROVE))) {
            BlockState state = level.getBlockState(at);
            if (!state.isRandomlyTicking() || !(state.is(BlockTags.SAPLINGS)
                    || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("rooty"))) continue;
            BlockPos pos = at.immutable();
            for (int i = 0; i < QUICKEN; i++) {
                BlockState now = level.getBlockState(pos);
                if (now.isRandomlyTicking()) now.randomTick(level, pos, level.random);
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0);
        }
    }

    /** The shout: every walking creature near the foot of the tree steps away from it. */
    private static void timber(ServerLevel level, BlockPos cut) {
        level.playSound(null, cut, SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), SoundSource.PLAYERS, 1.5F, 1.4F);
        Vec3 from = Vec3.atBottomCenterOf(cut);
        for (PathfinderMob mob : level.getEntitiesOfClass(PathfinderMob.class, new AABB(cut).inflate(CLEAR_RADIUS))) {
            Vec3 to = DefaultRandomPos.getPosAway(mob, CLEAR_RADIUS * 2, 4, from);
            if (to != null) mob.getNavigation().moveTo(to.x, to.y, to.z, 1.3);
        }
    }
}
