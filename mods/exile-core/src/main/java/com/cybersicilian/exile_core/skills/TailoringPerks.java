package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.BrokenGear;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Tailoring's Make perks (#1819):
 * <ul>
 *   <li><b>Upholstery</b> ({@code tailoring.upholstery}): sneak-use coloured wool or carpet on a dyeable block or
 *       furnishing to restyle its colour in place without rebuilding.</li>
 *   <li><b>Resonant Weave</b> ({@code tailoring.resonant_weave}): right-click a brew vial onto cloth or armour in
 *       inventory to weave its effect into the garment, triggering once every 10 seconds when struck.</li>
 *   <li><b>Tanning Pits</b> ({@code tailoring.tanning_pits}): soak raw hide in a water cauldron with tanning bark in
 *       the off hand to produce Graded Leather.</li>
 *   <li><b>Tooling</b> ({@code tailoring.tooling}): right-click shears or a knife onto leather or leather armour in
 *       inventory to stamp decorative tooling (+1 wear cushion).</li>
 * </ul>
 */
public final class TailoringPerks {
    public static final String UPHOLSTERY = "tailoring.upholstery",
            RESONANT_WEAVE = "tailoring.resonant_weave",
            TANNING_PITS = "tailoring.tanning_pits",
            TOOLING = "tailoring.tooling",
            PATTERNS = "tailoring.patterns",
            TAPESTRY = "tailoring.tapestry",
            SADDLER = "tailoring.saddler",
            HIDEBOUND = "tailoring.hidebound",
            TENTS = "tailoring.tents";
    static final String TOOLED_KEY = "exile_tooled", TAN_GRADE_KEY = "exile_tan_grade",
            PATTERNED_KEY = "exile_patterned_cloth", SADDLER_KEY = "exile_saddler_fit",
            HIDEBOUND_KEY = "exile_hidebound_trait";

    private TailoringPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TailoringPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(TailoringPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(TailoringPerks::onDamaged);
        NeoForge.EVENT_BUS.addListener(TextileWork::protect);
        ServerPerkTicks.add(e -> TextileWork.stride((ServerPlayer)e.getEntity()));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(TailoringPerks::onTooltip);
        }
    }

    /** Whether {@code stack} carries stamped leather tooling ({@link #TOOLING}). */
    public static boolean isTooled(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(TOOLED_KEY);
    }

    /** Whether {@code stack} is Patterned Cloth woven at a loom ({@link #PATTERNS}). */
    public static boolean isPatterned(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PATTERNED_KEY);
    }

    /** Whether {@code stack} is a Saddler-fitted harness or saddle ({@link #SADDLER}). */
    public static boolean isFittedSaddle(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(SADDLER_KEY);
    }

    /** Returns the Hidebound beast trait bound into {@code stack} ("swift", "hide", "ember", or empty). */
    public static String hideboundTrait(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(HIDEBOUND_KEY);
    }

    /** Extra room decor variety category granted by {@link #TAPESTRY}. */
    public static int tapestryBonus(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, TAPESTRY) ? 1 : 0;
    }

    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> TENT_BLOCKS =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                net.minecraft.resources.ResourceLocation.parse("camping:tents"));

    /** Tents ({@link #TENTS}): true when {@code pos} stands beneath a pitched wool/carpet tent canopy (2-4 blocks up). */
    public static boolean isUnderTent(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        if (!level.hasChunksAt(pos.offset(-1,0,-1),pos.offset(1,4,1))) return false;
        if (level.getBlockState(pos).is(TENT_BLOCKS) || level.getBlockState(pos.below()).is(TENT_BLOCKS)) return true;
        int wool = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 2; dy <= 4; dy++) {
                    BlockState s = level.getBlockState(pos.offset(dx, dy, dz));
                    if (s.is(net.minecraft.tags.BlockTags.WOOL) || s.is(net.minecraft.tags.BlockTags.WOOL_CARPETS)) {
                        wool++;
                        break;
                    }
                }
            }
        }
        return wool >= 5;
    }

    /** Home-multiplier room credit for resting under a pitched tent ({@link #TENTS}). */
    public static boolean tentRoomBonus(ServerPlayer p, net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        return NicheActs.real(p) && ExileSkills.has(p, TENTS) && isUnderTent(level, pos);
    }

    /** Tanning grade stamped on leather from {@link #TANNING_PITS} (0 if ordinary leather). */
    public static int tanGrade(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(TAN_GRADE_KEY);
    }

    /** Builds a Graded Leather hide from a tanning pit soak. */
    public static ItemStack makeGradedLeather(int grade) {
        ItemStack out = new ItemStack(Items.LEATHER);
        CustomData.update(DataComponents.CUSTOM_DATA, out, tag -> tag.putInt(TAN_GRADE_KEY, grade));
        return out;
    }

    /** Reads the DyeColor of a coloured wool or carpet item by registry path prefix, or null. */
    static DyeColor woolColour(ItemStack stack) {
        if (stack.isEmpty() || (!stack.is(ItemTags.WOOL) && !stack.is(ItemTags.WOOL_CARPETS))) return null;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        for (DyeColor c : DyeColor.values()) {
            if (path.startsWith(c.getName() + "_")) return c;
        }
        return null;
    }

    /** Follow the facing along one run of cloth. State, permissions and locks belong to each square. */
    private static boolean cover(ServerPlayer player, BlockPos start, BlockState first, Block target) {
        int limit = first.is(BlockTags.WOOL) || first.is(BlockTags.WOOL_CARPETS) ? 4 : 1;
        var level = player.serverLevel();
        var along = player.getDirection();
        for (int i = 0; i < limit; i++) {
            var at = start.relative(along, i);
            if (!PerkAction.allowed(player, at) || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level, at, player))
                return i > 0;
            var state = level.getBlockState(at);
            if (!state.is(first.getBlock()) || state.hasBlockEntity() ||
                    !level.setBlock(at, target.withPropertiesOf(state), Block.UPDATE_ALL)) return i > 0;
        }
        return true;
    }

    /** Upholstery (cloth on dyeable block) and Tanning Pits (raw hide + bark in water cauldron). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        BlockPos pos = e.getPos();
        if (!PerkAction.allowed(p,pos) || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(p.serverLevel(),pos,p)) return;
        BlockState state = p.level().getBlockState(pos);

        // 1. Upholstery: sneak-use wool or carpet on a dyeable block to restyle it in place
        if (p.isSecondaryUseActive() && !state.hasBlockEntity() && ExileSkills.has(p, UPHOLSTERY)) {
            DyeColor colour = woolColour(held);
            if (colour != null) {
                Optional<Block> restyled = DyePerks.recoloured(state.getBlock(), colour);
                if (restyled.isPresent() && cover(p, pos, state, restyled.get())) {
                    e.setCanceled(true);
                    e.setCancellationResult(InteractionResult.SUCCESS);
                    if (!p.getAbilities().instabuild) held.shrink(1);
                    ExileXp.awardFirst(p, Skill.TAILORING, 4.0, "upholstery:" + BuiltInRegistries.BLOCK.getKey(restyled.get()));
                    p.level().playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 1.1F);
                    return;
                }
            }
        }

        // 2. Patterns & Saddler on a Loom while sneaking
        if (p.isSecondaryUseActive() && HandStations.loom(state, e.getFace())
                && HandCosts.stock(held) && HandCosts.stock(p.getOffhandItem())) {
            if ((held.is(ItemTags.WOOL) || held.is(ItemTags.WOOL_CARPETS)) && p.getOffhandItem().getItem() instanceof net.minecraft.world.item.DyeItem
                    && !isPatterned(held)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                var cloth = held.split(HandCosts.batch(p, held, PATTERNS, held.getCount()));
                CustomData.update(DataComponents.CUSTOM_DATA, cloth, tag -> tag.putBoolean(PATTERNED_KEY, true));
                p.getOffhandItem().consume(1, p);
                if (held.isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, cloth);
                else PerkAction.give(p, cloth);
                p.level().playSound(null, pos, SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.BLOCKS, 0.8F, 1.15F);
                Cue.done(p.serverLevel(), pos);
                ExileXp.awardFirst(p, Skill.TAILORING, 4.0, "patterns:" + BuiltInRegistries.ITEM.getKey(cloth.getItem()));
                return;
            }
            if (held.is(Items.LEATHER)) {
                var fastener=p.getOffhandItem();
                ItemStack gear;
                int hides;
                if (fastener.is(Items.IRON_INGOT)) {
                    hides=3;
                    gear=new ItemStack(Items.SADDLE);
                } else if ((fastener.is(Items.CHEST) || fastener.is(net.neoforged.neoforge.common.Tags.Items.CHESTS_WOODEN))
                        && !fastener.has(DataComponents.BLOCK_ENTITY_DATA) && !fastener.has(DataComponents.CONTAINER)) {
                    hides=2;
                    gear=PerkAction.named(Items.CHEST,"Pack Saddlebags");
                } else if(fastener.is(Items.LEAD)) {
                    hides=7;
                    gear=PerkAction.named(Items.LEATHER_HORSE_ARMOR,"Riding Harness");
                } else return;
                if (ExileSkills.has(p, SADDLER)) hides--;
                if (held.getCount()<hides) return;
                CustomData.update(DataComponents.CUSTOM_DATA,gear,t -> t.putBoolean(SADDLER_KEY,true));
                if (!p.getAbilities().instabuild) {
                    held.shrink(hides);
                    fastener.shrink(1);
                }
                p.getInventory().placeItemBackInInventory(gear);
                p.level().playSound(null,pos,SoundEvents.HORSE_SADDLE,SoundSource.BLOCKS,.8f,1);
                Cue.done(p.serverLevel(),pos);
                ExileXp.awardFirst(p,Skill.TAILORING,5,"saddler:"+PerkAction.name(gear));
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                return;
            }
        }

        // 3. Tanning Pits: soak raw hide in a water cauldron with bark in off-hand -> Graded Leather
        if (ForagePerks.isRawHide(held) && ForagePerks.isTanBark(p.getOffhandItem())
                && HandCosts.stock(held) && HandCosts.stock(p.getOffhandItem())) {
            var graded = TextileWork.tan(held,ExileSkills.level(p,Skill.TAILORING));
            var source = BuiltInRegistries.ITEM.getKey(held.getItem());
            boolean water = false;
            if (state.is(Blocks.WATER_CAULDRON)) {
                water = true;
                LayeredCauldronBlock.lowerFillLevel(state, p.level(), pos);
            } else if (state.getBlock() instanceof AlchemistCauldronBlock
                    && p.level().getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be && be.plainWater()) {
                water = true;
                be.drawWater();
            }
            if (water) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                held.consume(1, p);
                HandCosts.reagent(p, p.getOffhandItem(), TANNING_PITS);
                if (!p.getInventory().add(graded)) p.drop(graded, false);
                ExileXp.awardFirst(p, Skill.TAILORING, 5.0, "tanning_pit:" + source);
                Cue.burst(p.serverLevel(), pos.getCenter().add(0, 0.5, 0), SoundEvents.GENERIC_SPLASH,
                        0.6F, 1.1F, ParticleTypes.SPLASH, 8);
            }
        }
    }

    /** Slot operations consume the carried material only after the target accepts it. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack target = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (!HandCosts.stock(target) || !HandCosts.stock(carried)) return;

        if (ResonantWeave.stack(p,e,target,carried)) return;

        if (isTooled(target) && target.getCount() == 1 && hideboundTrait(target).isEmpty()) {
            if (carried.is(Items.LEATHER) && tanGrade(carried)>0 && target.getItem() instanceof ArmorItem
                    && TextileWork.bind(p,target,carried)) {
                String trait = hideboundTrait(target);
                e.setCanceled(true);
                if (!p.getAbilities().instabuild) carried.shrink(1);
                e.getSlot().setChanged();
                ExileXp.awardFirst(p, Skill.TAILORING, 5.0, "hidebound:" + trait);
                p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8F, 1.15F);
                return;
            }
        }

        // 3. Tooling: shears or knife onto leather or leather armour -> stamps decorative tooling
        if ((carried.is(Items.SHEARS) || carried.is(HuntingPerks.KNIVES))
                && (target.is(Items.LEATHER) || BuiltInRegistries.ITEM.getKey(target.getItem()).getPath().contains("leather"))
                && !BrokenGear.isBroken(carried)) {
            e.setCanceled(true);
            if (isTooled(target)) {
                Cue.no(p, Why.DONE);
                return;
            }
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(TOOLED_KEY, true));
            if (target.getItem() instanceof ArmorItem && ExileSkills.has(p,HIDEBOUND)) TextileWork.bind(p,target,target);
            HandCosts.wear(p, carried, TOOLING);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.TAILORING, 4.0, "tooling:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.PLAYERS, 0.7F, 1.2F);
        }
    }

    static String beastTraitOf(ItemStack drop) { return TextileWork.trait(drop); }

    /** Resonant Weave triggers woven brew on combat hit (10s cooldown); Tooling cushions leather armour wear. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack piece = p.getItemBySlot(slot);
            if (piece.isEmpty()) continue;
            if (isTooled(piece) && piece.isDamaged() && p.getRandom().nextFloat() < 0.25F) {
                piece.setDamageValue(Math.max(0, piece.getDamageValue() - 1));
            }
            ResonantWeave.trigger(p,piece,slot.getName());
        }
        var worn=p.getData(com.cybersicilian.exile_core.vanity.Vanity.ITEMS.get());
        for(var slot:com.cybersicilian.exile_core.vanity.VanityItems.Place.values())
            ResonantWeave.trigger(p,worn.get(slot),slot.name());
    }

    private static void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        if (isTooled(stack)) {
            e.getToolTip().add(Component.translatable("exile_core.tailoring.tooled").withStyle(ChatFormatting.GOLD));
        }
        if (PerkAction.marked(stack,"weave")) e.getToolTip().add(Component.literal("Resonium · "+PerkAction.read(stack,"weave")));
        var cut=PerkAction.read(stack,"fitted");
        if (!cut.isBlank() && cut.length()<36)
            e.getToolTip().add(Component.literal("Cut for "+cut).withStyle(ChatFormatting.YELLOW));
        if (PerkAction.marked(stack,"fleshed")) e.getToolTip().add(Component.literal("Fleshed Hide"));
        if (!hideboundTrait(stack).isEmpty()) e.getToolTip().add(Component.literal("Hidebound · "+hideboundTrait(stack)));
        int grade = tanGrade(stack);
        if (grade > 0) {
            e.getToolTip().add(Component.translatable("exile_core.tailoring.tan_grade", grade).withStyle(ChatFormatting.YELLOW));
        }
    }
}
