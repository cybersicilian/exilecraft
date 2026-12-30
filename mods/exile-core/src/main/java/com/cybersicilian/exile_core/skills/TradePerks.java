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
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Trade's perks (#2421, #1818):
 * <ul>
 *   <li><b>Warm Greeting</b>: a townsperson you have never dealt with starts one regard level warmer toward you
 *       (neutral strangers start friendly), while you are awake in the world ({@link #greeting}).</li>
 *   <li><b>Beloved</b> waives service refusals while preserving stock and availability.</li>
 *   <li><b>Persuade</b>: once a day, any refusal is talked into a yes; that townsperson serves you until the next
 *       day.</li>
 *   <li><b>Sharp Eye</b>: every item tooltip shows a fair price in copper (from carried price slips or base
 *       appraisal).</li>
 *   <li><b>Barter</b>: trading goods for goods over the counter without coin gives a {@value #BARTER_BONUS_PCT}%
 *       credit bonus.</li>
 *   <li><b>Hard Bargain</b> permits another negotiation on a settled offer.</li>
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
    /** Maximum concession when goods can cover the price without coins. */
    public static final int BARTER_BONUS_PCT = 15;
    private static final String PERSUADED = "exile_persuaded", PRICES_KEY = "exile_seen_prices";

    private TradePerks() {}

    /** Registers Trade perk listeners and client-side Sharp Eye fair-price tooltip. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener(TradePerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(TradePerks::onBlockUse);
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

        // Ledger Keeping: record merchant offers when talking to a villager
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
        }
        if (!p.isSecondaryUseActive()) return;

        if (target instanceof net.minecraft.world.entity.Mob body && FieldSociety.host != null) {
            boolean done = held.isEmpty() && ExileSkills.has(p, MEDIATOR) && FieldSociety.host.deal(p, body, "mediate");
            if (!done && ExileSkills.has(p, INVESTOR) && (held.isEmpty() || Purse.value(held) > 0))
                done = FieldSociety.host.deal(p, body, held.isEmpty() ? "collect" : "invest");
            if (done) {
                e.setCanceled(true);
                e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                com.cybersicilian.exile_core.cue.Cue.done(level, body.blockPosition());
                return;
            }
        }

        // 3. Caravans: sneak-use lead or chest on a pack animal (donkey, mule, llama) to charter a caravan route
        if (target instanceof net.minecraft.world.entity.animal.horse.AbstractChestedHorse carrier
                && (held.is(net.minecraft.world.item.Items.LEAD) || held.is(net.minecraft.world.item.Items.CHEST))
                && ExileSkills.has(p, CARAVANS) && FieldSociety.host != null && carrier.hasChest()
                && !carrier.isVehicle() && !carrier.isLeashed() && p.getUUID().equals(carrier.getOwnerUUID())
                && FieldSociety.host.dispatch(p,carrier)) {
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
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
        if (!level.mayInteract(p, pos) || FieldSociety.host == null || !FieldSociety.host.guild(p,pos)) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        com.cybersicilian.exile_core.cue.Cue.done(level, pos);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 0.9F, 1.1F);
        com.cybersicilian.exile_core.data.ExileXp.awardFirst(p, com.cybersicilian.exile.rules.Skill.TRADE, 8.0, "guild:" + pos.asLong());
    }

    /**
     * Whether a refusal from townsperson {@code person} is set aside for {@code p}. {@code liking} is true when the refusal
     * is about how they feel about the player.
     */
    public static boolean waives(ServerPlayer p, UUID person, boolean liking) {
        if (!NicheActs.real(p)) return false;
        if (beloved(p)) return true;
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

    public static boolean secondAsk(ServerPlayer p) {
        return NicheActs.real(p) && ExileSkills.has(p, HARD_BARGAIN);
    }

    public static boolean beloved(@Nullable Player p) {
        return p instanceof ServerPlayer sp && NicheActs.real(sp) && ExileSkills.has(sp, BELOVED);
    }

    public static double haggleBonus(ServerPlayer p) {
        return FeatKit.feat(p,"haggler_s_ear") && PerkAction.active(p,"lowerQuote") ? .1 : 0;
    }

    /** Only the keeper who called this customer back can honour this price, once. */
    public static boolean calledBack(ServerPlayer p, UUID keeper) {
        if (!PerkAction.active(p, "discount")) return false;
        CompoundTag d = PerkAction.state(p);
        return d.hasUUID("dealer") && keeper.equals(d.getUUID("dealer")) && ExileSkills.has(p, "trade.walk_away");
    }

    public static void honoured(ServerPlayer p) {
        PerkAction.state(p).remove("discount");
    }

    /** Barter: boosts counter goods credit by {@value #BARTER_BONUS_PCT}% when bartering goods for goods. */
    public static long barterCredit(ServerPlayer p, long credit) {
        if (credit <= 0 || !NicheActs.real(p) || !ExileSkills.has(p, BARTER)) return credit;
        return inKind(credit);
    }

    public static long inKind(long credit) {
        return Math.round(credit * (1.0 + BARTER_BONUS_PCT / 100.0));
    }

    /** A concession only closes a goods-only deal. It never pays out change. */
    public static long cover(long price, long goods, long offered) {
        return goods > 0 && price > goods && offered >= price ? price - goods : 0;
    }

    static ItemStack reclaimed(ItemStack output) {
        if (!output.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA, output, tag -> tag.putBoolean("exile_salvaged", true));
        return output;
    }

    /**
     * Fence and Master Trader fallback quote for unmarked goods that no offer or town market bought.
     * Fence buys broken/damaged gear for salvage copper; Master Trader lets any merchant buy any unmarked item.
     */
    public static Optional<ShopValues.Quote> fallbackQuote(ServerPlayer p, ItemStack stack) {
        if (stack.isEmpty() || !NicheActs.real(p) || ShopPrice.marked(stack) || Purse.value(stack) > 0) {
            return Optional.empty();
        }
        if (ExileSkills.has(p, FENCE) && (com.cybersicilian.exile_core.gear.BrokenGear.isBroken(stack)
                || stack.isDamageableItem() && stack.isDamaged()
                || stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains("exile_salvaged"))) {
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
        long copper = fairPrice(p, stack);
        if (copper <= 0) return;
        e.getToolTip().add(Component.translatable("exile_core.trade.sharp_eye", copper)
                .withStyle(ChatFormatting.GOLD));
    }
}
