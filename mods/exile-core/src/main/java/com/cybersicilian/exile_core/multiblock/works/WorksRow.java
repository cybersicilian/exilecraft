package com.cybersicilian.exile_core.multiblock.works;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One machine on the Ledger's Works page (#2553, docs/multiblock-look-and-panels.md § Works), read from the same
 * {@link com.cybersicilian.exile_core.multiblock.panel.MachineHost} its panel shows: name, state and why, what it makes,
 * what it lacks, its output rate and its upgrades. A machine whose chunk isn't loaded shows what was last seen of it.
 *
 * @param at     where its panel's cell stands
 * @param name   the panel's title
 * @param kind   the State band's state
 * @param why    the State band's why ("" when working)
 * @param making what it makes now: the Recipe band's first, else the Flow band's first output; empty for nothing
 * @param lacks  what its why-mark asks for (the state's wanted stack); empty when it lacks nothing it can name
 * @param rate   output per minute over the last {@link Works#RATE_MINUTES} minutes of its Record
 * @param fitted upgrades that count, of {@code slots} (0 slots: it takes none)
 * @param live   false when its chunk wasn't loaded: the row is what was last seen
 * @param mine   false for a housemate's machine
 */
public record WorksRow(GlobalPos at, Component name, MachinePanel.Kind kind, Component why, ItemStack making, ItemStack lacks,
                       float rate, int fitted, int slots, boolean live, boolean mine) {

    public static final StreamCodec<RegistryFriendlyByteBuf, WorksRow> CODEC = StreamCodec.of(WorksRow::write, WorksRow::read);

    /** Whether it is doing its work. */
    public boolean working() { return kind == MachinePanel.Kind.WORKING; }

    private static void write(RegistryFriendlyByteBuf b, WorksRow r) {
        b.writeGlobalPos(r.at);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, r.name);
        b.writeEnum(r.kind);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, r.why);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(b, r.making);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(b, r.lacks);
        b.writeFloat(r.rate);
        b.writeVarInt(r.fitted);
        b.writeVarInt(r.slots);
        b.writeBoolean(r.live);
        b.writeBoolean(r.mine);
    }

    private static WorksRow read(RegistryFriendlyByteBuf b) {
        return new WorksRow(b.readGlobalPos(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b), b.readEnum(MachinePanel.Kind.class),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b), ItemStack.OPTIONAL_STREAM_CODEC.decode(b),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(b), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readBoolean());
    }
}
