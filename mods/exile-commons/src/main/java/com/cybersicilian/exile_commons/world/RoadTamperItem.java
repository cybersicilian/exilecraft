package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.world.update.WorldUpdates;
import java.util.Optional;
import net.minecraft.core.BlockPos;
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
 * The road tamper (#1465, Ian 1 Dec 2026: "a road stamper tool like from Eco"): a hand punner whose one verb is turning
 * the ground block it is used on into road, one tile a use. The road is the material you carry, not a tool tier
 * ({@link RoadSurfaces}): your other hand first, then your inventory, one item a tile; with nothing that makes road,
 * tamped earth for free. Ground is what town roads pave ({@link RoadWorks#paveable}: soil, sand, gravel, paths), or a
 * road already laid, whose old surface drops as if broken. One durability and Construction XP a tile. Tamping
 * charts nothing: walk the road with Via Romana's charting map, as any road (Ian's call on the issue).
 */
public class RoadTamperItem extends Item {
    /** Construction XP for each tile tamped. */
    static final double TILE_XP = 1.0;

    public RoadTamperItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        if (player == null || ctx.getClickedFace() == Direction.DOWN) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }
        BlockState ground = level.getBlockState(pos);
        if (!RoadWorks.paveable(ground) && !RoadSurfaces.isRoad(ground)) {
            Cue.no(sp, pos, Why.PLACE);   // not ground a road is laid on (stone, a floor, a plant)
            return InteractionResult.FAIL;
        }
        BlockPos above = pos.above();
        BlockState over = level.getBlockState(above);
        if (!over.isAir() && !over.canBeReplaced()) {
            Cue.no(sp, pos, Why.PLACE);   // something stands on the tile
            return InteractionResult.FAIL;
        }
        if (!player.mayUseItemAt(pos, ctx.getClickedFace(), ctx.getItemInHand()) || !level.mayInteract(player, pos)) {
            Cue.no(sp, pos, Why.OWNED);
            return InteractionResult.FAIL;
        }
        InteractionHand other = ctx.getHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        Optional<ItemStack> material = material(player, other);
        BlockState road = material.flatMap(RoadSurfaces::of).orElseGet(RoadSurfaces::bare);
        if (ground.is(road.getBlock())) {
            Cue.no(sp, pos, Why.DONE);   // already this road
            return InteractionResult.FAIL;
        }
        if (RoadSurfaces.isRoad(ground) && !ground.is(RoadSurfaces.bare().getBlock())) {
            Block.dropResources(ground, level, pos, null, player, ctx.getItemInHand());   // the old surface comes up whole
        }
        if (!over.isAir()) level.setBlock(above, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, road, Block.UPDATE_ALL);
        WorldUpdates.settle(level.getChunkAt(pos));   // built on, so a world update never regenerates it (#1563)
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, road));
        level.playSound(null, pos, road.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1f, 0.8f);
        if (!player.getAbilities().instabuild) material.ifPresent(stack -> stack.shrink(1));
        ctx.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(ctx.getHand()));
        ExileXp.award(sp, Skill.CONSTRUCTION, TILE_XP);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("item.exile_commons.road_tamper.tip")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /** The first stack that makes road: the other hand, then the inventory in slot order. */
    static Optional<ItemStack> material(Player player, InteractionHand other) {
        ItemStack held = player.getItemInHand(other);
        if (RoadSurfaces.of(held).isPresent()) return Optional.of(held);
        for (ItemStack stack : player.getInventory().items) {
            if (RoadSurfaces.of(stack).isPresent()) return Optional.of(stack);
        }
        return Optional.empty();
    }
}
