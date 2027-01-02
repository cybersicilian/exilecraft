package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.lumber.LumberMill;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.stoneworks.StoneYard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Distinct powered saw stations on a shared material order. The actual blade
 * position and cutting direction identify a single possible mount. Nothing is
 * taken from a second inventory, including on an interrupted or replayed stroke. */
public final class SawStations {
    private SawStations() {}
    private static final TagKey<Block> TIMBER_TABLES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_core", "crafting_stumps"));

    static boolean timberTable(BlockState state) {
        return state.is(TIMBER_TABLES) || idIsOakStump(state);
    }

    private static boolean idIsOakStump(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("exile_core:oak_crafting_stump");
    }
    public static boolean stone(FormedMachine m) { return StoneYard.ID.equals(m.definition()); }
    static boolean mill(FormedMachine m) { return stone(m) || LumberMill.ID.equals(m.definition()); }

    private static String id(ServerLevel level,BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
    }
    private static boolean live(ServerLevel level,BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos) && level.shouldTickBlocksAt(pos);
    }
    static Status inspect(FormedMachine m,ServerLevel level,RackTree.Row<FrameTool> head) {
        var base=RackGrid.pos(head.face().at());
        var side=RackGrid.side(head.face());
        if (!side.getAxis().isHorizontal() || !live(level,base)
                || !(level.getBlockEntity(base) instanceof FormedPartBlockEntity mount)
                || !RackGrid.attached(level,m.controllerPos(),mount,head)) return Status.CHAMBER;
        var feed=base.relative(side,2);
        var stand=feed.relative(side);
        var table=stand.relative(side);
        var saw=stand.above();
        if (!live(level,feed) || !live(level,stand) || !live(level,table)
                || !live(level,feed.above()) || !live(level,saw) || !live(level,table.above()))
            return Status.CHAMBER;
        var timber=!stone(m);
        var bed=id(level,feed);
        var support=id(level,stand);
        var finish=id(level,table);
        if (timber) {
            if (!bed.equals("exile_core:sawhorse") || !timberTable(level.getBlockState(table))
                    || !support.equals("exile_core:saw_arbor") && !support.equals("exile_core:tuned_saw_arbor"))
                return Status.CHAMBER;
        } else if (!bed.equals("exile_core:stone_feed_bed") && !bed.equals("exile_core:tuned_stone_feed_bed")
                || !support.equals("create:metal_girder")
                || !finish.equals("minecraft:stonecutter") && !finish.equals("chipped:mason_table")) return Status.CHAMBER;
        if (!id(level,saw).equals("create:mechanical_saw")
                || level.getBlockState(saw).getOptionalValue(BlockStateProperties.FACING).orElse(null)!=side
                || !id(level,feed.above()).equals("create:shaft")
                || level.getBlockState(feed.above()).getOptionalValue(BlockStateProperties.AXIS).orElse(null)!=side.getAxis()
                || !level.getBlockState(table.above()).getCollisionShape(level,table.above()).isEmpty())
            return Status.CHAMBER;
        float rpm=KineticSpeed.at(level,saw);
        return Float.isFinite(rpm) && rpm>=16 && rpm==KineticSpeed.at(level,feed.above()) ? Status.READY : Status.POWER;
    }

    /** Only engage a load for blades actually available at stroke start. The
     * original working cell is always the first one. A lost head gives up its cut. */
    public static int demand(FormedMachine m,int wanted) {
        if (wanted<=1 || !(m.level() instanceof ServerLevel level)) return Math.max(0,wanted);
        if (!PanelControl.modular(m)) return wanted;
        var rows=RackGrid.view(level,m.controllerPos());
        int total=RackDispatch.heads(rows);
        if (total==0) return 1;
        int active=1;
        // Use one bounded window even when every high-priority saw is jammed.
        // The completed stroke moves this window, including a base-only cut.
        int offset=Math.floorMod(m.data().getInt("saw_window"),total);
        for (int i=0;i<Math.min(total,8) && active<wanted;i++) {
            int index=(offset+i)%total;
            for (int p=3;p>=0;p--) {
                int count=rows.count(p+1);
                if (index>=count) { index-=count; continue; }
                var row=rows.worker(p,index);
                if (row!=null && inspect(m,level,row)==Status.READY) active++;
                break;
            }
        }
        return active;
    }

    public static void advance(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !PanelControl.modular(m)) return;
        int size=RackDispatch.heads(RackGrid.view(level,m.controllerPos()));
        if (size>8) m.data().putInt("saw_window",Math.floorMod(m.data().getInt("saw_window")+8,size));
        else m.data().remove("saw_window");
    }

    public static void schedule(FormedMachine m,int jobs) {
        if (jobs<=1 || !PanelControl.modular(m) || !(m instanceof FormedMasterBlockEntity master) || !mill(m)
                || !(FormBehaviours.of(m.definition()).orElse(null) instanceof QueuedProcessor host)
                || !(host.production(m) instanceof StockLine line)) return;
        RackDispatch.start(master,line,jobs,true);
    }

    static boolean work(FormedMasterBlockEntity m,int budget) {
        if (!mill(m) || !MachineSettings.running(m) || OrderBook.enabled(m)
                || !(FormBehaviours.of(m.definition()).orElse(null) instanceof QueuedProcessor host)
                || !(host.production(m) instanceof StockLine line)) return false;
        int[] units={0};
        boolean more=RackDispatch.work(m,(channel,row)->{
            if (channel>=0) return QueuedProcessor.Pass.stop(Status.WAITING);
            var done=line.pass(line.selected(),ItemStack.EMPTY,1,0,true,row);
            units[0]+=done.units();
            return done;
        },budget);
        if (units[0]>0) line.finish(units[0]);
        return more;
    }
}
