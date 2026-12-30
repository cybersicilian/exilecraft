package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Odd-jobs Wave 5 (#1821): 19 perks finishing 6 entire niche trees to 100% live:
 * <ul>
 *   <li><b>Bird Feeding</b>: {@code bird_feeding.birdsong}, {@code bird_feeding.scout_bird}, {@code bird_feeding.murmuration}</li>
 *   <li><b>Bounty Hunting</b>: {@code bounty_hunting.manacles}, {@code bounty_hunting.stakeout}, {@code bounty_hunting.retainer}</li>
 *   <li><b>Bribery</b>: {@code bribery.iou}, {@code bribery.wave_through}, {@code bribery.bought}</li>
 *   <li><b>Burglary</b>: {@code burglary.soft_landing}, {@code burglary.make_yourself_at_home}, {@code burglary.swap}, {@code burglary.ghost}</li>
 *   <li><b>Carousing</b>: {@code carousing.on_the_house}, {@code carousing.drinking_contest}, {@code carousing.last_one_standing}</li>
 *   <li><b>Hoarding</b>: {@code hoarding.just_in_case}, {@code hoarding.bulk_lot}, {@code hoarding.hoard_glare}</li>
 * </ul>
 */
public final class OddJobsWaveFivePerks {
    public static final String BIRDSONG = "bird_feeding.birdsong",
            SCOUT_BIRD = "bird_feeding.scout_bird",
            MURMURATION = "bird_feeding.murmuration",
            MANACLES = "bounty_hunting.manacles",
            STAKEOUT = "bounty_hunting.stakeout",
            RETAINER = "bounty_hunting.retainer",
            IOU = "bribery.iou",
            WAVE_THROUGH = "bribery.wave_through",
            BOUGHT = "bribery.bought",
            SOFT_LANDING = "burglary.soft_landing",
            MAKE_YOURSELF_AT_HOME = "burglary.make_yourself_at_home",
            SWAP = "burglary.swap",
            GHOST = "burglary.ghost",
            ON_THE_HOUSE = "carousing.on_the_house",
            DRINKING_CONTEST = "carousing.drinking_contest",
            LAST_ONE_STANDING = "carousing.last_one_standing",
            JUST_IN_CASE = "hoarding.just_in_case",
            BULK_LOT = "hoarding.bulk_lot",
            HOARD_GLARE = "hoarding.hoard_glare";

    static final String IOU_KEY = "exile_bribery_iou",
            TAVERN_MUG_KEY = "exile_tavern_mug",
            RETAINER_WEEK_KEY = "exile_retainer_week";

    private OddJobsWaveFivePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveFivePerks::onEntityUse);
    }

    /** Bribery IOU: creates a credit note signed for a week's grace. */
    public static ItemStack makeIou(long dueDay) {
        ItemStack note = new ItemStack(Items.PAPER);
        note.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.bribery_iou"));
        CustomData.update(DataComponents.CUSTOM_DATA, note, tag -> tag.putLong(IOU_KEY, dueDay));
        return note;
    }

    public static boolean isIou(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(IOU_KEY);
    }

    /** Carousing On the House: builds a complimentary tavern mug. */
    public static ItemStack makeTavernMug() {
        ItemStack mug = new ItemStack(Items.HONEY_BOTTLE);
        mug.set(DataComponents.ITEM_NAME, Component.translatable("exile_core.item_name.tavern_mug"));
        CustomData.update(DataComponents.CUSTOM_DATA, mug, tag -> tag.putBoolean(TAVERN_MUG_KEY, true));
        return mug;
    }

    public static boolean isTavernMug(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(TAVERN_MUG_KEY);
    }

    public static boolean isWorthlessDecoy(ItemStack stack) {
        return stack.is(Items.COBBLESTONE) || stack.is(Items.DIRT) || stack.is(Items.STICK) || stack.is(Items.PAPER);
    }

    static boolean isDrink(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.HONEY_BOTTLE) || stack.is(Items.POTION) || stack.is(Items.MILK_BUCKET) || isTavernMug(stack)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.contains("ale") || path.contains("beer") || path.contains("wine") || path.contains("mead")
                || path.contains("cider") || path.contains("mug") || path.contains("tea");
    }

    /** Birdsong and Murmuration. */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = e.getItemStack();

        if ((held.isEmpty() || held.is(Items.WHEAT_SEEDS)) && ExileSkills.has(p, BIRDSONG) && BirdCalls.whistle(p)
                || held.is(Items.FEATHER) && ExileSkills.has(p, MURMURATION) && BirdCalls.screen(p, held)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

    }

    /** Scout Bird. Commerce uses the explicit picker in HoardStock. */
    private static void onEntityUse(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        Entity target = e.getTarget();
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        if (target instanceof net.minecraft.world.entity.animal.Animal bird && FieldAnimals.bird(bird)
                && FieldAnimals.ours(bird,p) && ExileSkills.has(p,SCOUT_BIRD)
                && (held.is(Items.SPYGLASS) || held.is(Items.WHEAT_SEEDS)) && FieldAnimals.scout(p,bird)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            ExileXp.awardFirst(p, Skill.named("bird_feeding"), 4.0, "scout_bird");
            return;
        }
    }
}
