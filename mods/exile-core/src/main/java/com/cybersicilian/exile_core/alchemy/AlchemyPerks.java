package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Alchemy perks that act on drinking, finishing, and cauldron batches (#2421, #1819).
 * <ul>
 *   <li><b>Grand Alchemist</b>: drinking a flask with another flask in the other hand drinks that one too, a charge
 *       from each.</li>
 *   <li><b>Infusion</b> ({@code alchemy.infusion}): right-click a filled brew onto a food dish in inventory to infuse
 *       its alchemical effects into the meal; eating the dish applies the brew.</li>
 *   <li><b>Mother Liquor</b> ({@code alchemy.mother_liquor}): sneak-use a glass bottle on a brewed cauldron to keep
 *       its dregs ({@link #MOTHER_LIQUOR_KEY}) and start the next batch of the same brew directly.</li>
 *   <li><b>Counter-stir</b> ({@code alchemy.counter_stir}): sneak-use the paddle on a cauldron to stir an
 *       ingredient's queued path backwards.</li>
 *   <li><b>Cask Ageing</b> ({@code alchemy.cask_ageing}): right-click a draught or flask onto a barrel or cask to age
 *       it (+25% lasting) and choose a minor side effect (warmth, steadiness, or briskness).</li>
 *   <li><b>Essences</b> ({@code alchemy.essences}): right-click a glass bottle onto an alchemical ingredient in
 *       inventory to distil a pure essence that moves the cauldron marker in a straight line without side drift.</li>
 * </ul>
 */
public final class AlchemyPerks {
    public static final String GRAND_ALCHEMIST = "alchemy.grand_alchemist";
    public static final String INFUSION = "alchemy.infusion", MOTHER_LIQUOR = "alchemy.mother_liquor";
    public static final String COUNTER_STIR = "alchemy.counter_stir", CASK_AGEING = "alchemy.cask_ageing",
            ESSENCES = "alchemy.essences";
    static final String MOTHER_LIQUOR_KEY = "exile_mother_liquor",
            CASK_AGED_KEY = "exile_cask_aged", CASK_SIDE_KEY = "exile_cask_side",
            ESSENCE_KEY = "exile_essence", ESSENCE_ING_KEY = "exile_essence_ing";
    private static final String[] CASK_SIDES = {"warmth", "steadiness", "briskness"};

    private AlchemyPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(AlchemyPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(AlchemyPerks::onCaskAge);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, BrewItem::impact);
    }

    /** After {@code p} drank the flask in {@code hand}: crouching pairs a charged flask in the other hand with it. */
    static void secondFlask(ServerPlayer p, InteractionHand hand) {
        if (!p.isShiftKeyDown() || !ExileSkills.has(p, GRAND_ALCHEMIST)) return;
        ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(other.getItem() instanceof BrewItem b) || b.kind() != BrewKind.FLASK) return;
        AlchemyComponents.Brew brew = BrewItem.brew(other);
        if (brew == null || brew.sludge() || brew.charges() <= 0) return;
        AlchemyEffects.apply(p, brew, false);
        if (brew.stats().shared()) AlchemyEffects.share(p, brew);
        applyCaskSide(p, other);
        other.set(AlchemyRegistry.BREW.get(), brew.withCharges(brew.charges() - 1));
    }

    /** Applies an infused brew (and any cask-aged side effect) when {@code p} eats a dish carrying {@link AlchemyRegistry#BREW}. */
    public static void onEatInfused(ServerPlayer p, ItemStack eaten) {
        if (eaten.isEmpty() || !eaten.has(AlchemyRegistry.BREW.get())) return;
        AlchemyComponents.Brew brew = eaten.get(AlchemyRegistry.BREW.get());
        if (brew == null) return;
        AlchemyEffects.apply(p, brew, false);
        if (brew.stats().shared()) AlchemyEffects.share(p, brew);
        applyCaskSide(p, eaten);
    }

    /** Whether {@code stack} is a Mother Liquor dregs bottle holding a saved cauldron recipe. */
    public static boolean isMotherLiquor(ItemStack stack) {
        return !stack.isEmpty() && stack.has(AlchemyRegistry.CARD.get())
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(MOTHER_LIQUOR_KEY);
    }

    /** Whether {@code stack} is a distilled Pure Essence bottle ({@link #ESSENCES}). */
    public static boolean isEssence(ItemStack stack) {
        return !stack.isEmpty()
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(ESSENCE_KEY)
                && !essenceIngredient(stack).isEmpty();
    }

    /** The ingredient id distilled into {@code stack}, or empty if not an essence. */
    public static String essenceIngredient(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(ESSENCE_ING_KEY);
    }

    /** Builds a Pure Essence bottle for {@code ingredientId}. */
    public static ItemStack makeEssence(String ingredientId) {
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        bottle.set(DataComponents.ITEM_NAME, Component.translatable("item.exile_core.essence",
                Component.translatable("exile_core.alchemy.ingredient." + ingredientId)));
        CustomData.update(DataComponents.CUSTOM_DATA, bottle, tag -> {
            tag.putBoolean(ESSENCE_KEY, true);
            tag.putString(ESSENCE_ING_KEY, ingredientId);
        });
        return bottle;
    }

    /** The minor side effect chosen when cask-ageing {@code stack}, or empty if unaged. */
    public static String caskSide(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(CASK_SIDE_KEY);
    }

    /** Applies the chosen minor side effect of a cask-aged brew to {@code drinker}. */
    public static void applyCaskSide(LivingEntity drinker, ItemStack stack) {
        String side = caskSide(stack);
        if (side.isEmpty()) return;
        switch (side) {
            case "warmth" -> drinker.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0));
            case "steadiness" -> drinker.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 400, 0));
            case "briskness" -> drinker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 500, 0));
            default -> {}
        }
    }

    /** Cycles to the next cask-ageing minor side effect. */
    static String nextCaskSide(String current) {
        for (int i = 0; i < CASK_SIDES.length; i++) {
            if (CASK_SIDES[i].equals(current)) return CASK_SIDES[(i + 1) % CASK_SIDES.length];
        }
        return CASK_SIDES[0];
    }

    /** Captures a Mother Liquor bottle from a brewed cauldron when sneaking with a glass bottle. */
    static ItemStack captureMotherLiquor(ServerPlayer p, AlchemistCauldronBlockEntity be) {
        if (!NicheActs.real(p) || !ExileSkills.has(p, MOTHER_LIQUOR)) return ItemStack.EMPTY;
        ItemStack card = be.drawDregs();
        if (card.isEmpty() || !card.has(AlchemyRegistry.CARD.get())) return ItemStack.EMPTY;
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        bottle.set(AlchemyRegistry.CARD.get(), card.get(AlchemyRegistry.CARD.get()));
        bottle.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.mother_liquor"));
        CustomData.update(DataComponents.CUSTOM_DATA, bottle, tag -> tag.putBoolean(MOTHER_LIQUOR_KEY, true));
        return bottle;
    }

    /** Cask Ageing: right-click a draught or flask onto a barrel or cask to age it and pick its minor side effect. */
    private static void onCaskAge(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !NicheActs.real(p) || !ExileSkills.has(p, CASK_AGEING)) return;
        Block block = e.getLevel().getBlockState(e.getPos()).getBlock();
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (!block.defaultBlockState().is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN) && !path.contains("cask") && !path.contains("keg")) return;
        ItemStack held = p.getMainHandItem();
        if (!(held.getItem() instanceof BrewItem bi) || bi.kind() == BrewKind.COATING) return;
        AlchemyComponents.Brew brew = BrewItem.brew(held);
        if (brew == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        boolean first = !held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CASK_AGED_KEY);
        String next = nextCaskSide(caskSide(held));
        if (first) {
            held.set(AlchemyRegistry.BREW.get(), new AlchemyComponents.Brew(
                    brew.kind(), brew.map(), brew.effects(), brew.sludge(), brew.masterwork(),
                    brew.finishes(), brew.charges(), brew.maxCharges(), brew.seed(),
                    brew.lasting() * 1.25f, brew.keepsStrength()));
            ExileXp.awardFirst(p, Skill.ALCHEMY, 5.0, "cask:" + brew.map());
        }
        CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> {
            tag.putBoolean(CASK_AGED_KEY, true);
            tag.putString(CASK_SIDE_KEY, next);
        });
        Cue.burst(p.serverLevel(), e.getPos().getCenter().add(0, 0.5, 0),
                first ? SoundEvents.WOOD_PLACE : SoundEvents.AMETHYST_BLOCK_CHIME,
                0.7f, first ? 0.9f : 1.3f, ParticleTypes.WAX_ON, 5);
    }

    /** Finish a single dose directly from the same ledger, tier and quantity path used by bottles. */
    static boolean finishInto(ServerPlayer p, AlchemistCauldronBlockEntity pot, ItemStack target) {
        if (target.isEmpty() || !ExileSkills.has(p, INFUSION) || pot.brewKind() == null
                || pot.brewKind() == BrewKind.FLASK || pot.cauldron() == null) return false;
        var result = pot.cauldron().result().orElse(null);
        if (result == null || result.sludge() || result.effects().isEmpty()) return false;
        boolean food = FoodStacks.food(target) != null && !target.has(AlchemyRegistry.BREW.get());
        if (!food && (!BrewItem.coatable(target) || target.getCount() > 1)) return false;
        var brew = BrewItem.brew(pot.bottle(p));
        if (brew == null) return false;
        var treated = target.copyWithCount(1);
        if (food) {
            var portion = target.copyWithCount(1);
            portion.set(AlchemyRegistry.BREW.get(), brew.withCharges(1));
            if (!p.getAbilities().instabuild) target.shrink(1);
            if (!p.addItem(portion)) p.drop(portion, false);
        } else BrewItem.coat(p, target, brew);
        CauldronWork.issue(pot, "vat_effect", treated);
        ExileXp.awardFirst(p, Skill.ALCHEMY, 4.0, "infusion:" + brew.map());
        return true;
    }

    /** Inventory handwork for Infusion (brew onto food) and Essences (bottle onto ingredient). */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack target = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (target.isEmpty() || carried.isEmpty()) return;

        // 1. Infusion: filled brew vial/flask onto a food item -> infuse the meal
        if (carried.getItem() instanceof BrewItem && FoodStacks.food(target) != null && ExileSkills.has(p, INFUSION)) {
            AlchemyComponents.Brew brew = BrewItem.brew(carried);
            if (brew == null || brew.sludge() || brew.effects().isEmpty()
                    || carried.getItem() instanceof BrewItem item && item.kind() == BrewKind.FLASK && brew.charges() <= 0)
                return;
            e.setCanceled(true);
            if (target.has(AlchemyRegistry.BREW.get())) {
                Cue.no(p, Why.DONE);
                return;
            }
            var meal = target.getCount() > 1 ? target.split(1) : target;
            meal.set(AlchemyRegistry.BREW.get(), brew.withCharges(1));
            String side = caskSide(carried);
            if (!side.isEmpty()) {
                CustomData.update(DataComponents.CUSTOM_DATA, meal, tag -> {
                    tag.putBoolean(CASK_AGED_KEY, true);
                    tag.putString(CASK_SIDE_KEY, side);
                });
            }
            if (!p.getAbilities().instabuild) {
                if (brew.charges() > 1) {
                    carried.set(AlchemyRegistry.BREW.get(), brew.withCharges(brew.charges() - 1));
                } else {
                    carried.shrink(1);
                }
            }
            if (meal != target && !p.addItem(meal)) p.drop(meal, false);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.ALCHEMY, 4.0, "infusion:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.6F, 1.3F);
            return;
        }

        // 2. Essences: plain glass bottle onto an alchemical ingredient -> distil a straight-line Pure Essence
        if (carried.is(Items.GLASS_BOTTLE) && !isEssence(carried) && !isMotherLiquor(carried)
                && FoodStacks.food(target) == null && ExileSkills.has(p, ESSENCES)) {
            AlchemyTables.Ingredient ing = AlchemyTables.ingredientFor(target);
            if (ing == null) return;
            e.setCanceled(true);
            ItemStack essence = makeEssence(ing.rules().id());
            if (!p.getAbilities().instabuild) {
                target.shrink(1);
                carried.shrink(1);
            }
            if (!p.getInventory().add(essence)) p.drop(essence, false);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.ALCHEMY, 6.0, "essence:" + ing.rules().id());
            p.level().playSound(null, p.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.7F, 1.6F);
        }
    }
}
