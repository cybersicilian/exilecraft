package trial;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The pack's own monazite feature checks this namespace. No additional placed features. */
@Mod("electrodynamics")
public final class Monazite {
    public Monazite(IEventBus bus){
        var blocks=DeferredRegister.createBlocks("electrodynamics");
        var items=DeferredRegister.createItems("electrodynamics");
        items.registerSimpleItem("raworethorium");
        items.registerSimpleBlockItem(blocks.register("orethorium",()->new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE))));
        items.registerSimpleBlockItem(blocks.register("deepslateorethorium",()->new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE))));
        items.registerSimpleBlockItem(blocks.register("raworeblockthorium",()->new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.RAW_IRON_BLOCK))));
        blocks.register(bus);items.register(bus);
    }
}
