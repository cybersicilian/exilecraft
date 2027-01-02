package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.BrokenGear;
import com.cybersicilian.exile_core.lumber.Sawing;
import com.cybersicilian.exile_core.lumber.LumberRegistry;
import com.cybersicilian.exile_core.lumber.Joinery;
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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Logging's hand perks (#2421, #1818): Bark Stripper, Timber!, Limbing, Thinning, Sawdust, Seed Pocket, plus
 * <ul>
 *   <li><b>Froe Work</b> ({@link #FROE_WORK}): use a froe on a placed log to rive it into roofing and
 *       fence rails without a saw.</li>
 *   <li><b>Fine Grain</b> ({@link #FINE_GRAIN}): hand-sawn planks on a sawhorse carry a fine-grain mark for finer
 *       furniture work.</li>
 *   <li><b>Quarter-Sawing</b> ({@link #QUARTER_SAWING}): sneak while finishing a log on a sawhorse to buck it
 *       quarter-sawn (marked grain plus an extra plank).</li>
 *   <li><b>Pitch Kiln</b> ({@link #PITCH_KILN}): distil resin or root wood into pitch and wood tar.</li>
 *   <li><b>Coppicing</b> ({@link #COPPICING}) turns a low stump into a new shoot of its own species.</li>
 *   <li><b>Windbreak</b> ({@link #WINDBREAK}): a row of 3+ planted trees shelters crops and homes within 8 blocks from
 *       wind and storm.</li>
 * </ul>
 * Domino, Stump Puller and Lumberlord live in {@link TreeFellPerks}.
 */
public final class LoggingPerks {
    public static final String BARK_STRIPPER = "logging.bark_stripper", TIMBER = "logging.timber", LIMBING = "logging.limbing",
            THINNING = "logging.thinning", SAWDUST = "logging.sawdust", SEED_POCKET = "logging.seed_pocket",
            FROE_WORK = "logging.froe_work", FINE_GRAIN = "logging.fine_grain", QUARTER_SAWING = "logging.quarter_sawing",
            PITCH_KILN = "logging.pitch_kiln", COPPICING = "logging.coppicing", WINDBREAK = "logging.windbreak",
            NOTCH = "logging.notch", CROWN_DROP = "logging.crown_drop", CURVED_TIMBER = "logging.curved_timber",
            GROVE_SENSE = "logging.grove_sense", OLD_GROWTH = "logging.old_growth", LIVING_TIMBER = "logging.living_timber";
    public static final String FINE_GRAIN_KEY = "exile_fine_grain", QUARTER_SAWN_KEY = "exile_quarter_sawn",
            PITCH_KEY = "exile_pitch", CURVED_BEAM_KEY = "exile_curved_beam";
    /** Sawdust: how much a hand-sawn log gives. Seed Pocket: the chance a broken leaf block holds a foreign seed. */
    static final int SAWDUST_COUNT = 2, WINDBREAK_RANGE = 8;
    static final float SEED_CHANCE = 0.04F;
    static final TagKey<Item> SEEDS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("dynamictrees", "seeds"));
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
        GroveCare.init();
        TreeFellPerks.init();
        Joinery.init();
    }

    /** Curved Timber: creates a curved timber beam item carved from a log. */
    public static ItemStack makeCurvedBeam(BlockState logState) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(logState.getBlock());
        String wood = woodName(id.getPath());
        Item stairs = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), wood + "_stairs"))
                .orElse(Items.OAK_STAIRS);
        ItemStack beam = new ItemStack(stairs, 2);
        beam.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.curved_beam"));
        CustomData.update(DataComponents.CUSTOM_DATA, beam, tag -> tag.putBoolean(CURVED_BEAM_KEY, true));
        appendLore(beam, Component.translatable("exile_core.logging.curved_beam").withStyle(ChatFormatting.GOLD));
        return beam;
    }

    /** Whether {@code stack} is a Curved Timber beam ({@link #CURVED_TIMBER}). */
    public static boolean isCurvedBeam(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CURVED_BEAM_KEY);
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
        var stock = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("exile_wilderness", "pitch"));
        if (stock.isPresent()) return new ItemStack(stock.get());
        ItemStack pitch = new ItemStack(Items.SLIME_BALL);
        pitch.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.pitch"));
        CustomData.update(DataComponents.CUSTOM_DATA, pitch, tag -> tag.putBoolean(PITCH_KEY, true));
        return pitch;
    }

    /** Whether {@code stack} is distilled Pitch ({@link #PITCH_KILN}). */
    public static boolean isPitch(ItemStack stack) {
        return !stack.isEmpty() && (stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PITCH_KEY)
                || BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.fromNamespaceAndPath("exile_wilderness", "pitch")));
    }

    /** Notch, Froe Work, Curved Timber, Living Timber, Grove Sense, and Pitch Kiln interactions. */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || !p.serverLevel().mayInteract(p, e.getPos())
                || !p.isSecondaryUseActive() && !e.getItemStack().is(LumberRegistry.FROE.get())) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        if (state.is(LumberRegistry.SAWHORSE.get()) && held.is(Items.IRON_INGOT)
                && p.getOffhandItem().is(Items.STICK) && HandCosts.stock(held) && HandCosts.stock(p.getOffhandItem())
                && BuilderPlans.mayEdit(p, pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            held.consume(1, p);
            p.getOffhandItem().consume(1, p);
            p.getInventory().placeItemBackInInventory(new ItemStack(LumberRegistry.FROE.get()));
            Cue.done(level, pos);
            return;
        }

        if (GroveCare.use(p, pos, state, held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (held.isEmpty()) return;

        // 0c. Curved Timber: sneak-use a saw on a placed log to cut curved architectural beams
        if (state.is(BlockTags.LOGS) && !state.is(TreeFellPerks.BRANCHES) && held.is(Sawing.SAWS)
                && !BrokenGear.isBroken(held) && !state.hasBlockEntity() && BuilderPlans.mayEdit(p, pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            ItemStack beams = makeCurvedBeam(state);
            if (!level.removeBlock(pos, false)) return;
            Block.popResource(level, pos, beams);
            if (!ExileSkills.has(p, CURVED_TIMBER)) held.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.85F, 1.25F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.25, 0.25, 0.25, 0.04);
            ExileXp.awardFirst(p, Skill.LOGGING, 4.0, "curved_timber:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            return;
        }

        // 1a. Notch: sneak-use an axe on a standing tree trunk (log with trunk above or DT branch) to aim its fall direction
        boolean standingTrunk = (state.is(BlockTags.LOGS) && level.getBlockState(pos.above()).is(BlockTags.LOGS))
                || state.is(TreeFellPerks.BRANCHES);
        if (standingTrunk && !held.is(Sawing.SAWS)
                && (held.is(ItemTags.AXES) || held.canPerformAction(ItemAbilities.AXE_STRIP))
                && ExileSkills.has(p, NOTCH)) {
            net.minecraft.core.Direction face = e.getFace();
            if (face != null && face.getAxis().isHorizontal()) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                TreeFalls.mark(level, pos, face);
                level.playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 0.9F, 0.85F);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        pos.getX() + 0.5 + face.getStepX() * 0.55, pos.getY() + 0.5, pos.getZ() + 0.5 + face.getStepZ() * 0.55,
                        8, 0.15, 0.15, 0.15, 0.04);
                ExileXp.awardFirst(p, Skill.LOGGING, 3.0, "notch:" + pos.asLong());
                return;
            }
        }

        if (state.is(BlockTags.LOGS) && !state.is(TreeFellPerks.BRANCHES)
                && held.is(LumberRegistry.FROE.get()) && !BrokenGear.isBroken(held)
                && !state.hasBlockEntity() && BuilderPlans.mayEdit(p, pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            ItemStack[] riven = riveLog(level, state);
            if (!level.removeBlock(pos, false)) return;
            for (ItemStack drop : riven) {
                if (!drop.isEmpty()) Block.popResource(level, pos, drop);
            }
            if (!ExileSkills.has(p, FROE_WORK)) held.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.9F, 1.15F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.05);
            ExileXp.awardFirst(p, Skill.LOGGING, 3.0, "froe:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            return;
        }

        // Resin yields pitch. Distil the wood tar from stumps and roots.
        if (isPitchSource(held) && isLitKiln(state) && HandCosts.stock(held) && BuilderPlans.mayEdit(p, pos)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            boolean roots = held.is(Items.MANGROVE_ROOTS);
            var material = BuiltInRegistries.ITEM.getKey(held.getItem());
            held.consume(1, p);
            var result = roots ? new ItemStack(LumberRegistry.WOOD_TAR.get()) : makePitch();
            if (ExileSkills.has(p, PITCH_KILN) && p.getRandom().nextInt(4) == 0) result.grow(1);
            p.getInventory().placeItemBackInInventory(result);
            level.playSound(null, pos, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.7F, 0.85F);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    5, 0.15, 0.2, 0.15, 0.02);
            Cue.done(level, pos);
            ExileXp.awardFirst(p, Skill.LOGGING, 4.0, "pitch:" + material);
        }
    }

    static Block logForSapling(BlockState saplingState) {
        var dynamic = com.cybersicilian.exile_core.compat.TreeWork.log(saplingState.getBlock());
        if (dynamic != null) return dynamic;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(saplingState.getBlock());
        String path = id.getPath();
        String wood = path.endsWith("_sapling") ? path.substring(0, path.length() - "_sapling".length()) : "oak";
        Block found = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), wood + "_log")).orElse(null);
        return found != null ? found : Blocks.OAK_LOG;
    }

    /** Macaw's pitched timber roof and two-rail horse fence. Keep vanilla shapes without the decor packs. */
    static ItemStack[] riveLog(ServerLevel level, BlockState logState) {
        var id = BuiltInRegistries.BLOCK.getKey(logState.getBlock());
        String wood = woodName(id.getPath());
        return new ItemStack[]{
                new ItemStack(piece("mcwroofs", wood + "_roof", id.getNamespace(), wood + "_slab", Items.OAK_SLAB), 3),
                new ItemStack(piece("mcwfences", wood + "_horse_fence", id.getNamespace(), wood + "_fence", Items.OAK_FENCE), 2)};
    }

    private static Item piece(String mod, String name, String ns, String fallback, Item oak) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(mod, name))
                .or(() -> BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(ns, fallback))).orElse(oak);
    }

    private static boolean cutting(PerkAction c) {
        return c.edit() && (c.s.is(TreeFellPerks.BRANCHES) || c.s.is(BlockTags.LOGS))
                && c.h.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.AXE_DIG);
    }

    static boolean canPrune(PerkAction c) {
        return cutting(c) && hasCanopy(c.l,c.b);
    }

    static boolean prune(PerkAction c) {
        var level = c.l;
        var pos = c.b;
        int dropped = 0;
        for (var q : BlockSense.near(level,pos,2,s -> s.is(BlockTags.LEAVES),125)) {
            if (q.getY() < pos.getY() || !PerkAction.allowed(c.p,q)
                    || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,q,c.p)) continue;
            var s = level.getBlockState(q);
            var permanent = net.minecraft.world.level.block.LeavesBlock.PERSISTENT;
            if (s.hasProperty(permanent) && s.getValue(permanent)) continue;
            if (c.p.gameMode.destroyBlock(q) && ++dropped >= 12) break;
        }
        if (dropped == 0) return false;
        c.h.hurtAndBreak(1,c.p,net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        Block.popResource(level,pos,new ItemStack(Items.STICK,Math.clamp(dropped/2,1,4)));
        if (dropped >= 4 && level.random.nextFloat() < .25F) {
            var plumage = new ItemStack(Items.FEATHER,2);
            PerkAction.mark(plumage,"birdType","minecraft:chicken");
            Block.popResource(level,pos,plumage);
            Block.popResource(level,pos,new ItemStack(Items.EGG));
        }
        level.playSound(null,pos,SoundEvents.AZALEA_LEAVES_BREAK,SoundSource.BLOCKS,.9F,.95F);
        ExileXp.awardFirst(c.p,Skill.LOGGING,4,"crown_drop:"+BuiltInRegistries.BLOCK.getKey(c.s.getBlock()));
        return true;
    }

    static boolean canCoppice(PerkAction c) {
        if (!cutting(c) || !c.l.isEmptyBlock(c.b.above()) || !PerkAction.allowed(c.p,c.b.above())) return false;
        if (c.s.is(TreeFellPerks.BRANCHES)) return c.l.getBlockState(c.b.below()).is(TreeFellPerks.ROOTY)
                && com.cybersicilian.exile_core.compat.TreeWork.radius(c.s)>1;
        return c.l.getBlockState(c.b.below()).is(BlockTags.DIRT) && saplingFor(c.s) != null;
    }

    static boolean coppice(PerkAction c) {
        if (c.s.is(TreeFellPerks.BRANCHES)) {
            if (com.cybersicilian.exile_core.lockpick.Locks.keepsOut(c.l,c.b.above(),c.p)
                    || !com.cybersicilian.exile_core.compat.TreeWork.shoot(c.l,c.b)) return false;
            c.h.hurtAndBreak(1,c.p,net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        } else {
            Block sapling = saplingFor(c.s);
            if (sapling == null || !sapling.defaultBlockState().canSurvive(c.l,c.b)
                    || c.l.getBlockEntity(c.b)!=null || !c.p.gameMode.destroyBlock(c.b)) return false;
            if (!c.l.isEmptyBlock(c.b) || !c.l.setBlockAndUpdate(c.b,sapling.defaultBlockState())) return false;
        }
        c.l.sendParticles(ParticleTypes.HAPPY_VILLAGER,c.b.getX()+.5,c.b.getY()+1.2,c.b.getZ()+.5,5,.25,.2,.25,0);
        ExileXp.awardFirst(c.p,Skill.LOGGING,3,"coppice:"+BuiltInRegistries.BLOCK.getKey(c.s.getBlock()));
        return true;
    }

    private static boolean hasCanopy(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos.above()).is(BlockTags.LEAVES)) return true;
        int leaves = 0;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).is(BlockTags.LEAVES)) leaves++;
        }
        return leaves >= 2;
    }

    /** Do not change an unknown wood to another species. */
    static Block saplingFor(BlockState logState) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(logState.getBlock());
        String wood = woodName(id.getPath());
        Block found = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), wood + "_sapling")).orElse(null);
        if (found != null) return found;
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.withDefaultNamespace(wood + "_sapling")).orElse(null);
    }

    public static boolean shelteredByWindbreak(ServerLevel level, BlockPos pos) {
        return GroveCare.sheltered(level, pos);
    }

    private static boolean isPitchSource(ItemStack stack) {
        return stack.is(Items.MANGROVE_ROOTS) || stack.is(TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("c", "resins")));
    }

    private static boolean isLitKiln(BlockState state) {
        if (state.getBlock() instanceof com.cybersicilian.exile_core.pottery.KilnHatchBlock)
            return state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT);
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
        TreeFalls.cut(p, cut, branches);
        if (ExileSkills.has(p, THINNING)) thin(level, cut);
    }

    /** Compare the felled trunk with rooted neighbours before applying the extra growth ticks. */
    private static void thin(ServerLevel level, BlockPos cut) {
        if (!level.getBlockState(cut.below()).is(TreeFellPerks.ROOTY)) return;
        int size = com.cybersicilian.exile_core.compat.TreeWork.radius(level.getBlockState(cut));
        if (size <= 0) return;
        var roots = new java.util.ArrayList<BlockPos>();
        for (BlockPos at : BlockPos.betweenClosed(cut.offset(-GROVE, -GROVE_HEIGHT, -GROVE),
                cut.offset(GROVE, GROVE_HEIGHT, GROVE))) {
            if (!level.hasChunkAt(at) || at.equals(cut.below())) continue;
            var soil = level.getBlockState(at);
            if (!soil.is(TreeFellPerks.ROOTY)) continue;
            int thickness = com.cybersicilian.exile_core.compat.TreeWork.radius(level.getBlockState(at.above()));
            if (thickness <= 0) continue;
            if (thickness < size) return;
            roots.add(at.immutable());
        }
        for (BlockPos pos : roots) {
            for (int i = 0; i < QUICKEN; i++) {
                BlockState soil = level.getBlockState(pos);
                if (!soil.is(TreeFellPerks.ROOTY) || !soil.isRandomlyTicking()) break;
                soil.randomTick(level, pos, level.random);
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX()+.5, pos.getY()+.6, pos.getZ()+.5, 3, .3, .3, .3, 0);
        }
    }
}
