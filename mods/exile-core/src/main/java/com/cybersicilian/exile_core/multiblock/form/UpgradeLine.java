package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Each span and each junction is an actual paid, breakable piece of infrastructure.
 * Shape bits are a visual cache. The server routes only through live registered cells. */
public final class UpgradeLine extends Block implements EntityBlock {
    private static final List<Supplier<UpgradeLine>> TYPES=new ArrayList<>();
    public static final Supplier<BlockEntityType<LineEntity>> ENTITY=FormRegistry.BLOCK_ENTITIES.register(
            "upgrade_line",()->BlockEntityType.Builder.of(LineEntity::new,
                    TYPES.stream().map(Supplier::get).toArray(UpgradeLine[]::new)).build(null));

    public final PanelGrade grade;
    public final boolean distributor;
    private final VoxelShape[] shapes=new VoxelShape[64];

    static Supplier<? extends Item> register(DeferredRegister.Items items,String id,PanelGrade grade,
                                             boolean distributor,String label,int reach) {
        var block=FormRegistry.BLOCKS.register(id,()->new UpgradeLine(grade,distributor));
        TYPES.add(block);
        return items.register(id,()->new BlockItem(block.get(),new Item.Properties()) {
            @Override public Component getName(ItemStack stack) {
                return Component.translatableWithFallback(getDescriptionId(),label);
            }
            @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
                super.appendHoverText(stack,context,lines,flag);
                String text=distributor?"Branch and renew up to "+reach+" blocks · adds no sockets"
                        : grade==PanelGrade.PRIMITIVE?"Support every pushrod · turn at a distributor"
                        : grade==PanelGrade.BRASS?"Straight shaft · turn at a distributor"
                        : "Route on any axis · branch at a distributor";
                lines.add(Component.literal(text).withStyle(ChatFormatting.GOLD));
            }
        });
    }
    private UpgradeLine(PanelGrade grade,boolean distributor) {
        super(Properties.of().strength(1.8f,4).noOcclusion().pushReaction(PushReaction.BLOCK)
                .sound(grade==PanelGrade.PRIMITIVE ? SoundType.WOOD : SoundType.COPPER));
        this.grade=grade;
        this.distributor=distributor;
        var state=stateDefinition.any();
        for (var property:PipeBlock.PROPERTY_BY_DIRECTION.values()) state=state.setValue(property,false);
        registerDefaultState(state);
        int s=distributor?2:5;
        for (int mask=0;mask<64;mask++) {
            var shape=box(s,s,s,16-s,16-s,16-s);
            for (var d:Direction.values()) if ((mask & 1<<d.get3DDataValue())!=0) {
                int x=d.getStepX(),y=d.getStepY(),z=d.getStepZ();
                shape=Shapes.or(shape,box(x<0?0:5,y<0?0:5,z<0?0:5,x>0?16:11,y>0?16:11,z>0?16:11));
            }
            shapes[mask]=shape.optimize();
        }
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        PipeBlock.PROPERTY_BY_DIRECTION.values().forEach(p->builder.add(p));
    }
    public static boolean connected(BlockState state,Direction side) {
        return state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side));
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos at,CollisionContext context) {
        int mask=0;
        for (var d:Direction.values()) if (connected(state,d)) mask|=1<<d.get3DDataValue();
        return shapes[mask];
    }
    private static boolean touches(LevelAccessor level,BlockPos at,Direction towardLine) {
        if (!level.hasChunkAt(at)) return false;
        if (level.getBlockState(at).getBlock() instanceof UpgradeLine) return true;
        if (!(level.getBlockState(at).getBlock() instanceof FrameSocket)
                || !(level.getBlockEntity(at) instanceof FormedPartBlockEntity part) || !part.fitted()) return false;
        var rack=part.rack();
        if (rack.module(towardLine) instanceof FrameTool tool) return tool.connector();
        return rack.bracket()!=null && rack.module(towardLine)==null;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(defaultBlockState(),context.getLevel(),context.getClickedPos());
    }
    private static BlockState joined(BlockState state,LevelAccessor level,BlockPos pos) {
        for (var d:Direction.values()) state=state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d),
                touches(level,pos.relative(d),d.getOpposite()));
        return state;
    }
    @Override protected BlockState updateShape(BlockState state,Direction d,BlockState other,LevelAccessor level,
                                                BlockPos pos,BlockPos from) {
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d),touches(level,from,d.getOpposite()));
    }
    /** Face changes don't replace their block. Update the adjoining paid ends too. */
    static void refresh(ServerLevel level,BlockPos at) {
        if (!level.hasChunkAt(at)) return;
        var state=level.getBlockState(at);
        if (!(state.getBlock() instanceof UpgradeLine)) return;
        var next=joined(state,level,at);
        if (state!=next) level.setBlock(at,next,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        RackGrid.line(level,at,(UpgradeLine)state.getBlock());
    }
    @Override protected void neighborChanged(BlockState state,Level level,BlockPos pos,Block from,BlockPos fromPos,boolean moving) {
        if (level instanceof ServerLevel server) refresh(server,pos);
    }
    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if (!next.is(this) && level instanceof ServerLevel server) RackGrid.remove(server,pos);
        super.onRemove(state,level,pos,next,moving);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new LineEntity(pos,state); }
    @Override protected boolean triggerEvent(BlockState state,Level level,BlockPos pos,int id,int value) {
        return level.getBlockEntity(pos) instanceof LineEntity line && line.triggerEvent(id,value);
    }

    /** No ticker and no persisted network. Each loaded span adds / retires itself. */
    public static final class LineEntity extends BlockEntity {
        static final int RUN=71,SIGNAL=72;
        private int indicator=-1;
        public int indicator() { return indicator; }
        void signal(int mark) {
            if (indicator==mark || !(level instanceof ServerLevel server)
                    || !(getBlockState().getBlock() instanceof UpgradeLine junction)
                    || !junction.distributor || junction.grade.ordinal()<4) return;
            indicator=mark;
            server.blockEvent(worldPosition,junction,SIGNAL,mark+1);
        }
        @Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
            var tag=new net.minecraft.nbt.CompoundTag();
            tag.putInt("contact",indicator);
            return tag;
        }
        @Override public void handleUpdateTag(net.minecraft.nbt.CompoundTag tag,net.minecraft.core.HolderLookup.Provider registries) {
            indicator=tag.contains("contact")?Math.clamp(tag.getInt("contact"),-1,1):-1;
        }
        private long impulse=Long.MIN_VALUE;
        LineEntity(BlockPos pos,BlockState state) { super(ENTITY.get(),pos,state); }
        @Override public void onLoad() {
            super.onLoad();
            if (level instanceof ServerLevel server) refresh(server,worldPosition);
        }
        @Override public void onChunkUnloaded() {
            if (level instanceof ServerLevel server) RackGrid.remove(server,worldPosition);
            super.onChunkUnloaded();
        }
        @Override public void setRemoved() {
            if (level instanceof ServerLevel server) RackGrid.remove(server,worldPosition);
            super.setRemoved();
        }
        @Override public boolean triggerEvent(int id,int value) {
            if (id==SIGNAL && value>=0 && value<=2) {
                if (level!=null && level.isClientSide) indicator=value-1;
                return true;
            }
            if (id!=RUN || level==null) return super.triggerEvent(id,value);
            impulse=level.getGameTime();
            return true;
        }
        public float stroke(float partial) {
            if (level==null || impulse==Long.MIN_VALUE) return 0;
            long t=level.getGameTime()-impulse;
            return t>=0 && t<16 ? (t+partial)/16 : 0;
        }
    }
}
