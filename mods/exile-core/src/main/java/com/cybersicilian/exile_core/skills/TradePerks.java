package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.PriceSlip;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.shop.ShopValues;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Trade's perks (#2421, #1818):
 * <ul>
 *   <li><b>Warm Greeting</b>: a townsperson you have never dealt with starts one regard level warmer toward you
 *       (neutral strangers start friendly), while you are awake in the world ({@link #greeting}).</li>
 *   <li><b>Beloved</b>: no townsperson refuses you for how they feel about you (the liking gates); a shop short of
 *       stock or an errand still undone is another matter.</li>
 *   <li><b>Persuade</b>: once a day, any refusal is talked into a yes; that townsperson serves you until the next
 *       day.</li>
 *   <li><b>Sharp Eye</b>: every item tooltip shows a fair price in copper (from carried price slips or base
 *       appraisal).</li>
 *   <li><b>Barter</b>: trading goods for goods over the counter without coin gives a {@value #BARTER_BONUS_PCT}%
 *       credit bonus.</li>
 *   <li><b>Hard Bargain</b>: a second haggle pass when opening a merchant deal ({@value #HARD_BARGAIN_OFF} extra off
 *       each offer).</li>
 *   <li><b>Fence</b>: sell broken and salvaged gear over any merchant's counter for salvage copper.</li>
 *   <li><b>Master Trader</b>: any merchant buys any unmarked kind of goods at a universal fair price.</li>
 * </ul>
 */
public final class TradePerks {
    public static final String BELOVED = "trade.beloved", PERSUADE = "trade.persuade", WARM_GREETING = "trade.warm_greeting";
    public static final String SHARP_EYE = "trade.sharp_eye", BARTER = "trade.barter", HARD_BARGAIN = "trade.hard_bargain",
            FENCE = "trade.fence", MASTER_TRADER = "trade.master_trader";
    static final long DAY = 24000;
    /** Extra discount from Hard Bargain's second haggle pass. */
    public static final double HARD_BARGAIN_OFF = 0.10;
    /** Credit bonus (%) when Barter covers a purchase with goods on the counter. */
    public static final int BARTER_BONUS_PCT = 15;
    private static final String PERSUADED = "exile_persuaded";

    private TradePerks() {}

    /** Registers client-side Sharp Eye fair-price tooltip. */
    public static void init() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(TradePerks::onTooltip);
        }
    }

    /**
     * Whether a refusal from townsperson {@code person} is set aside for {@code p}. {@code liking} is true when the refusal
     * is about how they feel about the player.
     */
    public static boolean waives(ServerPlayer p, UUID person, boolean liking) {
        if (!NicheActs.real(p)) return false;
        if (liking && ExileSkills.has(p, BELOVED)) return true;
        if (!ExileSkills.has(p, PERSUADE)) return false;
        CompoundTag root = p.getPersistentData();
        CompoundTag talked = root.getCompound(PERSUADED);
        long now = p.level().getGameTime();
        String key = person.toString();
        if (talked.contains(key) && now < talked.getLong(key)) return true;
        if (!NicheActs.rationed(p, "persuade", (int) DAY)) return false;
        talked.putLong(key, now + DAY);
        root.put(PERSUADED, talked);
        return true;
    }

    /**
     * Warm Greeting: a first impression {@code felt} (from prejudice and kinship) raised to the next regard level's floor
     * when {@code character} is awake and holds the perk; unchanged otherwise, so it is also where the feeling fades back.
     */
    public static int greeting(@Nullable MinecraftServer server, UUID character, int felt) {
        ServerPlayer p = server == null ? null : Characters.awake(server, character);
        if (p == null || !ExileSkills.has(p, WARM_GREETING)) return felt;
        Regard.Level[] levels = Regard.Level.values();
        int next = Regard.level(felt).ordinal() + 1;
        return next < levels.length ? Math.max(felt, levels[next].from) : felt;
    }

    /** Hard Bargain: extra haggle discount applied on a second pass when opening a merchant window. */
    public static double haggleBonus(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, HARD_BARGAIN) ? HARD_BARGAIN_OFF : 0.0;
    }

    /** Barter: boosts counter goods credit by {@value #BARTER_BONUS_PCT}% when bartering goods for goods. */
    public static long barterCredit(ServerPlayer p, long credit) {
        if (credit <= 0 || !NicheActs.real(p) || !ExileSkills.has(p, BARTER)) return credit;
        return Math.round(credit * (1.0 + BARTER_BONUS_PCT / 100.0));
    }

    /**
     * Fence and Master Trader fallback quote for unmarked goods that no offer or town market bought.
     * Fence buys broken/damaged gear for salvage copper; Master Trader lets any merchant buy any unmarked item.
     */
    public static Optional<ShopValues.Quote> fallbackQuote(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty() || !NicheActs.real(p) || ShopPrice.marked(stack) || Purse.value(stack) > 0) {
            return Optional.empty();
        }
        if (stack.isDamageableItem() && stack.isDamaged() && ExileSkills.has(p, FENCE)) {
            return Optional.of(new ShopValues.Quote(salvageCopper(stack), false));
        }
        if (ExileSkills.has(p, MASTER_TRADER)) {
            long unit = baseFairUnit(stack);
            if (unit > 0) return Optional.of(new ShopValues.Quote(unit * stack.getCount(), false));
        }
        return Optional.empty();
    }

    /** Salvage copper paid for a broken or worn item under {@link #FENCE}. */
    public static long salvageCopper(ItemStack stack) {
        int max = Math.max(1, stack.getMaxDamage());
        double kept = Math.max(0.0, 1.0 - (double) stack.getDamageValue() / max);
        long rarityBase = baseFairUnit(stack);
        long each = Math.max(4L, Math.round(rarityBase * (0.35 + 0.65 * kept)));
        return each * stack.getCount();
    }

    /** Universal base fair price per unit in copper, scaled by item rarity and durability. */
    public static long baseFairUnit(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        long coin = Purse.value(stack);
        if (coin > 0) return coin;
        Rarity r = stack.getRarity();
        long base = switch (r) {
            case COMMON -> 2L;
            case UNCOMMON -> 10L;
            case RARE -> 25L;
            case EPIC -> 60L;
        };
        if (stack.isDamageableItem()) {
            base = Math.max(base, 16L);
            if (stack.isDamaged()) {
                double kept = Math.max(0.1, 1.0 - (double) stack.getDamageValue() / Math.max(1, stack.getMaxDamage()));
                base = Math.max(2L, Math.round(base * kept));
            }
        }
        return base;
    }

    /** Fair price shown by Sharp Eye: carried price slip price if known, else base fair estimate for the stack. */
    public static long fairPrice(@Nullable Player player, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        long coin = Purse.value(stack);
        if (coin > 0) return coin * stack.getCount();
        if (player != null) {
            for (PriceSlip slip : PriceSlip.carried(player)) {
                for (PriceSlip.Price entry : slip.prices()) {
                    if (entry.item() == stack.getItem() && entry.copper() > 0) {
                        return entry.copper() * stack.getCount();
                    }
                }
            }
        }
        return baseFairUnit(stack) * stack.getCount();
    }

    /** Sharp Eye: appends a fair-price line to every item tooltip for holders of {@link #SHARP_EYE}. */
    private static void onTooltip(ItemTooltipEvent e) {
        Player p = e.getEntity();
        ItemStack stack = e.getItemStack();
        if (p == null || stack.isEmpty() || !FightSync.clientHas(SHARP_EYE)) return;
        if (Purse.value(stack) > 0) return;
        long copper = fairPrice(p, stack);
        if (copper <= 0) return;
        e.getToolTip().add(Component.translatable("exile_core.trade.sharp_eye", copper)
                .withStyle(ChatFormatting.GOLD));
    }
}
