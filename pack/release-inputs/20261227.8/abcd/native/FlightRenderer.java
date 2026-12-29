package trial;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
@EventBusSubscriber(modid="cgs",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class FlightRenderer {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(RoundEntity.TYPE.get(),ThrownItemRenderer::new);
    }
}
