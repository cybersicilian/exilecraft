package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Foraging's perks on food, fire, wild plants, bark, and fibres (#2421, #1818):
 * <ul>
 *   <li><b>Tinder</b>: a bow drill catches in the rain as in the dry ({@link #tinder}, asked by {@code BowDrillItem}).</li>
 *   <li><b>Poultice</b>: crouch and use a herb ({@link #HERBS}) to chew it into a poultice on your worst wound: it
 *       dresses it as a bandage does. Nothing to dress, nothing used.</li>
 *   <li><b>Off the Land</b>: a raw fruit, berry or vegetable you eat counts for meal variety as a cooked dish does.</li>
 *   <li><b>Wild Seed</b> ({@link #WILD_SEED}): in Exile Genomics' {@code CropPerks}, where seeds carry genes.</li>
 *   <li><b>Wild Cutting</b> ({@code foraging.wild_cutting}): use shears on a wild flower, fern, sapling, berry bush,
 *       or reed to take a cutting without destroying the plant (once per 6,000 ticks per spot).</li>
 *   <li><b>Bark Tan</b> ({@code foraging.bark_tan}): stripping wild logs drops Tan Bark; right-click bark onto raw
 *       hide or pelt in inventory to tan it into Leather without alum.</li>
 *   <li><b>Wild Fibre</b> ({@code foraging.wild_fibre}): use 2 wild reeds, ferns, vines, or tall grass on a Loom to
 *       spin them into cordage (String).</li>
 *   <li><b>Rare Find</b> ({@code foraging.rare_find}): once per day per biome, highlights the rarest wild herb or
 *       flower within 16 blocks.</li>
 * </ul>
 */
public final class ForagePerks {
    public static final String TINDER = "foraging.tinder", POULTICE = "foraging.poultice", OFF_THE_LAND = "foraging.off_the_land",
            WILD_SEED = "foraging.wild_seed", WILD_CUTTING = "foraging.wild_cutting",
            BARK_TAN = "foraging.bark_tan", WILD_FIBRE = "foraging.wild_fibre", RARE_FIND = "foraging.rare_find";
    /** Herbs a Poultice is chewed from: the tea herbs (oxeye daisy, lily of the valley, cornflower, fern). */
    public static final TagKey<Item> HERBS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tea_herbs"));
    static final String TAN_BARK_KEY = "exile_tan_bark", RARE_FIND_KEY = "exile_rare_find";
    static final long CUTTING_COOLDOWN = 6000L;
    private static final Map<Long, Long> CUT_TIMES = new HashMap<>();

    private ForagePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ForagePerks::onUse);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onEat);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onStripBark);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onBarkTan);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onRareFindTick);
    }

    /** Tinder: whether rain leaves this player's bow drill alone. */
    public static boolean tinder(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, TINDER);
    }

    /** Builds a Tan Bark bundle stripped from a wild tree ({@link #BARK_TAN}). */
    public static ItemStack makeTanBark() {
        ItemStack bark = new ItemStack(Items.PAPER);
        bark.set(DataComponents.ITEM_NAME, Component.translatable("item.exile_core.tan_bark"));
        CustomData.update(DataComponents.CUSTOM_DATA, bark, tag -> tag.putBoolean(TAN_BARK_KEY, true));
        return bark;
    }

    /** Whether {@code stack} is stripped tanning bark (either our Tan Bark bundle or a mod's tree bark item). */
    public static boolean isTanBark(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(TAN_BARK_KEY)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("tree_bark") || path.endsWith("_bark");
    }

    /** Wild Cutting (shears on wild plant) and Wild Fibre (wild stems on Loom). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (held.isEmpty()) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);

        // 1. Wild Cutting: shears on a wild plant -> take a cutting without breaking the plant
        if ((held.is(Items.SHEARS) || held.canPerformAction(ItemAbilities.SHEARS_HARVEST))
                && isCuttablePlant(state) && ExileSkills.has(p, WILD_CUTTING)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            long key = pos.asLong();
            long now = level.getGameTime();
            Long last = CUT_TIMES.get(key);
            if (last != null && now - last < CUTTING_COOLDOWN) {
                Cue.no(p, pos, Why.TIME);
                return;
            }
            ItemStack cutting = state.getBlock().getCloneItemStack(level, pos, state);
            if (cutting.isEmpty()) return;
            CUT_TIMES.put(key, now);
            if (CUT_TIMES.size() > 512) CUT_TIMES.values().removeIf(t -> now - t >= CUTTING_COOLDOWN);
            if (!p.getAbilities().instabuild) held.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            if (!p.getInventory().add(cutting)) p.drop(cutting, false);
            ExileXp.awardFirst(p, Skill.FORAGING, 4.0, "cutting:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            Cue.burst(level, pos.getCenter(), SoundEvents.SHEEP_SHEAR, 0.7F, 1.15F, ParticleTypes.COMPOSTER, 5);
            return;
        }

        // 2. Wild Fibre: use 2 wild reeds/nettles/ferns/vines on a Loom -> spin into 1 String
        if (state.is(Blocks.LOOM) && isWildFibre(held) && ExileSkills.has(p, WILD_FIBRE)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (held.getCount() < 2) {
                Cue.no(p, pos, Why.MISSING);
                return;
            }
            if (!p.getAbilities().instabuild) held.shrink(2);
            ItemStack cord = new ItemStack(Items.STRING);
            if (!p.getInventory().add(cord)) p.drop(cord, false);
            ExileXp.awardFirst(p, Skill.FORAGING, 3.0, "fibre:" + BuiltInRegistries.ITEM.getKey(held.getItem()));
            level.playSound(null, pos, SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.BLOCKS, 0.7F, 1.1F);
        }
    }

    /** Bark Tan: stripping any log yields a bundle of Tan Bark for alum-free hide tanning. */
    private static void onStripBark(BlockEvent.BlockToolModificationEvent e) {
        if (e.isCanceled() || e.getItemAbility() != ItemAbilities.AXE_STRIP
                || !(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !ExileSkills.has(p, BARK_TAN)) return;
        Block.popResource(p.serverLevel(), e.getPos(), makeTanBark());
        ExileXp.awardFirst(p, Skill.FORAGING, 3.0, "bark_strip:" + BuiltInRegistries.BLOCK.getKey(e.getState().getBlock()));
    }

    /** Bark Tan: right-click stripped bark onto raw hide or pelt in inventory to tan it into Leather without alum. */
    private static void onBarkTan(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p) || !ExileSkills.has(p, BARK_TAN)) return;
        ItemStack hide = e.getStackedOnItem();
        ItemStack bark = e.getCarriedItem();
        if (!isTanBark(bark) || !isRawHide(hide)) return;
        e.setCanceled(true);
        if (!p.getAbilities().instabuild) {
            bark.shrink(1);
            hide.shrink(1);
        }
        ItemStack leather = new ItemStack(Items.LEATHER);
        if (!p.getInventory().add(leather)) p.drop(leather, false);
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.FORAGING, 4.0, "bark_tan:" + BuiltInRegistries.ITEM.getKey(hide.getItem()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8F, 1.1F);
    }

    /** Rare Find: once per day per biome, highlights the rarest wild herb or flower within 16 blocks. */
    private static void onRareFindTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 100 != 37
                || !p.isAlive() || !NicheActs.real(p) || !ExileSkills.has(p, RARE_FIND)) return;
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        String biome = level.getBiome(at).unwrapKey().map(k -> k.location().toString()).orElse("unknown");
        String dayKey = (level.getDayTime() / 24000L) + ":" + biome;
        CompoundTag seen = p.getPersistentData().getCompound(RARE_FIND_KEY);
        if (seen.getBoolean(dayKey)) return;
        BlockPos best = findRarestHerb(level, at);
        if (best == null) return;
        seen.putBoolean(dayKey, true);
        p.getPersistentData().put(RARE_FIND_KEY, seen);
        Cue.mark(p, best);
        Cue.burst(level, best.getCenter().add(0, 0.3, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 0.6F, 1.4F,
                ParticleTypes.END_ROD, 6);
    }

    static BlockPos findRarestHerb(ServerLevel level, BlockPos center) {
        BlockPos best = null;
        int bestScore = 0;
        for (BlockPos q : BlockPos.betweenClosed(center.offset(-16, -4, -16), center.offset(16, 4, 16))) {
            BlockState s = level.getBlockState(q);
            int score = herbRarity(s);
            if (score > bestScore) {
                bestScore = score;
                best = q.immutable();
            }
        }
        return best;
    }

    static int herbRarity(BlockState s) {
        if (s.isAir()) return 0;
        ItemStack icon = new ItemStack(s.getBlock());
        if (!icon.isEmpty() && icon.is(HERBS)) return 3;
        if (s.is(Blocks.LILY_OF_THE_VALLEY) || s.is(Blocks.BLUE_ORCHID) || s.is(Blocks.ALLIUM)
                || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.SWEET_BERRY_BUSH)) return 2;
        if (s.is(BlockTags.FLOWERS)) return 1;
        return 0;
    }

    static boolean isCuttablePlant(BlockState s) {
        return s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.FERN) || s.is(Blocks.LARGE_FERN) || s.is(Blocks.SUGAR_CANE)
                || s.is(Blocks.BAMBOO) || s.is(Blocks.CACTUS)
                || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BROWN_MUSHROOM);
    }

    static boolean isWildFibre(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.SUGAR_CANE) || stack.is(Items.FERN) || stack.is(Items.LARGE_FERN)
                || stack.is(Items.SHORT_GRASS) || stack.is(Items.TALL_GRASS)
                || stack.is(Items.VINE) || stack.is(Items.KELP) || stack.is(Items.HANGING_ROOTS)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("nettle") || path.contains("reed") || path.contains("hemp") || path.contains("flax");
    }

    static boolean isRawHide(ItemStack stack) {
        if (stack.isEmpty() || stack.is(Items.LEATHER)) return false;
        if (stack.is(Items.RABBIT_HIDE)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("hide") || path.contains("pelt") || path.contains("rawhide");
    }

    /** Poultice: a crouched use of a herb in the hand. */
    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !NicheActs.real(p)) return;
        ItemStack herb = e.getItemStack();
        if (!herb.is(HERBS) || !ExileSkills.has(p, POULTICE)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (ExileBody.treatNeediest(p, Treatments.Treatment.BANDAGE).isEmpty()) {
            Cue.no(p, Why.DONE);
            return;
        }
        if (!p.getAbilities().instabuild) herb.shrink(1);
        Cue.burst(p.serverLevel(), Cue.hands(p), SoundEvents.GENERIC_EAT, 0.5F, 1.2F, ParticleTypes.COMPOSTER, 6);
    }

    /** Off the Land: raw produce eaten counts as a cooked dish toward variety (the raw tier itself counts for none). */
    private static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack eaten = e.getItem();
        Food food = FoodStacks.food(eaten);
        if (food == null || food.tier() != FoodTier.RAW || !foraged(eaten) || !ExileSkills.has(p, OFF_THE_LAND)) return;
        FoodState state = p.getData(ExileFood.STATE);
        double before = state.varietyHearts();
        if (state.recordEaten(food.id(), FoodTier.COOKED) && state.varietyHearts() > before) {
            Cue.burst(p.serverLevel(), p.position().add(0, 1.6, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6F, 1.4F,
                    ParticleTypes.HEART, 3);
        }
    }

    /** Produce a forager picks: fruit, berries, vegetables. */
    static boolean foraged(ItemStack stack) {
        return stack.is(Tags.Items.FOODS_FRUIT) || stack.is(Tags.Items.FOODS_BERRY) || stack.is(Tags.Items.FOODS_VEGETABLE);
    }
}
