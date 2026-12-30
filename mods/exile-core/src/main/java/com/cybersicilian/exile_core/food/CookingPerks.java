package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Cuisine;
import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.HuntingPerks;
import java.util.List;
import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.resources.ResourceLocation;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Cooking's perks on the dishes themselves (#2421, #1819):
 * <ul>
 *   <li><b>Big Pot</b>: a cooking pot meal its cook holds the perk for serves four ({@link #bigPot}).</li>
 *   <li><b>Remedy Cook</b>: a dish the holder cooks at the kitchen is a remedy ({@link #REMEDY_KEY}).</li>
 *   <li><b>Banquet</b> shares variety with other diners.</li>
 *   <li><b>Butchery</b> turns one cut of meat into its distinct cooking ingredients.</li>
 *   <li><b>Seasoning</b> binds one portion to a diner.</li>
 *   <li><b>Trail Rations</b> ({@code cooking.trail_rations}): right-click paper onto a perishable meal to wrap it into
 *       non-spoiling rations that keep in any pack.</li>
 *   <li><b>Canner</b> ({@code cooking.canner}): right-click a glass bottle onto a cooked dish to can it permanently,
 *       keeping its table effects (+25% duration).</li>
 *   <li><b>Clamp Storage</b> keeps a pile of roots in outdoor soil or straw.</li>
 *   <li><b>Live Cultures</b> keeps a starter in a reusable jar.</li>
 *   <li><b>Tavern Keeper</b> hosts townsfolk in a tavern.</li>
 *   <li><b>Feastmaker</b> offers diners a choice of table effects.</li>
 * </ul>
 */
public final class CookingPerks {
    public static final String BIG_POT = "cooking.big_pot", REMEDY_COOK = "cooking.remedy_cook", BANQUET = "cooking.banquet";
    public static final String BUTCHERY = "cooking.butchery", SEASONING = "cooking.seasoning",
            TRAIL_RATIONS = "cooking.trail_rations", CANNER = "cooking.canner",
            CLAMP_STORAGE = "cooking.clamp_storage", LIVE_CULTURES = "cooking.live_cultures",
            TAVERN_KEEPER = "cooking.tavern_keeper", FEASTMAKER = "cooking.feastmaker";
    /** Servings a Big Pot meal comes to. */
    static final int SERVES = 4;
    /** Custom-data flags on perk-worked dishes. */
    static final String REMEDY_KEY = "exile_remedy", BUTCHERED_KEY = "exile_butchered",
            SEASONED_KEY = "exile_seasoned", RATIONS_KEY = "exile_rations", CANNED_KEY = "exile_canned",
            CLAMPED_KEY = "exile_clamped", CULTURE_KEY = "exile_live_culture", INOCULATED_KEY = "exile_inoculated";

    private CookingPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CookingPerks::onEat);
        NeoForge.EVENT_BUS.addListener(CookingPerks::onStacked);
        NeoForge.EVENT_BUS.addListener(CookingPerks::forGuest);
        LiveCultures.init();
        NeoForge.EVENT_BUS.addListener(CookingPerks::onFieldClamp);
    }

    /** A pot meal just finished in {@code pot}: its cook's Big Pot brings the {@code made} servings up to four per batch, within the meal slot limit. */
    public static void bigPot(BlockEntity pot, ItemStack mealSlot, int made) {
        ServerPlayer cook = Vessels.cookOf(pot);
        if (cook == null || made <= 0 || mealSlot.isEmpty() || !ExileSkills.has(cook, BIG_POT)) return;
        int extra = Math.min(SERVES - made, mealSlot.getMaxStackSize() - mealSlot.getCount());
        if (extra > 0) mealSlot.grow(extra);
    }

    /** A dish {@code cook} just made at a kitchen: a Remedy Cook's dish is marked a remedy. */
    static void remedy(@Nullable ServerPlayer cook, ItemStack dish) {
        if (cook != null && !dish.isEmpty() && ExileSkills.has(cook, REMEDY_COOK)) {
            CustomData.update(DataComponents.CUSTOM_DATA, dish, tag -> tag.putBoolean(REMEDY_KEY, true));
        }
    }

    /** Whether {@code dish} was seasoned under {@link #SEASONING} for a particular diner. */
    public static boolean seasoned(ItemStack dish) {
        return !dish.isEmpty() && dish.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(SEASONED_KEY);
    }

    /** Whether {@code dish} was canned under {@link #CANNER} (keeps and extends its table effects). */
    public static boolean canned(ItemStack dish) {
        return !dish.isEmpty() && dish.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CANNED_KEY);
    }

    /** Whether {@code roots} were packed in a field clamp under {@link #CLAMP_STORAGE}. */
    public static boolean clamped(ItemStack roots) {
        return !roots.isEmpty() && roots.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CLAMPED_KEY);
    }

    /** Whether {@code jar} holds a Live Culture mother under {@link #LIVE_CULTURES}. */
    public static boolean isLiveCulture(ItemStack jar) {
        return !jar.isEmpty() && jar.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CULTURE_KEY);
    }

    /** Whether {@code dish} was inoculated by a Live Culture mother. */
    public static boolean inoculated(ItemStack dish) {
        return !dish.isEmpty() && dish.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(INOCULATED_KEY);
    }

    /** Extends a table effect's duration by 25% when canned or served by a Tavern Keeper in a tavern. */
    public static Cuisine.TableEffect extendEffect(Cuisine.TableEffect effect, long now, double factor) {
        long extra = Math.round((effect.untilTick() - now) * factor);
        return new Cuisine.TableEffect(effect.effect(), now + Math.max(1L, extra));
    }

    /** Tavern Keeper: eating in a Tavern or Feast Hall settles nearby diners and extends table effects. */
    static boolean inTavern(ServerPlayer p) {
        if (!NicheActs.real(p) || !ExileSkills.has(p, TAVERN_KEEPER)) return false;
        String room = RoomUses.typeAt(p);
        return "tavern".equals(room) || "feast_hall".equals(room);
    }

    /** Clamp Storage: sneak-use root crops on outdoor soil or hay to pack them in a field clamp. */
    private static void onFieldClamp(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p) || !ExileSkills.has(p, CLAMP_STORAGE)) return;
        ItemStack held = p.getMainHandItem();
        if (!isRoot(held)) return;
        BlockState state = e.getLevel().getBlockState(e.getPos());
        if (!state.is(BlockTags.DIRT) && !state.is(Blocks.HAY_BLOCK)) return;
        if (!e.getLevel().canSeeSky(e.getPos().above())) {
            Cue.no(p, e.getPos(), Why.PLACE);
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (clamped(held)) {
            Cue.no(p, e.getPos(), Why.DONE);
            return;
        }
        var name=BuiltInRegistries.ITEM.getKey(held.getItem());
        if (!com.cybersicilian.exile_core.skills.FieldClamp.pack(p,e.getPos(),held)) {
            Cue.no(p,e.getPos(),Why.PLACE);
            return;
        }
        ExileXp.awardFirst(p, Skill.COOKING, 4.0, "clamp:" + name);
        Cue.burst(p.serverLevel(), e.getPos().getCenter().add(0, 0.6, 0), SoundEvents.SHOVEL_FLATTEN,
                0.7f, 1.0f, ParticleTypes.COMPOSTER, 6);
    }

    /** Inventory handwork for Butchery, Seasoning, Trail Rations, Canner and Live Cultures. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p)) return;
        ItemStack target = e.getStackedOnItem();
        ItemStack carried = e.getCarriedItem();
        if (target.isEmpty() || carried.isEmpty()) return;

        if (isKnife(carried) && ExileSkills.has(p,BUTCHERY)) {
            ItemStack result = cuts(target);
            if (!result.isEmpty()) {
                e.setCanceled(true);
                ExileXp.awardFirst(p,Skill.COOKING,3.0,"butchery:"+BuiltInRegistries.ITEM.getKey(target.getItem()));
                boolean bone=target.is(Items.CHICKEN);
                target.shrink(1);
                e.getSlot().setChanged();
                if(carried.isDamageableItem() && !p.getAbilities().instabuild)
                    carried.hurtAndBreak(1,p.serverLevel(),p,item -> {});
                p.getInventory().placeItemBackInInventory(result);
                if(bone)p.getInventory().placeItemBackInInventory(new ItemStack(Items.BONE_MEAL));
                p.playSound(SoundEvents.SHEEP_SHEAR,0.7f,1.2f);
                return;
            }
        }

        if (carried.is(ExileFood.SPICE_MIX.get()) && FoodStacks.food(target)!=null && ExileSkills.has(p,SEASONING)) {
            e.setCanceled(true);
            season(p,p,target,carried);
            e.getSlot().setChanged();
            return;
        }

        boolean bottle = carried.is(Items.GLASS_BOTTLE);
        if ((bottle || carried.is(Items.PAPER)) && !carried.has(DataComponents.CUSTOM_DATA)
                && !carried.has(DataComponents.CUSTOM_NAME) && ExileSkills.has(p, bottle ? CANNER : TRAIL_RATIONS)) {
            var food = FoodStacks.food(target);
            if (food == null || !food.tier().isDish()) return;
            long day = FoodStacks.today(p.level());
            if (!packable(target, food, day, bottle)) return;
            e.setCanceled(true);
            ItemStack portion = target.split(bottle ? 1 : Math.min(4, target.getCount()));
            pack(portion, day, bottle);
            carried.consume(1, p);
            e.getSlot().setChanged();
            ExileXp.awardFirst(p, Skill.COOKING, bottle ? 5.0 : 3.0,
                    (bottle ? "canner:" : "rations:") + BuiltInRegistries.ITEM.getKey(portion.getItem()));
            p.getInventory().placeItemBackInInventory(portion);
            p.level().playSound(null, p.blockPosition(), bottle ? SoundEvents.BOTTLE_FILL : SoundEvents.BOOK_PAGE_TURN,
                    SoundSource.PLAYERS, 0.8F, bottle ? 1.1F : 0.9F);
            return;
        }

        if (carried.is(PotteryRegistry.STORAGE_JAR_ITEM.get()) && ExileSkills.has(p,LIVE_CULTURES)
                && LiveCultures.prepare(p,carried,target)) {
            e.setCanceled(true);
            e.getSlot().setChanged();
        }
    }

    static boolean packed(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && (data.contains(RATIONS_KEY) || data.contains(CANNED_KEY));
    }

    static boolean packable(ItemStack stack, Food food, long day, boolean bottle) {
        return food.tier().isDish() && (bottle || food.tier() != FoodTier.COMPLEX)
                && !packed(stack) && FoodStacks.shelf(stack, food).rots()
                && FoodStacks.stage(stack, day).ordinal() <= Spoilage.Stage.GOOD.ordinal();
    }

    /** Preserve the maker's grade, skill and effects. A bottle also extends table effects when eaten. */
    static void pack(ItemStack portion, long day, boolean bottle) {
        var stamp = portion.get(ExileFood.STAMP.get());
        CustomData.update(DataComponents.CUSTOM_DATA, portion, tag -> tag.putBoolean(bottle ? CANNED_KEY : RATIONS_KEY, true));
        portion.set(ExileFood.STAMP.get(), stamp == null ? FoodStamp.of(day, 0, 0, Spoilage.Shelf.NEVER)
                : stamp.withShelf(Spoilage.Shelf.NEVER));
    }

    static boolean isRoot(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return switch (path) {
            case "carrot","potato","sweet_potato","beetroot","onion","turnip","parsnip",
                    "radish","garlic","ginger","ginger_root","yam","cassava","rutabaga" -> true;
            default -> false;
        };
    }

    static boolean isKnife(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(HuntingPerks.KNIVES)
                || BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("knife"));
    }

    // Match the butcher's board yields. A finished cut is never itself an input.
    static ItemStack cuts(ItemStack raw) {
        if(raw.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(BUTCHERED_KEY))return ItemStack.EMPTY;
        String id=raw.is(Items.CHICKEN)?"chicken_cuts":raw.is(Items.BEEF)?"minced_beef":
                raw.is(Items.PORKCHOP)?"bacon":raw.is(Items.MUTTON)?"mutton_chops":null;
        if(id==null)return ItemStack.EMPTY;
        var result=BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("farmersdelight",id))
                .map(i->new ItemStack(i,2)).orElse(ItemStack.EMPTY);
        if(result.isEmpty())return result;
        var old=raw.get(ExileFood.STAMP.get());
        if(old!=null)result.set(ExileFood.STAMP.get(),old.withShelf(FoodStacks.shelf(result,FoodStacks.food(result))));
        var taken=List.of(raw.copyWithCount(1));
        GrownWhere.carry(result,taken);
        com.cybersicilian.exile_core.contamination.LandContamination.carryFrom(result,taken);
        return result;
    }

    /** Split the original drops without rerolling the kill or discarding its pelt. */
    public static void dress(java.util.List<ItemStack> rolls) {
        var parts=new java.util.ArrayList<ItemStack>();
        for(var raw:rolls) {
            var portion=cuts(raw);
            if(portion.isEmpty()){parts.add(raw);continue;}
            int n=raw.getCount()*portion.getCount();
            while(n>0) {
                int amount=Math.min(n,portion.getMaxStackSize());
                parts.add(portion.copyWithCount(amount));
                n-=amount;
            }
            if(raw.is(Items.CHICKEN))parts.add(new ItemStack(Items.BONE_MEAL,raw.getCount()));
        }
        rolls.clear();
        rolls.addAll(parts);
    }

    private static void forGuest(PlayerInteractEvent.EntityInteract e) {
        if(e.getHand()!=InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer cook)
                || !(e.getTarget() instanceof ServerPlayer guest) || !cook.isShiftKeyDown() || !NicheActs.real(cook)
                || !cook.getOffhandItem().is(ExileFood.SPICE_MIX.get()) || FoodStacks.food(cook.getMainHandItem())==null
                || !ExileSkills.has(cook,SEASONING))return;
        season(cook,guest,cook.getMainHandItem(),cook.getOffhandItem());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void season(ServerPlayer cook,ServerPlayer guest,ItemStack food,ItemStack spice) {
        if(seasoned(food)){Cue.no(cook,Why.DONE);return;}
        var serving=food.split(1);
        serving.set(ExileFood.SPICED.get(),Unit.INSTANCE);
        CustomData.update(DataComponents.CUSTOM_DATA,serving,t->t.putUUID(SEASONED_KEY,Characters.id(guest)));
        if(!cook.getAbilities().instabuild)spice.shrink(1);
        ExileXp.awardFirst(cook,Skill.COOKING,4.0,"seasoning:"+BuiltInRegistries.ITEM.getKey(serving.getItem()));
        cook.getInventory().placeItemBackInInventory(serving);
        cook.level().playSound(null,cook.blockPosition(),SoundEvents.SAND_PLACE,SoundSource.PLAYERS,.6f,1.4f);
    }

    static boolean suits(ItemStack meal,ServerPlayer diner) {
        if(!seasoned(meal))return false;
        var data=meal.get(DataComponents.CUSTOM_DATA).copyTag();
        return data.hasUUID(SEASONED_KEY)?data.getUUID(SEASONED_KEY).equals(Characters.id(diner)):data.getBoolean(SEASONED_KEY);
    }

    private static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack eaten = e.getItem();
        Food food = FoodStacks.food(eaten);
        if (food == null) return;
        if (eaten.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(REMEDY_KEY)) mend(p);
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
}
