package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.hints.ExileHints;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The crafting mat (Act 0 step 4, docs/act0-first-hour.md): a bark strip in your own grid, laid on top of any log. The
 * log becomes that wood's crafting stump where it stands, its grid facing you, and the mat is used up. The stump has
 * no recipe of its own, so a log in your own grid is free to make planks (the old one-log stump recipe shared their
 * input). The bark comes from peeling a log bare-handed (Exile Tinkers {@code BarkStrips}), so the first bench is two
 * hands-on verbs on a tree: peel it, lay the mat.
 */
public final class CraftingMatItem extends Item {
    /** Each stump wood's log block tag; woods not named here use {@code minecraft:<wood>_logs}. */
    private static final Map<String, String> LOG_TAGS = Map.of(
            "crimson", "minecraft:crimson_stems",
            "warped", "minecraft:warped_stems",
            "bamboo", "minecraft:bamboo_blocks",
            "redwood", "exile_wilderness:redwood_logs");

    public CraftingMatItem(Properties props) { super(props); }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        Optional<String> wood = woodOf(ctx.getLevel().getBlockState(ctx.getClickedPos()));
        if (wood.isEmpty()) return InteractionResult.PASS;
        if (ctx.getLevel() instanceof ServerLevel level) {
            Direction facing = ctx.getHorizontalDirection().getOpposite();
            lay(level, ctx.getClickedPos(), wood.get(), facing, ctx.getPlayer() instanceof ServerPlayer sp ? sp : null);
            if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    /** The stump wood a log is, or empty for anything else (a plank, a stump, a log of a wood with no stump). */
    public static Optional<String> woodOf(BlockState state) {
        for (String wood : CraftingRegistry.WOODS) {
            if (state.is(logs(wood))) return Optional.of(wood);
        }
        return Optional.empty();
    }

    /**
     * Turns the log at {@code pos} into {@code wood}'s stump, its grid facing {@code facing}, with the rustle of the
     * mat going down; {@code by} (null in tests) gets the place hint and lead step, as if they had set a stump down.
     */
    public static void lay(ServerLevel level, BlockPos pos, String wood, Direction facing, ServerPlayer by) {
        BlockState log = level.getBlockState(pos);
        BlockState stump = CraftingRegistry.STUMPS.get(wood).get().defaultBlockState().setValue(CraftingStumpBlock.FACING, facing);
        level.setBlock(pos, stump, Block.UPDATE_ALL);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, log), pos.getX() + 0.5, pos.getY() + 1.0,
                pos.getZ() + 0.5, 12, 0.25, 0.05, 0.25, 0.05);
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        level.playSound(null, pos, log.getSoundType(level, pos, by).getPlaceSound(), SoundSource.BLOCKS, 0.6f, 1.0f);
        if (by != null) ExileHints.fire(by, "place", stump);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_core.crafting_mat.tip").withStyle(ChatFormatting.GRAY));
    }

    private static TagKey<Block> logs(String wood) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.parse(LOG_TAGS.getOrDefault(wood, "minecraft:" + wood + "_logs")));
    }
}
