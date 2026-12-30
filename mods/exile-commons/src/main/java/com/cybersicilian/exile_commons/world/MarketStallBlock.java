package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_core.alchemy.SenseVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.TradePrices;
import com.cybersicilian.exile_commons.economy.PriceBook;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.ShopRank;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Relationship;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A trader's counter, in the size their trade has earned ({@link ShopRank}, Ian, 2026-12-17): a table in the cellar, the
 * market stall (#1838), a shop two blocks wide, an emporium three. Blocks of one size side by side and facing one way
 * are one shop, and its goods run on from each to the next. The merchant's goods stand on its trays, three to a step,
 * and its blind is down while no merchant keeps it. One the town put up is its keeper's alone ({@link ShopFronts}) and
 * gives nothing when broken; one a player sets down is kept by whoever stands at it. A tray with something of the
 * keeper's own on it, not the town's goods, opens their shop. Point at a tray to ask that good's price; with beads piled on the counter, the same use buys it and
 * hands back the change. Hold a good to it to sell; goods that bear an owner's mark are refused with a knock and a word
 * from the merchant (docs/crime/stores.md). Use a book and quill on it to copy the town's prices onto a sheet of paper
 * from your pack, a price slip (#2125, {@code economy/PriceSlips}).
 */
public final class MarketStallBlock extends FacingEntityBlock implements Part.Parted {
    /** The trays, left to right as you face it: the lower step's three, then the upper's. */
    private static final List<Part> PARTS;
    /** A cellar table's three, on its boards. */
    private static final List<Part> TABLE;

    public final ShopRank rank;
    private final com.mojang.serialization.MapCodec<MarketStallBlock> codec;

    static {
        List<Part> trays = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) trays.add(Part.of("tray_" + i, 15 - 5 * i - 4, 4, 0, 15 - 5 * i, 6, 4));
        for (int i = 0; i < 3; i++) trays.add(Part.of("tray_" + (3 + i), 15 - 5 * i - 4, 9, 4, 15 - 5 * i, 11, 7));
        PARTS = List.copyOf(trays);
        List<Part> table = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) table.add(Part.of("tray_" + i, 15 - 5 * i - 4, 11, 3, 15 - 5 * i, 13, 9));
        TABLE = List.copyOf(table);
    }

    public MarketStallBlock(ShopRank rank, Properties properties) {
        super(rank == ShopRank.CELLAR ? net.minecraft.world.level.block.Block.box(0, 0, 1, 16, 12, 15)
                : net.minecraft.world.phys.shapes.Shapes.block(), properties);
        this.rank = rank;
        this.codec = simpleCodec(p -> new MarketStallBlock(rank, p));
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.block.BaseEntityBlock> codec() { return codec; }

    @Override
    public List<Part> parts(BlockState state) { return rank == ShopRank.CELLAR ? TABLE : PARTS; }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MarketStallBlockEntity(pos, state); }

    @Override
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, CommonsRegistries.MARKET_STALL_ENTITY.get(), MarketStallBlockEntity::serverTick);
    }

    /** A thing on a tray: what it looks like, and the town's good it is, or null for a ware of the keeper's own. */
    record Good(ItemStack shown, @javax.annotation.Nullable String commodity) {}

    /** What the merchant sells, in tray order across a whole shop: the town's goods by name, then wares of their own. */
    static List<Good> goods(ServerLevel server, TownspersonEntity merchant) {
        TownShop.Stall stall = TownShop.open(server, merchant.getUUID());
        List<Good> out = new java.util.ArrayList<>();
        trays(stall).forEach(out::add);
        for (var offer : stall.offers()) {
            TownShop.WareLot ware = stall.wares().get(offer);
            if (ware != null && !ware.bought()) out.add(new Good(offer.getResult().copyWithCount(1), null));
        }
        return out;
    }

    static java.util.stream.Stream<Good> trays(TownShop.Stall stall) {
        return stall.lots().values().stream().filter(l -> l.side() == ShopLots.Side.SELLS)
                .sorted(java.util.Comparator.comparing(ShopLots.Lot::commodity))
                .flatMap(l -> TownShop.goods(l.commodity()).stream().map(item -> new Good(new ItemStack(item), l.commodity())));
    }

    /** Which block of its shop this is, from the left as you face it. */
    static int column(Level level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof MarketStallBlock shop)) return 0;
        net.minecraft.core.Direction left = state.getValue(FACING).getClockWise();
        int n = 0;
        while (n < shop.rank.width * 4 && level.getBlockState(pos.relative(left, n + 1)) == state) n++;
        return n % shop.rank.width;
    }

    /** One the town put up for a trader gives nothing back: they put up another. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        return params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY)
                instanceof MarketStallBlockEntity b && b.keeper() != null ? List.of() : super.getDrops(state, params);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        int tray = Part.at(state, pos, hit.getLocation()).map(p -> p.name().startsWith("tray_") ? Integer.parseInt(p.name().substring(5)) : -1)
                .orElse(-1);
        if (tray < 0) return InteractionResult.SUCCESS;
        tray += column(level, pos, state) * rank.trays;
        TownspersonEntity merchant = merchant(server, pos);
        if (merchant == null) return no(player, pos, Why.EMPTY);   // blind down: nobody keeps the stall (#2549)
        if (merchant.checkRefusal(server, player)) return InteractionResult.SUCCESS;
        List<Good> goods = goods(server, merchant);
        if (tray >= goods.size()) return no(player, pos, Why.EMPTY);   // an empty tray
        String good = goods.get(tray).commodity();
        if (good == null) {   // a ware of their own: sold over the counter, in their shop
            if (player instanceof ServerPlayer sp) TownShop.serve(sp, merchant).ifPresent(word -> Cue.say(merchant, word));
            return InteractionResult.SUCCESS;
        }
        Commodity commodity = DailyTick.goods.get(good).orElse(null);
        var town = TownShop.townOf(server, merchant.getUUID()).orElse(null);
        if (commodity == null || town == null) return InteractionResult.SUCCESS;
        if (!commodity.canSupply(town.settlement.tier, ProfessionWares.townAct(server, town.center))) {
            StallOrder.cancel(player);
            return no(player, pos, Why.EMPTY);
        }
        double factor = factor(town, merchant, player);
        boolean exact = com.cybersicilian.exile_core.skills.Precision.exactChange(player);   // Exact Change (#2141)
        var s = town.settlement;
        var shown = goods.get(tray).shown();
        double target = s.target(commodity), reserve = TownWants.reserve(s, commodity);
        boolean bulk = player.isShiftKeyDown();
        int requested = bulk ? shown.getMaxStackSize() : 1;
        BlockState pile = level.getBlockState(pos.above());
        if (!(pile.getBlock() instanceof CoinPileBlock coins)) {
            StallOrder.cancel(player);
            long price = TradePrices.ask(s.market, commodity, s.market.stock(good), target, factor, exact);
            quote(merchant, player, pos, commodity, price, (int) Math.max(0, s.market.stock(good) - reserve));
            return InteractionResult.SUCCESS;
        }
        long offered = (long) pile.getValue(CoinPileBlock.COINS) * coins.kind.value;
        var preview = s.market.quotePurchase(commodity, requested, target, factor, exact, offered, reserve);
        if (preview.units() == 0) {
            StallOrder.cancel(player);
            if (preview.limit() != Market.Limit.PURSE) return no(player, pos, Why.EMPTY);
            if (player instanceof ServerPlayer sp) {
                Cue.no(sp, pos.above(), Why.MISSING, new ItemStack(CommonsRegistries.coin(coins.kind)));
            }
            return InteractionResult.SUCCESS;
        }
        int needed = town.shelves.required(good, s.market.stock(good), preview.units());
        if (needed > 0 && TownStock.take(server, town, good, needed, true) != needed) {
            StallOrder.cancel(player);
            return no(player, pos, Why.EMPTY);
        }
        if (bulk) {
            var order = new StallOrder(Characters.id(player), merchant.getUUID(), s.id, pos.immutable(), tray, good, pile, preview);
            if (!order.confirm(player)) {
                Cue.say(merchant, Component.translatable("exile_commons.stall.bulk", preview.units(),
                        shown.getHoverName(), Coins.format(preview.coins()), Coins.format(offered - preview.coins())));
                return InteractionResult.SUCCESS;
            }
        } else {
            if (StallOrder.releasing(player)) return InteractionResult.SUCCESS;
            StallOrder.cancel(player);
        }
        // Same tick as the shelf check. The pile pays once, and a later stock refresh must not recreate the goods.
        if (!level.removeBlock(pos.above(), false)) return no(player, pos, Why.EMPTY);
        Market.Trade trade = s.market.buyFromTown(commodity, requested, target, factor, offered, exact, reserve);
        TownStock.sellFrom(server, town, merchant.getUUID(), good, trade.units());
        PriceBook.traded(server.getServer(), s, good, trade.units());
        drop(level, pos, shown.copyWithCount(trade.units()));
        change(level, pos, offered - trade.coins());
        town.settlement.person(merchant.getUUID()).ifPresent(p -> ShopFronts.sold(town.settlement, p, trade.coins()));
        traded(server, town, merchant, player);
        com.cybersicilian.exile_core.event.HandActs.traded(player, trade.coins());   // Trade (#2145)
        return InteractionResult.SUCCESS;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        // an empty hand points at a tray: that is useWithoutItem's (the game calls this first, with the empty stack)
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.getItem() instanceof CoinItem) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        if (stack.is(net.minecraft.world.item.Items.WRITABLE_BOOK) && player instanceof ServerPlayer sp) {
            // a book and quill copies the town's prices onto a sheet of paper (#2125)
            SettlementData.get(server.getServer()).townAt(server, pos).ifPresentOrElse(
                    town -> com.cybersicilian.exile_commons.economy.PriceSlips.copy(server, sp, town, pos),
                    () -> Cue.no(sp, pos, Why.PLACE));
            return ItemInteractionResult.SUCCESS;
        }
        TownspersonEntity merchant = merchant(server, pos);
        var commodity = EconomyData.commodityFor(stack);
        if (merchant == null) return itemNo(player, pos, Why.EMPTY);   // nobody keeps the stall (#2549)
        if (commodity.isEmpty()) return itemNo(player, pos, Why.WRONG_TOOL);   // no good the market deals in
        if (merchant.checkRefusal(server, player)) return ItemInteractionResult.SUCCESS;
        if (Law.stolen(stack)) {
            refuseStolen(merchant, player, pos, stack);
            return ItemInteractionResult.SUCCESS;
        }
        var town = TownShop.townOf(server, merchant.getUUID()).orElse(null);
        if (town == null) return ItemInteractionResult.SUCCESS;
        // a good above the town's tier: this place doesn't trade in it yet (#2549)
        if (commodity.get().minTier().ordinal() > town.settlement.tier.ordinal()) return itemNo(player, pos, Why.PLACE);
        StallOrder.cancel(player);
        TownStock.refresh(server, town);
        Market.Trade trade = town.settlement.market.sellToTown(commodity.get(), stack.getCount(),
                town.settlement.target(commodity.get()), factor(town, merchant, player),
                com.cybersicilian.exile_core.skills.Precision.exactChange(player));   // Exact Change (#2141)
        if (trade.units() == 0) return itemNo(player, pos, Why.EMPTY);   // the town's purse can't pay for one
        TownStock.buyInto(server, town, merchant.getUUID(), stack.copyWithCount(trade.units()));
        PriceBook.traded(server.getServer(), town.settlement, commodity.get().id(), trade.units());
        stack.shrink(trade.units());
        change(level, pos, trade.coins());
        traded(server, town, merchant, player);
        com.cybersicilian.exile_core.event.HandActs.traded(player, trade.coins());   // Trade (#2145)
        return ItemInteractionResult.SUCCESS;
    }

    /** The stall won't, and why: the knock and mark at the counter, for the player who tried. */
    private static InteractionResult no(Player player, BlockPos pos, Why why) {
        if (player instanceof ServerPlayer sp) Cue.no(sp, pos, why);
        return InteractionResult.SUCCESS;
    }

    private static ItemInteractionResult itemNo(Player player, BlockPos pos, Why why) {
        no(player, pos, why);
        return ItemInteractionResult.SUCCESS;
    }

    /** An honest stall won't buy marked goods: the merchant says so, the counter knocks, and the Diary notes who will. */
    private static void refuseStolen(TownspersonEntity merchant, Player player, BlockPos pos, ItemStack stack) {
        Cue.say(merchant, Component.translatable("exile_commons.stall.stolen"));
        if (!(player instanceof ServerPlayer sp)) return;
        Cue.no(sp, pos, Why.TURNED);
        ExileHints.fire(sp, ShopValues.STOLEN_REFUSED, net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                com.cybersicilian.exile_core.hints.HintTip.Where.of(merchant));   // the card stands by the merchant
    }

    /** Who keeps it now: its own keeper while they stand at it, or whoever stands nearest one that is nobody's. */
    static TownspersonEntity merchant(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof MarketStallBlockEntity b && b.keeper() != null) {
            return level.getEntity(b.keeper()) instanceof TownspersonEntity p && !p.isSleeping()
                    && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 25 ? p : null;
        }
        return level.getEntitiesOfClass(TownspersonEntity.class, new AABB(pos).inflate(3)).stream()
                .filter(p -> !p.isSleeping()).min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5))).orElse(null);
    }

    private static double factor(SettlementData.Town town, TownspersonEntity merchant, Player player) {
        return town.settlement.person(merchant.getUUID()).map(p -> factor(p, player)).orElseGet(() -> SenseVerbs.priceFactor(player));
    }

    static double factor(Townsperson keeper, Player player) {
        return Mood.priceFactor(keeper.needs.mood()) * Relationship.priceFactor(keeper.relationship(Characters.id(player)))
                * SenseVerbs.priceFactor(player);
    }

    /** The merchant names the good, its price and what is left; the good shows as a ghost over the counter. */
    private static void quote(TownspersonEntity merchant, Player player, BlockPos pos, Commodity commodity, long price, int stock) {
        var item = TownShop.goods(commodity.id());
        Component name = item.map(i -> i.getDescription()).orElse(Component.literal(commodity.id()));
        Cue.say(merchant, Component.translatable("exile_commons.stall.quote", name, Coins.format(price), stock));
        if (player instanceof ServerPlayer sp) item.ifPresent(i -> Cue.show(sp, pos.above(), new ItemStack(i)));
    }

    private static void traded(ServerLevel level, SettlementData.Town town, TownspersonEntity merchant, Player player) {
        town.settlement.person(merchant.getUUID()).ifPresent(p -> p.feel(Characters.id(player), Relationship.Event.TRADE));
        SettlementData.get(level.getServer()).setDirty();
    }

    private static void change(Level level, BlockPos pos, long copper) {
        Coins.Kind[] kinds = Coins.Kind.values();
        for (int i = kinds.length - 1; i >= 0; i--) {
            long count = copper / kinds[i].value;
            copper %= kinds[i].value;
            while (count > 0) {
                int n = (int) Math.min(count, 100);
                drop(level, pos, new ItemStack(CommonsRegistries.coin(kinds[i]), n));
                count -= n;
            }
        }
    }

    private static void drop(Level level, BlockPos pos, ItemStack item) {
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, item);
    }
}
