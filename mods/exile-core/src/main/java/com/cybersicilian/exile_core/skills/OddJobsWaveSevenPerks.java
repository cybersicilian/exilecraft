package com.cybersicilian.exile_core.skills;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * Odd-jobs Wave 7 (#1821): 35 perks finishing 8 entire niche trees to 100% live:
 * <ul>
 *   <li><b>Forgery (5)</b>: {@code aged_ink}, {@code copyist}, {@code trade_writ}, {@code pin_it_on_them}, {@code masterwork}</li>
 *   <li><b>Freeloading (5)</b>: {@code seconds}, {@code doggy_bag}, {@code dine_and_dash}, {@code sob_story}, {@code guilt_trip}</li>
 *   <li><b>Gardening (4)</b>: {@code deadhead}, {@code trellis}, {@code hedge_maze}, {@code evergreen}</li>
 *   <li><b>Getting Lost (4)</b>: {@code bushwhack}, {@code asking_for_directions}, {@code lucky_find}, {@code feral}</li>
 *   <li><b>Gift Giving (4)</b>: {@code gift_horse}, {@code care_package}, {@code ribbon}, {@code keepsake}</li>
 *   <li><b>Highway Robbery (5)</b>: {@code lie_in_wait}, {@code spook_the_horses}, {@code toll_collector}, {@code over_the_hedge}, {@code legend_of_the_road}</li>
 *   <li><b>Hitchhiking (4)</b>: {@code backseat}, {@code lookout}, {@code are_we_there_yet}, {@code roof_rider}</li>
 *   <li><b>Hosting (4)</b>: {@code welcome_mat}, {@code dinner_party}, {@code next_day_stew}, {@code regulars}</li>
 * </ul>
 */
public final class OddJobsWaveSevenPerks {
    // Forgery
    public static final String AGED_INK = "forgery.aged_ink",
            COPYIST = "forgery.copyist",
            TRADE_WRIT = "forgery.trade_writ",
            PIN_IT_ON_THEM = "forgery.pin_it_on_them",
            MASTERWORK = "forgery.masterwork";
    // Freeloading
    public static final String SECONDS = "freeloading.seconds",
            DOGGY_BAG = "freeloading.doggy_bag",
            DINE_AND_DASH = "freeloading.dine_and_dash",
            SOB_STORY = "freeloading.sob_story",
            GUILT_TRIP = "freeloading.guilt_trip";
    // Gardening
    public static final String DEADHEAD = "gardening.deadhead",
            TRELLIS = "gardening.trellis",
            HEDGE_MAZE = "gardening.hedge_maze",
            EVERGREEN = "gardening.evergreen";
    // Getting Lost
    public static final String BUSHWHACK = "getting_lost.bushwhack",
            ASKING_FOR_DIRECTIONS = "getting_lost.asking_for_directions",
            LUCKY_FIND = "getting_lost.lucky_find",
            FERAL = "getting_lost.feral";
    // Gift Giving
    public static final String GIFT_HORSE = "gift_giving.gift_horse",
            CARE_PACKAGE = "gift_giving.care_package",
            RIBBON = "gift_giving.ribbon",
            KEEPSAKE = "gift_giving.keepsake";
    // Highway Robbery
    public static final String LIE_IN_WAIT = "highway_robbery.lie_in_wait",
            SPOOK_THE_HORSES = "highway_robbery.spook_the_horses",
            TOLL_COLLECTOR = "highway_robbery.toll_collector",
            OVER_THE_HEDGE = "highway_robbery.over_the_hedge",
            LEGEND_OF_THE_ROAD = "highway_robbery.legend_of_the_road";
    // Hitchhiking
    public static final String BACKSEAT = "hitchhiking.backseat",
            LOOKOUT = "hitchhiking.lookout",
            ARE_WE_THERE_YET = "hitchhiking.are_we_there_yet",
            ROOF_RIDER = "hitchhiking.roof_rider";
    // Hosting
    public static final String WELCOME_MAT = "hosting.welcome_mat",
            DINNER_PARTY = "hosting.dinner_party",
            NEXT_DAY_STEW = "hosting.next_day_stew",
            REGULARS = "hosting.regulars";

    public static final String FORGED_KEY = "exile_forged_paper",
            FORGED_GRADE_KEY = "exile_forged_masterwork",
            WRIT_KEY = "exile_forged_trade_writ";

    private OddJobsWaveSevenPerks() {}

    public static void init() {
        OffMap.init();
    }

    /** Forgery: stamps a forged document as aged/masterwork/trade writ. */
    public static void forgePaper(ItemStack stack, boolean masterwork, boolean tradeWrit) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean(FORGED_KEY, true);
            if (masterwork) tag.putBoolean(FORGED_GRADE_KEY, true);
            if (tradeWrit) tag.putBoolean(WRIT_KEY, true);
        });
    }

    public static boolean isForged(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(FORGED_KEY);
    }
}
