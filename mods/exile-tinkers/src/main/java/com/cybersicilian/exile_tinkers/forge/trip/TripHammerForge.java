package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.CycleRemainder;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.ForgeEvents;
import com.cybersicilian.exile_tinkers.forge.ForgeTable;
import com.cybersicilian.exile_tinkers.forge.Heat;
import com.cybersicilian.exile_tinkers.forge.Smith;
import com.cybersicilian.exile_tinkers.forge.Work;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlock;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlockEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The trip-hammer forge, the smithy's tier 4 (#2299; docs/crafting-stations.md § Smithy, docs/multiblocks.md). Its
 * frame is {@code exile_core:trip_hammer_forge}: a hearth ({@code forge}), a fan for bellows ({@code bellows}) and a
 * cam shaft ({@code shaft}) in a timber frame. The anvil stands in front of the hearth outside the frame, a real anvil,
 * so the hand forge works on it unchanged: lay a piece, turn the part wheel, strike by hand. Formed, while Create
 * rotation turns the shaft, the hammer strikes that piece once per cam turn with the hand blow's own rule
 * ({@link WorkpieceBlockEntity#blow}) at the pixel a good blow would take ({@link DrawGrid#bestBlow}).
 *
 * <p>A smith guides the piece under the hammer: it strikes only with a player within {@link #SMITH_REACH} blocks and
 * only metal at working heat (or metal that cold-works), so it never cracks a cooled piece. The blows are that smith's,
 * graded by their Smithing and paying the finished part's XP exactly as hand strikes do. The hearth burns at Fire, and
 * at Hot while the drive turns the bellows. Unformed, nothing here runs: the smithy works as tier 3.
 *
 * <p>Client: {@link FormedMachine#data()} holds {@code arm} (degrees the head is raised at the top of a lift, 0 at
 * rest), {@code period} (ticks per blow, 0 when still) and {@code struck} (game time of the last blow); the arm model
 * ({@code exile_core:formed/trip_hammer_forge_arm}) is drawn at {@code arm * min(1, (time - struck) / period)}.
 *
 * <p>Panel (#2552): the shaft carries the machine's plate (heat and drive speed, seen by everyone near) and an empty
 * hand on it opens the panel ({@link TripHammerPanel}). Its settings drive the hammer: Hold, or the redstone rule, stops
 * it; pace strikes every cam turn or every second one. Speed upgrades against the frame shorten the cam's period (read
 * every {@link #UPGRADE_TICKS} into {@code work_time}). The Record counts blows struck.
 *
 * <p>Hub (#2674): the forge is also the smithy's process hub ({@link SmithyHub}). Its Recipe band lists the parts the
 * room's metal makes; a pick starts a job the hub's courier carries through the bloomery, the hearth, this anvil, the
 * quench and the assembly bench, each a row on the Jobs band. The arm's blows on a hub-laid piece count off its job.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class TripHammerForge implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("exile_core", "trip_hammer_forge");
    public static final String FORGE = "forge", BELLOWS = "bellows", SHAFT = "shaft";
    public static final String ARM = "arm", PERIOD = "period", STRUCK = "struck", WORK_TIME = "work_time";
    /** How often the upgrades against the frame are read again. */
    static final int UPGRADE_TICKS = 100;
    /** How far the head rises at the top of a lift, in degrees about the helve's pin. */
    static final float RAISE = 20f;
    /** How near a smith must stand to guide the piece. */
    static final double SMITH_REACH = 5.0;
    /** Ticks of heating one held use gives (the client's repeat rate, as at any fire). */
    static final int HEAT_STEP = 4;
    /** One blow per cam turn: ticks per minute over RPM. */
    static final float TICKS_PER_MINUTE = 1200f;
    /** Drive load in Create stress units per RPM while the cam and bellows run. */
    static final float STRESS = 8f;

    @SubscribeEvent
    static void setup(FMLCommonSetupEvent event) {
        FormBehaviours.register(ID, new TripHammerForge());
        MachineActivity.serverOnly(ID, SmithyHub.JOBS);
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the forge and bellows show how hot the hearth burns, as a click shows. */
    @Override
    public Tell tell(FormedMachine machine, String part) {
        if (!part.equals(FORGE) && !part.equals(BELLOWS)) {
            return null;
        }
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.HEAT, hearth(machine).celsius() / HeatLevel.HOT.celsius()));
    }

    private static final String ALIGNED = "trip_aligned_v1";
    private static final ResourceLocation FAN = ResourceLocation.fromNamespaceAndPath("create", "encased_fan");

    /** New framed installations must put the cam on the front-back axis and point the fan at the hearth. */
    @Override
    public boolean canForm(Level level, BlockPos controller, FormLayout layout, boolean framed) {
        if (!framed) return true;
        var shaft = level.getBlockState(controller);
        var fans = layout.cellsOf(BELLOWS);
        var forges = layout.cellsOf(FORGE);
        if (fans.size() != 1 || forges.size() != 1) return false;
        var fanCell = fans.get(0);
        var forgeCell = forges.get(0);
        BlockPos fan = controller.offset(fanCell.dx(), fanCell.dy(), fanCell.dz());
        Direction towardHearth = Direction.fromDelta(forgeCell.dx() - fanCell.dx(),
                forgeCell.dy() - fanCell.dy(), forgeCell.dz() - fanCell.dz());
        var fanState = level.getBlockState(fan);
        var front = layout.cellsOf(SHAFT);
        if (front.size() != 1 || towardHearth == null) return false;
        // The controller axis follows the pattern's front/back direction, perpendicular to the fan.
        Direction.Axis camAxis = towardHearth.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        return shaft.hasProperty(BlockStateProperties.AXIS) && shaft.getValue(BlockStateProperties.AXIS) == camAxis
                && fanState.hasProperty(BlockStateProperties.FACING)
                && fanState.getValue(BlockStateProperties.FACING) == towardHearth;
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand,
                                     ItemStack stack, BlockHitResult hit) {
        boolean ours = part.equals(FORGE) || part.equals(BELLOWS);
        if (!(player instanceof ServerPlayer smith)) {
            return ours ? ItemInteractionResult.SUCCESS : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // Sneak-use a new fan on the formed bellows to exchange the paid component in place.
        if (part.equals(BELLOWS) && machine.data().getBoolean(ALIGNED) && smith.isShiftKeyDown()
                && stack.is(BuiltInRegistries.ITEM.get(FAN))
                && machine.level().getBlockEntity(hit.getBlockPos()) instanceof FormedPartBlockEntity bellows
                && BuiltInRegistries.BLOCK.getKey(bellows.original().getBlock()).equals(FAN)) {
            if (bellows.replaceOriginalWithFreshSameBlock()) {
                if (!smith.getAbilities().instabuild) {
                    stack.shrink(1);
                    ItemStack old = new ItemStack(BuiltInRegistries.ITEM.get(FAN));
                    if (!smith.getInventory().add(old)) smith.drop(old, false);
                }
                return ItemInteractionResult.SUCCESS;
            }
        }
        if (part.equals(FORGE) && heat(machine, smith, hand, hit.getBlockPos())) {
            return ItemInteractionResult.SUCCESS;
        }
        if (ours) {   // the bellows, or the hearth with nothing to heat: how hot it burns
            Cue.glance(smith, hit.getBlockPos(), Cue.Gauge.HEAT, hearth(machine).celsius() / HeatLevel.HOT.celsius());
            return ItemInteractionResult.SUCCESS;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public boolean ticks() {
        return true;
    }

    @Override
    public void formed(FormedMachine machine) {
        CompoundTag data = machine.data();
        // This marker is only written during new formation; old saves keep their original behavior.
        if (machine instanceof FormedMasterBlockEntity master
                && master.originals().values().stream().anyMatch(s -> s.getBlock() instanceof
                    com.cybersicilian.exile_core.multiblock.form.MachineFrame)) data.putBoolean(ALIGNED, true);
        data.putFloat(ARM, 0f);
        data.putInt(PERIOD, 0);
        data.putLong(STRUCK, machine.level().getGameTime());
        machine.changed();
    }

    @Override
    public void unforming(FormedMachine machine) {
        FormedStress.set(machine.level(), drive(machine), machine.controllerPos(), 0f);
        SmithyHub.unforming(machine);
    }

    @Override
    public void unloaded(FormedMachine machine) {
        FormedStress.set(machine.level(), drive(machine), machine.controllerPos(), 0f);
    }

    @Override
    public void serverTick(FormedMachine machine) {
        BlockPos drivePos = drive(machine);
        Direction toward = Direction.fromDelta(machine.controllerPos().getX() - drivePos.getX(), 0,
                machine.controllerPos().getZ() - drivePos.getZ());
        boolean connected = KineticSpeed.shaft(machine.level(), drivePos, toward, false) != 0f;
        if (machine.data().getBoolean(ALIGNED)) FormedStress.set(machine.level(), drivePos, machine.controllerPos(),
                MachineSettings.running(machine) && connected ? STRESS : 0f);
        SmithyHub.tick(machine);
        CompoundTag data = machine.data();
        long now = machine.level().getGameTime();
        if (Math.floorMod(now, UPGRADE_TICKS) == 0) data.putDouble(WORK_TIME, upgrades(machine).stats().workTime());
        float drive = speed(machine);
        double interval = MachineSettings.running(machine)
                ? intervalTicks(drive, MachineSettings.get(machine, TripHammerPanel.PACE) + 1, workTime(data)) : 0;
        int period = CycleRemainder.preview(data, interval);
        if (period != data.getInt(PERIOD)) {   // started, stopped or changed pace: the lift starts over
            data.putInt(PERIOD, period);
            data.putFloat(ARM, period > 0 ? RAISE : 0f);
            data.putLong(STRUCK, now);
            HammerMotion.sample(machine, drive);
            machine.changed();
            return;
        }
        if (period == 0 || now - data.getLong(STRUCK) < period) {
            if ((Math.floorMod(now + machine.controllerPos().asLong(), 5) == 0 || MachineActivity.state(data).isEmpty())
                    && HammerMotion.sample(machine, drive)) machine.changed();
            return;
        }
        data.putLong(STRUCK, now);
        // Commit once per completed turn, then expose the next period before the next tick.
        CycleRemainder.take(data, interval);
        data.putInt(PERIOD, CycleRemainder.preview(data, interval));
        strike(machine, now);
        HammerMotion.sample(machine, drive);
        machine.changed();
    }

    /** Ticks per blow at this speed; 0 when still. Never faster than a hand can follow the piece. */
    static int period(float rpm) {
        return period(rpm, 1, 1.0);
    }

    /**
     * The upgrades against the frame. A formed machine's body has already searched for them (FormedBody.read, every
     * 100 ticks), so the hammer takes that result and searches only where there is none yet: a master that has not
     * read, or a test's stand-in machine (#2614).
     */
    private static UpgradeSearch.Result upgrades(FormedMachine machine) {
        UpgradeSearch.Result read = machine instanceof FormedMasterBlockEntity master ? master.body().upgrades() : null;
        return read != null ? read : MachinePanels.upgrades(machine);
    }

    /** Ticks per blow striking every {@code turns} cam turns, the period scaled by the upgrades' {@code workTime}. */
    static int period(float rpm, int turns, double workTime) {
        return (int) Math.round(intervalTicks(rpm, turns, workTime));
    }

    private static double intervalTicks(float rpm, int turns, double workTime) {
        if (rpm <= 0f) return 0;
        return Math.max(WorkpieceBlockEntity.STRIKE_TICKS, TICKS_PER_MINUTE / rpm * turns * workTime);
    }

    private static double workTime(CompoundTag data) {
        return data.contains(WORK_TIME) ? Math.max(0.1, data.getDouble(WORK_TIME)) : 1.0;
    }

    /** One blow on the piece lying on the anvil in front of the hearth, if a smith is there to guide it. */
    static void strike(FormedMachine machine, long now) {
        Level level = machine.level();
        BlockPos at = anvil(machine);
        if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof WorkpieceBlockEntity piece)) {
            return;
        }
        ItemStack metal = piece.piece();
        Work work = metal.get(Forge.WORK.get());
        Optional<ForgeTable.Metal> kind = ForgeTable.metalFor(metal);
        if (work == null || kind.isEmpty() || !workable(metal, kind.get(), now)) {
            return;   // no part chosen yet (turn the part wheel), or too cold to strike
        }
        int[] pixel = DrawGrid.bestBlow(work.draw());
        Player near = level.getNearestPlayer(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, SMITH_REACH,
                EntitySelector.NO_SPECTATORS);
        boolean hubPiece = machine.controllerPos().equals(piece.hub());
        if (pixel == null || !(near instanceof ServerPlayer smith)) return;
        var facing = WorkpieceBlock.smithFacing(piece.getBlockState());
        var before = metal.copy();
        var struck = piece.blow(smith, pixel[0], pixel[1], now);
        if (struck != WorkpieceBlockEntity.Strike.NONE) {
            HammerMotion.impact(machine, before, struck, pixel[0], pixel[1], facing, true);
            MachineRecord.add(machine, 1);
            if (hubPiece) SmithyHub.struck(machine);   // only credit the hub that laid this piece
        }
    }

    static boolean workable(ItemStack metal, ForgeTable.Metal kind, long now) {
        return kind.coldWork() || Heat.of(metal, now) >= kind.workTemp();
    }

    /** Holding metal at the hearth heats it as any fire does, a cold ingot split off the stack first. */
    private static boolean heat(FormedMachine machine, ServerPlayer smith, InteractionHand hand, BlockPos at) {
        ItemStack held = smith.getItemInHand(hand);
        Optional<ForgeTable.Metal> metal = held.isEmpty() ? Optional.empty() : ForgeTable.metalFor(held);
        if (metal.isEmpty()) {
            return false;
        }
        ItemStack piece = held;
        if (held.getCount() > 1 && !held.has(Forge.HEAT.get()) && !held.has(Forge.WORK.get())) {
            piece = held.split(1);
            smith.setItemInHand(hand, piece);
            if (!smith.getInventory().add(held)) {
                smith.drop(held, false);
            }
        }
        long now = machine.level().getGameTime();
        double temp = ForgeEvents.heat(piece, hearth(machine).celsius(), HEAT_STEP, now, Smith.heatRetention(smith));
        HammerMotion.heat(machine, at, piece, temp);
        Cue.glance(smith, at, Cue.Gauge.HEAT, temp / Math.max(1.0, metal.get().workTemp()), piece);
        return true;
    }

    /** The hearth's rung: Fire, Hot while the drive works the bellows. */
    static HeatLevel hearth(FormedMachine machine) {
        return speed(machine) > 0f && bellowsEngaged(machine) ? HeatLevel.HOT : HeatLevel.FIRE;
    }

    /** A framed fan must still be the aligned component belonging to this master. */
    static boolean bellowsEngaged(FormedMachine machine) {
        // Legacy installations predate the aligned-component contract.
        if (!machine.data().getBoolean(ALIGNED)) return true;
        var fans = machine.layout().cellsOf(BELLOWS);
        var forges = machine.layout().cellsOf(FORGE);
        if (fans.size() != 1 || forges.size() != 1) return false;
        BlockPos fan = machine.worldPos(fans.get(0));
        BlockPos forge = machine.worldPos(forges.get(0));
        if (!machine.level().hasChunkAt(fan)) return false;
        Direction facing = Direction.fromDelta(forge.getX() - fan.getX(), forge.getY() - fan.getY(),
                forge.getZ() - fan.getZ());
        if (facing == null || !(machine.level().getBlockEntity(fan) instanceof FormedPartBlockEntity part)
                || !part.masterPos().equals(machine.controllerPos())) return false;
        var original = part.original();
        return BuiltInRegistries.BLOCK.getKey(original.getBlock()).equals(FAN)
                && original.hasProperty(BlockStateProperties.FACING)
                && original.getValue(BlockStateProperties.FACING) == facing;
    }

    /** Where the anvil stands: in front of the hearth, outside the frame. */
    static BlockPos anvil(FormedMachine machine) {
        return machine.controllerPos().offset(turned(0, 1, machine.rotation()));
    }

    /** The block feeding the shaft from behind. */
    static BlockPos drive(FormedMachine machine) {
        return machine.controllerPos().offset(turned(0, -1, machine.rotation()));
    }

    /** The hearth's cell. */
    static BlockPos hearthPos(FormedMachine machine) {
        return machine.layout().cellsOf(FORGE).stream().findFirst().map(machine::worldPos).orElse(machine.controllerPos());
    }

    /** The drive's speed: at the shaft cell, or at the block feeding it from behind (the frame's shaft may be a part). */
    static float speed(FormedMachine machine) {
        BlockPos drive = drive(machine);
        Direction toward = Direction.fromDelta(machine.controllerPos().getX() - drive.getX(), 0,
                machine.controllerPos().getZ() - drive.getZ());
        return machine.data().getBoolean(ALIGNED)
                ? Math.abs(KineticSpeed.shaft(machine.level(), drive, toward, true))
                : KineticSpeed.fastest(machine.level(), machine.controllerPos(), drive);
    }

    // ---- Panel and plate (#2552; TripHammerPanel) ----------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine machine) { return TripHammerPanel.gauges(machine); }

    @Override
    public MachinePanel.State state(FormedMachine machine) { return TripHammerPanel.state(machine); }

    @Override
    public MachinePanel.Flow flow(FormedMachine machine) { return TripHammerPanel.flow(machine); }

    /** The hub's picks (#2674): every part the room's metal makes; the part on the anvil shows in Flow. */
    @Override
    public MachinePanel.Recipe recipe(FormedMachine machine) { return SmithyHub.recipe(machine); }

    @Override
    public List<MachinePanel.Job> jobs(FormedMachine machine) { return SmithyHub.board(machine); }

    @Override
    public boolean act(FormedMachine machine, ServerPlayer player, String action, String arg, int value) {
        return MachinePanels.PICK.equals(action) && SmithyHub.pick(machine, player, value);
    }

    @Override
    public List<MachineSettings.Def> settings() { return TripHammerPanel.SETTINGS; }

    /** A pattern offset (front to the south) turned {@code rotation} quarter turns clockwise, as the pattern turns. */
    static BlockPos turned(int dx, int dz, int rotation) {
        for (int i = 0; i < Math.floorMod(rotation, 4); i++) {
            int t = dx;
            dx = -dz;
            dz = t;
        }
        return new BlockPos(dx, 0, dz);
    }
}
