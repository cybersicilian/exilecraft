package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.form.FacadeItem;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FrameOptics;
import com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;
import com.cybersicilian.exile_core.multiblock.form.FrameTelemetry;
import com.cybersicilian.exile_core.multiblock.form.PanelGrade;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Private, separate full-pack case. Fit through normal item interactions and recover the same part. */
final class BoreLensFixture {
    private final GameTestHelper h;
    private final ServerPlayer player;
    private final Block frames;
    private final BlockPos lens;
    private final ItemStack receiver;
    private static final Direction FACE = Direction.NORTH;

    BoreLensFixture(GameTestHelper h) {
        this.h = h;
        player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "bore_optics"));
        h.assertTrue(!player.getAbilities().instabuild && player.mayBuild(), "need survival inventory");
        frames = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        lens = h.absolutePos(new BlockPos(2, 4, 4));
        receiver = FacadeItem.stack(Role.OPTICAL, PanelGrade.BRONZE);
    }

    BlockPos port(BlockPos head) {
        h.assertTrue(head.equals(lens.north(4)), "side-on head outside fixture");
        return lens.south().east();
    }

    BlockPos seat() { return lens; }

    private void use(BlockPos cell, Direction side, ItemStack stack) {
        var level = h.getLevel();
        var eye = cell.relative(side, 2).getCenter();
        player.setPos(eye.x, eye.y - 1.55, eye.z);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.assertTrue(player.canInteractWithBlock(cell, 1), "face out of reach");
        var hit = new BlockHitResult(cell.getCenter().add(Vec3.atLowerCornerOf(side.getNormal()).scale(.5)),
                side, cell, false);
        level.getBlockState(cell).useItemOn(stack, level, player, InteractionHand.MAIN_HAND, hit);
    }

    private FormedPartBlockEntity member(BlockPos pos) {
        if (!h.getLevel().getBlockState(pos).is(frames)
                || !(h.getLevel().getBlockEntity(pos) instanceof FormedPartBlockEntity cell) || !cell.fitted())
            throw new AssertionError("missing structural frame at " + pos);
        return cell;
    }

    private void install(BlockPos pos, Direction side, Role role, ItemStack stock) {
        h.assertTrue(stock.getCount() == 1, "one fitting per paid face");
        use(pos, side, stock);
        h.assertTrue(stock.isEmpty() && member(pos).rack().role(side) == role, "unpaid or wrong fitting " + role);
    }

    void prepare(BlockPos port) {
        var level = h.getLevel();
        var pattern = com.cybersicilian.exile_core.multiblock.MultiblockTable.INSTANCE.get(DeepBore.ID)
                .orElseThrow().pattern();
        int count = 0;
        for (var cell : pattern.cellsOf('C', 0)) {
            var at = port.offset(cell.dx(), cell.dy(), cell.dz());
            level.setBlockAndUpdate(at, frames.defaultBlockState());
            count++;
        }
        h.assertTrue(count == 8 && level.getBlockState(lens).is(frames), "wrong structural drawing");
        // The aperture needs a free approach. Failed placement must preserve both items.
        ItemStack paid = receiver.copy();
        level.setBlockAndUpdate(lens.north(), Blocks.BEDROCK.defaultBlockState());
        use(lens, FACE, paid);
        h.assertTrue(paid.getCount() == 1 && level.getBlockState(lens).is(frames), "charged for an obstructed lens");
        level.removeBlock(lens.north(), false);
        install(lens, FACE, Role.OPTICAL, paid);
        h.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, lens, FACE) == null,
                "loose lens leaked electrical access");
    }

    void formed(FormedMasterBlockEntity bore) {
        var c = bore.getBlockPos();
        h.assertTrue(bore.frameOffsets().size() == 8 && bore.originalAt(lens.subtract(c)).is(frames),
                "formation replaced a structural member");
        install(c.offset(0, -3, -1), Direction.NORTH, Role.PANEL, FacadeItem.stack(Role.PANEL, PanelGrade.BRONZE));
        install(c.offset(1, -3, 0), Direction.EAST, Role.OUTPUT, FacadeItem.stack(Role.OUTPUT, PanelGrade.STEEL));
        install(c.offset(1, 0, -1), Direction.EAST, Role.DRAIN, FacadeItem.stack(Role.DRAIN, PanelGrade.STEEL));
        check(bore, true);
        var links = FrameTelemetry.connections(bore);
        for (var kind : new MachinePanel.Link[]{MachinePanel.Link.ITEM_OUT, MachinePanel.Link.FLUID_OUT})
            h.assertTrue(links.stream().anyMatch(p -> p.link() == kind), "unbound hatch " + kind);
    }

    private void check(FormedMasterBlockEntity bore, boolean installed) {
        var part = member(lens);
        h.assertTrue(!FrameOptics.controllerOpen(bore) && FrameOptics.protects(part), "bypass or mining");
        h.assertTrue(FrameOptics.mounted(part) == installed
                && part.rack().role(FACE) == (installed ? Role.OPTICAL : Role.FRAME), "stale lens");
        var ports = FrameTelemetry.connections(bore);
        h.assertTrue(ports.stream().filter(p -> p.link() == MachinePanel.Link.BEAM && lens.equals(p.at())
                && p.face() == FACE).count() == (installed ? 1 : 0), "wrong optical endpoint");
        h.assertTrue(h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, lens, FACE) == null,
                "an optical window must not expose FE");
        long saved = BeamCharge.get(bore);
        h.assertTrue(FrameOptics.receive(part, lens.north(4).getCenter(), 128) == 0 && BeamCharge.get(bore) == saved,
                "unfunded credit outside the native firing path");
    }

    void remove(FormedMasterBlockEntity bore) {
        use(lens, FACE, FormGameTest.hammer());
        check(bore, false);
        h.assertTrue(player.getInventory().countItem(receiver.getItem()) == 1, "missing or duplicated recovered lens");
    }

    void refit(FormedMasterBlockEntity bore) {
        var inv = player.getInventory();
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            if (!inv.getItem(slot).is(receiver.getItem())) continue;
            install(lens, FACE, Role.OPTICAL, inv.removeItem(slot, 1));
            h.assertTrue(inv.countItem(receiver.getItem()) == 0, "refit left a duplicate");
            check(bore, true);
            return;
        }
        throw new AssertionError("lost lens during interruption");
    }
}
