package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.Laboratory.Run;
import com.cybersicilian.exile_core.work.*;
import com.cybersicilian.exile_core.workshop.WorkshopTableBlockEntity;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;

/** Short, supervised production orders. Hold the original pair as templates. Pin both
 * crates for the entire order, including their marks, permissions and typed stock.
 * This only mutates local Work Crates on the server thread, never external handlers. */
record CrateSeries(WorkCrateBlockEntity feed,WorkCrateBlockEntity tray,UUID specimen,int remaining) {
    static final int LIMIT=16;

    static Optional<CrateSeries> start(ServerPlayer p,WorkshopTableBlockEntity table,Run run) {
        var archive=MaterialArchive.get(p.server);
        var known=archive.specimens.existing(archive.research(),run);
        if (known.isEmpty()) return Optional.empty();
        var crates=WorkCrates.around(p.serverLevel(),table.getBlockPos());
        for (var feed:crates) for (var tray:crates) {
            if (feed.mark()!=WorkMark.IN || tray.mark()!=WorkMark.OUT) continue;
            var job=new CrateSeries(feed,tray,known.get(),LIMIT);
            if (job.ready(p,table,run)) return Optional.of(job);
        }
        return Optional.empty();
    }
    private static boolean covers(ItemStack stock,ItemStack expected,int count) {
        return stock.getCount()>=count && ItemStack.isSameItemSameComponents(stock,expected);
    }
    private static int bucket(ItemStack s,int count) { return s.hasCraftingRemainingItem()?count:0; }
    private ItemStack returns(Run run) {
        int n=bucket(feed.getItem(0),run.n())+bucket(feed.getItem(1),run.m());
        return n==0?ItemStack.EMPTY:new ItemStack(Items.BUCKET,n);
    }
    ItemStack output(Run run) { return SpecimenBlock.stack(specimen,run.proposal().phase()); }
    boolean ready(ServerPlayer p,WorkshopTableBlockEntity table,Run run) {
        if (!table.acceptsLabRun() || remaining<1) return false;
        var level=p.serverLevel();
        var crates=WorkCrates.around(level,table.getBlockPos());
        if (!crates.contains(feed) || !crates.contains(tray) || feed.mark()!=WorkMark.IN || tray.mark()!=WorkMark.OUT
                || !level.mayInteract(p,feed.getBlockPos()) || !level.mayInteract(p,tray.getBlockPos())) return false;
        var source=WorkCrates.worker(feed);
        if (!covers(source.extractItem(0,run.n(),true),p.getMainHandItem(),run.n())
                || !covers(source.extractItem(1,run.m(),true),p.getOffhandItem(),run.m())) return false;
        var sink=WorkCrates.worker(tray);
        var buckets=returns(run);
        return sink.insertItem(0,output(run),true).isEmpty()
                && (buckets.isEmpty() || sink.insertItem(1,buckets,true).isEmpty());
    }
    /** The caller revalidates the ruling, stock and capacity immediately before paying the drive. */
    void transfer(Run run) {
        var buckets=returns(run);
        feed.removeItem(0,run.n());
        feed.removeItem(1,run.m());
        var sink=WorkCrates.worker(tray);
        sink.insertItem(0,output(run),false);
        if (!buckets.isEmpty()) sink.insertItem(1,buckets,false);
    }
    CrateSeries next() { return new CrateSeries(feed,tray,specimen,remaining-1); }
}
