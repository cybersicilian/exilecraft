package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.Material;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import java.util.*;
import java.util.function.ToDoubleBiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Nightly .11 opt-in. Native harvest, shape and protection checks keep their existing owners. */
public final class MaterialBlocks {
    public static final boolean ENABLED=Boolean.getBoolean("exile.materials11");
    private static ToDoubleBiFunction<ItemStack,Material> cutting=(s,m)->1;
    private MaterialBlocks() {}

    public static void init() {
        if (!ENABLED) return;
        NeoForge.EVENT_BUS.addListener(MaterialBlocks::work);
        Experiments.init();
    }
    public static void cutting(ToDoubleBiFunction<ItemStack,Material> reader) { cutting=reader; }

    public static Optional<Material> of(BlockState state) {
        if (!ENABLED || state.isAir()) return Optional.empty();
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return MakeupData.material(id);
    }

    private static void work(PlayerEvent.BreakSpeed e) {
        if (e.getNewSpeed()<=0 || e.getPosition().isEmpty()) return;
        var state=e.getState();
        var level=e.getEntity().level();
        var pos=e.getPosition().get();
        if (!level.isLoaded(pos) || state.getDestroySpeed(level,pos)<=0) return;
        of(state).ifPresent(m->{
            boolean wet=state.getFluidState().is(FluidTags.WATER) || level.isRainingAt(pos.above());
            double edge=cutting.applyAsDouble(e.getEntity().getMainHandItem(),m);
            e.setNewSpeed((float)(e.getNewSpeed()*edge/m.work(wet)));
        });
    }

    /** Do not reduce a fluid floor, a protection or another mod's resistance override. */
    public static float blast(BlockState state,float original) {
        if (!ENABLED || original<=0 || original>=1200 || original!=state.getBlock().getExplosionResistance()
                || !state.getFluidState().isEmpty()) return original;
        return of(state).map(m->(float)(original*m.blast(false))).orElse(original);
    }

    /** Survey only an already validated shaft. Read paid originals behind formed proxies. */
    public static double furnace(Level level,Collection<BlockPos> shell) {
        if (!ENABLED || shell.isEmpty()) return 1;
        double retained=0;
        int walls=0;
        for (BlockPos pos:shell) {
            if (!level.isLoaded(pos)) return 1;
            var state=FormedParts.originalState(level,pos);
            if (!state.is(com.cybersicilian.exile_core.smelting.SmeltingRegistry.BLAST_WALLS)) continue;
            walls++;
            var material=of(state);
            if (material.isPresent() && material.get().canLine(.5,.5))
                retained+=material.get().insulation()*(1-material.get().sorption());
        }
        return walls==0?1:1-.1*retained/walls;
    }
}
