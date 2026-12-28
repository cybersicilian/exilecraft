package com.cybersicilian.exile_commons.demo;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.MarketStallBlock;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownFolk;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.demo.DemoStates;
import com.cybersicilian.exile_core.demo.DemoStates.Result;
import com.cybersicilian.exile_core.gear.Wares;
import com.cybersicilian.exile_core.storage.PackChestBlock;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.ChestBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Commons' demo states for the process test kits (#2564, {@link DemoStates}): townsfolk for a fresh town, and a
 * market stall kept by a butcher with meat in the town's storage. {@link #townsperson} is the shared way to put a
 * person in a town (Legends' burial uses it too).
 */
@EventBusSubscriber(modid = ExileCommons.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class CommonsDemoStates {
    /** How many people {@code townsfolk} brings. */
    static final int FOLK = 3;
    /** What the stall's town keeps in its purse, so it can buy what a tester sells. */
    static final long TREASURY = 5_000;

    private CommonsDemoStates() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        DemoStates.register("townsfolk", CommonsDemoStates::townsfolk);
        DemoStates.register("stall_keeper", CommonsDemoStates::stallKeeper);
    }

    /** The town the player stands in, or a demo town founded at their feet. */
    public static SettlementData.Town town(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        SettlementData data = SettlementData.get(level.getServer());
        return data.townAt(level, p.blockPosition()).orElseGet(() -> data.found(level, p.blockPosition(), "Demo Town"));
    }

    /** A new person on the town's roll, standing at {@code at} (none: on the roll only); {@code still} stops their AI. */
    public static Townsperson townsperson(ServerLevel level, SettlementData.Town town, @Nullable BlockPos at,
                                          @Nullable String profession, boolean still) {
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.profession = profession;
        town.settlement.people.add(person);
        SettlementData.get(level.getServer()).setDirty();
        if (at == null) return person;
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (e == null) return person;
        e.setUUID(person.id);
        e.setHome(town.center);
        e.setOutfit(profession);
        e.setVillage(town.village);
        e.setSpecies(TownFolk.species(level.getServer(), town, person));
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        e.setNoAi(still);
        level.addFreshEntity(e);
        return person;
    }

    private static Result townsfolk(ServerPlayer p) {
        SettlementData.Town town = town(p);
        Direction side = p.getDirection().getClockWise();
        for (int i = 0; i < FOLK; i++) {
            townsperson(p.serverLevel(), town, p.blockPosition().relative(side, 2 + i), null, false);
        }
        return Result.ok(FOLK + " townsfolk moved into " + town.settlement.name + ".");
    }

    private static Result stallKeeper(ServerPlayer p) {
        Optional<BlockPos> stall = DemoStates.near(p, s -> s.getBlock() instanceof MarketStallBlock);
        if (stall.isEmpty()) return Result.no("No market stall near you.");
        Optional<Item> meat = TownShop.goods("meat");
        if (meat.isEmpty()) return Result.no("The market has no goods for meat.");
        ServerLevel level = p.serverLevel();
        SettlementData.Town town = town(p);
        Market market = town.settlement.market;
        market.addTreasury(TREASURY - market.treasury());
        // The butcher stands behind the counter, a block back from where the tester faces it.
        townsperson(level, town, stall.get().relative(p.getDirection()), "butcher", true);
        Optional<BlockPos> store = DemoStates.near(p, s -> s.getBlock() instanceof PackChestBlock || s.getBlock() instanceof ChestBlock);
        if (store.isPresent() && level.getBlockEntity(store.get()) instanceof Container chest) stock(chest, meat.get(), 40);
        return Result.ok("A butcher keeps the stall, with meat in " + town.settlement.name + "'s storage.");
    }

    /** Fills empty slots with {@code count} of a good, made whole as a shop sells it. */
    private static void stock(Container chest, Item item, int count) {
        for (int slot = 0; count > 0 && slot < chest.getContainerSize(); slot++) {
            if (!chest.getItem(slot).isEmpty() || !chest.canPlaceItem(slot, item.getDefaultInstance())) continue;
            int n = Math.min(count, Math.min(chest.getMaxStackSize(), item.getDefaultMaxStackSize()));
            chest.setItem(slot, Wares.make(item, n));
            count -= n;
        }
    }
}
