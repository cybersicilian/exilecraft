package com.cybersicilian.exile_core.power.quantum;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

final class IlluminatorEntity extends MultiblockControllerBlockEntity {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "quantum_illuminator");
    private String address = "";
    private boolean output;
    private long lastPulse = Long.MIN_VALUE;
    private long power;
    private boolean checked;

    IlluminatorEntity(BlockPos pos, BlockState state) {
        super(QuantumIlluminator.BE.get(), pos, state, ID);
    }

    String address() { return address; }
    boolean output() { return output; }

    @Override public void onLoad() {
        super.onLoad();
        checked = false;
        if (level instanceof ServerLevel server) QuantumGrid.of(server).join(this);
    }

    @Override public void serverTick() {
        if (!checked && level instanceof ServerLevel server && loaded(server)) {
            checkSiteSoon();
            checked = true;
        }
        super.serverTick();
    }

    private boolean loaded(ServerLevel server) {
        return definition().filter(def -> MultiblockService.loaded(server, worldPosition, def)).isPresent();
    }

    boolean online() {
        return checked && !isRemoved() && isFormed() && level instanceof ServerLevel server
                && loaded(server) && server.getBlockEntity(worldPosition) == this;
    }

    @Override public void onChunkUnloaded() {
        detach();
        super.onChunkUnloaded();
    }

    @Override public void setRemoved() {
        detach();
        super.setRemoved();
    }

    private void detach() {
        checked = false;
        if (level instanceof ServerLevel server) QuantumGrid.of(server).leave(this);
    }

    void configure(String name, boolean sendOut) {
        if (!(level instanceof ServerLevel server)) return;
        QuantumGrid grid = QuantumGrid.of(server);
        grid.leave(this);
        address = name;
        output = sendOut;
        lastPulse = Long.MIN_VALUE;
        grid.join(this);
        setChanged();
    }

    long receive(long amount) {
        return level instanceof ServerLevel server ? QuantumGrid.of(server).offer(this, amount) : 0;
    }

    void light(long amount) {
        long tick = level.getGameTime();
        power = tick == lastPulse ? power + amount : amount;
        lastPulse = tick;
    }

    Component reading() {
        if (!QuantumGrid.available()) return Component.translatable("exile_core.quantum.fork");
        if (address.isEmpty()) return Component.translatable("exile_core.quantum.unset");
        int peers = level instanceof ServerLevel server ? QuantumGrid.of(server).peers(this) : 0;
        long watts = lastPulse >= level.getGameTime() - 1 ? Math.min(power, Long.MAX_VALUE / 2000) * 2000 : 0;
        return Component.translatable(output ? "exile_core.quantum.output" : "exile_core.quantum.input",
                address, peers, watts);
    }

    @Override protected MachineHost panel() {
        return new BuildingPanel() {
            @Override public List<MachinePanel.Gauge> gauges() { return List.of(); }

            @Override public MachinePanel.State state() {
                boolean lit = lastPulse >= level.getGameTime() - 1;
                return MachinePanel.State.of(lit ? MachinePanel.Kind.WORKING : MachinePanel.Kind.IDLE, reading());
            }
        };
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("QuantumAddress", address);
        tag.putBoolean("QuantumOutput", output);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        address = tag.getString("QuantumAddress");
        output = tag.getBoolean("QuantumOutput");
        checked = false;
    }
}
