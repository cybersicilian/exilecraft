package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile.rules.units.ElectricHeat;
import com.cybersicilian.exile.rules.units.ElectricHeat.Heat;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.IAirCurrentSource;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * The heater's works. Wires push FE into a small buffer on any side; each second it looks for a user (a basin on top,
 * or a turning fan whose air passes through it), and while it has one and the buffer covers a tick's draw it is
 * Heated and draws {@link ElectricHeat#WIRE_FE_PER_TICK}. A laser beam fills its {@link BeamCharge} instead (#1344):
 * while that covers {@link ElectricHeat#BEAM_FE_PER_TICK} it is Superheated, draws on the charge and rests the wire.
 * With no user it draws nothing and goes cold.
 */
@KeepsState.Exempt("Its buffer and beam charge are a second of current in passing; it has no settings.")
public class ElectricHeaterBlockEntity extends BlockEntity implements Moves {
    private final PartState parts = new PartState(1);
    private int stored;
    private boolean used;
    private int lookIn;
    private final IEnergyStorage face = new Face();

    public ElectricHeaterBlockEntity(BlockPos pos, BlockState state) {
        super(ElectricHeater.BE.get(), pos, state);
    }

    /** The wire face on every side. Not on the null side, which is how a laser asks: a beam is not a wire. */
    @Nullable IEnergyStorage energyFace(@Nullable Direction side) {
        return side == null ? null : face;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, ElectricHeaterBlockEntity be) {
        if (level instanceof ServerLevel sl) be.tick(sl);
    }

    @Override
    public PartState parts() { return parts; }

    /** The coil's heat: cold, red, white. */
    @Override
    public float want(int part) {
        return switch (getBlockState().getValue(ElectricHeater.HEAT)) {
            case SEETHING -> 1;
            case KINDLED, FADING -> 0.5f;
            default -> 0;
        };
    }

    /** One tick: look for a user now and then, pay for the heat, show it. Public for the GameTest. */
    public void tick(ServerLevel level) {
        if (--lookIn <= 0) {
            lookIn = ElectricHeat.LOOK_EVERY;
            used = used(level, worldPosition);
        }
        if (used && com.cybersicilian.exile_core.infinity.InfinityField.contains(level, worldPosition, "eternal_hearth")) {
            show(level, HeatLevel.SEETHING);
            return;
        }
        Heat heat = ElectricHeat.heat(used, stored, BeamCharge.get(this));
        stored -= ElectricHeat.draw(heat);
        BeamCharge.drain(this, ElectricHeat.beamDraw(heat));
        show(level, switch (heat) {
            case SUPERHEATED -> HeatLevel.SEETHING;
            case HEATED -> HeatLevel.KINDLED;
            case COLD -> HeatLevel.NONE;
        });
    }

    /** A beam lands (Oritech's laser, through {@code BeamSinks}): its FE fills the charge; returns what it took. */
    public long beam(long fe) {
        return BeamCharge.fill(this, fe, ElectricHeat.BEAM_CHARGE_FE);
    }

    /** Whether anything uses heat from a heater at {@code pos}: a basin on top, or a turning fan's air through it. */
    public static boolean used(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos.above()) instanceof BasinBlockEntity) return true;
        Vec3 at = Vec3.atCenterOf(pos);
        for (Direction d : Direction.values()) {
            for (int i = 1; i <= ElectricHeat.FAN_REACH; i++) {
                BlockPos p = pos.relative(d, i);
                if (!level.isLoaded(p)) break;
                if (level.getBlockEntity(p) instanceof IAirCurrentSource fan) {
                    AirCurrent air = fan.getAirCurrent();
                    if (fan.getSpeed() != 0 && air != null && air.bounds.contains(at)) return true;
                    break;
                }
            }
        }
        return false;
    }

    /** Sets the heat Create reads; a heater coming on ticks and glows, one going off breathes a wisp of smoke. */
    private void show(ServerLevel level, HeatLevel heat) {
        BlockState state = getBlockState();
        HeatLevel was = state.getValue(ElectricHeater.HEAT);
        if (was == heat) return;
        level.setBlock(worldPosition, state.setValue(ElectricHeater.HEAT, heat), Block.UPDATE_ALL);
        // a basin's mixer or press looks for a recipe only when its contents or speed change, so one loaded before the
        // heat came up would wait forever: tell it the heat changed (Create's blaze burner does this only when placed)
        if (level.getBlockEntity(worldPosition.above()) instanceof BasinBlockEntity basin) basin.notifyChangeOfContents();
        Vec3 top = Vec3.atCenterOf(worldPosition).add(0, 0.55, 0);
        if (heat.isAtLeast(was)) {
            Cue.burst(level, top, SoundEvents.FIRECHARGE_USE, 0.5f, heat == HeatLevel.SEETHING ? 1.6f : 1.2f,
                    heat == HeatLevel.SEETHING ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME, 6);
        } else {
            Cue.motes(level, top, ParticleTypes.SMOKE, 4, 0.2);
        }
    }

    /** Takes FE in up to the buffer's room; gives none back. */
    private final class Face implements IEnergyStorage {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int took = ElectricHeat.accept(stored, amount);
            if (!simulate) stored += took;
            return took;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) { return 0; }

        @Override
        public int getEnergyStored() { return stored; }

        @Override
        public int getMaxEnergyStored() { return ElectricHeat.BUFFER_FE; }

        @Override
        public boolean canExtract() { return false; }

        @Override
        public boolean canReceive() { return true; }
    }
}
