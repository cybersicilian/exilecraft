package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.Cooking;
import net.minecraft.advancements.CriteriaTriggers;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The bow drill (Design tab, By hand: lighting a fire is a verb): a slower, hungrier flint and steel. It lights what
 * flint and steel lights (Ian, 2026-11-29): aimed at a cold campfire, candle or candle cake it lights that block;
 * aimed at any other face it sets fire against it, as flint and steel would (so it lights a nether portal too).
 * Campfires are placed cold. Hold use and draw the bow for a couple of seconds: smoke curls from the spot, and at the
 * end the tinder catches or it doesn't. The chance grows with Cooking (the campfire is the first kitchen); damp air
 * halves it, and rain on an open spot makes it hopeless. Each draw spends calories and wears the cord, lit or not.
 * A fire laid by other means (a pit kiln, a kiln, a charcoal pile) registers a {@link Hearth}, so the drill lights it by
 * the same draw and roll as a campfire (#2551) and the hearth only says what catching means.
 */
public final class BowDrillItem extends Item {
    /** One full draw, in ticks. */
    public static final int DRAW_TICKS = 50;
    /** Calories one draw spends. */
    public static final double DRAW_CALORIES = 5.0;

    public BowDrillItem(Properties props) { super(props); }

    /**
     * Where a draw would catch: {@code pos} is lit in place when {@code inPlace} (a campfire, candle or candle cake),
     * otherwise fire is placed there. {@code origin} is where the smoke and embers rise from. A {@code hearth} spark is
     * aimed at {@code face} of the hearth's block {@code pos}.
     */
    record Spark(BlockPos pos, boolean inPlace, Vec3 origin, @Nullable Hearth hearth, Direction face) {}

    /**
     * A fire laid by other means that the drill lights by its draw: a pit kiln, a kiln hatch, a charcoal pile. The
     * block takes the drill's use past its own ({@code ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION}), so the
     * draw runs here and the roll is the campfire's.
     */
    public interface Hearth {
        /**
         * True when a draw at {@code face} of {@code pos} would light this hearth. Asked on both sides every tick of the
         * draw, so it reads only the block state the client has.
         */
        boolean aimed(Level level, BlockPos pos, BlockState state, Direction face);

        /**
         * The tinder caught: light it (the hearth gives its own reasons when it can't, such as a gap in a kiln's lining).
         * False hands the spark back, and the drill sets fire against the face as flint and steel would.
         */
        boolean light(ServerPlayer player, BlockPos pos);
    }

    private static final List<Hearth> HEARTHS = new CopyOnWriteArrayList<>();

    /** Adds a fire the drill lights by its draw (at mod construction). */
    public static void hearth(Hearth hearth) { HEARTHS.add(hearth); }

    /** Blocks the drill lights in place, flint-and-steel's list: unlit, dry campfires, candles and candle cakes. */
    static boolean lightable(BlockState state) {
        return (state.is(BlockTags.CAMPFIRES) && CampfireBlock.canLight(state))
                || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || target(ctx.getLevel(), player) == null) return InteractionResult.PASS;
        player.startUsingItem(ctx.getHand());
        return InteractionResult.CONSUME;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        // NONE keeps vanilla's held-item transform when the custom hand renderer is disabled.
        return WorkBeat.animationsEnabled() ? UseAnim.CUSTOM : UseAnim.NONE;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return DRAW_TICKS; }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) return;
        Spark spark = target(level, player);
        if (spark == null) {
            player.releaseUsingItem();
            return;
        }
        if (level instanceof ServerLevel server) {
            drawEffects(server, spark.origin(), 1.0 - remaining / (double) DRAW_TICKS, remaining);
            if (remaining % 10 == 0) {
                level.playSound(null, spark.pos(), SoundEvents.WOOD_HIT, SoundSource.PLAYERS, 0.4f, 1.6f + level.random.nextFloat() * 0.2f);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer player)) return stack;
        Spark spark = target(level, player);
        if (spark == null) return stack;
        BlockPos pos = spark.pos();
        if (!player.isCreative()) {
            if (ExileXp.of(player).calories().empty()) {
                Cue.spent(player);
                return stack;
            }
            ExileXp.of(player).calories().drain(DRAW_CALORIES);
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        }
        boolean wet = wet(player, level, pos);
        boolean open = CampWeather.openSky(level, pos);
        if (player.getRandom().nextDouble() < chance(player, level, pos)) {
            ignite(level, player, spark, stack);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
        } else if (level instanceof ServerLevel server) {
            // no catch: the ember winks out in a thin curl of smoke (in the rain it hisses out)
            server.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 6, 0.08, 0.05, 0.08, 0.01);
            level.playSound(null, pos, wet && open ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.WOOD_HIT, SoundSource.BLOCKS,
                    wet && open ? 0.5f : 0.4f, wet && open ? 1.6f : 0.7f);
        }
        return stack;
    }

    /** Foraging's Tinder: dry tinder catches in the rain as in the dry. */
    private static boolean wet(ServerPlayer player, Level level, BlockPos pos) {
        return Sky.precipitating(level, pos) && !com.cybersicilian.exile_core.skills.ForagePerks.tinder(player);
    }

    /** The chance one full draw by {@code player} at {@code pos} catches now: their Cooking, the damp, open rain. */
    public static double chance(ServerPlayer player, Level level, BlockPos pos) {
        if (player.isCreative()) return 1.0;
        return CampRules.bowDrillChance(Cooking.baseLevel(player), wet(player, level, pos), CampWeather.openSky(level, pos));
    }

    /** The slip lines a cold campfire gives (#2677): the looker's odds in one draw, and what a draw costs. */
    public static final String ODDS_LINE = "exile_core:slip_odds", CALORIES_LINE = "exile_core:slip_calories";

    /**
     * A cold campfire's look-at (#2677): the steel work mark with a bow drill beside it; sneaking, the slip gives the
     * looker's own odds of a catch in one draw here and now, and the calories each draw spends, lit or not.
     */
    @Nullable
    public static com.cybersicilian.exile_core.cue.Tell tell(ServerLevel level, BlockPos pos) {
        if (!lightable(level.getBlockState(pos))) return null;
        ItemStack drill = new ItemStack(CampfireRegistry.BOW_DRILL.get());
        com.cybersicilian.exile_core.work.Step draw = new com.cybersicilian.exile_core.work.Step.Stroke("draw",
                s -> s.getItem() instanceof BowDrillItem, List.of(drill));
        return new com.cybersicilian.exile_core.cue.Tell() {
            @Override
            public com.cybersicilian.exile_core.cue.Tell.Dial dial() { return null; }

            @Override
            public com.cybersicilian.exile_core.work.Step next() { return draw; }

            @Override
            public List<Figure> figures(ServerPlayer looker) {
                long odds = Math.round(chance(looker, level, pos) * 100);
                return List.of(Figure.of(ODDS_LINE, CampfireRegistry.BOW_DRILL.get(), odds + "%"),
                        Figure.of(CALORIES_LINE, net.minecraft.world.item.Items.BREAD, "-" + Math.round(DRAW_CALORIES) + " Cal"));
            }
        };
    }

    /** The tinder caught: light the block in place, or set fire as flint and steel does. */
    private static void ignite(Level level, ServerPlayer player, Spark spark, ItemStack stack) {
        BlockPos pos = spark.pos();
        if (spark.hearth() != null) {
            if (spark.hearth().light(player, pos)) return;
            BlockPos beside = pos.relative(spark.face());
            if (!BaseFireBlock.canBePlacedAt(level, beside, player.getDirection())) return;
            spark = new Spark(beside, false, spark.origin(), null, spark.face());
            pos = beside;
        }
        if (spark.inPlace()) {
            BlockState state = level.getBlockState(pos);
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        } else {
            level.setBlock(pos, BaseFireBlock.getState(level, pos), Block.UPDATE_ALL_IMMEDIATE);
            level.gameEvent(player, GameEvent.BLOCK_PLACE, pos);
            CriteriaTriggers.PLACED_BLOCK.trigger(player, pos, stack);
        }
    }

    /**
     * The draw's smoke and embers, sent from the server so everyone nearby sees the hearth build: a thin wisp at the
     * start, thickening smoke past halfway, then glowing embers and a first flicker in the last few strokes.
     */
    private static void drawEffects(ServerLevel level, Vec3 origin, double strength, int remaining) {
        if (remaining % 2 != 0) return;
        RandomSource r = level.random;
        double x = origin.x, y = origin.y, z = origin.z;
        int puffs = 1 + (int) (strength * 3);
        for (int i = 0; i < puffs; i++) {
            // count 0: the three "spread" values are the particle's velocity
            level.sendParticles(strength > 0.6 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    x + (r.nextDouble() - 0.5) * 0.25, y, z + (r.nextDouble() - 0.5) * 0.25, 0,
                    (r.nextDouble() - 0.5) * 0.01, 0.02 + 0.05 * strength, (r.nextDouble() - 0.5) * 0.01, 1.0);
        }
        if (strength > 0.45 && r.nextDouble() < strength) {
            level.sendParticles(ParticleTypes.SMALL_FLAME, x + (r.nextDouble() - 0.5) * 0.15, y - 0.05,
                    z + (r.nextDouble() - 0.5) * 0.15, 0, (r.nextDouble() - 0.5) * 0.02, 0.02 + 0.02 * r.nextDouble(),
                    (r.nextDouble() - 0.5) * 0.02, 1.0);
        }
        if (strength > 0.8 && remaining % 6 == 0) {
            level.sendParticles(ParticleTypes.LAVA, x, y, z, 1, 0.05, 0.0, 0.05, 0.0);
        }
    }

    /**
     * Where the player is drilling, re-read every tick so looking away stops the draw: the block they look at when it
     * lights in place, else the space against the face they look at when fire could go there; null otherwise.
     */
    static Spark target(Level level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        Direction face = hit.getDirection();
        for (Hearth hearth : HEARTHS) {
            if (hearth.aimed(level, pos, state, face)) return new Spark(pos, true, hit.getLocation(), hearth, face);
        }
        if (lightable(state)) return new Spark(pos, true, Vec3.atBottomCenterOf(pos).add(0, 0.3, 0), null, face);
        BlockPos beside = pos.relative(face);
        if (!BaseFireBlock.canBePlacedAt(level, beside, player.getDirection())) return null;
        return new Spark(beside, false, hit.getLocation(), null, face);
    }
}
