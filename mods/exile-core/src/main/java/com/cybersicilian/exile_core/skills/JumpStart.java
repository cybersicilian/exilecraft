package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.Locks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** One shock buys one connection. Field marks already tick loaded targets every half second. */
final class JumpStart {
    static final String SITE = "jump_start";
    private static final String CHARGE = "jump_charge";
    static final int WINDOW = 200, DURATION = 1200, PULSE = 100;

    private JumpStart() {}

    static void charge(ServerPlayer p) { PerkAction.start(p,CHARGE,WINDOW); }

    private static IEnergyStorage energy(ServerLevel level, BlockPos at, Direction face) {
        var sided = level.getCapability(Capabilities.EnergyStorage.BLOCK,at,face);
        return sided != null ? sided : level.getCapability(Capabilities.EnergyStorage.BLOCK,at,null);
    }

    static String sense(PerkAction c) {
        if (Locks.keepsOut(c.l,c.b,c.p)) return null;
        var store = energy(c.l,c.b,c.face);
        if (store != null) return store.getEnergyStored() + " / " + store.getMaxEnergyStored() + " FE";
        if (c.s.hasProperty(BlockStateProperties.POWER)) return "Signal " + c.s.getValue(BlockStateProperties.POWER) + " / 15";
        if (!c.s.isSignalSource()) return null;
        int signal = 0;
        for (var side : Direction.values()) signal = Math.max(signal,c.s.getSignal(c.l,c.b,side));
        return "Signal " + signal + " / 15";
    }

    static boolean emptyInput(IEnergyStorage store) {
        return store != null && store.canReceive() && store.getEnergyStored() == 0 && store.receiveEnergy(PULSE,true) > 0;
    }

    static boolean ready(PerkAction c) {
        return c.h.isEmpty() && PerkAction.active(c.p,CHARGE) && c.edit() && emptyInput(energy(c.l,c.b,c.face));
    }

    static boolean connect(PerkAction c) {
        if (!ready(c) || !FieldMarks.place(c,SITE,0,DURATION)) return false;
        var mark = FieldMarks.get(c.l).sites.get(c.b.asLong());
        mark.putInt("face",c.face.get3DDataValue());
        mark.putString("machine",net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(c.s.getBlock()).toString());
        c.data.remove(CHARGE);
        return true;
    }

    static boolean pulse(ServerLevel level, BlockPos at, BlockState block, CompoundTag site) {
        long left = site.getLong("end") - level.getGameTime();
        if (left < 0 || !site.getString("machine").equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getKey(block.getBlock()).toString()) || !site.hasUUID("owner")) return false;
        if (left >= DURATION) return true;
        ServerPlayer owner = Characters.awake(level.getServer(),site.getUUID("owner"));
        if (owner == null || owner.level() != level || !owner.isAlive() || owner.isSpectator()
                || !owner.mayBuild() || !level.mayInteract(owner,at) || Locks.keepsOut(level,at,owner)) return false;
        var store = energy(level,at,Direction.from3DDataValue(site.getInt("face")));
        if (store == null || !store.canReceive()) return false;
        if (store.receiveEnergy(PULSE,false) > 0)
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,at.getX()+.5,at.getY()+1.05,at.getZ()+.5,2,.15,.1,.15,0);
        return left > 0;
    }
}
