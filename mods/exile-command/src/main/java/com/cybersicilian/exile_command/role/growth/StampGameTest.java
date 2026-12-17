package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownRooms;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Buildings as plans (docs/plans/command-post-rts.md § 8 phase 7, #1925): a template stamped from the post is raised
 * from the town's barrels by its builders, and Commons reads what stands. The storehouse is typed as a storehouse; the
 * smithy and the mill report their features, so a town of 15 passes Village. Each runs in its own batch: the
 * buildings stand past the field template, east of it.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class StampGameTest {
    private static final int BUILDERS = 4;

    private StampGameTest() {
    }

    @GameTest(template = "field", timeoutTicks = 9000, batch = "stamp_storehouse")
    public static void aStampedStorehouseIsRaisedFromBarrelsAndTypedAStorehouse(GameTestHelper h) {
        Optional<Setup> s = setup(h, List.of("storehouse"));
        if (s.isEmpty()) return;
        h.succeedWhen(() -> {
            raised(h, s.get());
            RaiseGameTest.loadTown(h.getLevel(), s.get().town().center);
            TownRooms.refresh(h.getLevel(), s.get().town());
            if (s.get().town().settlement.rooms.getOrDefault(RoomType.STOREHOUSE, 0) <= 0) {
                h.fail("the raised storehouse should be typed a storehouse: " + s.get().town().settlement.rooms);
            }
        });
    }

    @GameTest(template = "field", timeoutTicks = 12000, batch = "stamp_features")
    public static void aStampedSmithyAndMillReportTheirFeaturesAndOpenTheTownTier(GameTestHelper h) {
        Optional<Setup> s = setup(h, List.of("smithy", "mill"));
        if (s.isEmpty()) return;
        h.succeedWhen(() -> {
            raised(h, s.get());
            SettlementData.Town town = s.get().town();
            RaiseGameTest.loadTown(h.getLevel(), town.center);
            TownRooms.refresh(h.getLevel(), town);
            // The blocks that make them a smithy and a mill are Tinkers' and Create's: a test game without those mods
            // raises both buildings and has nothing in them to report.
            boolean tinkers = net.neoforged.fml.ModList.get().isLoaded("tconstruct"), create = net.neoforged.fml.ModList.get().isLoaded("create");
            if (tinkers && !town.settlement.features.contains("smithy") || create && !town.settlement.features.contains("mill")) {
                h.fail("the smithy and the mill should report their features: " + town.settlement.features);
            }
            if (!tinkers || !create) return;
            if (Tier.of(15, town.settlement.features).ordinal() <= Tier.VILLAGE.ordinal()) h.fail("a town of 15 with both should pass Village");
        });
    }

    /** The town, its stamped sites, and where they stand. */
    private record Setup(SettlementData.Town town, TownBuilds.Town builds, List<TownBuilds.Site> sites,
                         List<net.minecraft.world.entity.PathfinderMob> builders) {
    }

    /** Why a template cannot be stamped centred on {@code at}: which of {@link Stamps#placement}'s checks refuses it. */
    static String why(ServerLevel level, CommonsTowns.View town, Stamps.Template t, BlockPos at) {
        int[] fp = t.footprint(0);
        int x0 = at.getX() - fp[0] / 2, z0 = at.getZ() - fp[1] / 2;
        Sites.Rect rect = new Sites.Rect(x0, z0, x0 + fp[0], z0 + fp[1]);
        int outside = 0, unloaded = 0, wet = 0;
        TownPlan.Ground ground = LiveGround.of(level, town);
        for (int x = rect.x0(); x < rect.x1(); x++) {
            for (int z = rect.z0(); z < rect.z1(); z++) {
                if (!town.contains(x, z)) outside++;
                if (!level.isLoaded(new BlockPos(x, 0, z))) unloaded++;
                else if (ground.wet(x, z)) wet++;
            }
        }
        boolean taken = TownBuilds.get(level).existing(town.id()).map(b -> b.sites.values().stream()
                .anyMatch(s -> Sites.rect(s).filter(r -> r.overlaps(rect, Stamps.MARGIN)).isPresent())).orElse(false);
        return " (footprint " + rect + ": " + outside + " columns off the town's land, " + unloaded + " not loaded, " + wet
                + " wet, dry with its shore " + TownPlan.dry(rect, ground, 1) + ", another site within the margin " + taken
                + ", level " + Sites.level(level, rect, ground) + ", origin " + Sites.origin(level, rect, ground, t.first()) + ")";
    }

    /** Flat ground, a town kept from growing on its own, the templates stamped in a row east of the field, and their cost in barrels. */
    private static Optional<Setup> setup(GameTestHelper h, List<String> names) {
        ServerLevel level = h.getLevel();
        int east = 14 + names.size() * 8;
        // The buildings stand past the field template, whose chunks alone the runner keeps loaded and ticking: a lot
        // in a chunk not loaded cannot be stamped, and a builder who walks off the ticking chunks freezes.
        com.cybersicilian.exile_core.gametest.Arena.forceLoad(h, new BlockPos(0, -2, -2), new BlockPos(east, 12, 10));
        RaiseGameTest.ownGround(h, new BlockPos(0, -2, -2), new BlockPos(east, 12, 10));
        RaiseGameTest.fence(h, new BlockPos(0, -2, -2), new BlockPos(east, 12, 10));
        for (int x = 0; x <= east; x++) {
            for (int z = -2; z <= 10; z++) {
                for (int y = -2; y <= 12; y++) h.setBlock(x, y, z, y <= 0 ? Blocks.STONE : y == 1 ? Blocks.DIRT : Blocks.AIR);
            }
        }
        BlockPos hall = h.absolutePos(new BlockPos(6, 2, 6));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Stampton");
        TownBuilds book = TownBuilds.get(level);
        TownBuilds.Town t = book.town(town.settlement.id);
        t.growth.noProjectsUntil = Long.MAX_VALUE;
        Optional<CommonsTowns.View> view = Stamps.townAt(level, hall);
        if (view.isEmpty()) {
            h.fail("the founded town should stand round its hall");
            return Optional.empty();
        }
        List<TownBuilds.Site> sites = new ArrayList<>();
        List<ItemStack> stock = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            ResourceLocation id = ExileCommand.id(Stamps.FOLDER + names.get(i));
            Optional<Stamps.Template> tpl = Stamps.template(h.getLevel(), view.get(), id);
            if (tpl.isEmpty()) {
                h.fail("no stamp template " + id + " in the loaded data");
                return Optional.empty();
            }
            Optional<StageSteps.Steps> steps = Fittings.steps(level, tpl.get().blueprint(), tpl.get().variant(), tpl.get().first());
            if (steps.isEmpty()) {
                h.fail("the template " + id + " has no structure (its blocks' mods may be missing)");
                return Optional.empty();
            }
            BlockPos at = h.absolutePos(new BlockPos(18 + i * 8, 2, 3));
            Optional<TownBuilds.Site> site = Stamps.stamp(level, view.get(), tpl.get(), at.getX(), at.getZ(), 0);
            if (site.isEmpty()) {
                h.fail("the template " + id + " should stand on flat town ground at " + at + why(level, view.get(), tpl.get(), at));
                return Optional.empty();
            }
            sites.add(site.get());
            steps.get().cost().forEach((item, n) -> RaiseGameTest.stacks(stock, item, n + 1));
        }
        RaiseGameTest.stacks(stock, Items.DIRT, 32);
        RaiseGameTest.barrels(h, stock);
        List<net.minecraft.world.entity.PathfinderMob> builders = new ArrayList<>();
        for (int i = 0; i < BUILDERS; i++) builders.add(RaiseGameTest.builder(h, new BlockPos(8, 2, 1 + 2 * i)));
        return Optional.of(new Setup(town, t, sites, builders));
    }

    /** Every stamped site is finished and its work gone. */
    private static void raised(GameTestHelper h, Setup s) {
        for (TownBuilds.Site site : s.sites()) {
            if (s.builds().works.containsKey(site.id) || !site.complete) {
                h.fail(site.blueprint + " is still going up" + RaiseGameTest.progress(h, s.builds(), site, s.builders()));
            }
        }
    }
}
