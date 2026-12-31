package com.cybersicilian.exile_core.multiblock.panel;

import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Hardware.*;
import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks.Channel;
import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks.Result;
import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks.Status;
import com.cybersicilian.exile_core.multiblock.panel.DisplayReading.Page;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** A wall has shared wires and independent detents at each seat. Persist the two local choices only. */
public record DisplayView(int joins, int index, int count, Tuning tuning, Result link, int shared, Run run, int occupied) {
    /** A physical row stops at a corner, a gap or a different cable. Derived afresh
     * per sample. A disconnected display never remembers another bank's scale. */
    public record Run(int tile,int width,boolean ruler) {
        public Run(int tile,int width) { this(tile,width,true); }
        Run scale(boolean selected) { return new Run(tile,width,selected); }
        public Run {
            if(width<1 || width>DisplayWall.MAX_CELLS || tile<0 || tile>=width)
                throw new IllegalArgumentException("span");
        }
        public boolean start() { return tile==0; }
        public boolean end() { return tile==width-1; }
        public double part(double share) { return Math.clamp(share*width-tile,0,1); }
        private static Run minimal(int shared) {
            int left=(shared&PanelShape.LEFT)!=0?1:0;
            return new Run(left,left+1+((shared&PanelShape.RIGHT)!=0?1:0));
        }
    }
    public DisplayView(int joins,int index,int count,Tuning tuning,Result link,int shared) {
        this(joins,index,count,tuning,link,shared,Run.minimal(shared),0);
    }

    public DisplayView(int joins, int index, int count, Tuning tuning, Result link) {
        this(joins,index,count,tuning,link,joins & 15);
    }
    public boolean joinedTo(int edge) { return (shared & edge) != 0; }
    public static final DisplayView EMPTY = new DisplayView(0,0,1,Tuning.DEFAULT,Result.EMPTY);

    public record Tuning(Channel channel, Page page) {
        public static final Tuning DEFAULT = new Tuning(Channel.AUTO, Page.AUTO);

        public Tuning turn(boolean chooseWire, DisplayView view) {
            if (chooseWire) return new Tuning(channel.next(view.link.wires()), page);
            var reading = view.link.reading();
            if (reading == null) return page == Page.AUTO ? this : new Tuning(channel,Page.AUTO);
            // Start at the visible detent. Complete a lap at AUTO so the instrument
            // follows the wall again after a split or refit.
            var home = reading.page(Page.AUTO,view.index);
            if (!reading.supports(page)) return new Tuning(channel, Page.AUTO);
            var next = reading.next(page == Page.AUTO ? home : page);
            if (next == Page.AUTO) next = reading.next(Page.AUTO);
            return new Tuning(channel, next == home ? Page.AUTO : next);
        }
        public void save(CompoundTag t) {
            t.putString("channel",channel.id());
            t.putString("page",page.id());
        }
        public static Tuning load(CompoundTag t) {
            return new Tuning(Channel.parse(t.getString("channel")),Page.parse(t.getString("page")));
        }
    }

    public DisplayView {
        if ((occupied&~((1<<Page.values().length)-2))!=0 || run==null || count<run.width() || run.start()!=((shared&PanelShape.LEFT)==0)
                || run.end()!=((shared&PanelShape.RIGHT)==0) || (shared & ~(joins & 15)) != 0 || joins < 0 || joins > 255 || index < 0 || index >= count || count > DisplayWall.MAX_CELLS
                || count == 1 && joins != 0 || count > 1 && (joins & 15) == 0 || link == null || tuning == null)
            throw new IllegalArgumentException("seat");
    }

    public Page page() {
        return link.reading() == null ? tuning.page() : link.reading().page(tuning.page(),index);
    }

    public boolean presentElsewhere(Page key) { return (occupied & (1<<key.ordinal()))!=0; }
    public boolean leader() { return index==0; }

    /** The casing can adapt without reassigning the comparator under a panel.
     * A deliberate duplicate is preserved. An automatic duplicate presents the
     * local redstone output of the same measurement, never a different reading. */
    public enum Face { OFF, DIAL, OVERVIEW, CLOCK, STOCK, STATE, TAP }

    public Face face() {
        var r=link.reading();
        var selected=page();
        if(r==null || !r.supports(selected)) return Face.OFF;
        if(tuning.page()==Page.AUTO && presentElsewhere(selected)) return Face.TAP;
        if(selected.index()>=0) return Face.DIAL;
        if(selected==Page.STOCK) return Face.STOCK;
        if(selected==Page.CYCLE) return Face.CLOCK;
        boolean clock=r.drive().has(CYCLE) && !presentElsewhere(Page.CYCLE);
        boolean stock=r.drive().has(IN|OUT) && !presentElsewhere(Page.STOCK);
        if(clock && stock) return Face.OVERVIEW;
        if(clock) return Face.CLOCK;
        return stock ? Face.STOCK : Face.STATE;
    }

    public boolean scale() {
        return run.ruler() && link.reading()!=null && link.reading().drive().has(CYCLE);
    }

    public int analog() { return link.analog(page()); }

    /** Only this short-lived, whitelisted tag goes to a client tracking the receiver. */
    public CompoundTag update() {
        var t = new CompoundTag();
        tuning.save(t);
        t.putInt("join", joins);
        t.putInt("shared", shared);
        t.putInt("row",run.width());
        t.putInt("tile",run.tile());
        if (!run.ruler()) t.putBoolean("bypass",true);
        t.putInt("occupied",occupied);
        t.putInt("seat", index);
        t.putInt("count", count);
        t.putInt("wires", link.wires());
        t.putString("tuned", link.tuned().id());
        t.putString("link", link.status().name());
        if (link.reading() != null) t.put("reading", link.reading().save());
        return t;
    }

    public static DisplayView read(CompoundTag t) {
        if (t == null) return EMPTY;
        try {
            var status = Status.valueOf(t.getString("link"));
            if(!t.contains("tile",Tag.TAG_INT) || !t.contains("row",Tag.TAG_INT)
                    || !t.getString("channel").equals(Channel.parse(t.getString("channel")).id())
                    || !t.getString("tuned").equals(Channel.parse(t.getString("tuned")).id())
                    || !t.getString("page").equals(Page.parse(t.getString("page")).id())) return EMPTY;
            var value = status == Status.LIVE && t.contains("reading", Tag.TAG_COMPOUND)
                    ? DisplayReading.load(t.getCompound("reading")) : null;
            var link = new Result(status,Channel.parse(t.getString("tuned")),t.getInt("wires"),value);
            return new DisplayView(t.getInt("join"),t.getInt("seat"),t.getInt("count"),Tuning.load(t),link,t.getInt("shared"),
                    new Run(t.getInt("tile"),t.getInt("row"),!t.getBoolean("bypass")),t.getInt("occupied"));
        } catch (IllegalArgumentException malformed) {
            return EMPTY;
        }
    }

    /** Local coordinates in blocks relative to the centre of a face. A generous
     * finger target over the cable entry, plus sneak-use anywhere as a shortcut. */
    public boolean wireTarget(double right,double up,boolean crouched) {
        return DisplayKeys.wire(this,DisplayKeys.Point.local(right,up),crouched);
    }
}
