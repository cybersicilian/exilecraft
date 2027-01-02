package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.belt.BeltDrive;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import com.cybersicilian.exile_core.multiblock.form.DriveAttachments;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * Belt Mk1, the drive pulley (#2383, docs/plans/belt-power.md § Mk1): a belt run from a wire, with speed control, at
 * Act 3. The belt's drive axis beside its body ({@link BeltBodies}); the rules are exile-rules {@link BeltDrive}.
 *
 * <ul>
 *   <li><b>Fitting:</b> a wrench in the main hand and a drive pulley in the off hand, used on a belt's end pulley (or a
 *       pulley along it), fits it in place. The belt keeps its length, items, funnels and tunnels; the shaft that fed
 *       it can go. One a belt.</li>
 *   <li><b>Direction:</b> the wrench alone on the fitted pulley flips which way it runs. Sneaking with the wrench and an
 *       empty off hand takes it back off; breaking the belt drops it ({@code BeltDriveDropMixin}).</li>
 *   <li><b>Plate and panel (#2680):</b> a plate on its motor drum reads speed, buffer and signal; an empty hand on it
 *       opens the panel, with Run/Hold and the direction ({@link BeltDrivePanel}). The drum and its turning fan are drawn
 *       on Create's belt renderer ({@code client/DrivePulleyRenderer}).</li>
 *   <li><b>Power:</b> wires feed it on any side ({@link DrivePulley#face()}); it draws what the electric motor would for
 *       that speed, without the motor's loss, only while it runs. Short of power the belt stops and holds its items.</li>
 *   <li><b>Speed:</b> a signal 0-15 beside the pulley sets the belt from stopped to its body's cap; with no signal source
 *       beside it, it runs at the cap.</li>
 *   <li><b>Never a motor:</b> it sets the belt's own speed ({@code BeltDriveMixin} overrides the segments'
 *       {@code getSpeed}) and puts nothing into the shaft network, so it never turns a shaft out of the belt.</li>
 * </ul>
 *
 * <p><b>Belt Mk2, the beam face (#2386, § Mk2, Act 7):</b> the wrench in the main hand and a beam face in the off hand,
 * used on a fitted drive pulley, fits the face to it. Create's belt is in {@code #oritech:laser_powered}, and the beam
 * on it goes to {@link #beam}: an Enderic Laser (or a Laser Mirror's bounce) aimed at the pulley's segment runs the belt
 * with no wire, at the speed its signal and panel set, while the shot covers its need ({@code BeltDrive.beamRuns}). A
 * beam on a belt with no face is held, not cut, as on a formed machine's controller. Sneak-wrenching takes the pulley and
 * its face off together.
 *
 * <p>Loaded only with Create ({@code CreateCompat}). A driven belt handed to the factory engine goes as the engine's
 * {@code wire} drive ({@link #unattended}, Exile Compat's {@code ManifoldBelts}, #2680): its setpoint, and the draw at
 * full speed from the line's energy store at the pulley. A beam-fed one goes as its {@code beam} drive, drawing from the
 * line's store at the emitter its last shot came from.
 */
public final class BeltDrives {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredItem<Item> DRIVE_PULLEY = ITEMS.register("drive_pulley", DriveAttachments::pulley);
    /** Belt Mk2 (#2386): fitted to a drive pulley, it runs the belt from a laser beam. */
    public static final DeferredItem<Item> BEAM_FACE = ITEMS.register("beam_face", DriveAttachments::lens);
    /** The hint a fitted pulley fires, as {@code place} of the item (Act 3 tab node). */
    public static final String FITTED = "exile_core:drive_pulley";
    /** The hint a fitted beam face fires, as {@code place} of the item (Act 7 tab node). */
    public static final String FITTED_BEAM = "exile_core:beam_face";
    /** How often, in ticks, every segment's drive is checked against the pulley's (a lengthened belt's new segments). */
    private static final int RESYNC = 40;

    /**
     * A driven belt as the factory engine runs it unattended: where its pulley is, its setpoint (0-15 of 256 RPM), whether
     * a beam face runs it, and then the emitter its last shot came from (null: none seen yet).
     */
    public record Unattended(BlockPos pulley, int setpoint, boolean beam, @Nullable BlockPos from) {}

    private BeltDrives() {}

    public static void init(IEventBus modBus, IEventBus game) {
        DriveAttachments.init(modBus);
        ITEMS.register(modBus);
        BeamCharge.register();
        modBus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, AllBlockEntityTypes.BELT.get(), BeltDrives::face));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeSections.MACHINERY) return;
            e.accept(DRIVE_PULLEY);
            e.accept(BEAM_FACE);
        });
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> BeamCharge.registerSink(AllBlocks.BELT.get(), BeltDrives::beam)));
        game.addListener(BeltDrives::onUse);
        MachinePanels.addHost(BeltDrivePanel::at);
    }

    /** The pulley's wire face, on the segment it is fitted to; never on the null side (a beam is not a wire), nor with a beam face. */
    private static @Nullable IEnergyStorage face(BeltBlockEntity be, @Nullable Direction side) {
        if (side == null || !(be instanceof BeltDriveHolder h)) return null;
        DrivePulley p = h.exile$pulley();
        return p == null ? null : p.face();
    }

    /** Server, each tick of the segment holding {@code pulley}: read the signal now and then, pay, set the belt's speed. */
    public static void tick(BeltBlockEntity be, DrivePulley pulley) {
        Level level = be.getLevel();
        if (level == null) return;
        long now = level.getGameTime();
        if (now % BeltDrive.LOOK_EVERY == 0 || Float.isNaN(pulley.running)) pulley.look(level, be.getBlockPos());
        BeltBlockEntity controller = be.getControllerBE();
        boolean still = BeltDrivePanel.held(be) || controller != null && BeltHolds.held(controller);
        int want = still ? 0 : BeltDrive.rpm(BeltBodies.of(be), pulley.controlled, pulley.signal);
        int run;
        if (pulley.beam) {
            run = BeltDrive.beamRuns(want, now, pulley.landed, pulley.shot) ? want : 0;
        } else {
            int draw = BeltDrive.drawAt(want, now);
            run = want > 0 && pulley.stored >= draw ? want : 0;
            if (run > 0) pulley.stored -= draw;
        }
        float signed = BeltDrivePanel.reversed(be) ? -run : run;
        if (signed != pulley.running || now % RESYNC == 0) set(be, true, signed);
        pulley.running = signed;
        if (Math.floorMod(now + be.getBlockPos().asLong(), MachinePlates.REFRESH_TICKS) == 0) BeltDrivePanel.of(be).ifPresent(BeltDrivePanel::refreshPlate);
    }

    /**
     * The drive of {@code any}'s belt as the factory engine takes it (#2680): its pulley's cell and the setpoint for the
     * speed it is set to (held: 0), whether or not the wire powers it now. Empty for a belt no pulley drives.
     */
    public static Optional<Unattended> unattended(BeltBlockEntity any) {
        BeltBlockEntity controller = any.getControllerBE();
        if (controller == null) return Optional.empty();
        for (int i = 0; i < controller.beltLength; i++) {
            BeltBlockEntity seg = BeltHelper.getBeltAtSegment(controller, i);
            if (!(seg instanceof BeltDriveHolder h) || h.exile$pulley() == null) continue;
            DrivePulley p = h.exile$pulley();
            int rpm = BeltDrivePanel.held(seg) ? 0 : BeltDrive.rpm(BeltBodies.of(seg), p.controlled, p.signal);
            return Optional.of(new Unattended(seg.getBlockPos().immutable(), BeltDrive.setpoint(rpm), p.beam, p.from));
        }
        return Optional.empty();
    }

    /** Sets every segment of {@code any}'s belt driven at {@code rpm}, or not driven; sends only the segments that change. */
    static void set(BeltBlockEntity any, boolean driven, float rpm) {
        BeltBlockEntity controller = any.getControllerBE();
        if (controller == null) return;
        for (int i = 0; i < controller.beltLength; i++) {
            BeltBlockEntity seg = BeltHelper.getBeltAtSegment(controller, i);
            if (!(seg instanceof BeltDriveHolder h)) continue;
            if (h.exile$driven() == driven && (!driven || h.exile$driveRpm() == rpm)) continue;
            h.exile$setDrive(driven, driven ? rpm : 0f);
            seg.setChanged();
            seg.sendData();
        }
    }

    /** Whether any segment of {@code any}'s belt holds a drive pulley. */
    static boolean hasPulley(BeltBlockEntity any) {
        BeltBlockEntity controller = any.getControllerBE();
        if (controller == null) return false;
        for (int i = 0; i < controller.beltLength; i++) {
            if (BeltHelper.getBeltAtSegment(controller, i) instanceof BeltDriveHolder h && h.exile$pulley() != null) return true;
        }
        return false;
    }

    /** Whether the belt block at this state is a pulley a drive fits: an end, or a pulley along it. */
    static boolean isPulley(BlockState state) {
        if (!state.hasProperty(BeltBlock.PART)) return false;
        BeltPart part = state.getValue(BeltBlock.PART);
        return part == BeltPart.START || part == BeltPart.END || part == BeltPart.PULLEY;
    }

    /**
     * The beam on a Create belt (#2386), from the fork's {@code BeamSinks}: a segment holding a pulley with a beam face
     * takes the whole shot and notes it; any other segment takes none, so the beam is held there, not cut.
     */
    private static long beam(BlockEntity be, long fe) {
        if (!(be instanceof BeltDriveHolder h) || h.exile$pulley() == null || be.getLevel() == null) return 0;
        return h.exile$pulley().take(fe, be.getLevel().getGameTime(), BeamCharge.source());
    }

    /**
     * Takes the pulley off {@code seg}, stops the belt it drove, and hands back the item, and its beam face if one was
     * fitted (dropped when {@code to} is null).
     */
    public static void remove(ServerLevel level, BeltBlockEntity seg, @Nullable ServerPlayer to) {
        if (!(seg instanceof BeltDriveHolder h) || h.exile$pulley() == null) return;
        boolean beam = h.exile$pulley().beam;
        h.exile$setPulley(null);
        set(seg, false, 0f);
        h.exile$setDrive(false, 0f);
        BlockPlates.refresh(seg, Optional.empty());
        seg.setChanged();
        seg.sendData();
        level.invalidateCapabilities(seg.getBlockPos());
        give(level, seg.getBlockPos(), to, new ItemStack(DRIVE_PULLEY.get()));
        if (beam) give(level, seg.getBlockPos(), to, new ItemStack(BEAM_FACE.get()));
    }

    private static void give(ServerLevel level, BlockPos pos, @Nullable ServerPlayer to, ItemStack back) {
        if (to == null || !to.getInventory().add(back)) Block.popResource(level, pos, back);
    }

    /** A wrench on a belt pulley: fit (drive pulley or beam face in the off hand), flip, or sneak to take it off. */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!(e.getLevel() instanceof ServerLevel level) || !e.getItemStack().is(Tags.Items.TOOLS_WRENCH)) return;
        BlockPos pos = e.getPos();
        ItemStack off = p.getOffhandItem();
        boolean facing = off.is(BEAM_FACE.get());
        boolean fitting = off.is(DRIVE_PULLEY.get());
        if (!fitting && !facing && !off.isEmpty()) return;
        BeltBlockEntity seg = BeltHelper.getSegmentBE(level, pos);
        if (!(seg instanceof BeltDriveHolder h)) return;
        DrivePulley fitted = h.exile$pulley();
        if (!fitting && !facing && fitted == null) return; // Create's own wrench
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        p.swing(InteractionHand.MAIN_HAND, true);
        if (facing) {
            if (fitted == null) Cue.no(p, pos, Why.PLACE); // a beam face fits only a fitted drive pulley
            else fitBeam(level, seg, fitted, p, off);
            return;
        }
        if (!fitting) {
            if (p.isShiftKeyDown()) {
                remove(level, seg, p);
                level.playSound(null, pos, SoundEvents.COPPER_BREAK, SoundSource.BLOCKS, 0.8f, 0.9f);
                return;
            }
            BeltDrivePanel.flip(seg);
            Vec3 at = Vec3.atCenterOf(pos).add(0, 0.4, 0);
            Cue.burst(level, at, SoundEvents.COPPER_BULB_TURN_ON, 0.6f, BeltDrivePanel.reversed(seg) ? 0.8f : 1.2f, ParticleTypes.ELECTRIC_SPARK, 6);
            return;
        }
        if (!isPulley(level.getBlockState(pos))) {
            Cue.no(p, pos, Why.PLACE);
            return;
        }
        if (fitted != null || hasPulley(seg)) {
            Cue.no(p, pos, Why.DONE);
            return;
        }
        DrivePulley fresh = new DrivePulley();
        h.exile$setPulley(fresh);
        fresh.look(level, pos);
        BeltDrivePanel.of(seg).ifPresent(BeltDrivePanel::refreshPlate);
        seg.setChanged();
        seg.sendData();
        level.invalidateCapabilities(pos);
        Beats.beat(p, WorkBeat.CLAMP, "mechanical");
        if (!p.getAbilities().instabuild) off.shrink(1);
        level.playSound(null, pos, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 1.0f, 1.1f);
        ExileHints.fire(p, "place", FITTED);
    }

    /** Fits the beam face in {@code off} to the pulley {@code fitted} on {@code seg}; one a pulley. */
    private static void fitBeam(ServerLevel level, BeltBlockEntity seg, DrivePulley fitted, ServerPlayer p, ItemStack off) {
        BlockPos pos = seg.getBlockPos();
        if (fitted.beam) {
            Cue.no(p, pos, Why.DONE);
            return;
        }
        fitted.fitBeam();
        BeltDrivePanel.of(seg).ifPresent(BeltDrivePanel::refreshPlate);
        seg.setChanged();
        seg.sendData();
        level.invalidateCapabilities(pos);
        Beats.beat(p, WorkBeat.CLAMP, "mechanical");
        if (!p.getAbilities().instabuild) off.shrink(1);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 1.2f);
        ExileHints.fire(p, "place", FITTED_BEAM);
    }
}
