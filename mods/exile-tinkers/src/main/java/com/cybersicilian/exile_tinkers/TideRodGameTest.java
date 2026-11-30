package com.cybersicilian.exile_tinkers;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Tinkers rod casts Tide's hook (#349; the Tide fork's change 5, {@code #tide:casts_tide_hook}), so it gets Tide's
 * fish tables, minigame and catch gates instead of Tinkers' own hook and vanilla loot. Runs only with Tide in the dev
 * run: {@code ./gradlew :exile-tinkers:runGameTestServer -PwithTide} (build {@code mods/tide} first, FORK.md);
 * without Tide it passes as skipped. Names no Tide class, so it compiles without the fork.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class TideRodGameTest {
    private static final ResourceLocation TIDE_BOBBER = ResourceLocation.fromNamespaceAndPath("tide", "fishing_bobber");
    private static final GameProfile ANGLER =
            new GameProfile(UUID.fromString("7a1d0000-0000-4000-8000-0000000349aa"), "tide_rod_test");

    private TideRodGameTest() {}

    @GameTest(template = "empty")
    public static void tinkersRodCastsTideHook(GameTestHelper h) {
        if (!ModList.get().isLoaded("tide")) {
            h.succeed();
            return;
        }
        ServerPlayer angler = FakePlayerFactory.get(h.getLevel(), ANGLER);
        Vec3 at = h.absoluteVec(new Vec3(1.5, 2, 1.5));
        angler.moveTo(at.x, at.y, at.z, 0, 30);
        ItemStack rod = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:fishing_rod")));
        angler.setItemInHand(InteractionHand.MAIN_HAND, rod);
        angler.gameMode.useItem(angler, h.getLevel(), rod, InteractionHand.MAIN_HAND);

        EntityType<?> bobber = BuiltInRegistries.ENTITY_TYPE.get(TIDE_BOBBER);
        AABB around = new AABB(BlockPos.containing(at)).inflate(16);
        List<Entity> hooks = h.getLevel().getEntities((Entity) null, around, e -> e instanceof Projectile p && p.getOwner() == angler);
        if (hooks.isEmpty()) h.fail("the Tinkers rod cast no hook");
        else if (hooks.stream().anyMatch(e -> e.getType() != bobber))
            h.fail("the Tinkers rod cast " + hooks.stream().map(e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())).toList()
                    + ", not Tide's " + TIDE_BOBBER);
        else {
            hooks.forEach(Entity::discard);
            h.succeed();
        }
    }
}
