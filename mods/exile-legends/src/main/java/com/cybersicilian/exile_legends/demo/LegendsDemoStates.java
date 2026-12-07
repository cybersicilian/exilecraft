package com.cybersicilian.exile_legends.demo;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_commons.demo.CommonsDemoStates;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.defense.ListeningDrumBlock;
import com.cybersicilian.exile_core.demo.DemoStates;
import com.cybersicilian.exile_core.demo.DemoStates.Result;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.FolkHooks;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.raids.roles.RaiderRoles;
import com.cybersicilian.exile_legends.realm.toll.TollPostBlock;
import com.cybersicilian.exile_legends.realm.toll.TollPostEntity;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Husk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Legends' demo states for the process test kits (#2564, {@link DemoStates}): a sapper digging toward a listening
 * drum, a toll post with its boom laid and a share set, a townsperson's death (their coffin drops at your feet) and an
 * event for a memorial to carve.
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class LegendsDemoStates {
    /** How far past the drum, the way the tester faces, the sapper starts: behind the kit's bank. */
    static final int SAPPER_FROM = 10;
    /** The toll a demo post takes, in permille (TollGameTest's). */
    static final int SHARE = 120;

    private LegendsDemoStates() {}

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        DemoStates.register("sapper", LegendsDemoStates::sapper);
        DemoStates.register("toll_post", LegendsDemoStates::tollPost);
        DemoStates.register("burial", LegendsDemoStates::burial);
        DemoStates.register("memorial_event", LegendsDemoStates::memorialEvent);
    }

    /** A husk sapper behind the bank, marching on the tester: it digs through the earth, and the drum hears it. */
    private static Result sapper(ServerPlayer p) {
        Optional<BlockPos> drum = DemoStates.near(p, s -> s.getBlock() instanceof ListeningDrumBlock);
        if (drum.isEmpty()) return Result.no("No listening drum near you.");
        ServerLevel level = p.serverLevel();
        Direction ahead = p.getDirection();
        BlockPos from = drum.get().relative(ahead, SAPPER_FROM);
        Husk husk = EntityType.HUSK.spawn(level, from, MobSpawnType.COMMAND);
        if (husk == null) return Result.no("The sapper could not be spawned.");
        husk.setPersistenceRequired();
        RaiderRoles.give(husk, RaidRole.SAPPER, null, drum.get().relative(ahead.getOpposite(), 4));
        return Result.ok("A sapper is digging toward you from behind the bank.");
    }

    /** The post's boom laid across the road and its share fixed, as a realm's post has. */
    private static Result tollPost(ServerPlayer p) {
        Optional<BlockPos> at = DemoStates.near(p, s -> s.getBlock() instanceof TollPostBlock);
        if (at.isEmpty() || !(p.serverLevel().getBlockEntity(at.get()) instanceof TollPostEntity post)) {
            return Result.no("No toll post near you.");
        }
        post.settle(p.serverLevel());
        post.fix(p.serverLevel(), SHARE, false);
        return Result.ok("The boom is down and the toll is " + SHARE / 10.0 + "%.");
    }

    /** A townsperson of the town you stand in dies here: their coffin drops at your feet with their death record. */
    private static Result burial(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        SettlementData.Town town = CommonsDemoStates.town(p);
        Townsperson person = CommonsDemoStates.townsperson(level, town, null, null, false);
        String name = FolkHooks.ensure(level.getServer(), town.settlement, person).name;
        FolkHooks.die(level.getServer(), new Towns.Found(town, person), "by misfortune", p.blockPosition());
        return Result.ok(name + " of " + town.settlement.name + " has died; their coffin is at your feet.");
    }

    /** The founding of the town you stand in goes in the Chronicle, so a memorial here has an event to carve. */
    private static Result memorialEvent(ServerPlayer p) {
        SettlementData.Town town = CommonsDemoStates.town(p);
        ChronicleData.record(p.serverLevel(), "town_founded", town.center, Map.of("town", town.settlement.name), List.of(), true);
        return Result.ok("The founding of " + town.settlement.name + " is in the Chronicle.");
    }
}
