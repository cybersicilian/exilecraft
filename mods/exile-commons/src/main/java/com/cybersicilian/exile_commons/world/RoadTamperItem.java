package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.world.update.WorldUpdates;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * The road tamper (#1465) turns
 * the ground block it is used on into road, one tile a use. The road is the material you carry, not a tool tier
 * ({@link RoadSurfaces}): your other hand first, then your inventory, one item a tile; with nothing that makes road,
 * tamped earth for free. Ground is what town roads pave ({@link RoadWorks#paveable}: soil, sand, gravel, paths), or a
 * road already laid, whose old surface drops as if broken. One durability and Construction XP a tile. Tamping
 * charts nothing: walk the road with Via Romana's charting map. The asphalt paver uses the same placement
 * rules for a crosswise strip, with no bare fallback. Sneaking lays the center tile alone.
 */
public class RoadTamperItem extends Item {
    /** Construction XP for each tile tamped. */
    static final double TILE_XP = 1.0;

    private static final ResourceLocation ASPHALT = ResourceLocation.parse("createdieselgenerators:asphalt_block");
    private final boolean paver;

    public RoadTamperItem(Properties properties) {
        this(properties, false);
    }

    public RoadTamperItem(Properties properties, boolean paver) {
        super(properties);
        this.paver = paver;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        if (player == null || ctx.getClickedFace() == Direction.DOWN) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }
        if (!lay(ctx, level, sp, pos, true)) return InteractionResult.FAIL;
        if (paver && !player.isShiftKeyDown()) {
            Direction side = player.getDirection().getClockWise();
            if (!ctx.getItemInHand().isEmpty()) lay(ctx, level, sp, pos.relative(side), false);
            if (!ctx.getItemInHand().isEmpty()) lay(ctx, level, sp, pos.relative(side.getOpposite()), false);
        }
        return InteractionResult.CONSUME;
    }

    /** The clicked tile must succeed first. Each shoulder is checked and paid for independently. */
    private boolean lay(UseOnContext ctx, ServerLevel level, ServerPlayer player, BlockPos pos, boolean center) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        BlockState ground = level.getBlockState(pos);
        if (!RoadWorks.paveable(ground) && !RoadSurfaces.isRoad(ground)) {
            return refuse(player, pos, center, Why.PLACE);
        }
        BlockPos above = pos.above();
        BlockState over = level.getBlockState(above);
        if (!over.isAir() && (!over.canBeReplaced() || (paver && !over.getFluidState().isEmpty()))) {
            return refuse(player, pos, center, Why.PLACE);
        }
        if (!player.mayUseItemAt(pos, ctx.getClickedFace(), ctx.getItemInHand()) || !level.mayInteract(player, pos)
                || (!over.isAir() && !level.mayInteract(player, above))) {
            return refuse(player, pos, center, Why.OWNED);
        }
        InteractionHand other = ctx.getHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        Optional<ItemStack> material = material(player, other);
        if (paver && material.isEmpty() && !player.getAbilities().instabuild) {
            return refuse(player, pos, center, Why.EMPTY);
        }
        Optional<BlockState> surface = material.flatMap(RoadSurfaces::of);
        if (paver && surface.isEmpty()) {
            surface = BuiltInRegistries.ITEM.getOptional(ASPHALT).flatMap(item -> RoadSurfaces.of(new ItemStack(item)));
            if (surface.isEmpty()) return refuse(player, pos, center, Why.PLACE);
        }
        BlockState road = surface.orElseGet(RoadSurfaces::bare);
        if (ground.is(road.getBlock())) {
            return refuse(player, pos, center, Why.DONE);
        }
        if (!level.setBlock(pos, road, Block.UPDATE_ALL)) return false;
        if (RoadSurfaces.isRoad(ground) && !ground.is(RoadSurfaces.bare().getBlock())) {
            Block.dropResources(ground, level, pos, null, player, ctx.getItemInHand());   // the old surface comes up whole
        }
        if (!over.isAir()) level.setBlock(above, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        WorldUpdates.settle(level.getChunkAt(pos));   // built on, so a world update never regenerates it (#1563)
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, road));
        level.playSound(null, pos, road.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1f, 0.8f);
        if (!player.getAbilities().instabuild) material.ifPresent(stack -> stack.shrink(1));
        ctx.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(ctx.getHand()));
        ExileXp.award(player, Skill.CONSTRUCTION, TILE_XP);
        return true;
    }

    private static boolean refuse(ServerPlayer player, BlockPos pos, boolean center, Why reason) {
        if (center) Cue.no(player, pos, reason);
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable(getDescriptionId() + ".tip")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    private boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && (!paver || ASPHALT.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())))
                && RoadSurfaces.of(stack).isPresent();
    }

    /** The first stack that makes road: the other hand, then the inventory in slot order. */
    private Optional<ItemStack> material(Player player, InteractionHand other) {
        ItemStack held = player.getItemInHand(other);
        if (accepts(held)) return Optional.of(held);
        for (ItemStack stack : player.getInventory().items) {
            if (accepts(stack)) return Optional.of(stack);
        }
        return Optional.empty();
    }
}
