package trial;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;
import static trial.Arms.KEY;

final class Components {
    static final DeferredRegister.DataComponents TYPES=DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE,"ntgl");
    static <T> Supplier<DataComponentType<T>> component(String key,Codec<T> codec){
        return TYPES.registerComponentType(key,b->b.persistent(codec));
    }
    static final Supplier<DataComponentType<CompoundTag>> PARTS=component("attachments",CompoundTag.CODEC),
        TANKS=component("fuel",CompoundTag.CODEC);
    static final Supplier<DataComponentType<Integer>> COUNT=component("ammo_count",Codec.INT);
    static final Supplier<DataComponentType<String>> AMMO=component("ammo",Codec.STRING),MODE=component("fire_mode",Codec.STRING);
    static final Supplier<DataComponentType<Boolean>> FREE=component("ignore_ammo",Codec.BOOL);
    static {
        component("chassis_component",CompoundTag.CODEC);component("weapon_component",CompoundTag.CODEC);
        component("cock",Codec.INT);component("throw_mode",Codec.STRING);
    }
    static CompoundTag read(ItemStack gun){
        if(!(gun.getItem() instanceof Arms.Tool t))return Magazine.blocked();
        var custom=gun.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        var previous=custom.getCompound(KEY);
        if(!previous.isEmpty()&&!gun.has(PARTS.get())&&!gun.has(COUNT.get()))return previous;
        return Magazine.read(t.w,previous,custom.getList(Magazine.ORDER,Tag.TAG_STRING),
            gun.getOrDefault(PARTS.get(),new CompoundTag()),gun.getOrDefault(TANKS.get(),new CompoundTag()),
            gun.getOrDefault(AMMO.get(),""),gun.getOrDefault(COUNT.get(),0),gun.getOrDefault(FREE.get(),false),
            gun.getOrDefault(MODE.get(),""));
    }
    static void save(ItemStack gun,CompoundTag n){
        var out=Magazine.write(((Arms.Tool)gun.getItem()).w,n,gun.getOrDefault(TANKS.get(),new CompoundTag()));
        gun.set(PARTS.get(),out.parts());gun.set(TANKS.get(),out.tanks());
        gun.set(COUNT.get(),n.getInt("count"));gun.set(AMMO.get(),n.getString("ammo"));
        CustomData.update(DataComponents.CUSTOM_DATA,gun,custom->{
            var compact=n.copy();
            for(String k:new String[]{"seated","count","ammo","air","heat","water","free","mode"})compact.remove(k);
            custom.put(KEY,compact);
            if(out.order().isEmpty())custom.remove(Magazine.ORDER);else custom.put(Magazine.ORDER,out.order());
        });
    }
}
