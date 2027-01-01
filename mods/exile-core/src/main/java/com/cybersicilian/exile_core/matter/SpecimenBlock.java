package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile.rules.matter.*;
import com.cybersicilian.exile.rules.matter.Laboratory.*;
import com.cybersicilian.exile_core.ExileCore;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

/** Only a solid can be laid as masonry. State carries the public physical class for prediction on
 * either side. A block entity keeps the opaque reference through break and reload, never the method. */
public final class SpecimenBlock extends Block implements EntityBlock {
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ExileCore.MODID);
    private static final List<Material.Form> FORMS=List.of(Material.Form.GRAIN, Material.Form.ROCK, Material.Form.BRICK,
            Material.Form.GLASS,Material.Form.FIRED,Material.Form.REFRACTORY,Material.Form.CRYSTAL);
    private static final IntegerProperty BAND=IntegerProperty.create("body",0,FORMS.size()-1);
    static final DeferredBlock<SpecimenBlock> BLOCK=BLOCKS.register("lab_specimen",SpecimenBlock::new);
    static final DeferredItem<BlockItem> ITEM=ITEMS.registerSimpleBlockItem(BLOCK);
    private static final Supplier<BlockEntityType<Reference>> TYPE=TYPES.register("lab_specimen",
            ()->BlockEntityType.Builder.of(Reference::new,BLOCK.get()).build(null));
    static void init(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); TYPES.register(bus); }
    private SpecimenBlock() { super(Properties.of().strength(2,5).pushReaction(PushReaction.BLOCK)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(BAND); }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new Reference(pos,state); }

    record Sample(UUID id,Product product) {}
    static Optional<Sample> read(ServerLevel level,ItemStack stack) {
        if (!stack.is(ITEM.get())) return Optional.empty();
        var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if (!tag.hasUUID("sample")) return Optional.empty();
        UUID id=tag.getUUID("sample");
        var catalog=MaterialArchive.get(level.getServer()).specimens;
        try {
            Phase phase=Phase.valueOf(tag.getString("phase"));
            return catalog.find(id).map(p->new Sample(id,new Product(p.elements(),p.form(),phase,p.grade())));
        } catch (IllegalArgumentException invalid) { return Optional.empty(); }
    }
    static ItemStack stack(UUID id,Phase phase) {
        ItemStack stack=new ItemStack(ITEM.get());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
            t.putUUID("sample",id);
            t.putString("phase",phase.name());
        });
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("Specimen "+id.toString().substring(0,8)+" · "+phase));
        return stack;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!(context.getLevel() instanceof ServerLevel server)) return defaultBlockState();
        return read(server,context.getItemInHand()).filter(s->s.product.phase()==Phase.BLOCK)
                .map(s->defaultBlockState().setValue(BAND,FORMS.indexOf(s.product.form()))).orElse(null);
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,LivingEntity who,ItemStack stack) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof Reference ref)
            read(server,stack).ifPresent(s->{ ref.id=s.id; ref.setChanged(); });
    }
    @Override protected List<ItemStack> getDrops(BlockState state,LootParams.Builder params) {
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof Reference ref && ref.id!=null)
            return List.of(stack(ref.id,Phase.BLOCK));
        return List.of();
    }
    static Optional<Material> surface(ServerLevel server,BlockPos pos) {
        if (!(server.getBlockEntity(pos) instanceof Reference ref) || ref.id==null) return Optional.empty();
        return MaterialArchive.get(server.getServer()).specimens.find(ref.id)
                .map(product->product.material("exile_core:lab_specimen"));
    }
    static Optional<Material> bulk(BlockState state) {
        // No fabricated element or stock substitution. The public body gives only form-dependent responses.
        return Optional.of(new Material("exile_core:lab_specimen",Makeup.of(List.of(),List.of("?")),
                FORMS.get(state.getValue(BAND)),0,false));
    }
    public static final class Reference extends BlockEntity {
        private UUID id;
        Reference(BlockPos pos,BlockState state) { super(TYPE.get(),pos,state); }
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider provider) {
            super.saveAdditional(tag,provider);
            if (id!=null) tag.putUUID("sample",id);
        }
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider provider) {
            super.loadAdditional(tag,provider);
            id=tag.hasUUID("sample")?tag.getUUID("sample"):null;
        }
    }
}
