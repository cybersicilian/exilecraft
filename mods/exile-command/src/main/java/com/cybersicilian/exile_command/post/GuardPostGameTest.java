package com.cybersicilian.exile_command.post;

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
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Guard posts (#1923; docs/plans/command-post-rts.md §8 phase 3): a posted guard goes back to its post after a fight,
 * and when a posted guard falls the next guard takes the post. With Commons loaded, so the posts reach the town's books.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class GuardPostGameTest {
    private static final BlockPos POST = new BlockPos(10, 1, 10);

    private GuardPostGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    private static UUID town(GameTestHelper h, String name) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        ServerLevel level = h.getLevel();
        return SettlementData.get(level.getServer()).found(level, h.absolutePos(new BlockPos(6, 1, 6)), name).settlement.id;
    }

    private static TownspersonEntity guard(GameTestHelper h, BlockPos at) {
        TownspersonEntity t = h.spawn(townsperson(), at);
        t.setOutfit("smith");
        Roles.set(t, RoleKind.GUARD);
        return t;
    }

    private static boolean onPost(GameTestHelper h, TownspersonEntity g) {
        return g.distanceToSqr(Vec3.atBottomCenterOf(h.absolutePos(POST))) <= 4;
    }

    @GameTest(template = "field", timeoutTicks = 600)
    public static void aPostedGuardGoesBackToItsPostAfterAFight(GameTestHelper h) {
        UUID town = town(h, "Wardley");
        TownspersonEntity g = guard(h, new BlockPos(2, 1, 2));
        if (!Posts.add(h.getLevel(), town, h.absolutePos(POST))) h.fail("the post should be set");
        if (Posts.postOf(h.getLevel(), g).isEmpty()) h.fail("the one guard should be given the post");
        h.runAfterDelay(140, () -> {
            Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(9, 1, 6));
            h.runAfterDelay(60, () -> {
                z.discard(); // the fight is over, however it went
                h.succeedWhen(() -> {
                    if (!onPost(h, g)) h.fail("the guard should be back at its post");
                    if (Roles.task(g) != Task.ON_POST) h.fail("it should show as on its post, shows " + Roles.task(g));
                });
            });
        });
    }

    @GameTest(template = "field", timeoutTicks = 700)
    public static void aFallenGuardsPostIsTakenByTheNext(GameTestHelper h) {
        UUID town = town(h, "Holdfast");
        TownspersonEntity first = guard(h, new BlockPos(9, 1, 9));
        TownspersonEntity next = guard(h, new BlockPos(1, 1, 1));
        Posts.add(h.getLevel(), town, h.absolutePos(POST));
        if (Posts.postOf(h.getLevel(), first).isEmpty()) h.fail("the guard nearest the post should take it");
        if (Posts.postOf(h.getLevel(), next).isPresent()) h.fail("one post, one guard on it");
        first.discard(); // fallen
        h.succeedWhen(() -> {
            if (Posts.postOf(h.getLevel(), next).isEmpty()) h.fail("the next guard should be given the post");
            if (!onPost(h, next)) h.fail("and stand it");
        });
    }
}
