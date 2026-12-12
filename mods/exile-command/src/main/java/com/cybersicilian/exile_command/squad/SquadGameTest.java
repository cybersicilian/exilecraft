package com.cybersicilian.exile_command.squad;

import com.cybersicilian.exile.rules.command.SquadUpkeep;
import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile.rules.work.Wages;
import com.cybersicilian.exile_command.CommandConfig;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.CoinItem;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Squads (#1049): a soldier is fed and paid from its squad's crate, leaves after three dry days, a golem serves for
 * nothing, and squads outlive saving and their members unloading. Each test keys its squads to a town of its own.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class SquadGameTest {
    private static final BlockPos CRATE = new BlockPos(2, 1, 2);

    private SquadGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    private static void ground(GameTestHelper h) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) h.setBlock(x, 0, z, Blocks.STONE);
    }

    private static WorkCrateBlockEntity crate(GameTestHelper h, ItemStack... stock) {
        h.setBlock(CRATE, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        WorkCrateBlockEntity crate = (WorkCrateBlockEntity) h.getBlockEntity(CRATE);
        for (int i = 0; i < stock.length; i++) crate.worker().setStackInSlot(i, stock[i]);
        return crate;
    }

    /** A townsperson on a new town's books as a builder. */
    private static TownspersonEntity soldier(GameTestHelper h, String townName) {
        TownspersonEntity mob = h.spawn(townsperson(), new BlockPos(4, 1, 4));
        mob.setOutfit("builder");
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), h.absolutePos(new BlockPos(4, 1, 4)), townName);
        Townsperson p = new Townsperson(mob.getUUID(), null);
        p.profession = "builder";
        town.settlement.people.add(p);
        return mob;
    }

    /** A player-created iron golem so Exile Commons does not convert and discard it as a village golem (#2916). */
    private static IronGolem golem(GameTestHelper h, BlockPos rel) {
        IronGolem g = EntityType.IRON_GOLEM.create(h.getLevel());
        if (g == null) throw new IllegalStateException("no iron golem");
        g.setPlayerCreated(true);
        BlockPos abs = h.absolutePos(rel);
        g.moveTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0, 0);
        h.getLevel().addFreshEntity(g);
        return g;
    }

    /** Squad 1 of a fresh town key, holding {@code members}, drawing on the crate. */
    private static Squads.Squad squad(GameTestHelper h, SquadData data, UUID town, Entity... members) {
        Squads squads = data.squads(town);
        squads.assign(1, java.util.Arrays.stream(members).map(Entity::getUUID).toList(), id -> true);
        squads.supply(1, OptionalLong.of(h.absolutePos(CRATE).asLong()));
        return squads.get(1).orElseThrow();
    }

    private static int count(WorkCrateBlockEntity crate, Item item) {
        int n = 0;
        for (int i = 0; i < crate.getContainerSize(); i++) if (crate.getItem(i).is(item)) n += crate.getItem(i).getCount();
        return n;
    }

    private static long coins(WorkCrateBlockEntity crate) {
        long n = 0;
        for (int i = 0; i < crate.getContainerSize(); i++) {
            if (crate.getItem(i).getItem() instanceof CoinItem c) n += c.kind.value * crate.getItem(i).getCount();
        }
        return n;
    }

    @GameTest(template = "field")
    public static void aSquadSoldierIsFedAndPaidFromItsCrate(GameTestHelper h) {
        ground(h);
        WorkCrateBlockEntity crate = crate(h, new ItemStack(Items.BREAD, 4), new ItemStack(CommonsRegistries.coin(Coins.Kind.SAPPHIRE)));
        TownspersonEntity mob = soldier(h, "Messhall");
        SettlementData settlements = SettlementData.get(h.getLevel().getServer());
        SettlementData.Town town = settlements.townAt(h.getLevel(), mob.blockPosition()).orElseThrow();
        try {
            long wage = Wages.soldier(town.settlement.wage(town.settlement.person(mob.getUUID()).orElseThrow(), DailyTick.professions,
                    DailyTick.goods), CommandConfig.soldierRate());
            long treasury = town.settlement.market.treasury();
            SquadData data = SquadData.get(h.getLevel().getServer());
            UUID key = UUID.randomUUID();
            Squads.Squad squad = squad(h, data, key, mob);
            h.assertFalse(Payday.serve(h.getLevel(), mob, squad, data), "a fed and paid soldier stays");
            Payday.serve(h.getLevel(), mob, squad, data); // a second check the same day takes nothing more
            long day = Payday.today(h.getLevel());
            SquadUpkeep u = data.upkeepIfAny(mob.getUUID()).orElseThrow();
            h.assertTrue(u.fedOn(day) && u.paidOn(day) && u.status(day) == SquadUpkeep.Status.OK, "today should be fed and paid");
            h.assertTrue(count(crate, Items.BREAD) == 3, "one bread a day from the crate, has " + count(crate, Items.BREAD));
            h.assertTrue(coins(crate) == Coins.SAPPHIRE - wage, "the crate should hold the sapphire bead's change after a wage of " + wage
                    + ", has " + coins(crate));
            h.assertTrue(town.settlement.market.treasury() == treasury + wage, "the wage goes into the town's treasury");
            data.squads(key).disband(1);
            data.tidy();
            h.succeed();
        } finally {
            settlements.forget(town.settlement.id);
        }
    }

    @GameTest(template = "field")
    public static void aSoldierLeavesItsSquadAfterThreeDryDays(GameTestHelper h) {
        ground(h);
        crate(h);
        TownspersonEntity mob = soldier(h, "Hungerford");
        SettlementData settlements = SettlementData.get(h.getLevel().getServer());
        SettlementData.Town town = settlements.townAt(h.getLevel(), mob.blockPosition()).orElse(null);
        try {
            SquadData data = SquadData.get(h.getLevel().getServer());
            UUID key = UUID.randomUUID();
            Squads.Squad squad = squad(h, data, key, mob);
            long today = Payday.today(h.getLevel());
            // Two unfed days behind it, paid yesterday: today, with the crate empty, is the third.
            data.upkeep(mob.getUUID(), new SquadUpkeep(new Wages.Account(today - 3, today - 1, Wages.QUIT_AFTER - 1),
                    new Wages.Account(today - 1, today - 2, 0)));
            mob.setData(CommandRegistries.ORDER, Order.hold(mob.blockPosition()));
            h.assertTrue(Payday.serve(h.getLevel(), mob, squad, data), "the third dry day should send it out of the squad");
            h.assertTrue(data.find(mob.getUUID()).isEmpty(), "it is in no squad");
            h.assertTrue(data.upkeepIfAny(mob.getUUID()).isEmpty(), "and owes nothing now");
            h.assertFalse(mob.hasData(CommandRegistries.ORDER), "its standing order ends, so it goes back to its role");
            h.assertTrue(data.squads(key).get(1).isPresent(), "the squad itself stays");
            data.squads(key).disband(1);
            h.succeed();
        } finally {
            if (town != null) settlements.forget(town.settlement.id);
        }
    }

    @GameTest(template = "field")
    public static void aGolemServesForNothing(GameTestHelper h) {
        ground(h);
        crate(h);
        IronGolem golem = golem(h, new BlockPos(4, 1, 4));
        SquadData data = SquadData.get(h.getLevel().getServer());
        UUID key = UUID.randomUUID();
        Squads.Squad squad = squad(h, data, key, golem);
        h.assertFalse(Payday.serve(h.getLevel(), golem, squad, data), "a golem never leaves for want of upkeep");
        h.assertTrue(data.upkeepIfAny(golem.getUUID()).isEmpty(), "a golem keeps no upkeep");
        data.squads(key).disband(1);
        h.succeed();
    }

    @GameTest(template = "field")
    public static void squadsSurviveSavingAndTheirMembersUnloading(GameTestHelper h) {
        ground(h);
        crate(h);
        IronGolem stays = golem(h, new BlockPos(3, 1, 4));
        IronGolem dies = golem(h, new BlockPos(5, 1, 4));
        SquadData data = SquadData.get(h.getLevel().getServer());
        UUID key = UUID.randomUUID();
        squad(h, data, key, stays, dies);
        data.squads(key).rename(1, "Wall");
        CompoundTag saved = data.save(new CompoundTag(), h.getLevel().registryAccess());
        SquadData loaded = SquadData.load(saved, h.getLevel().registryAccess());
        h.assertTrue(loaded.squads(key).all().equals(data.squads(key).all()), "squads should come back from the save as they were");
        stays.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        dies.discard();
        h.runAfterDelay(1, () -> {
            Squads.Squad wall = data.squads(key).get(1).orElseThrow();
            h.assertTrue(wall.members().equals(List.of(stays.getUUID())), "an unloaded member stays, a gone one leaves: " + wall.members());
            data.squads(key).disband(1);
            h.succeed();
        });
    }
}
