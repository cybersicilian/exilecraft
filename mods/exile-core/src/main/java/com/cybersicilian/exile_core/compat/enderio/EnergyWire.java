package com.cybersicilian.exile_core.compat.enderio;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitCapabilityAccessor;
import com.enderio.enderio.api.conduits.ConduitType;
import com.enderio.enderio.api.conduits.connection.ConnectionReader;
import com.enderio.enderio.api.conduits.connection.ConnectionStatus;
import com.enderio.enderio.api.conduits.connection.path.ConnectionPathPropertyConsumer;
import com.enderio.enderio.api.conduits.network.node.ConduitNode;
import com.enderio.enderio.api.io.RedstoneControl;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduit;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduitConnectionConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/**
 * One colour of energy wire: an Ender IO energy conduit whose conduit type is its colour's own
 * ({@link EnergyWires#type}). Ender IO lets a bundle hold one conduit of each type, so the four colours share a tile,
 * and a wire only ever joins wires of its own colour: four separate FE networks per tile (#22). Moving energy is Ender
 * IO's (its network, path speed limit, priorities and connection screen); this class only says which type it is and
 * offers the block-side storage of its own colour. Defined by data: {@code data/exile_core/enderio/conduit/*.json}.
 */
public record EnergyWire(WireColour colour, ResourceLocation texture, Component description, int transferRatePerTick)
        implements Conduit<EnergyWire, EnergyConduitConnectionConfig> {

    /** The data codec for one colour; the colour is the conduit type, so it is not in the JSON. */
    public static MapCodec<EnergyWire> codec(WireColour colour) {
        return RecordCodecBuilder.mapCodec(b -> b.group(
                        ResourceLocation.CODEC.fieldOf("texture").forGetter(EnergyWire::texture),
                        ComponentSerialization.CODEC.fieldOf("description").forGetter(EnergyWire::description),
                        Codec.INT.fieldOf("transfer_rate").forGetter(EnergyWire::transferRatePerTick))
                .apply(b, (texture, description, rate) -> new EnergyWire(colour, texture, description, rate)));
    }

    @Override
    public ConduitType<EnergyWire, EnergyConduitConnectionConfig> type() {
        return EnergyWires.type(colour);
    }

    @Override
    public boolean hasMenu() {
        return true;
    }

    @Override
    public boolean canConnectToConduit(EnergyWire other) {
        return colour.joins(other.colour);
    }

    @Override
    public boolean shouldCheckConnectionsOnNeighborChange() {
        return false;
    }

    @Override
    public boolean canConnectToBlock(Level level, ConduitCapabilityAccessor access, BlockPos pos, Direction side) {
        return access.getSidedCapability(Capabilities.EnergyStorage.BLOCK, side) != null;
    }

    @Override
    public void collectNodePathProperties(ConduitNode node, ConnectionPathPropertyConsumer consumer) {
        consumer.accept(EnergyConduit.PATH_MAX_TRANSFER_RATE, transferRatePerTick);
    }

    /**
     * The bundle hands a neighbour the first conduit's answer, so a wire answers only for a side it is wired to a
     * block on and takes energy in from (extract); otherwise it stays silent and leaves the side to another colour.
     */
    @SuppressWarnings("unchecked")
    @Override
    public @Nullable <C, X> C proxyCapability(Level level, ConnectionReader reader, @Nullable ConduitNode node,
            BlockCapability<C, X> capability, @Nullable X context) {
        if (capability != Capabilities.EnergyStorage.BLOCK || !(context instanceof Direction side) || node == null) {
            return null;
        }
        if (reader.getConnectionStatus(side) != ConnectionStatus.CONNECTED_BLOCK) {
            return null;
        }
        EnergyConduitConnectionConfig config = reader.getConnectionConfig(side, EnergyConduitConnectionConfig.TYPE);
        return config.isExtract() ? (C) new EnergyWireStorage(side, node) : null;
    }

    @Override
    public void onRemoved(ConduitNode node, Level level, BlockPos pos) {
        level.invalidateCapabilities(pos);
    }

    @Override
    public EnergyConduitConnectionConfig convertConnection(boolean isInsert, boolean isExtract, DyeColor inputChannel,
            DyeColor outputChannel, RedstoneControl redstoneControl, DyeColor redstoneChannel) {
        return new EnergyConduitConnectionConfig(isInsert, isExtract, redstoneControl, redstoneChannel, 0);
    }

    @Override
    public void addToTooltip(Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.exile_core.energy_wire.rate", EnergyUnits.watts(transferRatePerTick))
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.exile_core.energy_wire.colour").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public int compareTo(EnergyWire o) {
        return Integer.compare(transferRatePerTick, o.transferRatePerTick);
    }
}
