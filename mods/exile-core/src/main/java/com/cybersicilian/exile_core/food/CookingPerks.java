package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.HuntingPerks;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * Cooking's perks on the dishes themselves (#2421, #1819):
 * <ul>
 *   <li><b>Big Pot</b>: a cooking pot meal its cook holds the perk for serves four ({@link #bigPot}).</li>
 *   <li><b>Remedy Cook</b>: a dish the holder cooks at the kitchen is a remedy ({@link #REMEDY_KEY}).</li>
 *   <li><b>Banquet</b>: a dish the holder eats counts as variety for every player eating within {@link #TABLE} blocks.</li>
 *   <li><b>Butchery</b> ({@code cooking.butchery}): right-click a knife onto raw meat in inventory to trim it into
 *       two higher-grade cuts.</li>
 *   <li><b>Seasoning</b> ({@code cooking.seasoning}): right-click spice mix onto a dish in inventory so any diner
 *       relishes it regardless of palate.</li>
 *   <li><b>Trail Rations</b> ({@code cooking.trail_rations}): right-click paper onto a perishable meal to wrap it into
 *       non-spoiling rations that keep in any pack.</li>
 *   <li><b>Canner</b> ({@code cooking.canner}): right-click a glass bottle onto a cooked dish to can it permanently,
 *       keeping its table effects (+25% duration).</li>
 *   <li><b>Tavern Keeper</b> ({@code cooking.tavern_keeper}): eating in a Tavern or Feast Hall restores stamina and
 *       extends table effects for you and nearby diners.</li>
 *   <li><b>Feastmaker</b> ({@code cooking.feastmaker}): a dish's table effects are shared with every player within
 *       {@link #TABLE} blocks.</li>
 * </ul>
 */
public final class CookingPerks {
    public static final String BIG_POT = "cooking.big_pot", REMEDY_COOK = "cooking.remedy_cook", BANQUET = "cooking.banquet";
    public static final String BUTCHERY = "cooking.butchery", SEASONING = "cooking.seasoning",
            TRAIL_RATIONS = "cooking.trail_rations", CANNER = "cooking.canner",
            TAVERN_KEEPER = "cooking.tavern_keeper", FEASTMAKER = "cooking.feastmaker";
    /** Servings a Big Pot meal comes to. */
    static final int SERVES = 4;
    /** Blocks around a Banquet/Feastmaker host that count as their table. */
    static final double TABLE = 6;
    /** Custom-data flags on perk-worked dishes. */
    static final String REMEDY_KEY = "exile_remedy", BUTCHERED_KEY = "exile_butchered",
            SEASONED_KEY = "exile_seasoned", RATIONS_KEY = "exile_rations", CANNED_KEY = "exile_canned";

    private CookingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CookingPerks::onEat);
        NeoForge.EVENT_BUS.addListener(CookingPerks::onStacked);
    }

    /** A pot meal just finished in {@code pot}: its cook's Big Pot brings the {@code made} servings up to four each. */
    public static void bigPot(BlockEntity pot, ItemStack mealSlot, int made) {
        ServerPlayer cook = Vessels.cookOf(pot);
        if (cook == null || made <= 0 || mealSlot.isEmpty() || !ExileSkills.has(cook, BIG_POT)) return;
        int extra = Math.min(made * (SERVES - 1), mealSlot.getMaxStackSize() - mealSlot.getCount());
        if (extra > 0) mealSlot.grow(extra);
    }

    /** A dish {@code cook} just made at a kitchen: a Remedy Cook's dish is marked a remedy. */
    static void remedy(@Nullable ServerPlayer cook, ItemStack dish) {
        if (cook != null && !dish.isEmpty() && ExileSkills.has(cook, REMEDY_COOK)) {
            CustomData.update(DataComponents.CUSTOM_DATA, dish, tag -> tag.putBoolean(REMEDY_KEY, true));
        }
    }

    /** Whether {@code dish} was seasoned under {@link #SEASONING} to suit any diner's palate. */
    public static boolean seasoned(ItemStack dish) {
        return !dish.isEmpty() && dish.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(SEASONED_KEY);
    }

    /** Whether {@code dish} was canned under {@link #CANNER} (keeps and extends its table effects). */
    public static boolean canned(ItemStack dish) {
        return !dish.isEmpty() && dish.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CANNED_KEY);
    }

    /** Extends a table effect's duration by 25% when canned or served by a Tavern Keeper in a tavern. */
    public static Cuisine.TableEffect extendEffect(Cuisine.TableEffect effect, long now, double factor) {
        long extra = Math.round((effect.untilTick() - now) * factor);
        return new Cuisine.TableEffect(effect.effect(), now + Math.max(1L, extra));
    }

    /** Feastmaker: shares a dish's table effects with every player eating beside {@code host}. */
    static void shareFeast(ServerPlayer host, List<Cuisine.TableEffect> effects, long now) {
        if (effects.isEmpty() || !NicheActs.real(host) || !ExileSkills.has(host, FEASTMAKER)) return;
        for (ServerPlayer guest : host.serverLevel().getEntitiesOfClass(ServerPlayer.class, host.getBoundingBox().inflate(TABLE),
                g -> g != host && g.isAlive() && !g.isSpectator())) {
            FoodState state = guest.getData(ExileFood.STATE);
            for (Cuisine.TableEffect effect : effects) {
                state.addTableEffect(RoomUses.dine(guest, effect, now));
            }
            Cue.burst(guest.serverLevel(), guest.position().add(0, 1.3, 0), SoundEvents.AMETHYST_BLOCK_CHIME,
                    0.45f, 1.15f, ParticleTypes.WAX_ON, 4);
        }
    }

    /** Tavern Keeper: eating in a Tavern or Feast Hall settles nearby diners and extends table effects. */
    static boolean inTavern(ServerPlayer p) {
        if (!NicheActs.real(p) || !ExileSkills.has(p, TAVERN_KEEPER)) return false;
        String room = RoomUses.typeAt(p);
        return "tavern".equals(room) || "feast_hall".equals(room);
    }

    /** Inventory handwork for Butchery, Seasoning, Trail Rations, and Canner (right-click carrier onto food). */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack target = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (target.isEmpty() || carried.isEmpty()) return;

        // 1. Butchery: knife onto raw meat -> trim 1 carcass into 2 higher-grade cuts
        if (isKnife(carried) && isRawMeat(target) && ExileSkills.has(p, BUTCHERY)) {
            e.setCanceled(true);
            if (target.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(BUTCHERED_KEY)
                    || target.getCount() >= target.getMaxStackSize()) {
                Cue.no(p, Why.DONE);
                return;
            }
            target.grow(1);
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(BUTCHERED_KEY, true));
            FoodStamp s = target.get(ExileFood.STAMP.get());
            if (s != null) {
                target.set(ExileFood.STAMP.get(), new FoodStamp(s.batchDay(), s.grade() + 1, s.cookLevel(),
                        s.freshDays(), s.rotDays(), s.rots()));
            }
            if (carried.isDamageableItem() && !p.getAbilities().instabuild) {
                carried.setDamageValue(carried.getDamageValue() + 1);
                if (carried.getDamageValue() >= carried.getMaxDamage()) carried.shrink(1);
            }
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.COOKING, 3.0, "butchery:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.7F, 1.2F);
            return;
        }

        // 2. Seasoning: spice mix onto any food dish -> seasoned for any diner's palate
        if (carried.is(ExileFood.SPICE_MIX.get()) && FoodStacks.food(target) != null && ExileSkills.has(p, SEASONING)) {
            e.setCanceled(true);
            if (seasoned(target)) {
                Cue.no(p, Why.DONE);
                return;
            }
            target.set(ExileFood.SPICED.get(), Unit.INSTANCE);
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(SEASONED_KEY, true));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.COOKING, 4.0, "seasoning:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 0.6F, 1.4F);
            return;
        }

        // 3. Trail Rations: paper onto perishable food -> pack into non-rotting rations
        if (carried.is(Items.PAPER) && FoodStacks.food(target) != null && ExileSkills.has(p, TRAIL_RATIONS)) {
            FoodStamp s = target.get(ExileFood.STAMP.get());
            if (s != null && !s.rots()) return;
            e.setCanceled(true);
            long today = FoodStacks.today(p.level());
            FoodStamp next = s == null
                    ? new FoodStamp(today, 0, 0, 999f, 999f, false)
                    : new FoodStamp(today, s.grade(), s.cookLevel(), s.freshDays(), s.rotDays(), false);
            target.set(ExileFood.STAMP.get(), next);
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(RATIONS_KEY, true));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.COOKING, 3.0, "rations:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.9F);
            return;
        }

        // 4. Canner: glass bottle onto cooked dish -> seal permanently keeping table effects
        if (carried.is(Items.GLASS_BOTTLE) && FoodStacks.food(target) != null && ExileSkills.has(p, CANNER)) {
            e.setCanceled(true);
            if (canned(target)) {
                Cue.no(p, Why.DONE);
                return;
            }
            long today = FoodStacks.today(p.level());
            FoodStamp s = target.get(ExileFood.STAMP.get());
            FoodStamp next = s == null
                    ? new FoodStamp(today, 1, 65, 999f, 999f, false)
                    : new FoodStamp(today, s.grade(), Math.max(s.cookLevel(), 65), s.freshDays(), s.rotDays(), false);
            target.set(ExileFood.STAMP.get(), next);
            CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> tag.putBoolean(CANNED_KEY, true));
            if (!p.getAbilities().instabuild) carried.shrink(1);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.COOKING, 5.0, "canner:" + BuiltInRegistries.ITEM.getKey(target.getItem()));
            p.level().playSound(null, p.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8F, 1.1F);
        }
    }

    static boolean isKnife(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(HuntingPerks.KNIVES)
                || BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("knife"));
    }

    static boolean isRawMeat(ItemStack stack) {
        if (stack.isEmpty() || FoodStacks.food(stack) == null) return false;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("beef") || path.contains("pork") || path.contains("mutton")
                || path.contains("chicken") || path.contains("rabbit") || path.contains("venison")
                || path.contains("meat") || path.startsWith("raw_");
    }

    private static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack eaten = e.getItem();
        Food food = FoodStacks.food(eaten);
        if (food == null) return;
        if (eaten.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(REMEDY_KEY)) mend(p);
        if (ExileSkills.has(p, BANQUET)) share(p, food);
        if (inTavern(p)) {
            p.getFoodData().setExhaustion(0.0F);
            for (ServerPlayer guest : p.serverLevel().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(8.0),
                    g -> g != p && g.isAlive() && !g.isSpectator())) {
                guest.getFoodData().setExhaustion(0.0F);
            }
        }
    }

    /** A remedy dish: splint, settle, warm, and cure an infected wound (the medicinal dish, #80). */
    static void mend(ServerPlayer p) {
        ExileBody.treatNeediest(p, Treatments.Treatment.SPLINT);
        ExileBody.cure(p, Sickness.Cure.MEDICINAL_DISH);
        p.removeEffect(MobEffects.CONFUSION);
        p.removeEffect(MobEffects.HUNGER);
        p.setTicksFrozen(0);
        p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.6, p.getZ(), 2, 0.3, 0.2, 0.3, 0);
    }

    /** The host's dish counts as eaten, for variety, by everyone at the table. */
    private static void share(ServerPlayer host, Food food) {
        for (ServerPlayer guest : host.serverLevel().getEntitiesOfClass(ServerPlayer.class, host.getBoundingBox().inflate(TABLE),
                g -> g != host && g.isAlive() && !g.isSpectator())) {
            if (guest.getData(ExileFood.STATE).recordEaten(food.id(), food.tier())) {
                guest.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, guest.getX(), guest.getY() + 1.6, guest.getZ(),
                        3, 0.3, 0.2, 0.3, 0);
            }
        }
    }
}
