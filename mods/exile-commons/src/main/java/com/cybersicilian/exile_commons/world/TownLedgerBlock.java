package com.cybersicilian.exile_commons.world;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.BaseEntityBlock;
import java.util.List;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import com.cybersicilian.exile_core.part.FacingEntityBlock;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_commons.economy.Coins;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A town hall fixture, not a separate portable Ledger (#1838): a writing desk with the town's book open on it. Use the
 * book to read the town and your account in it (a page turns); use the drawer to draw your account into your purse; put beads on it to pay in
 * ({@link CoinItem#useOn}), and the drawer slides out to take them.
 */
public final class TownLedgerBlock extends FacingEntityBlock implements Part.Parted {
    public static final com.mojang.serialization.MapCodec<TownLedgerBlock> CODEC = simpleCodec(TownLedgerBlock::new);
    public static final int DRAWER = 0, PAGE = 1;
    /**
     * More lines for the town's page from other mods, each for a town it knows something of (a hub's lift to the seam,
     * Exile Command, #2757), added after the town's own lines.
     */
    public static final List<java.util.function.BiFunction<ServerLevel, SettlementData.Town, java.util.Optional<Component>>> LINES =
            new java.util.concurrent.CopyOnWriteArrayList<>();
    private static final List<Part> PARTS = List.of(Part.of("drawer", 3, 3, 0.5, 13, 8, 3));

    public TownLedgerBlock(Properties properties) {
        super(Shapes.or(box(1, 0, 2, 15, 10, 15), box(0, 10, 1, 16, 14, 16)), properties);
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public List<Part> parts(BlockState state) { return PARTS; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return CommonsRegistries.TOWN_LEDGER_ENTITY.get().create(pos, state); }

    /** Slides the drawer out and back, or turns a page. */
    static void move(Level level, BlockPos pos, int part) {
        if (level.getBlockEntity(pos) instanceof FixtureBlockEntity desk) desk.parts().pulse(desk, part);
    }

    /** A coin in hand deposits into your town account ({@link CoinItem#useOn}) instead of reading the ledger. */
    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        return stack.getItem() instanceof CoinItem
                ? net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && Part.is("drawer", state, pos, hit.getLocation())
                && player instanceof net.minecraft.server.level.ServerPlayer sp) {
            withdraw(serverLevel, sp, pos);
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel serverLevel) {
            move(level, pos, PAGE);
            if (player.isShiftKeyDown() && player instanceof net.minecraft.server.level.ServerPlayer signer) {
                CountingHouse.open(signer);
                return InteractionResult.SUCCESS;
            }
            SettlementData.get(serverLevel.getServer()).townAt(serverLevel, pos).ifPresentOrElse(town -> {
                if (player instanceof net.minecraft.server.level.ServerPlayer readerPlayer
                        && TownBook.open(readerPlayer, town, TownBook.Tab.TOWN)) return;
                var s = town.settlement;
                java.util.List<Component> page = new java.util.ArrayList<>(java.util.List.of(
                        Component.translatable("command.exile_commons.info.head", s.name,
                        s.tier.name().toLowerCase(java.util.Locale.ROOT), s.population(), Math.round(s.averageMood()),
                        Coins.format(s.market.treasury()), s.freeBedrooms)));
                // A cavern town says how deep it lies and where its way in is (#2753), as the map marks it.
                int below = town.below();
                if (below > 0) page.add(Component.translatable("command.exile_commons.info.below", below,
                        town.gate().getX(), town.gate().getZ()));
                // The reader's own account and standing here, so the desk shows what the drawer would give (#2677).
                java.util.UUID reader = Characters.id(player);
                page.add(Component.translatable("command.exile_commons.info.you",
                        Coins.format(SettlementData.get(serverLevel.getServer()).balance(town, reader)),
                        Math.round(s.standing(reader))));
                for (var line : LINES) line.apply(serverLevel, town).ifPresent(page::add);
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.read(sp, page);
            }, () -> { if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, pos, Why.PLACE); });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * The drawer, empty-handed: your account at this town goes into your purse. Sneaking, a house's officer or leader
     * draws its house's purse instead (docs/companies.md § The house).
     */
    private static void withdraw(ServerLevel level, net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        SettlementData data = SettlementData.get(level.getServer());
        java.util.UUID account = com.cybersicilian.exile_core.company.Fellows.purse(player, true).orElse(Characters.id(player));
        data.townAt(level, pos).ifPresentOrElse(town -> {
            long have = data.balance(town, account);
            if (have <= 0) {
                Cue.no(player, pos, Why.EMPTY);
                return;
            }
            town.accounts.remove(account);
            data.setDirty();
            com.cybersicilian.exile_core.purse.Purse.add(player, have);
            move(level, pos, DRAWER);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHAIN_STEP, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.4f);
        }, () -> Cue.no(player, pos, Why.PLACE));
    }
}
