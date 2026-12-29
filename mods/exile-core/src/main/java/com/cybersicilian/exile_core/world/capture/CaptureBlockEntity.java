package com.cybersicilian.exile_core.world.capture;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.WaterCapture;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * A water-capture block's tank and clock (#475): a cistern fills while it rains, a dew cairn at dawn, a well from the
 * region's aquifer ({@link AquiferData}). The rates are {@link WaterCapture}'s; this class only keeps the water and
 * asks the world for readings. Pipes and buckets take water out of any of them; only a cistern takes it in.
 */
@KeepsState.Exempt("A worksite: its water belongs to the place that fills it, and a well's real store is the aquifer.")
public final class CaptureBlockEntity extends BlockEntity {
    /** Ticks between passes. */
    static final int PASS = 100;
    /** A well pumps this much a pass into its tank (20 mB a second). */
    static final int PUMP_MB = 100;
    /** Dawn lasts this many ticks from sunrise. */
    static final long DAWN_TICKS = 2000;

    private final CaptureKind kind;
    private final FluidTank tank;
    private double rainRemainder;
    private int pumpMb = PUMP_MB;

    /** Size the pump once when built. The aquifer still pays for every mB. */
    void pumpRate(double bonus) {
        pumpMb = SkillGains.raised(PUMP_MB, PUMP_MB * bonus, tank.getCapacity());
        setChanged();
    }
    private long lastDay = -1;

    public CaptureBlockEntity(BlockPos pos, BlockState state) {
        super(WaterCaptureBlocks.BE.get(), pos, state);
        this.kind = ((CaptureBlock) state.getBlock()).kind();
        boolean fill = kind.fillable;
        this.tank = new FluidTank(WaterCapture.TANK_MB, s -> s.getFluid() == Fluids.WATER) {
            @Override
            public int fill(FluidStack resource, FluidAction action) { return fill ? super.fill(resource, action) : 0; }

            @Override
            protected void onContentsChanged() { setChanged(); }
        };
    }

    public CaptureKind kind() { return kind; }

    public IFluidHandler handler() { return tank; }

    public int stored() { return tank.getFluidAmount(); }

    /** Takes up to {@code mb} out for a field (a ditch or olla draw, #475 step 3); returns what was taken. */
    public int take(int mb) {
        FluidStack out = tank.drain(Math.max(0, mb), IFluidHandler.FluidAction.EXECUTE);
        return out.getAmount();
    }

    private void add(int mb) {
        if (mb <= 0) return;
        int room = tank.getCapacity() - tank.getFluidAmount();
        int put = Math.min(room, mb);
        if (put > 0) tank.setFluid(new FluidStack(Fluids.WATER, tank.getFluidAmount() + put));
        setChanged();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, CaptureBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || level.getGameTime() % PASS != (pos.asLong() & 63) % PASS) return;
        switch (be.kind) {
            case CISTERN -> be.rain(sl);
            case DEW_CAIRN -> {
                if (Catch.inCloud(sl, pos)) be.cloud(sl);
                else be.dawn(sl, true);
            }
            case WELL -> be.pump(sl);
        }
        if (be.kind == CaptureKind.CISTERN) be.dawn(sl, false);
    }

    private void rain(ServerLevel level) {
        if (!Sky.precipitating(level, worldPosition)) return;
        double mb = WaterCapture.rainMb(Catch.catchBlocks(level, worldPosition), Catch.downfall(level, worldPosition), PASS) + rainRemainder;
        int whole = (int) mb;
        rainRemainder = mb - whole;
        add(whole);
    }

    /**
     * In the cloud layer a cairn drinks the cloud itself, all day (#3393): rime feathers its stones and melts into the
     * tank. The rime shows as a few snowflakes off the cairn each pass while there is room for water.
     */
    private void cloud(ServerLevel level) {
        if (tank.getFluidAmount() >= tank.getCapacity()) return;
        double mb = WaterCapture.cloudMb(PASS) + rainRemainder;
        int whole = (int) mb;
        rainRemainder = mb - whole;
        add(whole);
        level.sendParticles(ParticleTypes.SNOWFLAKE, worldPosition.getX() + 0.5, worldPosition.getY() + 0.8,
                worldPosition.getZ() + 0.5, 3, 0.35, 0.2, 0.35, 0.0);
    }

    /** Once each morning, by the sun over it (#1689): a cairn gathers dew; an open cistern in a hot place loses to the sun. */
    private void dawn(ServerLevel level, boolean dew) {
        long day = LocalSky.localDayAt(level, worldPosition);
        if (lastDay == day || LocalSky.tickOfDayAt(level, worldPosition) >= DAWN_TICKS) return;
        lastDay = day;
        setChanged();
        if (dew) {
            if (level.canSeeSky(worldPosition.above())) add(Catch.dew(level, worldPosition));
            return;
        }
        RoomClimate.Effects fx = RoomClimates.effectsAt(level, worldPosition);
        boolean hot = RoomClimate.Warmth.of(RoomClimates.outdoor(level, worldPosition).tempC()) == RoomClimate.Warmth.HOT;
        int kept = WaterCapture.afterEvaporation(tank.getFluidAmount(), fx.enclosed(), hot);
        if (kept != tank.getFluidAmount()) tank.setFluid(kept <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, kept));
    }

    private void pump(ServerLevel level) {
        int room = tank.getCapacity() - tank.getFluidAmount();
        if (room <= 0) return;
        int recharge = Catch.recharge(level, worldPosition);
        add(AquiferData.get(level).draw(AquiferData.region(new ChunkPos(worldPosition)), Catch.today(level), recharge,
                Math.min(room, pumpMb)));
    }

    /** What the aquifer under a well holds now, mB. */
    public int aquiferMb(ServerLevel level) {
        return AquiferData.get(level).held(AquiferData.region(new ChunkPos(worldPosition)), Catch.today(level),
                Catch.recharge(level, worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("mb", tank.getFluidAmount());
        tag.putDouble("rain", rainRemainder);
        if (pumpMb != PUMP_MB) tag.putInt("PumpMb", pumpMb);
        tag.putLong("day", lastDay);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int mb = tag.getInt("mb");
        tank.setFluid(mb > 0 ? new FluidStack(Fluids.WATER, Math.min(mb, tank.getCapacity())) : FluidStack.EMPTY);
        rainRemainder = tag.getDouble("rain");
        pumpMb = Math.clamp(tag.getInt("PumpMb"), PUMP_MB, tank.getCapacity());
        lastDay = tag.contains("day") ? tag.getLong("day") : -1;
    }
}
