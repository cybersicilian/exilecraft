package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The town's alarm in a real server, with Commons loaded (#1922): the bell, the rally point and what townsfolk do. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class AlarmGameTest {
    private AlarmGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** A stone floor and a town founded in the middle of it; the town's id. */
    private static UUID town(GameTestHelper h, String name) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        ServerLevel level = h.getLevel();
        return SettlementData.get(level.getServer()).found(level, h.absolutePos(new BlockPos(6, 1, 6)), name).settlement.id;
    }

    private static TownspersonEntity person(GameTestHelper h, BlockPos at, String job) {
        TownspersonEntity t = h.spawn(townsperson(), at);
        t.setOutfit(job);
        return t;
    }

    @GameTest(template = "field")
    public static void theBellCallsTheTownToBattle(GameTestHelper h) {
        UUID town = town(h, "Bellford");
        BlockPos bell = h.absolutePos(new BlockPos(6, 2, 10));
        h.getLevel().setBlockAndUpdate(bell, CommandRegistries.ALARM_BELL.get().defaultBlockState());
        Alarms.ring(h.getLevel(), bell);
        if (Alarms.state(h.getLevel(), town) != Alarm.State.BATTLE) h.fail("ringing the bell should raise the town to battle");
        if (!AlarmBook.get(h.getLevel()).find(town).flatMap(AlarmBook.Entry::muster).map(bell::equals).orElse(false)) {
            h.fail("the guards should muster at the bell that rang");
        }
        Alarms.set(h.getLevel(), town, Alarm.State.PEACE);
        h.succeed();
    }

    /** Under an alert a guard walks between the rally point and the centre. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void anAlertSendsAGuardToTheRallyPoint(GameTestHelper h) {
        UUID town = town(h, "Watchford");
        TownspersonEntity guard = person(h, new BlockPos(2, 1, 2), "smith");
        Roles.set(guard, RoleKind.GUARD);
        BlockPos rally = h.absolutePos(new BlockPos(10, 1, 10));
        Alarms.rally(h.getLevel(), town, rally);
        Alarms.set(h.getLevel(), town, Alarm.State.ALERT);
        h.succeedWhen(() -> {
            if (guard.distanceToSqr(Vec3.atBottomCenterOf(rally)) > 9) h.fail("the guard should reach the rally point");
            Alarms.set(h.getLevel(), town, Alarm.State.PEACE);
        });
    }

    /** In battle a townsperson goes into the roofed room the rally point stands in, and comes out at peace. */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void aBattleSheltersTheTownsfolkAtARoofedRallyPoint(GameTestHelper h) {
        UUID town = town(h, "Roofton");
        for (int x = 8; x <= 11; x++) for (int z = 8; z <= 11; z++) h.setBlock(x, 4, z, Blocks.STONE_BRICKS);
        TownspersonEntity civilian = person(h, new BlockPos(2, 1, 2), null);
        BlockPos rally = h.absolutePos(new BlockPos(9, 1, 9));
        Alarms.rally(h.getLevel(), town, rally);
        Alarms.set(h.getLevel(), town, Alarm.State.BATTLE);
        h.succeedWhen(() -> {
            if (civilian.distanceToSqr(Vec3.atBottomCenterOf(rally)) > 4) h.fail("the townsperson should shelter at the roofed rally point");
            if (Roles.task(civilian) != Task.SHELTERING) h.fail("it should show as sheltering");
            Alarms.set(h.getLevel(), town, Alarm.State.PEACE);
        });
    }

    /** Peace lets a sheltering townsperson go back to its day. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void peaceEndsTheShelter(GameTestHelper h) {
        UUID town = town(h, "Calmwick");
        TownspersonEntity civilian = person(h, new BlockPos(2, 1, 2), null);
        Alarms.set(h.getLevel(), town, Alarm.State.BATTLE);
        h.runAfterDelay(60, () -> {
            if (Roles.task(civilian) != Task.SHELTERING) h.fail("in battle a townsperson shelters");
            Alarms.set(h.getLevel(), town, Alarm.State.PEACE);
            h.succeedWhen(() -> {
                if (Roles.task(civilian) == Task.SHELTERING) h.fail("at peace it should stop sheltering");
            });
        });
    }
}
