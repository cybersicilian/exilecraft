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
            FENCE = "trade.fence", MASTER_TRADER = "trade.master_trader",
            PATRON = "trade.patron", MEDIATOR = "trade.mediator", LEDGER_KEEPING = "trade.ledger_keeping",
            CARAVANS = "trade.caravans", INVESTOR = "trade.investor",
            GUILD_TIES = "trade.guild_ties", GUILD_FOUNDER = "trade.guild_founder";
    static final long DAY = 24000;
    /** Extra discount from Hard Bargain's second haggle pass. */
    public static final double HARD_BARGAIN_OFF = 0.10;
    /** Credit bonus (%) when Barter covers a purchase with goods on the counter. */
    public static final int BARTER_BONUS_PCT = 15;
    private static final String PERSUADED = "exile_persuaded", PRICES_KEY = "exile_seen_prices",
            INVEST_KEY = "exile_shop_investments", DIVIDEND_DAY_KEY = "exile_dividend_day",
            MEDIATED_DAY_KEY = "exile_mediated_day", GUILDS_KEY = "exile_founded_guilds";

    private TradePerks() {}

    /** Registers Trade perk listeners and client-side Sharp Eye fair-price tooltip. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(TradePerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(TradePerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(TradePerks::onTick);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(TradePerks::onTooltip);
        }
    }

    /** Patron: true when townsfolk this player has helped bring requests to them first. */
    public static boolean isPatron(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, PATRON);
    }

    /** Guild Ties: extra merchants attracted to each town led by {@code p} (+1 with Guild Ties). */
    public static int extraMerchants(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, GUILD_TIES) ? 1 : 0;
    }

    /** Ledger Keeping: records a seen market price for {@code itemId} in the player's persistent ledger. */
    public static void recordPrice(ServerPlayer p, String itemId, long copper) {
        if (!NicheActs.real(p) || !ExileSkills.has(p, LEDGER_KEEPING) || copper <= 0) return;
        CompoundTag seen = p.getPersistentData().getCompound(PRICES_KEY);
        seen.putLong(itemId, copper);
        p.getPersistentData().put(PRICES_KEY, seen);
    }

    public static int seenPricesCount(ServerPlayer p) {
        return p.getPersistentData().getCompound(PRICES_KEY).size();
    }

    /** Mediator, Caravans, Investor, Patron, and Ledger Keeping entity interactions. */
    private static void onEntityUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        net.minecraft.server.level.ServerLevel level = p.serverLevel();
        net.minecraft.world.entity.Entity target = e.getTarget();
        ItemStack held = p.getMainHandItem();

        // Ledger Keeping + Patron: record merchant offers when talking to a villager
        if (target instanceof net.minecraft.world.entity.npc.AbstractVillager v) {
            if (ExileSkills.has(p, LEDGER_KEEPING)) {
                for (var offer : v.getOffers()) {
                    ItemStack out = offer.getResult();
                    if (!out.isEmpty()) {
                        recordPrice(p, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(out.getItem()).toString(),
                                Math.max(1L, offer.getBaseCostA().getCount()));
                    }
                }
            }
            if (ExileSkills.has(p, PATRON) && !p.isSecondaryUseActive()) {
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.HERO_OF_THE_VILLAGE, 400, 0, true, false, false));
            }
        }

        if (!p.isSecondaryUseActive()) return;

        // 1. Mediator: bare-handed crouch on a villager with another villager nearby settles a dispute for standing
        if (target instanceof net.minecraft.world.entity.npc.AbstractVillager v && held.isEmpty() && ExileSkills.has(p, MEDIATOR)) {
            long others = level.getEntitiesOfClass(net.minecraft.world.entity.npc.AbstractVillager.class,
                    v.getBoundingBox().inflate(8.0), o -> o != v && o.isAlive()).size();
            long day = level.getDayTime() / DAY;
            if (others >= 1 && p.getPersistentData().getLong(MEDIATED_DAY_KEY) < day + 1L) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                p.getPersistentData().putLong(MEDIATED_DAY_KEY, day + 1L);
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.HERO_OF_THE_VILLAGE, 2400, 0, true, false, true));
                com.cybersicilian.exile_core.cue.Cue.burst(level, v.position().add(0, 1.5, 0),
                        net.minecraft.sounds.SoundEvents.VILLAGER_CELEBRATE, 0.8F, 1.1F,
                        net.minecraft.core.particles.ParticleTypes.HEART, 6);
                com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.TRADE, 5.0, "mediate:" + day);
                return;
            }
        }

        // 2. Investor: sneak-use gold ingot/coin on a villager to invest coin for daily sales dividends
        if (target instanceof net.minecraft.world.entity.npc.AbstractVillager v
                && (held.is(net.neoforged.neoforge.common.Tags.Items.INGOTS_GOLD) || Purse.value(held) > 0)
                && ExileSkills.has(p, INVESTOR)) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            if (!p.getAbilities().instabuild) held.shrink(1);
            CompoundTag inv = p.getPersistentData().getCompound(INVEST_KEY);
            String k = v.getStringUUID();
            inv.putInt(k, inv.getInt(k) + 1);
            p.getPersistentData().put(INVEST_KEY, inv);
            com.cybersicilian.exile_core.cue.Cue.done(level, v.blockPosition());
            com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.TRADE, 5.0, "invest:" + k);
            return;
        }

        // 3. Caravans: sneak-use lead or chest on a pack animal (donkey, mule, llama) to charter a caravan route
        if (target instanceof net.minecraft.world.entity.animal.horse.AbstractChestedHorse carrier
                && (held.is(net.minecraft.world.item.Items.LEAD) || held.is(net.minecraft.world.item.Items.CHEST))
                && ExileSkills.has(p, CARAVANS)) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            carrier.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 6000, 1, true, false, true));
            carrier.getPersistentData().putBoolean("exile_caravan_carrier", true);
            com.cybersicilian.exile_core.cue.Cue.burst(level, carrier.position().add(0, 1.0, 0),
                    net.minecraft.sounds.SoundEvents.HORSE_SADDLE, 0.8F, 1.1F,
                    net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, 6);
            com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.TRADE, 5.0,
                    "caravan:" + carrier.getStringUUID());
        }
    }

    /** Guild Founder: sneak-use a banner on a bell or lectern to charter a specialty town guild. */
    private static void onBlockUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || !(e.getEntity() instanceof ServerPlayer p) || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (!held.is(net.minecraft.tags.ItemTags.BANNERS) || !ExileSkills.has(p, GUILD_FOUNDER)) return;
        net.minecraft.server.level.ServerLevel level = p.serverLevel();
        net.minecraft.core.BlockPos pos = e.getPos();
        net.minecraft.world.level.block.state.BlockState s = level.getBlockState(pos);
        if (!s.is(net.minecraft.world.level.block.Blocks.BELL) && !s.is(net.minecraft.world.level.block.Blocks.LECTERN)) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        CompoundTag guilds = p.getPersistentData().getCompound(GUILDS_KEY);
        guilds.putString(pos.getX() + "," + pos.getY() + "," + pos.getZ(),
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).getPath());
        p.getPersistentData().put(GUILDS_KEY, guilds);
        com.cybersicilian.exile_core.cue.Cue.done(level, pos);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 0.9F, 1.1F);
        com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.TRADE, 8.0, "guild:" + pos.asLong());
    }

    /** Investor daily dividend payout and Guild Ties standing pulse. */
    private static void onTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 200 != 47 || !p.isAlive() || !NicheActs.real(p)) return;
        if (ExileSkills.has(p, INVESTOR)) {
            int shares = p.getPersistentData().getCompound(INVEST_KEY).size();
            long day = p.serverLevel().getDayTime() / DAY;
            if (shares > 0 && p.getPersistentData().getLong(DIVIDEND_DAY_KEY) < day + 1L) {
                p.getPersistentData().putLong(DIVIDEND_DAY_KEY, day + 1L);
                ItemStack dividend = new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET, Math.min(16, shares * 2));
                if (!p.getInventory().add(dividend)) p.drop(dividend, false);
                p.level().playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.3F);
            }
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
        double off = NicheActs.real(p) && ExileSkills.has(p, HARD_BARGAIN) ? HARD_BARGAIN_OFF : 0.0;
        if(FeatKit.feat(p,"good_tipper")&&PerkAction.active(p,"keeperDeal"))off+=.1;
        if(FeatKit.feat(p,"haggler_s_ear")&&PerkAction.active(p,"lowerQuote"))off+=.1;
        return PerkAction.active(p,"discount") && ExileSkills.has(p,"trade.walk_away") ? off + .1 : off;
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
