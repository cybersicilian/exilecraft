package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.alchemy.SenseVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.ShopLots;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** A physical market counter. Coins placed on top pay for the selected good. */
public final class MarketStallBlock extends Block {
    public static final IntegerProperty SELECTION = IntegerProperty.create("selection", 0, 15);

    public MarketStallBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SELECTION, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SELECTION);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        TownspersonEntity merchant = merchant(server, pos);
        if (merchant == null || merchant.checkRefusal(server, player)) return InteractionResult.SUCCESS;
        List<ShopLots.Lot> goods = TownShop.open(server, merchant.getUUID()).lots().values().stream()
                .filter(l -> l.side() == ShopLots.Side.SELLS).sorted(java.util.Comparator.comparing(ShopLots.Lot::commodity)).toList();
        if (goods.isEmpty()) return InteractionResult.SUCCESS;
        int selection = state.getValue(SELECTION) % goods.size();
        if (player.isShiftKeyDown()) {
            selection = (selection + 1) % Math.min(16, goods.size());
            level.setBlock(pos, state.setValue(SELECTION, selection), 3);
        }
        Commodity commodity = DailyTick.goods.get(goods.get(selection).commodity()).orElse(null);
        var town = TownShop.townOf(server, merchant.getUUID()).orElse(null);
        if (commodity == null || town == null) return InteractionResult.SUCCESS;
        double factor = factor(town, merchant, player);
        long price = Math.max(1, Math.round(town.settlement.market.price(commodity, town.settlement.target(commodity)) * factor));
        quote(merchant, player, pos, commodity, price, (int) town.settlement.market.stock(commodity.id()));
        if (player.isShiftKeyDown()) return InteractionResult.SUCCESS;
        BlockState pile = level.getBlockState(pos.above());
        if (!(pile.getBlock() instanceof CoinPileBlock coins)) return InteractionResult.SUCCESS;
        long offered = (long) pile.getValue(CoinPileBlock.COINS) * coins.kind.value;
        Market.Trade trade = town.settlement.market.buyFromTown(commodity, 1, town.settlement.target(commodity), factor, offered);
        if (trade.units() == 0) return InteractionResult.SUCCESS;
        level.removeBlock(pos.above(), false);
        TownShop.goods(commodity.id()).ifPresent(item -> drop(level, pos, new ItemStack(item, trade.units())));
        change(level, pos, offered - trade.coins());
        traded(server, town, merchant, player);
        return InteractionResult.SUCCESS;
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof CoinItem) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        TownspersonEntity merchant = merchant(server, pos);
        var commodity = EconomyData.commodityFor(stack);
        if (merchant == null || commodity.isEmpty() || merchant.checkRefusal(server, player)) return ItemInteractionResult.SUCCESS;
        var town = TownShop.townOf(server, merchant.getUUID()).orElse(null);
        if (town == null || commodity.get().minTier().ordinal() > town.settlement.tier.ordinal()) return ItemInteractionResult.SUCCESS;
        Market.Trade trade = town.settlement.market.sellToTown(commodity.get(), stack.getCount(),
                town.settlement.target(commodity.get()), factor(town, merchant, player));
        if (trade.units() > 0) {
            stack.shrink(trade.units());
            change(level, pos, trade.coins());
            traded(server, town, merchant, player);
        }
        return ItemInteractionResult.SUCCESS;
    }

    private static TownspersonEntity merchant(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(TownspersonEntity.class, new AABB(pos).inflate(3)).stream()
                .filter(p -> !p.isSleeping()).min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5))).orElse(null);
    }

    private static double factor(SettlementData.Town town, TownspersonEntity merchant, Player player) {
        return town.settlement.person(merchant.getUUID()).map(p -> Mood.priceFactor(p.needs.mood())
                * Relationship.priceFactor(p.relationship(Characters.id(player)))).orElse(1.0) * SenseVerbs.priceFactor(player);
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
