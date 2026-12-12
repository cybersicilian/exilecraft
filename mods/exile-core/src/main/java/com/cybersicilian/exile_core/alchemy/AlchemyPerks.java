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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;

/**
 * Alchemy perks that act on drinking, finishing, and cauldron batches (#2421, #1819).
 * <ul>
 *   <li><b>Grand Alchemist</b>: drinking a flask with another flask in the other hand drinks that one too, a charge
 *       from each.</li>
 *   <li><b>Infusion</b> ({@code alchemy.infusion}): right-click a filled brew onto a food dish in inventory to infuse
 *       its alchemical effects into the meal; eating the dish applies the brew.</li>
 *   <li><b>Mother Liquor</b> ({@code alchemy.mother_liquor}): sneak-use a glass bottle on a brewed cauldron to keep
 *       its dregs ({@link #MOTHER_LIQUOR_KEY}) and start the next batch of the same brew directly.</li>
 * </ul>
 */
public final class AlchemyPerks {
    public static final String GRAND_ALCHEMIST = "alchemy.grand_alchemist";
    public static final String INFUSION = "alchemy.infusion", MOTHER_LIQUOR = "alchemy.mother_liquor";
    static final String MOTHER_LIQUOR_KEY = "exile_mother_liquor";

    private AlchemyPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(AlchemyPerks::onInfuseFood);
    }

    /** After {@code p} drank the flask in {@code hand}: a charged flask in the other hand goes down with it. */
    static void secondFlask(ServerPlayer p, InteractionHand hand) {
        if (!ExileSkills.has(p, GRAND_ALCHEMIST)) return;
        ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(other.getItem() instanceof BrewItem b) || b.kind() != BrewKind.FLASK) return;
        AlchemyComponents.Brew brew = BrewItem.brew(other);
        if (brew == null || brew.charges() <= 0) return;
        AlchemyEffects.apply(p, brew, false);
        if (brew.stats().shared()) AlchemyEffects.share(p, brew);
        other.set(AlchemyRegistry.BREW.get(), brew.withCharges(brew.charges() - 1));
    }

    /** Applies an infused brew when {@code p} eats a dish carrying {@link AlchemyRegistry#BREW}. */
    public static void onEatInfused(ServerPlayer p, ItemStack eaten) {
        if (eaten.isEmpty() || !eaten.has(AlchemyRegistry.BREW.get())) return;
        AlchemyComponents.Brew brew = eaten.get(AlchemyRegistry.BREW.get());
        if (brew == null) return;
        AlchemyEffects.apply(p, brew, false);
        if (brew.stats().shared()) AlchemyEffects.share(p, brew);
    }

    /** Whether {@code stack} is a Mother Liquor dregs bottle holding a saved cauldron recipe. */
    public static boolean isMotherLiquor(ItemStack stack) {
        return !stack.isEmpty() && stack.has(AlchemyRegistry.CARD.get())
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(MOTHER_LIQUOR_KEY);
    }

    /** Captures a Mother Liquor bottle from a brewed cauldron when sneaking with a glass bottle. */
    static ItemStack captureMotherLiquor(ServerPlayer p, AlchemistCauldronBlockEntity be) {
        if (!NicheActs.real(p) || !ExileSkills.has(p, MOTHER_LIQUOR)) return ItemStack.EMPTY;
        ItemStack card = be.writeCard();
        if (card.isEmpty() || !card.has(AlchemyRegistry.CARD.get())) return ItemStack.EMPTY;
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        bottle.set(AlchemyRegistry.CARD.get(), card.get(AlchemyRegistry.CARD.get()));
        bottle.set(DataComponents.ITEM_NAME, Component.translatable("item.exile_core.mother_liquor"));
        CustomData.update(DataComponents.CUSTOM_DATA, bottle, tag -> tag.putBoolean(MOTHER_LIQUOR_KEY, true));
        return bottle;
    }

    /** Infusion: right-click a filled brew vial/flask onto a food item in inventory to infuse the meal. */
    private static void onInfuseFood(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack dish = e.getStackedOnItem();
        ItemStack vial = e.getCarriedItem();
        if (!(vial.getItem() instanceof BrewItem) || FoodStacks.food(dish) == null || !ExileSkills.has(p, INFUSION)) return;
        AlchemyComponents.Brew brew = BrewItem.brew(vial);
        if (brew == null || brew.charges() <= 0) return;
        e.setCanceled(true);
        if (dish.has(AlchemyRegistry.BREW.get())) {
            Cue.no(p, Why.DONE);
            return;
        }
        dish.set(AlchemyRegistry.BREW.get(), brew.withCharges(1));
        if (!p.getAbilities().instabuild) {
            if (brew.charges() > 1) {
                vial.set(AlchemyRegistry.BREW.get(), brew.withCharges(brew.charges() - 1));
            } else {
                vial.shrink(1);
            }
        }
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.ALCHEMY, 4.0, "infusion:" + BuiltInRegistries.ITEM.getKey(dish.getItem()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.6F, 1.3F);
    }
}
