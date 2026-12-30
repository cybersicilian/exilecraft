package trial;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.neoforge.registries.*;
import java.util.*;
import java.util.function.Supplier;

/** Reuse vanilla interaction, shape and redstone logic for the generic crafted family. */
final class Scorched {
    static final Map<String,Supplier<Block>> blocks=new HashMap<>();
    static void register(){
        for(var id:Timber.KEYS){
            var b=Char.blocks.<Block>register(id,()->block(id));
            blocks.put(id,b);Char.items.registerSimpleBlockItem(b);
        }
    }
    static Block block(String id){
        var props=BlockBehaviour.Properties.ofFullCopy(Blocks.DARK_OAK_PLANKS);
        if(id.equals("burnt_barrel"))return new Barrel();
        if(id.equals("burnt_vertical_slab"))return new Remnants.Vertical();
        if(id.startsWith("cooked_"))return new Remnants.Mushroom(props);
        if(Set.of("burnt_ivy","burnt_sail").contains(id))return new Remnants.Face(props.noOcclusion());
        if(Set.of("burnt_forest","burnt_forest_block","burnt_hay","burnt_symmetric_sail","stripped_broken_burnt_log_2").contains(id))
            return new RotatedPillarBlock(props);
        if(Set.of("burnt_campfire","burnt_carved_pumpkin","burnt_jack_o_lantern","burnt_pumpkin","burnt_melon","charred_mycelium","burnt_vine").contains(id))
            return new Remnants.Horizontal(props);
        if(Set.of("burnt_fern","burnt_crops","burnt_high_grass","burnt_cave_vines","burnt_cave_vines_plant","burnt_sugar_cane","burnt_bamboo_stalk").contains(id))
            return new Block(props.noCollission().instabreak());
        if(id.endsWith("_stairs"))return new StairBlock(Blocks.DARK_OAK_PLANKS.defaultBlockState(),props){};
        if(id.endsWith("_slab"))return new SlabBlock(props);
        if(id.endsWith("_fence"))return new FenceBlock(props);
        if(id.endsWith("_fencegate"))return new FenceGateBlock(WoodType.DARK_OAK,props);
        if(id.endsWith("_trapdoor"))return new TrapDoorBlock(BlockSetType.DARK_OAK,props){};
        if(id.endsWith("_door"))return new DoorBlock(BlockSetType.DARK_OAK,props){};
        if(id.endsWith("_button"))return new ButtonBlock(BlockSetType.DARK_OAK,30,props.noCollission()){};
        if(id.endsWith("_pressure_plate"))return new PressurePlateBlock(BlockSetType.DARK_OAK,props){};
        if(id.endsWith("_carpet"))return new CarpetBlock(props){};
        if(id.endsWith("_wall"))return new WallBlock(props);
        if(id.endsWith("_ladder"))return new LadderBlock(props.noOcclusion()){};
        if(id.endsWith("_log") || id.endsWith("_wood") || id.endsWith("_bamboo_block"))return new RotatedPillarBlock(props);
        if(id.startsWith("cracked_")||id.equals("burnt_cobblestone"))return new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.TERRACOTTA));
        return new Block(props);
    }
    static String key(BlockState s){
        var id=BuiltInRegistries.BLOCK.getKey(s.getBlock());
        if(id.getNamespace().equals("burnt"))return "";
        String name=id.getPath();
        if(s.is(BlockTags.WOOL))return "burnt_wool";
        if(s.is(BlockTags.WOOL_CARPETS))return "burnt_carpet";
        if(!id.getNamespace().equals("minecraft"))return "";
        if(Set.of("azalea","cactus","carved_pumpkin","fern","jack_o_lantern","melon","pumpkin","sugar_cane").contains(name))return "burnt_"+name;
        if(name.equals("short_grass"))return "burnt_high_grass";
        if(s.getBlock() instanceof CropBlock)return "burnt_crops";
        if(name.endsWith("_terracotta"))return "cracked_"+name.replace("gray","grey");
        for(String suffix:List.of("trapdoor","door"))if(name.endsWith("_"+suffix)){
            String wood=name.substring(0,name.length()-suffix.length()-1);
            if(!Timber.WOODS.contains(wood))return "";
            return wood.equals("bamboo")?"burnt_"+name:"burnt_"+suffix;
        }
        if(name.endsWith("_wood") && s.is(BlockTags.LOGS))return "burnt_wood";
        for(var suffix:List.of("slab","stairs","fence","fence_gate","button","pressure_plate")){
            if(!name.endsWith("_"+suffix))continue;
            String material=name.substring(0,name.length()-suffix.length()-1);
            if(!Timber.WOODS.contains(material))return "";
            return "burnt_"+(material.startsWith("bamboo")?material+"_":"")+suffix.replace("fence_gate","fencegate");
        }
        return switch(name){
            case "ladder","bookshelf","bamboo_block","bamboo_planks","bamboo_mosaic","moss_carpet" ->
                name.equals("bamboo_mosaic")?"burnt_bamboo_mosaic_planks":"burnt_"+name;
            default -> "";
        };
    }
    static boolean convert(ServerLevel l,BlockPos pos,BlockState s){
        String name=key(s);
        if(name.isEmpty())return false;
        return replace(l,pos,s,switch(name){
            case "burnt_door"->Embers.DOOR;
            case "burnt_trapdoor"->Embers.HATCH;
            default->blocks.get(name);
        });
    }
    static boolean replace(ServerLevel l,BlockPos pos,BlockState s,Supplier<Block> b){
        if(b==null)return true;
        var dest=b.get().withPropertiesOf(s);
        if(!dest.getProperties().containsAll(s.getProperties())&&!(s.getBlock() instanceof CropBlock||s.getBlock() instanceof CactusBlock||s.getBlock() instanceof SugarCaneBlock))return true;
        if(s.getBlock() instanceof DoorBlock){
            boolean lower=s.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER;
            var pair=lower?pos.above():pos.below();
            var other=l.getBlockState(pair);
            if(!other.is(s.getBlock()) || other.getValue(DoorBlock.HALF)==s.getValue(DoorBlock.HALF)
                || Char.protectedArea.test(l,pair) || !other.getFluidState().isEmpty())return true;
            // Defer neighbouring shape checks until both halves have matching IDs.
            int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
            if(!l.setBlock(pair,b.get().withPropertiesOf(other),flags))return true;
            if(!l.setBlock(pos,dest,flags)){
                l.setBlock(pair,other,flags);return true;
            }
            l.updateNeighborsAt(pos,b.get());l.updateNeighborsAt(pair,b.get());
            return true;
        }
        l.setBlockAndUpdate(pos,dest);
        return true;
    }
}
