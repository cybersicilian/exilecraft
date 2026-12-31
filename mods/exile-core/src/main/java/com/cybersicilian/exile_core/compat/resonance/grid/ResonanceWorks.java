package com.cybersicilian.exile_core.compat.resonance.grid;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.ResonanceSources.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.*;

public final class ResonanceWorks {
    private ResonanceWorks(){}
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ExileCore.MODID);
    static final EnumMap<Kind,DeferredBlock<GridBlock>> MACHINES=new EnumMap<>(Kind.class);
    static final DeferredItem<Item> PHIAL=ITEMS.registerSimpleItem("soul_phial",new Item.Properties().durability(1));
    static final Supplier<BlockEntityType<GridEntity>> TYPE=TYPES.register("resonance_works",
            ()->BlockEntityType.Builder.of(GridEntity::new,MACHINES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static void init(IEventBus bus){
        for(Kind k:Kind.values()){
            var block=BLOCKS.register(k.id(),()->new GridBlock(k));
            MACHINES.put(k,block);
            ITEMS.registerSimpleBlockItem(k.id(),block);
        }
        BLOCKS.register(bus);ITEMS.register(bus);TYPES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey()!=CreativeModeTabs.FUNCTIONAL_BLOCKS)return;
            for(var block:MACHINES.values())e.accept(block.get());
            e.accept(PHIAL.get());
        });
        bus.addListener((RegisterCapabilitiesEvent e)->e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
                TYPE.get(),GridEntity::fluid));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,ResonanceWorks::strike);
    }
    static boolean allowed(ServerPlayer player,Kind kind){
        if(player instanceof FakePlayer || !player.mayBuild() || player.isSpectator())return false;
        if(player.isCreative() || kind.unlocked(Acts.of(player),ExileSkills.level(player,Skill.ARCANA)))return true;
        Cue.no(player,Why.UNSKILLED);
        return false;
    }
    private static void strike(EntityJoinLevelEvent event){
        if(event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !level.isThundering()
                || !(event.getEntity() instanceof LightningBolt bolt) || bolt.getCause()!=null)return;
        var rod=BlockPos.containing(bolt.getX(),bolt.getY()-1.0e-6,bolt.getZ());
        if(level.hasChunkAt(rod) && level.getBlockState(rod).is(Blocks.LIGHTNING_ROD)
                && level.getBlockEntity(rod.below()) instanceof GridEntity cell)cell.strike(bolt.getUUID());
    }
}
