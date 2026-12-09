package com.cybersicilian.exile_core.compat.voltaic;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import voltaic.api.electricity.ICapabilityElectrodynamic;
import voltaic.prefab.tile.GenericTile;
import voltaic.prefab.utilities.object.TransferPack;

/**
 * FE in, Voltaic joules out, for the machines in {@link #BRIDGED}. One FE is one joule, delivered at the machine's
 * own voltage, so FE can never over-volt a machine; the stored figures are the machine's joules. This is Voltaic's
 * own conversion ({@code ComponentForgeEnergy}), which the machines never switch on.
 *
 * <p>The capability is registered for every block entity type of the namespaces in {@link #MODS} and answers only for
 * blocks in {@code #exile_core:fe_bridged}, so which machines take FE is data, read when queried (tags load after
 * capabilities are registered). Input only: nothing pulls FE back out of a bridged machine.
 */
final class VoltaicFe {
    /** Mods whose block entities are Voltaic tiles that do not expose FE themselves (Voltaic's own do). */
    private static final Set<String> MODS = Set.of("nuclearscience", "electrodynamics");

    static final TagKey<Block> BRIDGED =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "fe_bridged"));

    private VoltaicFe() {}

    static void register(RegisterCapabilitiesEvent e) {
        BuiltInRegistries.BLOCK_ENTITY_TYPE.entrySet().forEach(entry -> {
            if (!MODS.contains(entry.getKey().location().getNamespace())) return;
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, entry.getValue(), VoltaicFe::storage);
        });
    }

    private static IEnergyStorage storage(BlockEntity be, Direction side) {
        if (!(be instanceof GenericTile tile) || !be.getBlockState().is(BRIDGED)) return null;
        ICapabilityElectrodynamic electro = tile.getElectrodynamicCapability(side);
        return electro == null || !electro.isEnergyReceiver() ? null : new Input(electro);
    }

    /** An FE face on a Voltaic machine that takes energy in. */
    private record Input(ICapabilityElectrodynamic electro) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int fe, boolean simulate) {
            if (fe <= 0) return 0;
            TransferPack taken = electro.receivePower(TransferPack.joulesVoltage(fe, electro.getVoltage()), simulate);
            return Math.min(fe, (int) Math.ceil(taken.getJoules()));
        }

        @Override
        public int extractEnergy(int fe, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, electro.getJoulesStored());
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, electro.getMaxJoulesStored());
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
