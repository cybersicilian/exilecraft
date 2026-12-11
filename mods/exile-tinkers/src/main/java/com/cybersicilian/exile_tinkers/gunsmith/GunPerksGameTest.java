package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Gun perks (#609) on a real Iron's Arms musket, headless with {@code ORG_GRADLE_PROJECT_withGuns=true} (skipped
 * without it): a silver round seats, a second ammo perk does not, and the musket's rounds then hit a zombie half
 * again as hard and a cow no harder; taking the perk out puts it back to plain. Kill Clip's window opens on a kill
 * and shuts after {@link GunPerks#KILL_WINDOW} ticks.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GunPerksGameTest {
    private GunPerksGameTest() {
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    @GameTest(template = "empty")
    public static void silverRoundHitsTheUndead(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        ItemStack musket = new ItemStack(item("irons_artifice:musket"));
        ItemStack silver = new ItemStack(item("exile_tinkers:silver_round"));
        ItemStack jhp = new ItemStack(item("exile_tinkers:jhp_round"));
        GunPerks perks = (GunPerks) com.cybersicilian.exile_tinkers.vise.Vise.fitter(musket, silver).orElse(null);
        if (perks == null || !perks.seat(musket, silver, null)) {
            helper.fail("a silver round did not seat in a musket");
            return;
        }
        if (perks.fits(musket, jhp)) {
            helper.fail("a second ammo perk fitted beside the silver round");
            return;
        }
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, 3, 2, 1);
        if (Math.abs(GunPerks.damage(musket, zombie) - 1.5) > 1e-9 || GunPerks.damage(musket, cow) != 1.0) {
            helper.fail("silver round: zombie x" + GunPerks.damage(musket, zombie) + ", cow x" + GunPerks.damage(musket, cow));
            return;
        }
        if (!perks.unseat(musket, null).is(silver.getItem()) || GunPerks.damage(musket, zombie) != 1.0) {
            helper.fail("taking the silver round out did not put the musket back to plain");
            return;
        }
        helper.succeed();
    }

    /** The on-kill path: Kill Clip adds nothing until its shooter kills, then a quarter for the window, then nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void killClipOpensAfterAKill(GameTestHelper helper) {
        if (!ModList.get().isLoaded("irons_artifice")) {
            helper.succeed();
            return;
        }
        ItemStack musket = new ItemStack(item("irons_artifice:musket"));
        ItemStack clip = new ItemStack(item("exile_tinkers:kill_clip"));
        GunPerks perks = (GunPerks) com.cybersicilian.exile_tinkers.vise.Vise.fitter(musket, clip).orElse(null);
        if (perks == null || !perks.seat(musket, clip, null)) {
            helper.fail("a kill clip did not seat in a musket");
            return;
        }
        net.minecraft.server.level.ServerPlayer shooter =
                net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 1);
        double before = GunPerks.damage(musket, new GunPerk.Hit(zombie, shooter, false, GunPerks.afterKill(shooter)));
        GunPerks.killed(shooter);
        double after = GunPerks.damage(musket, new GunPerk.Hit(zombie, shooter, false, GunPerks.afterKill(shooter)));
        if (before != 1.0 || Math.abs(after - 1.25) > 1e-9) {
            helper.fail("kill clip: before a kill x" + before + ", after x" + after);
            return;
        }
        helper.runAfterDelay(GunPerks.KILL_WINDOW + 1, () -> {
            if (GunPerks.afterKill(shooter)) {
                helper.fail("the kill window stayed open past " + GunPerks.KILL_WINDOW + " ticks");
            } else {
                helper.succeed();
            }
        });
    }
}
