package trial;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** Client only. Observe a confirmed shot once, never force a player position or a global FOV option. */
@EventBusSubscriber(modid="cgs",value=Dist.CLIENT)
public final class Sights {
    private static int last,slot;
    private static Item item;
    @SubscribeEvent public static void tick(ClientTickEvent.Post tick){
        var p=Minecraft.getInstance().player;
        if(p==null || !(p.getMainHandItem().getItem() instanceof Arms.Tool gun)){item=null;return;}
        var stack=p.getMainHandItem();int count=Arms.state(stack).getInt("fired");
        if(item==gun && slot==p.getInventory().selected && count==last+1){
            var fit=Loadout.of(gun.w,Arms.fitted(stack),false);
            p.setXRot(Math.clamp((float)(p.getXRot()+fit.recoil()),-90f,90f));
        }
        item=gun;last=count;slot=p.getInventory().selected;
    }
    @SubscribeEvent public static void zoom(ComputeFovModifierEvent e){
        var p=e.getPlayer();
        if(p.isShiftKeyDown() && p.getMainHandItem().getItem() instanceof Arms.Tool && Arms.fitted(p.getMainHandItem()).contains("cgs:scope"))
            e.setNewFovModifier(e.getNewFovModifier()*.25f);
    }
}
