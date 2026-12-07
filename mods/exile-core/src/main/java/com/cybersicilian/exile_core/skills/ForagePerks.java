package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Foraging's perks on food, fire and herbs (#2421):
 * <ul>
 *   <li><b>Tinder</b>: a bow drill catches in the rain as in the dry ({@link #tinder}, asked by {@code BowDrillItem}).</li>
 *   <li><b>Poultice</b>: crouch and use a herb ({@link #HERBS}) to chew it into a poultice on your worst wound: it
 *       dresses it as a bandage does. Nothing to dress, nothing used.</li>
 *   <li><b>Off the Land</b>: a raw fruit, berry or vegetable you eat counts for meal variety as a cooked dish does.</li>
 *   <li><b>Wild Seed</b> ({@link #WILD_SEED}): in Exile Genomics' {@code CropPerks}, where seeds carry genes.</li>
 * </ul>
 */
public final class ForagePerks {
    public static final String TINDER = "foraging.tinder", POULTICE = "foraging.poultice", OFF_THE_LAND = "foraging.off_the_land",
            WILD_SEED = "foraging.wild_seed";
    /** Herbs a Poultice is chewed from: the tea herbs (oxeye daisy, lily of the valley, cornflower, fern). */
    public static final TagKey<Item> HERBS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tea_herbs"));

    private ForagePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ForagePerks::onUse);
        NeoForge.EVENT_BUS.addListener(ForagePerks::onEat);
    }

    /** Tinder: whether rain leaves this player's bow drill alone. */
    public static boolean tinder(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, TINDER);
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
