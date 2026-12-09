package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormTable;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.pottery.KilnGameTest;
import com.hbm.ntm.rbmk.ColumnBlockEntity;
import com.hbm.ntm.rbmk.FuelRodItem;
import com.hbm.ntm.rbmk.RbmkReactor;
import com.hbm.ntm.rbmk.RbmkReactors;
import com.hbm.ntm.rbmk.RbmkRegistry;
import com.hbm.ntm.rbmk.sim.ColumnType;
import com.hbm.ntm.rbmk.sim.Rod;
import com.hbm.ntm.rbmk.sim.RodSpec;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** {@link HbmRbmkGameTest}'s body: loaded only with the port. */
final class HbmRbmkChecks {
    /** The smallest RBMK, a 3×3 core: the one the tests build. */
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("hbm", "rbmk_3");
    /** Ticks the rods are driven for: short of fully out at either speed (bare, 0.00277 a tick). */
    private static final int DRIVE = 100;

    private HbmRbmkChecks() {}

    /** A built frame, in test coordinates: the console (the controller) and the frame's box around it. */
    private record Frame(BlockPos controller, MultiblockPattern.Bounds bounds) {
        BlockPos at(int dx, int dy, int dz) { return controller.offset(dx, dy, dz); }
    }

    static void forms(GameTestHelper h) {
        Optional<ItemStack> hammer = ready(h);
        if (hammer.isEmpty()) return;
        Frame f = build(h, ColumnType.BLANK);
        try {
            FormedMasterBlockEntity m = form(h, f, hammer.get());
            h.assertTrue(m.definition().equals(ID), "the strike formed " + m.definition() + ", not " + ID);
            List<BlockPos> columns = HbmRbmk.columns(m);
            h.assertTrue(columns.size() == 9, "the formed RBMK keeps " + columns.size() + " columns, not 9");
            RbmkReactor r = HbmRbmk.reactor(m).orElseThrow();
            h.assertTrue(r.width() == 3 && r.depth() == 3, "the reactor opened over " + r.width() + "×" + r.depth() + " columns");
            h.assertTrue(r.console().equals(h.absolutePos(f.controller())), "the reactor's console is not the controller");
            h.assertFalse(r.tooBig(), "a 3×3 core reads too big for the console");
            h.succeed();
        } finally {
            clear(h, f);
        }
    }

    static void gapDoesNotForm(GameTestHelper h) {
        Optional<ItemStack> hammer = ready(h);
        if (hammer.isEmpty()) return;
        Frame f = build(h, ColumnType.BLANK);
        try {
            MultiblockPattern.Bounds b = f.bounds();
            h.setBlock(f.at(b.minX(), 0, b.minZ()), Blocks.AIR);   // the back corner of the shield
            h.assertTrue(strike(h, f, hammer.get()) != FormService.Outcome.FORMED, "an RBMK short one shield block formed");
            h.assertBlockNotPresent(FormRegistry.MASTER.get(), f.controller());
            h.assertBlockPresent(RbmkRegistry.CONSOLE.get(), f.controller());
            h.succeed();
        } finally {
            clear(h, f);
        }
    }

    static void speedUpgrade(GameTestHelper h) {
        Optional<ItemStack> hammer = ready(h);
        if (hammer.isEmpty()) return;
        Frame f = build(h, ColumnType.CONTROL);
        try {
            FormedMasterBlockEntity m = form(h, f, hammer.get());
            double slow = driven(h, m);
            h.setBlock(f.at(f.bounds().minX() - 1, 0, 0), KilnGameTest.upgrade("brass_speed_upgrade"));   // against the front shield
            double quick = driven(h, m);
            double speed = RbmkReactors.get(h.getLevel(), m.controllerPos()).orElseThrow().boost().rodSpeed();
            h.assertTrue(speed > 1, "a brass speed upgrade against the shield read as rod speed " + speed);
            h.assertTrue(quick > slow * 1.05, "a speed upgrade drove the rods to " + quick + ", without it " + slow);
            h.succeed();
        } finally {
            clear(h, f);
        }
    }

    static void meltdown(GameTestHelper h) {
        Optional<ItemStack> hammer = ready(h);
        if (hammer.isEmpty()) return;
        Frame f = build(h, ColumnType.FUEL);
        try {
            FormedMasterBlockEntity m = form(h, f, hammer.get());
            RbmkReactor r = HbmRbmk.reactor(m).orElseThrow();
            BlockPos centre = r.centre();
            for (BlockPos p : HbmRbmk.columns(m)) {
                RodSpec rod = p.equals(centre) ? RodSpec.RA226BE : RodSpec.MEU;   // a neutron source starts the core
                h.assertTrue(column(h, p).insertRod(new ItemStack(RbmkRegistry.ROD_ITEMS.get(rod).get())), "a fuel column took no rod");
            }
            double before = LandContamination.at(h.getLevel(), centre);
            r.lever(1);
            for (int t = 0; t < 20_000 && !r.melted(); t++) r.tick();
            h.assertTrue(r.melted(), "an uncontrolled formed core never melted down (hottest " + Math.round(r.last().hottest()) + " °C)");
            double after = LandContamination.at(h.getLevel(), centre);
            h.assertTrue(after > before, "the meltdown wrote no land contamination (" + before + " before, " + after + " after)");
            h.assertBlockNotPresent(FormRegistry.MASTER.get(), f.controller());
            h.succeed();
        } finally {
            clear(h, f);
        }
    }

    /**
     * #2821: a row of sources and breeders ({@code S U S T S}) opened as a reactor shows, on its panel, one bred buffer
     * per breeder kind beside condensate: the rod it becomes, filled by {@link RbmkReactor#breeding()}'s share bred.
     */
    static void breedingPanel(GameTestHelper h) {
        RodSpec[] row = {RodSpec.RA226BE, RodSpec.U238, RodSpec.RA226BE, RodSpec.TH232, RodSpec.RA226BE};
        List<BlockPos> cells = new java.util.ArrayList<>();
        for (int x = 0; x < row.length; x++) {
            BlockPos rel = new BlockPos(x + 1, 1, 1);
            h.setBlock(rel, RbmkRegistry.COLUMNS.get(ColumnType.FUEL).get());
            h.setBlock(rel.above(), RbmkRegistry.LID.get());
            cells.add(h.absolutePos(rel));
            h.assertTrue(column(h, cells.get(x)).insertRod(new ItemStack(RbmkRegistry.ROD_ITEMS.get(row[x]).get())), "a fuel column took no rod");
        }
        BlockPos console = h.absolutePos(new BlockPos(0, 1, 0));
        try {
            RbmkReactor r = RbmkReactors.open(h.getLevel(), console, cells, new net.minecraft.nbt.CompoundTag());
            for (int t = 0; t < 200; t++) r.tick();
            List<RbmkReactor.Breeding> bred = r.breeding();
            List<MachinePanel.Buffer> out = HbmRbmk.flow(r).out();
            h.assertTrue(bred.size() == 2 && out.size() == 3, "the panel shows " + out.size() + " buffers out for " + bred.size() + " breeder kinds");
            for (int i = 0; i < 2; i++) {
                RbmkReactor.Breeding b = bred.get(i);
                MachinePanel.Buffer buf = out.get(1 + i);
                h.assertTrue(buf.stack().is(RbmkRegistry.ROD_ITEMS.get(b.spec().bredInto()).get()), b.spec() + "'s buffer shows " + buf.stack());
                h.assertTrue(buf.stack().getCount() == b.rods(), b.spec() + "'s buffer counts " + buf.stack().getCount());
                h.assertTrue(b.bred() > 0 && Math.abs(buf.fill() - (float) b.bred()) < 1e-6, b.spec() + "'s buffer fills " + buf.fill() + ", bred " + b.bred());
            }
            h.succeed();
        } finally {
            RbmkReactors.close(h.getLevel(), console);
            for (BlockPos p : cells) {
                h.getLevel().setBlockAndUpdate(p.above(), Blocks.AIR.defaultBlockState());
                h.getLevel().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
        }
    }

    /**
     * #2821: a carried rod doses by its burnup. A spent MEU rod doses more than a fresh one, a fresh breeder nothing and
     * a half-bred one something, by the exposure data's own rows (state {@link HbmRodDose#BURNUP}).
     */
    static void spentRodDosesHotter(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), CARRIER);
        try {
            double fresh = carrying(p, new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.MEU).get()));
            double spent = carrying(p, FuelRodItem.stackOf(new Rod(RodSpec.MEU, 0, 0, 20, 20)));
            double breeder = carrying(p, new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.U238).get()));
            double halfBred = carrying(p, FuelRodItem.stackOf(new Rod(RodSpec.U238, RodSpec.BREED_DOSE / 2, 0, 20, 20)));
            h.assertTrue(fresh > 0, "a fresh MEU rod in a pocket doses nothing");
            h.assertTrue(spent > fresh * 2, "a spent MEU rod doses " + spent + ", a fresh one " + fresh);
            h.assertTrue(breeder == 0, "a fresh U-238 breeder doses " + breeder);
            h.assertTrue(halfBred > 0, "a half-bred U-238 breeder doses nothing");
            h.succeed();
        } finally {
            p.getInventory().clearContent();
        }
    }

    private static final GameProfile CARRIER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-000000002821"), "rbmk_rod_carrier_test");

    /** The carried radiation dose a second with only {@code stack} in the pocket. */
    private static double carrying(ServerPlayer p, ItemStack stack) {
        p.getInventory().clearContent();
        p.getInventory().setItem(0, stack);
        return SicknessSources.carriedDose(p, Sickness.RADIATION_SICKNESS);
    }

    /** The rods' level after {@value #DRIVE} ticks of the lever out, from all in, on a reactor opened afresh. */
    private static double driven(GameTestHelper h, FormedMasterBlockEntity m) {
        RbmkReactors.close(h.getLevel(), m.controllerPos());   // the next open reads the upgrades on its first tick
        List<BlockPos> columns = HbmRbmk.columns(m);
        for (BlockPos p : columns) {
            ColumnBlockEntity c = column(h, p);
            c.state.level = c.state.target = c.state.startLevel = 0;
        }
        RbmkReactor r = HbmRbmk.reactor(m).orElseThrow();
        r.lever(1);
        for (int t = 0; t < DRIVE; t++) r.tick();
        return column(h, columns.get(0)).state.level;
    }

    private static ColumnBlockEntity column(GameTestHelper h, BlockPos abs) {
        if (h.getLevel().getBlockEntity(abs) instanceof ColumnBlockEntity c) return c;
        throw new GameTestAssertException("no RBMK column at " + abs);
    }

    /** The hammer, or empty after passing as skipped when the definition or a forming hammer is missing. */
    private static Optional<ItemStack> ready(GameTestHelper h) {
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (MultiblockTable.INSTANCE.get(ID).isEmpty() || FormTable.INSTANCE.get(ID).isEmpty() || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("RBMK forming GameTest skipped: definition {} or a forming hammer missing", ID);
            h.succeed();
            return Optional.empty();
        }
        return hammer;
    }

    /** Strikes the console with the hammer and returns the formed master there; fails the test when nothing formed. */
    private static FormedMasterBlockEntity form(GameTestHelper h, Frame f, ItemStack hammer) {
        h.assertTrue(strike(h, f, hammer) == FormService.Outcome.FORMED, "a complete " + ID + " did not form");
        if (h.getLevel().getBlockEntity(h.absolutePos(f.controller())) instanceof FormedMasterBlockEntity m) return m;
        throw new GameTestAssertException("no formed master at the console");
    }

    private static FormService.Outcome strike(GameTestHelper h, Frame f, ItemStack hammer) {
        return FormService.strike(h.getLevel(), h.absolutePos(f.controller()), h.makeMockPlayer(GameType.SURVIVAL), hammer);
    }

    /**
     * Builds the definition at rotation 0 from each key's first matcher, the column cells (part {@link HbmRbmk#COLUMN})
     * as {@code columns}, which the column key's tag admits.
     */
    private static Frame build(GameTestHelper h, ColumnType columns) {
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(ID).orElseThrow().pattern();
        FormSpec spec = FormTable.INSTANCE.get(ID).orElseThrow();
        MultiblockPattern.Bounds b = pattern.bounds(0);
        Frame f = new Frame(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()), b);
        Block column = RbmkRegistry.COLUMNS.get(columns).get();
        h.setBlock(f.controller(), first(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0)) {
            Block block = HbmRbmk.COLUMN.equals(spec.parts().get(c.key())) ? column : first(pattern.keys().get(c.key()));
            h.setBlock(f.at(c.dx(), c.dy(), c.dz()), block);
        }
        return f;
    }

    /** A key's first matcher's block (a tag's first block); air for anything else. */
    private static Block first(@Nullable List<BlockMatcher> matchers) {
        if (matchers == null || matchers.isEmpty()) return Blocks.AIR;
        BlockMatcher m = matchers.get(0);
        ResourceLocation id = ResourceLocation.tryParse(m.value());
        if (id == null) return Blocks.AIR;
        return switch (m.kind()) {
            case EXACT -> BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
            case TAG -> BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, id))
                    .flatMap(set -> set.stream().findFirst()).map(holder -> holder.value()).orElse(Blocks.AIR);
            case AIR, ANY -> Blocks.AIR;
        };
    }

    /** Clears the frame's box with a margin for the upgrade, debris and fire; the master first, so it unforms cleanly. */
    private static void clear(GameTestHelper h, Frame f) {
        MultiblockPattern.Bounds b = f.bounds();
        h.setBlock(f.controller(), Blocks.AIR);
        for (BlockPos p : BlockPos.betweenClosed(f.at(b.minX() - 1, b.minY(), b.minZ() - 1), f.at(b.maxX() + 1, b.maxY() + 2, b.maxZ() + 1)))
            h.setBlock(p, Blocks.AIR);
        h.killAllEntitiesOfClass(ItemEntity.class);
    }
}
