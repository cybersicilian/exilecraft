package rearth.oritech.neoforge;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkDataEvent;
import rearth.oritech.Oritech;
import rearth.oritech.block.blocks.processing.MachineCoreBlock;
import rearth.oritech.block.entity.MachineCoreEntity;

/** In upstream saves a connected core exposed its controller's native services.
 * A plain fork core also has no role in its block entity, but its block state has
 * an explicit port property. Check the original section palette before that
 * distinction is lost. Never read a level or ask for another chunk during load. */
@EventBusSubscriber(modid=Oritech.MOD_ID)
public final class LegacyCoreLinks {
    private LegacyCoreLinks() {}

    @SubscribeEvent
    public static void loading(ChunkDataEvent.Load event) {
        var data=event.getData();
        var entities=data.getList("block_entities",Tag.TAG_COMPOUND);
        Map<Integer,Section> sections=null;
        for (int n=0;n<entities.size();n++) {
            var be=entities.getCompound(n);
            if (!"oritech:machine_core_entity".equals(be.getString("id"))
                    || be.contains("port_role") || be.contains(MachineCoreEntity.LEGACY_LINK)
                    || !be.contains("controller_y",Tag.TAG_INT)
                    || !be.contains("x",Tag.TAG_INT) || !be.contains("y",Tag.TAG_INT) || !be.contains("z",Tag.TAG_INT)) continue;
            if (sections==null) sections=sections(data);
            if (sections.isEmpty()) return;
            var at=new BlockPos(be.getInt("x"),be.getInt("y"),be.getInt("z"));
            var chunk=event.getChunk();
            if (!chunk.getPos().equals(new net.minecraft.world.level.ChunkPos(at))) continue;
            var state=chunk.getBlockState(at);
            if (!(state.getBlock() instanceof MachineCoreBlock) || !state.getValue(MachineCoreBlock.USED)
                    || state.getValue(MachineCoreBlock.PORT)!=rearth.oritech.util.PortRole.NONE) continue;
            var section=sections.get(at.getY()>>4);
            if (section!=null && section.historical(at,BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()))
                be.putBoolean(MachineCoreEntity.LEGACY_LINK,true);
        }
    }

    /** A section can contain both historical and role-aware cores of the same tier.
     * Blocks are x-fastest. Since 1.16 entries never straddle words. */
    private record Section(ListTag palette, SimpleBitStorage cells) {
        static Section read(CompoundTag storage) {
            var palette=storage.getList("palette",Tag.TAG_COMPOUND);
            int size=palette.size();
            if (size<1 || size>4096) return null;
            if (size==1 && !storage.contains("data")) return new Section(palette,null);
            int bits=Math.max(4,32-Integer.numberOfLeadingZeros(size-1));
            int perWord=Long.SIZE/bits;
            long[] words=storage.getLongArray("data");
            if (words.length!=(4096+perWord-1)/perWord) return null;
            return new Section(palette,new SimpleBitStorage(bits,4096,words));
        }

        boolean historical(BlockPos at,String name) {
            int local=(at.getY()&15)<<8 | (at.getZ()&15)<<4 | (at.getX()&15);
            int index=cells==null?0:cells.get(local);
            if (index>=palette.size()) return false;
            var entry=palette.getCompound(index);
            var props=entry.getCompound("Properties");
            return name.equals(entry.getString("Name")) && !props.contains("port")
                    && "true".equals(props.getString("core_used"));
        }
    }

    private static Map<Integer,Section> sections(CompoundTag data) {
        Map<Integer,Section> result=new HashMap<>();
        var sections=data.getList("sections",Tag.TAG_COMPOUND);
        for (int n=0;n<sections.size();n++) {
            var section=sections.getCompound(n);
            if (!section.contains("Y",Tag.TAG_BYTE)) continue;
            int y=section.getByte("Y");
            result.put(y,result.containsKey(y)?null:Section.read(section.getCompound("block_states")));
        }
        return result;
    }
}
