package decor;
import com.simibubi.create.content.logistics.box.*;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("createframed")
public class Parcels {
    public Parcels(IEventBus bus){
        var items=DeferredRegister.createItems("createframed");
        for(String id:Ids.PARCELS){
            boolean big=id.equals("karpboard_package");
            String type=id.substring(0,id.length()-8);
            var style=new PackageStyles.PackageStyle(type,big?12:10,big?12:8,big?23:18,true);
            items.register(id,()->new PackageItem(new Item.Properties().stacksTo(1),style));
        }
        items.register(bus);
    }
}
