package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.FMLEnvironment;
import net.minecraft.core.component.DataComponents;

/**
 * The multiblock plan (#2376, docs/multiblocks.md § Plans): an Act 1 book whose page is one multiblock, drawn by
 * MineTorio's 3D preview in its tooltip. Use on a block lays the page out as MineTorio ghosts, in the blocks the
 * player carries most of, for the player to fill by hand (or construction robots, at Act 6); any hammer then forms
 * it. Use in the air opens the page picker (#2429: every multiblock in a table with its preview, and its blueprint
 * code to copy); sneak and use turns to the next. It can't record a layout: that is MineTorio's blueprint, at Act 6.
 *
 * <p>The page lives in the stack's custom data: {@code Plan} (the definition id) and {@code Page} (its blueprint with
 * the default blocks), written on the server so a client without the definitions still draws the preview.</p>
 */
public final class PlanItem extends Item implements com.cybersicilian.exile_core.multiblock.ConstructionPlans.Sheet {
    @Override
    public void requestPage(ResourceLocation id) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new PlanNetwork.Choose(id));
    }

    @Override
    public boolean shows(ItemStack stack, ResourceLocation id) {
        return planOf(stack).filter(id::equals).isPresent();
    }

    static final String PLAN = "Plan";
    static final String PAGE = "Page";

    public PlanItem(Properties props) { super(props); }

    /** The definition a stack shows, if any. */
    public static Optional<ResourceLocation> planOf(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(PLAN) ? Optional.ofNullable(ResourceLocation.tryParse(tag.getString(PLAN))) : Optional.empty();
    }

    /** The page's blueprint (default blocks), or an empty tag. */
    static CompoundTag pageOf(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(PAGE);
    }

    /** Turns a stack to a definition, writing its page; false when that definition has no complete plan. */
    public static boolean turnTo(ItemStack stack, ResourceLocation id) {
        Optional<CompoundTag> page = PlanBlueprints.blueprint(id, multiblockName(id).getString(), b -> 0);
        if (page.isEmpty()) return false;
        CompoundTag tag = new CompoundTag();
        tag.putString(PLAN, id.toString());
        tag.put(PAGE, page.get());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return true;
    }

    /** A multiblock's name: {@code multiblock.<ns>.<path>}, else its path in words ("kiln_2" reads "Kiln 2"). */
    public static Component multiblockName(ResourceLocation id) {
        String words = id.getPath().replace('_', ' ');
        words = words.isEmpty() ? words : Character.toUpperCase(words.charAt(0)) + words.substring(1);
        return Component.translatableWithFallback("multiblock." + id.getNamespace() + "." + id.getPath(), words);
    }

    @Override
    public Component getName(ItemStack stack) {
        return planOf(stack).<Component>map(id -> Component.translatable("item.exile_compat.multiblock_plan.named", multiblockName(id)))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        // A fresh plan (from the recipe, a chest or the creative tab) opens at the first multiblock.
        if (holder instanceof ServerPlayer player && planOf(stack).isEmpty())
            PlanBlueprints.next(null, Acts.of(player)).ifPresent(id -> turnTo(stack, id));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) turn(stack, player);
            else if (player instanceof ServerPlayer sp) PlanNetwork.open(sp, stack);   // the page picker (#2429)
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        ItemStack stack = ctx.getItemInHand();
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            turn(stack, player);
            return InteractionResult.CONSUME;
        }
        Optional<ResourceLocation> id = planOf(stack);
        if (id.isEmpty()) return InteractionResult.PASS;
        BlockPos clicked = ctx.getClickedPos();
        BlockPos at = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(ctx.getClickedFace());
        Component name = multiblockName(id.get());
        Optional<Integer> planned = PlanBlueprints.stamp(level, id.get(), name.getString(), at, ctx.getHorizontalDirection(), player);
        // Diegetic (docs/feedback.md): the ghosts are the answer; a chime where they stand, or a "no" at the spot.
        if (planned.isPresent()) Cue.done(level, at);
        else if (player instanceof ServerPlayer sp) Cue.no(sp, at, Why.PLACE);
        return InteractionResult.CONSUME;
    }

    private static void turn(ItemStack stack, Player player) {
        if (!(player instanceof ServerPlayer sp)) return;
        PlanBlueprints.next(planOf(stack).orElse(null), Acts.of(sp)).ifPresent(next -> {
            // The new page shows in the item's own name over the hotbar; the page turns aloud.
            if (turnTo(stack, next)) {
                player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.0f);
            }
        });
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        if (!FMLEnvironment.dist.isClient()) return Optional.empty();
        CompoundTag page = pageOf(stack);
        return page.isEmpty() ? Optional.empty() : com.cybersicilian.exile.compat.plan.client.PlanPreview.of(page);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.exile_compat.multiblock_plan.use").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.exile_compat.multiblock_plan.pick").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.exile_compat.multiblock_plan.turn").withStyle(ChatFormatting.GRAY));
    }
}
