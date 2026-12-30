package decor;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import java.util.*;
import java.util.function.Supplier;

/** Material selection uses the old component. Never clear a depot, filter or moving mechanism. */
final class Recaser extends Item {
    static final DeferredRegister.DataComponents components=DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE,"createcasing");
    static final Supplier<DataComponentType<Item>> PREFERRED=components.registerComponentType("recaser_preferred_item",
        b->b.persistent(BuiltInRegistries.ITEM.byNameCodec()));
    static void register(DeferredRegister.Items items,IEventBus bus){
        components.register(bus);items.register("recaser",Recaser::new);
    }
    Recaser(){super(new Properties().stacksTo(1));}
    static String finish(ItemStack stack){
        String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if(stack.isEmpty())return "";
        if(id.endsWith("_casing"))id=id.substring(0,id.length()-7);
        else if(id.endsWith("_sheet"))id=id.substring(0,id.length()-6);
        else if(id.endsWith("_plate"))id=id.substring(0,id.length()-6);
        else if(id.equals("andesite_alloy"))id="andesite";
        else return "";
        if(id.equals("creative"))return "";
        return Arrays.asList(Ids.MACHINES).contains(id+"_automatic_clutch")?id:"";
    }
    static ItemStack pick(Player p,ItemStack tool){
        ItemStack fallback=p.getOffhandItem();
        if(!finish(fallback).isEmpty())return fallback;
        fallback=ItemStack.EMPTY;
        for(var s:p.getInventory().items){
            if(finish(s).isEmpty())continue;
            if(s.getItem()==tool.get(PREFERRED.get()))return s;
            if(fallback.isEmpty())fallback=s;
        }
        return fallback;
    }
    public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand){
        var tool=p.getItemInHand(hand);var input=p.getOffhandItem();
        if(finish(input).isEmpty())return InteractionResultHolder.pass(tool);
        if(!l.isClientSide){
            tool.set(PREFERRED.get(),input.getItem());
            p.displayClientMessage(input.getHoverName(),true);
        }
        return InteractionResultHolder.success(tool);
    }
    public InteractionResult onItemUseFirst(ItemStack tool,UseOnContext c){
        if(Finish.accepts(c.getLevel().getBlockEntity(c.getClickedPos())))return useOn(c);
        return InteractionResult.PASS;
    }
    public InteractionResult useOn(UseOnContext c){
        var user=c.getPlayer();var l=c.getLevel();var p=c.getClickedPos();
        if(user==null || !user.mayBuild() || !l.mayInteract(user,p))return InteractionResult.FAIL;
        var s=l.getBlockState(p);var input=pick(user,c.getItemInHand());var name=finish(input);
        var target=l.getBlockEntity(p);
        if(Finish.accepts(target))return Finish.apply(l,target,user,input,name);
        if(name.isEmpty())return InteractionResult.PASS;
        String suffix=s.getBlock() instanceof Drive.Box?"_configurable_gearbox":s.getBlock() instanceof Drive.Auto?"_automatic_clutch":"";
        var be=l.getBlockEntity(p);
        if(suffix.isEmpty() || be==null)return InteractionResult.PASS;
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("createcasing",name+suffix));
        if(block.isEmpty() || s.is(block.get()))return InteractionResult.PASS;
        var next=block.get().withPropertiesOf(s);
        if(!be.getType().isValid(next))return InteractionResult.FAIL;
        if(l.isClientSide)return InteractionResult.SUCCESS;
        var backup=be.saveCustomOnly(l.registryAccess());
        KineticBlockEntity.switchToBlockState(l,p,next);
        var after=l.getBlockEntity(p);
        if(l.getBlockState(p)!=next || after==null || after.getType()!=be.getType()){
            KineticBlockEntity.switchToBlockState(l,p,s);
            var restored=l.getBlockEntity(p);
            if(restored!=null)restored.loadCustomOnly(backup,l.registryAccess());
            return InteractionResult.FAIL;
        }
        if(after instanceof Drive.Axle fresh && be instanceof Drive.Axle old){
            fresh.rule=old.rule;fresh.locked=old.locked;fresh.signal=old.signal;fresh.sendData();
        }
        after.setChanged();
        if(!user.isCreative())input.shrink(1);
        user.displayClientMessage(block.get().getName(),true);
        return InteractionResult.SUCCESS;
    }
}
