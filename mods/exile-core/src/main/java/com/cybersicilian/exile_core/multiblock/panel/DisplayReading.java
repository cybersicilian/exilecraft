package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile.rules.wiring.ChargeSignal;
import com.cybersicilian.exile_core.cue.Cue;
import static com.cybersicilian.exile_core.multiblock.panel.MachinePlates.Hardware.*;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Public front-of-house readings only. The receiving end has no host, coordinates, packet
 * targets, inventory handles or inspection text. Do not forward a whole plate or panel.
 */
public record DisplayReading(String title, MachinePanel.Era era, Operating operation, int progress,
                             int stock, List<Dial> dials, Drive drive) {
    /** The elapsed stroke can be reconstructed between samples only when the host
     * actually reported a clock. No inventory or inferred batch crosses the signal. */
    public record Drive(int readings, boolean moving, boolean reverse, int period, long began, boolean recovery) {
        public Drive(int readings, boolean moving, boolean reverse, int period, long began) {
            this(readings,moving,reverse,period,began,false);
        }
        public Drive {
            if ((readings & ~7) != 0 || period < 0 || began != BatchClock.UNKNOWN && began < 0)
                throw new IllegalArgumentException("display drive");
        }
        public boolean has(int channel) { return (readings & channel) != 0; }
        public static final Drive STILL = new Drive(0,false,false,0,BatchClock.UNKNOWN);
        CompoundTag save() {
            var t = new CompoundTag();
            t.putInt("parts",readings);
            if (moving) t.putBoolean("moving",true);
            if (recovery) t.putBoolean("recovery",true);
            if (reverse) t.putBoolean("reverse",true);
            if (period > 0) t.putInt("period",period);
            if (began != BatchClock.UNKNOWN) t.putLong("began",began);
            return t;
        }
        static Drive load(CompoundTag t) {
            return new Drive(t.getInt("parts"),t.getBoolean("moving"),t.getBoolean("reverse"),t.getInt("period"),
                    t.contains("began",Tag.TAG_LONG) ? t.getLong("began") : BatchClock.UNKNOWN,t.getBoolean("recovery"));
        }
    }

    public static final int MAX_DIALS = MachinePlates.MAX_GAUGES;

    public enum Operating {
        WORKING, STARVED, BLOCKED, HOT, IDLE, HOLD, METER;
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public boolean alert() { return this == BLOCKED || this == STARVED || this == HOT; }
    }

    public enum Page {
        AUTO, STATUS, FIRST, SECOND, THIRD, CYCLE, STOCK;
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public int index() { return this == FIRST ? 0 : this == SECOND ? 1 : this == THIRD ? 2 : -1; }
        public static Page parse(String id) {
            for (Page p : values()) if (p.id().equals(id)) return p;
            return AUTO;
        }
    }

    public record Dial(Cue.Gauge kind, float fill, String value, String unit, String label) {
        public Dial {
            if (kind == null || !Float.isFinite(fill) || fill < 0 || fill > 1 || value.length() > 96
                    || unit.length() > 160 || label.length() > 160) throw new IllegalArgumentException("dial");
        }
        static Dial of(MachinePanel.Gauge g) {
            return new Dial(g.kind(), g.share(), g.figure(), g.unit(), g.label());
        }
        CompoundTag save() {
            var t = new CompoundTag();
            t.putString("kind", kind.name());
            t.putFloat("fill", fill);
            t.putString("value", value);
            t.putString("unit", unit);
            t.putString("label", label);
            return t;
        }
        static Dial load(CompoundTag t) {
            if (!t.contains("fill", Tag.TAG_FLOAT) || !t.contains("value", Tag.TAG_STRING))
                throw new IllegalArgumentException("incomplete dial");
            return new Dial(Cue.Gauge.valueOf(t.getString("kind")), t.getFloat("fill"), t.getString("value"),
                    t.getString("unit"), t.getString("label"));
        }
    }

    public DisplayReading {
        dials = List.copyOf(dials);
        if (drive == null || (operation != Operating.WORKING && operation != Operating.IDLE && drive.moving()))
            throw new IllegalArgumentException("false operation");
        if (drive.recovery() && (!drive.has(CYCLE) || dials.size()!=1 || dials.getFirst().kind()!=Cue.Gauge.PROGRESS
                || !dials.getFirst().unit().isEmpty() || operation==Operating.METER))
            throw new IllegalArgumentException("invalid recovery reading");
        if (title.length() > 160 || era == null || operation == null || progress < 0 || progress > 255
                || stock < 0 || stock > 3 || dials.size() > MAX_DIALS || operation == Operating.METER && dials.size() != 1)
            throw new IllegalArgumentException("display reading");
    }

    public static DisplayReading from(String title, MachinePlates.Plate plate) {
        var kind = plate.glance().state();
        return from(title,plate,kind,kind == MachinePanel.Kind.WORKING,0,BatchClock.UNKNOWN);
    }

    static DisplayReading from(String title, MachinePlates.Plate plate, MachinePanel.Kind kind,
                               boolean moving, int period, long began) {
        var g = plate.glance();
        var state = plate.lever() == MachinePlates.Lever.HOLD ? Operating.HOLD : Operating.valueOf(kind.name());
        int seen = g.hardware().readings() | g.load() | (g.stroke() > 0 || period > 0 ? CYCLE : 0);
        boolean reverse = g.knob() == MachinePlates.Knob.DIRECTION && g.selector() == 1;
        // A hand stroke already supplies its recovery as its single progress
        // gauge. A speed gauge, bin fill or job total is never an alias, even
        // if its instantaneous percentage happens to match the stroke.
        boolean recovery=g.manual() && (seen&CYCLE)!=0 && plate.gauges().size()==1
                && plate.gauges().getFirst().kind()==Cue.Gauge.PROGRESS && plate.gauges().getFirst().unit().isEmpty();
        var drive = new Drive(seen, moving && (state == Operating.WORKING || state == Operating.IDLE),
                reverse,period,began < 0 ? BatchClock.UNKNOWN : began,recovery);
        return new DisplayReading(title.isEmpty() ? g.title() : title, plate.era(), state, g.stroke(), g.load(),
                plate.gauges().stream().limit(MAX_DIALS).map(Dial::of).toList(), drive);
    }

    public static DisplayReading meter(String title, MachinePanel.Era era, ChargeSignal charge) {
        if (charge.sources() < 1) throw new IllegalArgumentException("no meter");
        var d = new Dial(Cue.Gauge.FILL, (float) ((double) charge.joules()/charge.capacity()),
                charge.joules()+" / "+charge.capacity(), "exile_core.display.joules", "exile_core.display.stored");
        return new DisplayReading(title, era, Operating.METER, 0, 0, List.of(d), Drive.STILL);
    }

    public boolean supports(Page page) {
        if (page == Page.AUTO) return true;
        if (page.index() >= 0) return page.index() < dials.size();
        if (page == Page.CYCLE) return drive.has(CYCLE);
        if (page == Page.STOCK) return drive.has(IN | OUT);
        return operation != Operating.METER;
    }

    /** Stable hardware pages. A pinned missing gauge never silently becomes another page. */
    public Page page(Page requested, int station) {
        if (requested != Page.AUTO) return requested;
        if (operation == Operating.METER) return Page.FIRST;
        int total = 1 + dials.size() + (supports(Page.CYCLE) ? 1 : 0) + (supports(Page.STOCK) ? 1 : 0);
        int i = Math.floorMod(station, total);
        if (i == 0) return Page.STATUS;
        if (i <= dials.size()) return Page.values()[Page.FIRST.ordinal() + i - 1];
        return i == dials.size()+1 && supports(Page.CYCLE) ? Page.CYCLE : Page.STOCK;
    }

    public Page next(Page p) {
        var pages = Page.values();
        do { p = pages[(p.ordinal()+1)%pages.length]; } while (!supports(p));
        return p;
    }

    /** A comparator under the receiver polls the chosen dial, never the signal network.
     * On the status plate 15 is working, 10 is a fault, 5 is hold and 0 is idle.
     * Stock exposes one bit for the inlet and one for the outlet. */
    public int analog(Page p) {
        if (p == Page.AUTO || !supports(p)) return 0;
        if (p.index() >= 0) return scale(dials.get(p.index()).fill());
        if (p == Page.CYCLE) return scale(progress / 255.0);
        if (p == Page.STOCK) return stock * 5;
        return operation == Operating.WORKING ? 15 : operation.alert() ? 10 : operation == Operating.HOLD ? 5 : 0;
    }

    private static int scale(double v) { return v <= 0 ? 0 : 1 + (int) (v * 14); }

    CompoundTag save() {
        var t = new CompoundTag();
        t.putString("title", title);
        t.putString("era", era.name());
        t.putString("state", operation.name());
        t.putInt("progress", progress);
        t.putInt("stock", stock);
        t.put("drive",drive.save());
        var list = new ListTag();
        dials.forEach(d -> list.add(d.save()));
        t.put("dials", list);
        return t;
    }

    static DisplayReading load(CompoundTag t) {
        if (!t.contains("progress", Tag.TAG_INT) || !t.contains("stock", Tag.TAG_INT)
                || !t.contains("dials", Tag.TAG_LIST) || !t.contains("drive",Tag.TAG_COMPOUND)) throw new IllegalArgumentException("short display");
        var list = t.getList("dials", Tag.TAG_COMPOUND);
        if (list.size() > MAX_DIALS) throw new IllegalArgumentException("too many dials");
        return new DisplayReading(t.getString("title"), MachinePanel.Era.valueOf(t.getString("era")),
                Operating.valueOf(t.getString("state")), t.getInt("progress"), t.getInt("stock"),
                list.stream().map(x -> Dial.load((CompoundTag) x)).toList(), Drive.load(t.getCompound("drive")));
    }
}
