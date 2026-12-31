package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.units.ResonancePower;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.power.ResonanceCoilBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** A reversible structure. Each loaded arm is one straight run from the basin to a working station. */
final class CairnConfluence {
    private CairnConfluence() {}
    private static final String LINKS = "cairn_links";

    enum Anchor {
        ALTAR("neovitae:ara_vitae"), POOL("botania:mana_pool"), JAR("ars_nouveau:source_jar");
        final ResourceLocation block;
        Anchor(String id) { block = ResourceLocation.parse(id); }
        int bit() { return 1<<ordinal(); }
    }

    static int linked(FormedMachine m) { return m.data().getInt(LINKS); }

    static int scan(Level level, BlockPos basin, boolean trace) {
        int links = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int i=2; i<=12; i++) {
                var at = basin.relative(d,i);
                if (!level.hasChunkAt(at)) break;
                var state = level.getBlockState(at);
                if (state.is(Blocks.RED_STAINED_GLASS)) continue;
                if (i>=6 && level.getBlockEntity(at)!=null) {
                    var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                    for (Anchor anchor : Anchor.values()) if (id.equals(anchor.block)) {
                        links |= anchor.bit();
                        if (trace && level instanceof ServerLevel server) {
                            var type = switch (anchor) {
                                case ALTAR -> ParticleTypes.CRIMSON_SPORE;
                                case POOL -> ParticleTypes.END_ROD;
                                case JAR -> ParticleTypes.WITCH;
                            };
                            for (int j=2+(int)(server.getGameTime()/20%3); j<i; j+=3) {
                                var p = basin.relative(d,j);
                                server.sendParticles(type,p.getX()+.5,p.getY()+1.08,p.getZ()+.5,2,.045,.06,.045,.005);
                            }
                        }
                    }
                }
                break;
            }
        }
        return links;
    }

    static void tick(FormedMachine m, HeartbloodLayout rules, boolean free) {
        if (!(m.level() instanceof ServerLevel level)) return;
        var basin = m.controllerPos().above();
        int links = scan(level,basin,true);
        if (links!=linked(m)) {
            m.data().putInt(LINKS,links);
            m.changed();
        }
        if (!MachineSettings.running(m)) return;
        if (!RitualRules.canGenerate(m.data().getInt("cairn_tier"),StarAura.charged(m),
                (links & Anchor.ALTAR.bit())!=0,free,HeartbloodCircle.cups(m))) return;

        // One removable End rod keys a coil on the outermost ledge. Use its normal FE rate and back pressure.
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var at = basin.relative(d,5).below(3);
            if (!level.hasChunkAt(at) || !level.getBlockState(at.below()).is(Blocks.PURPUR_PILLAR)
                    || !level.getBlockState(at.above()).is(Blocks.END_ROD)
                    || !(level.getBlockEntity(at) instanceof ResonanceCoilBlockEntity coil)
                    || coil.energy()+coil.fePerMb()>ResonancePower.BUFFER_FE
                    || coil.resonance()>20*ResonancePower.MAX_MB_PER_TICK) continue;
            if (rules.tier(level,basin)!=5) return;
            var tank = level.getCapability(Capabilities.FluidHandler.BLOCK,at,Direction.DOWN);
            var dose = LiquidResonance.stack(RitualRules.CUP_MB);
            if (tank==null || dose.isEmpty() || tank.fill(dose,FluidAction.SIMULATE)!=RitualRules.CUP_MB) continue;
            if (tank.fill(dose,FluidAction.EXECUTE)!=RitualRules.CUP_MB) return;
            HeartbloodCircle.fill(m,3,false);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,at.getX()+.5,at.getY()+1.3,at.getZ()+.5,18,.2,.35,.2,.05);
            return;
        }
    }
}
