package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The cauldron, the pack's only one (Alchemy tab, the rig; Ian, 29 Nov 2026: one cauldron, not a vanilla one beside an
 * alchemist's one). Set over a fire, filled with a base, its liquid surface is the
 * brew map. Everything is done with things in hand: an ingredient (used, or dropped in), the paddle to stir, the
 * ladle, a salt, the bellows to heat, a vial or flask body to bottle, a blank sheet to write a recipe card, a recipe card to
 * repeat one; an empty hand on a fresh pot follows a bookmarked brew from memory (#1220). Take its rim (the top band of its wall,
 * {@link #rim}) with an empty hand to tip it out (#1842: a part, not a sneak mode). Plain water still does what the vanilla cauldron did (bottles,
 * buckets, washing dye off), and vanilla cauldrons met in the world become this block (see AlchemyEvents).
 *
 * <p>Two tiers share this block (Ian, 29 Nov 2026: "a clay cauldron for basic alchemy"): the clay cauldron of Act 0,
 * shaped on the clay forming table and fired in the pit kiln, holds only water, sits over a campfire and reaches only
 * the middle of the water map (the basic draughts); the iron Cauldron reaches every base's whole map.
 */
public class AlchemistCauldronBlock extends BaseEntityBlock implements Part.Parted {
    public static final MapCodec<AlchemistCauldronBlock> CODEC = simpleCodec(AlchemistCauldronBlock::new);
    public static final MapCodec<AlchemistCauldronBlock> CLAY_CODEC = simpleCodec(p -> new AlchemistCauldronBlock(p, AlchemistCauldronBlock.CLAY));
    /** Blocks that heat the cauldron from below (campfires must be lit). */
    public static final TagKey<Block> HEAT_SOURCES =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alchemy_heat_sources"));
    /** What heats a clay cauldron: a lit campfire, nothing hotter (it would crack). */
    public static final TagKey<Block> CLAY_HEAT_SOURCES =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alchemy_clay_heat_sources"));
    /** Every non-water base fill (the alchemy_bases/* tags). Tags reach the client, the maps don't, so the click is
     *  predicted from this. */
    public static final TagKey<Item> BASE_FILLS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alchemy_bases"));

    /**
     * A vessel: what heats it, how far across the map its marker can go (0 is the whole map), which bases it holds
     * (empty is every base), and where its liquid sits, block-local in sixteenths: the brim it fills to, the floor of
     * its hollow, and the half-width of its square mouth.
     */
    public record Vessel(String id, TagKey<Block> heat, double reach, Set<String> bases, float surface, float floor,
                         float radius, VoxelShape shape) {
        public boolean holds(String base) { return bases.isEmpty() || bases.contains(base); }

        public AlchemyMap map(AlchemyMap full) {
            return reach > 0 ? full.within(reach) : full;
        }

        /** The liquid's height, in sixteenths, at this many thirds of plain water (a brew stands at the brim). */
        public float level(int thirds) {
            return floor + (surface - floor) * Math.max(1, Math.min(3, thirds)) / 3f;
        }
    }

    public static final Vessel IRON = new Vessel("iron", HEAT_SOURCES, 0, Set.of(), 14, 4, 6,
            Shapes.join(Shapes.block(), box(2, 4, 2, 14, 16, 14), BooleanOp.ONLY_FIRST));
    /** Reach 6.5 of the water map's 10: the eight basic draughts nearest the centre; the life flask is out of reach. */
    public static final Vessel CLAY = new Vessel("clay", CLAY_HEAT_SOURCES, 6.5, Set.of("water"), 12.5f, 10, 4,
            Shapes.join(box(2, 0, 2, 14, 13.5, 14), box(4, 10, 4, 12, 16, 12), BooleanOp.ONLY_FIRST));

    static final String LIQUID = "liquid";
    static final String RIM = "rim";

    private final Vessel vessel;
    private final List<Part> parts;

    public AlchemistCauldronBlock(Properties props) { this(props, IRON); }

    public AlchemistCauldronBlock(Properties props, Vessel vessel) {
        super(props);
        this.vessel = vessel;
        this.parts = List.of(Part.of(LIQUID, 8 - vessel.radius(), vessel.floor(), 8 - vessel.radius(), 8 + vessel.radius(), 16, 8 + vessel.radius()),
                rim(vessel));
    }

    /** The top two texels of the vessel's wall, all round its mouth: where you take hold of it to tip it. */
    static Part rim(Vessel vessel) {
        double top = vessel.shape().max(net.minecraft.core.Direction.Axis.Y) * 16, out = vessel.radius() + 2;
        return Part.of(RIM, 8 - out, top - 2, 8 - out, 8 + out, top, 8 + out);
    }

    /** The liquid in its mouth (hits land on the hollow's floor and inner walls), then the rim. */
    @Override
    public List<Part> parts(BlockState state) { return parts; }

    public Vessel vessel() { return vessel; }

    /** The vessel of the cauldron at this block state (iron for anything else). */
    public static Vessel vessel(BlockState state) {
        return state.getBlock() instanceof AlchemistCauldronBlock b ? b.vessel : IRON;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return vessel == CLAY ? CLAY_CODEC : CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return vessel.shape(); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AlchemistCauldronBlockEntity(pos, state); }

    /** A lit heat source of the vessel's kind below it, or a kindle drinker beside it ({@link com.cybersicilian.exile_core.heat.Heat#kindled}). */
    public static boolean heated(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.is(vessel(level.getBlockState(pos)).heat())
                && (!below.hasProperty(BlockStateProperties.LIT) || below.getValue(BlockStateProperties.LIT))) return true;
        return com.cybersicilian.exile_core.heat.Heat.kindled(level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) {
            return be.view().liquid() || CauldronBuckets.water(stack) || waterBottle(stack) || stack.is(BASE_FILLS)
                    ? ItemInteractionResult.SUCCESS : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        ServerPlayer sp = (ServerPlayer) player;
        Component msg;
        if (be.hasLava()) {
            if (com.cybersicilian.exile_core.measure.Measures.drawParts(player, hand, net.minecraft.world.level.material.Fluids.LAVA, 1, 1) > 0) {
                be.reset();
                CauldronWork.level(be, "vat_draw", AlchemistCauldronBlockEntity.WATER_FULL);
                level.playSound(null, pos, SoundEvents.BUCKET_FILL_LAVA, SoundSource.BLOCKS, 1f, 1f);
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (waterUse(stack, be, sp, hand, level, pos)) return ItemInteractionResult.SUCCESS;

        if (!be.hasLiquid()) {
            AlchemyTables.MapEntry base = AlchemyTables.mapFilledBy(stack);
            if (base == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!vessel.holds(base.map().base())) {
                Cue.want(sp, pos, new ItemStack(Items.WATER_BUCKET));   // a clay cauldron takes only water
                return ItemInteractionResult.SUCCESS;
            }
            if (com.cybersicilian.exile_core.measure.Measure.part(stack)) {
                Cue.want(sp, pos, com.cybersicilian.exile_core.measure.Measure.brim(stack));   // a base takes a whole bucket
                return ItemInteractionResult.SUCCESS;
            }
            if (!be.fill(base, sp)) return ItemInteractionResult.SUCCESS;
            if (!player.getAbilities().instabuild) {
                // the container comes back: an iron bucket, or a milk bucket's or wooden bucket's own remainder
                ItemStack left = stack.getItem() instanceof BucketItem ? new ItemStack(Items.BUCKET) : stack.getCraftingRemainingItem();
                if (left.isEmpty()) stack.shrink(1);
                else player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, left));
            }
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 1f);
            return ItemInteractionResult.SUCCESS;
        }

        if (player.isShiftKeyDown() && !stack.is(AlchemyRegistry.PADDLE.get())
                && !stack.is(AlchemyRegistry.LADLE.get()) && AlchemyPerks.finishInto(sp, be, stack)) {
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, .6f, 1.3f);
            return ItemInteractionResult.SUCCESS;
        }
        if (Steeping.steep(sp, be, stack, pos)) return ItemInteractionResult.SUCCESS;   // an item recipe (#3060)

        if (stack.is(AlchemyRegistry.PADDLE.get())) {
            boolean reverse = player.isShiftKeyDown()
                    && com.cybersicilian.exile_core.skills.ExileSkills.has(sp, AlchemyPerks.COUNTER_STIR);
            msg = reverse ? be.counterStir(sp) : be.stir(sp);
            level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.3f, reverse ? 1.15f : 1.6f);
        } else if (stack.is(AlchemyRegistry.LADLE.get())) {
            msg = be.ladle(sp);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.6f, 1f);
        } else if (stack.is(AlchemyRegistry.BELLOWS.get())) {
            msg = be.heat(sp);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.3f, 1.5f);
        } else if (stack.is(AlchemyRegistry.RECIPE_CARD.get()) && stack.has(AlchemyRegistry.CARD.get())) {
            msg = be.repeatCard(sp, stack.get(AlchemyRegistry.CARD.get()));
            if (msg == null) msg = Component.translatable("exile_core.alchemy.card_repeated");   // read as done below
        } else if (AlchemyPerks.isMotherLiquor(stack)) {
            msg = be.repeatCard(sp, stack.get(AlchemyRegistry.CARD.get()), true);
            if (msg == null) {
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                }
                msg = Component.translatable("exile_core.alchemy.card_repeated");
            }
        } else if (AlchemyPerks.isEssence(stack)) {
            AlchemyTables.Ingredient ing = AlchemyTables.ingredientEntry(AlchemyPerks.essenceIngredient(stack));
            if (ing == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            msg = be.addEssence(sp, ing);
            if (msg == null) {
                boolean paid = !player.getAbilities().instabuild && !com.cybersicilian.exile_core.skills.Precision.spares(sp);
                var portion = stack.copyWithCount(1);
                if (paid) {
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
                    mixture(be, portion, ItemStack.EMPTY);
                } else CauldronWork.feed(be, portion, false);
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.8f);
            }
        } else if (RoleMaterials.blankSheet(stack)) {
            ItemStack card = be.writeCard();
            if (card.isEmpty()) msg = Component.translatable("exile_core.alchemy.nothing_brewed");
            else {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                give(player, card);
                msg = Component.translatable("exile_core.alchemy.card_written");
            }
        } else if (stack.is(Items.GLASS_BOTTLE) && player.isShiftKeyDown()
                && com.cybersicilian.exile_core.skills.ExileSkills.has(sp, AlchemyPerks.MOTHER_LIQUOR)) {
            ItemStack dregs = AlchemyPerks.captureMotherLiquor(sp, be);
            if (dregs.isEmpty()) msg = Component.translatable("exile_core.alchemy.nothing_brewed");
            else {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                give(player, dregs);
                msg = Component.translatable("exile_core.alchemy.card_written");
            }
        } else if (stack.is(Items.GLASS_BOTTLE) || stack.is(AlchemyRegistry.FLASK_BODY.get())) {
            BrewKind kind = be.brewKind();
            boolean flaskBody = stack.is(AlchemyRegistry.FLASK_BODY.get());
            if (kind == null) msg = Component.translatable("exile_core.alchemy.nothing_brewed");
            else if ((kind == BrewKind.FLASK) != flaskBody) {
                msg = Component.translatable(kind == BrewKind.FLASK ? "exile_core.alchemy.needs_flask" : "exile_core.alchemy.needs_vial");
            } else {
                ItemStack out = be.bottle(sp);
                if (!out.isEmpty()) {
                    var vial = player.getAbilities().instabuild ? ItemStack.EMPTY : stack.split(1);
                    mixture(be, vial, out);
                    CauldronWork.issue(be, "vat_vial", out);
                    msg = Component.translatable("exile_core.alchemy.bottled", out.getHoverName());
                    com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "craft", out.copy());   // the first brew: how to keep it
                    give(player, out);
                    level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1f, 1f);
                } else {
                    msg = null;
                }
            }
        } else {
            AlchemyTables.Salt salt = AlchemyTables.saltFor(stack);
            AlchemyTables.Ingredient ing = salt == null ? AlchemyTables.ingredientFor(stack) : null;
            if (salt == null && ing == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            msg = salt != null ? be.salt(sp, salt) : be.addIngredient(sp, ing, MortarItem.grind(stack));
            if (msg == null) {
                // in it goes: the splash, and the chart moves; Measure Twice (Precision) may spare it
                if (!player.getAbilities().instabuild && !com.cybersicilian.exile_core.skills.Precision.spares(sp))
                    mixture(be, stack.split(1), ItemStack.EMPTY);
                else CauldronWork.feed(be, stack.copyWithCount(1), false);
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.4f);
            }
        }
        if (msg != null) react(sp, pos, msg);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide()) return be.view().liquid() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        if (!be.hasLiquid()) return InteractionResult.PASS;
        if (Part.is(RIM, state, pos, hit.getLocation())) {
            be.tip();
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 0.8f);
        } else if (player instanceof ServerPlayer sp) {
            // a bookmarked brew of this base (#1220): followed from memory, as a card would be
            Component memo = RememberedBrews.fromBookmark(sp, be);
            if (memo != null) {
                react(sp, pos, memo);
                return InteractionResult.SUCCESS;
            }
            // a look in: the brew's place is the chart's job; here the pot only says whether a fire is under it
            if (!heated(level, pos)) {
                Cue.mark(sp, pos.below());
                Cue.no(sp, pos, Why.HEAT);
            } else {
                level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.4f, 1.2f);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Ingredients and salts dropped into the liquid go in one at a time, for the player who dropped them. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide() || !(entity instanceof ItemEntity item)) return;
        if (item.getY() > pos.getY() + 1.0 || item.getY() < pos.getY() + 0.2) return;
        if (!(item.getOwner() instanceof ServerPlayer player)) return;
        if (!(level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be) || !be.hasLiquid()) return;
        ItemStack stack = item.getItem();
        if (be.plainWater() && washDrop(item, be, level, pos)) return;
        AlchemyTables.Salt salt = AlchemyTables.saltFor(stack);
        AlchemyTables.Ingredient ing = salt == null ? AlchemyTables.ingredientFor(stack) : null;
        if (salt == null && ing == null) return;
        if (!be.takeDrop(level.getGameTime())) return;
        Component msg = salt != null ? be.salt(player, salt) : be.addIngredient(player, ing, MortarItem.grind(stack));
        if (msg == null) {
            ItemStack one = stack.copyWithCount(1);
            stack.shrink(1);
            item.setItem(stack);
            // Measure Twice (Precision): a spared ingredient comes back to the hand that dropped it, not into the pot
            if (com.cybersicilian.exile_core.skills.Precision.spares(player)) {
                CauldronWork.feed(be, one, false);
                give(player, one);
            } else mixture(be, one, ItemStack.EMPTY);
            level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4f, 1.4f);
        } else {
            react(player, pos, msg);
        }
    }

    private static void mixture(AlchemistCauldronBlockEntity vat, ItemStack input, ItemStack output) {
        if (output.isEmpty()) CauldronWork.feed(vat, input, true);
        var work = new ProcessWork.Operation();
        work.input().add(input);
        work.output().add(output);
        work.retained(vat, 26, output.isEmpty() ? ProcessWork.Destination.EFFECT : ProcessWork.Destination.PLAYER);
    }

    /** A dropped item a wash takes (a scroll) goes in one at a time and what it washes to floats back up. */
    private static boolean washDrop(ItemEntity item, AlchemistCauldronBlockEntity be, Level level, BlockPos pos) {
        ItemStack stack = item.getItem();
        ItemStack out = washed(stack.copyWithCount(1), level.getRandom());
        if (out == null) return false;
        if (!be.takeDrop(level.getGameTime())) return true;
        mixture(be, stack.split(1), out);
        item.setItem(stack);
        be.drawWater();
        level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.2f);
        if (!out.isEmpty()) Block.popResource(level, pos.above(), out);
        return true;
    }

    /**
     * Turns what the cauldron answered into a cue (no text): heating shows the heat dial, a finished brew chimes
     * and floats the empty vessel it bottles into over the pot, bottling or carding an unbrewed pot shows the bellows
     * it still wants, a curdle belches dark smoke, the wrong vessel shows a ghost of the right one, no fire puffs ash under the pot,
     * and every other refusal is the plain knock. Outcomes that already make their own sound (bottled, card written)
     * show nothing more.
     */
    static void react(ServerPlayer sp, BlockPos pos, Component msg) {
        String key = msg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : "";
        Object[] args = msg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getArgs() : new Object[0];
        net.minecraft.server.level.ServerLevel level = sp.serverLevel();
        switch (key.replace("exile_core.alchemy.", "")) {
            case "heating" -> {
                double share = args.length > 2 && args[1] instanceof Number p && args[2] instanceof Number n && n.doubleValue() > 0
                        ? p.doubleValue() / n.doubleValue() : 0.5;
                Cue.glance(sp, pos, Cue.Gauge.HEAT, share);
            }
            case "brewed", "card_repeated" -> {
                Cue.done(level, pos);
                ItemStack vessel = vesselFor(level, pos);   // what bottles it now, floated over the pot
                if (!vessel.isEmpty()) Cue.show(sp, pos, vessel);
            }
            case "nothing_brewed" -> Cue.no(sp, pos, Why.MISSING, new ItemStack(AlchemyRegistry.BELLOWS.get()));
            case "bottled", "card_written" -> {}
            case "curdled", "sludged" -> {
                Cue.burst(level, net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0.5, 0), SoundEvents.MUD_BREAK, 0.7f, 0.6f,
                        net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, 6);
                Cue.no(sp, pos, Why.DONE);
            }
            case "needs_flask" -> Cue.want(sp, pos, new ItemStack(AlchemyRegistry.FLASK_BODY.get()));
            case "needs_vial" -> Cue.want(sp, pos, new ItemStack(Items.GLASS_BOTTLE));
            case "no_fire" -> {
                Cue.mark(sp, pos.below());
                Cue.no(sp, pos, Why.HEAT);
            }
            default -> Cue.no(sp, pos, Why.MISSING);
        }
    }

    /** The empty vessel the pot's finished brew goes into (a glass bottle or a flask body), or empty with none brewed. */
    private static ItemStack vesselFor(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be)) return ItemStack.EMPTY;
        BrewKind kind = be.brewKind();
        if (kind == null) return ItemStack.EMPTY;
        return new ItemStack(kind == BrewKind.FLASK ? AlchemyRegistry.FLASK_BODY.get() : Items.GLASS_BOTTLE);
    }

    /** A drop from pointed dripstone lands (vanilla schedules this tick, #1488): water or lava. */
    @Override
    protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, RandomSource random) {
        CauldronDrip.land(level, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be) || !be.view().liquid()) return;
        if (!heated(level, pos) || random.nextInt(3) != 0) return;
        double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
        double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
        level.addParticle(be.view().sludge() ? ParticleTypes.SMOKE : ParticleTypes.BUBBLE_POP, x, pos.getY() + 0.9, z, 0, 0.02, 0);
    }

    /** What the action bar says when an ingredient or salt goes in: its name, and how fine it was ground. */
    private static Component added(ItemStack stack, AlchemyTables.Ingredient ing) {
        // an ingredient goes by its alchemical name (a dandelion is sunwort); a salt by its item name
        Component name = ing != null
                ? Component.translatable("exile_core.alchemy.ingredient." + ing.rules().id())
                : stack.getHoverName();
        float grind = MortarItem.grind(stack);
        return grind > 0
                ? Component.translatable("exile_core.alchemy.added_ground", name, Math.round(grind * 100))
                : Component.translatable("exile_core.alchemy.added", name);
    }

    // --- what the old cauldron did, on water nothing has gone into yet ---------------------------------------------

    private static boolean waterBottle(ItemStack stack) {
        PotionContents p = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.POTION) && p != null && p.is(Potions.WATER);
    }

    /**
     * The vanilla cauldron's uses, kept now that this is the only cauldron: a water bottle pours in a third, a glass
     * bottle draws one, a bucket pours or draws by measure ({@link CauldronBuckets}), and plain water washes dye off leather, the top
     * layer off a banner and the colour off a shulker box. Powder snow and rain are left out. Returns false when none applies, so the alchemy uses get the click.
     */
    private boolean waterUse(ItemStack stack, AlchemistCauldronBlockEntity be, ServerPlayer player, InteractionHand hand,
                             Level level, BlockPos pos) {
        boolean creative = player.getAbilities().instabuild;
        if (waterBottle(stack)) {
            AlchemyTables.MapEntry water = AlchemyTables.map("water");
            if (water == null || !be.pourWater(water, player)) return false;
            if (!creative) player.setItemInHand(hand, new ItemStack(Items.GLASS_BOTTLE));
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1f, 1f);
            return true;
        }
        // buckets by measure: pour the thirds that fit and keep the rest, or draw what is there (CauldronBuckets)
        if (CauldronBuckets.pour(stack, be, player, hand, level, pos)) return true;
        if (!be.plainWater()) return false;
        if (CauldronBuckets.draw(be, player, hand, level, pos)) return true;
        ItemStack out = null;
        if (stack.is(Items.GLASS_BOTTLE)) {
            out = PotionContents.createItemStack(Items.POTION, Potions.WATER);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1f, 1f);
        } else if (stack.is(ItemTags.DYEABLE) && stack.has(DataComponents.DYED_COLOR)) {
            out = stack.copyWithCount(1);
            out.remove(DataComponents.DYED_COLOR);
        } else if (stack.getItem() instanceof BannerItem) {
            BannerPatternLayers layers = stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
            if (layers.layers().isEmpty()) return false;
            out = stack.copyWithCount(1);
            out.set(DataComponents.BANNER_PATTERNS, layers.removeLast());
        } else if (stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof ShulkerBoxBlock box
                && box.getColor() != null) {
            out = stack.transmuteCopy(Items.SHULKER_BOX, 1);
        } else {
            out = washed(stack, level.getRandom());
        }
        if (out == null) return false;
        boolean bottle = stack.is(Items.GLASS_BOTTLE);
        be.drawWater();
        if (!creative) stack.shrink(1);
        give(player, out);
        if (!bottle) level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 1.2f);
        return true;
    }

    /** What plain water washes an item back into beyond the vanilla washes; compat adds its own (Iron's scrolls, #216). */
    @FunctionalInterface
    public interface Wash {
        /** Null when this wash doesn't take the item; an empty stack when it takes the item and gives nothing back. */
        ItemStack wash(ItemStack in, RandomSource random);
    }

    private static final List<Wash> WASHES = new CopyOnWriteArrayList<>();

    public static void addWash(Wash wash) { WASHES.add(wash); }

    private static ItemStack washed(ItemStack in, RandomSource random) {
        for (Wash w : WASHES) {
            ItemStack out = w.wash(in, random);
            if (out != null) return out;
        }
        return null;
    }

    private static void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
