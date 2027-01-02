package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.panel.BatchClock;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeTable;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a formed machine's body shows (#2547, docs/multiblock-look-and-panels.md § Part 1), kept on its master and sent
 * to every client near: the state it is in (one {@link MachinePanel.Kind}: idle, working, starved, blocked, hot), the
 * why-mark a stopped machine wears ({@link Why}, #2540), when it formed (the client plays the forming from it), the
 * upgrades that count as parts fitted to it (offsets from the controller) and its core grade (the act its cores lift
 * it to, #2404), which sets its trim. Drawn on the client by {@code form/client/FormedBodyRenderer}.
 *
 * <p>The server reads it from the machine's panel source ({@link #read}) as its plate is read, and the upgrades every
 * {@link #UPGRADE_TICKS}; a machine with no source stays idle unless its behaviour sets a state ({@link #set}).
 */
public final class FormedBody {
    /** How often the fitted upgrades are read again. */
    public static final int UPGRADE_TICKS = 100;
    /** How long forming (and unforming) plays, in ticks: about a second and a half. */
    public static final int FORM_TICKS = 30;

    /** Local offset in world axes. Sync mount geometry once, read the actual fitted block client-side. */
    public record Badge(BlockPos at, String role, String block, net.minecraft.core.Direction face) {}
    private List<Badge> badges = List.of();
    private Fittings.Profile profile;
    private StrokeTrack stroke = StrokeTrack.NONE;
    public StrokeTrack stroke() { return stroke; }
    public List<Badge> badges() { return badges; }

    private boolean geometry(FormedMasterBlockEntity master) {
        var current = Fittings.of(master);
        if (current == profile || master.knownLayout().isEmpty()) return false;
        profile = current;
        var next = new ArrayList<Badge>();
        for (var mount : current.mounts()) Fittings.site(master, mount).ifPresent(s ->
                next.add(new Badge(s.at().subtract(master.controllerPos()), mount.role(), mount.block().toString(), s.face())));
        if (badges.equals(next) && stroke.equals(current.stroke())) return false;
        stroke = current.stroke();
        badges = List.copyOf(next);
        return true;
    }

    private FormLook look = FormLook.NONE;
    private MachinePanel.Kind state = MachinePanel.Kind.IDLE;
    @Nullable private Why why;
    private long formedAt = Long.MIN_VALUE;
    private List<BlockPos> fitted = List.of();
    /** Server only: the last upgrade search ({@link #read}); null until the first. Not saved or sent. */
    @Nullable
    private UpgradeSearch.Result upgrades;
    private int grade;
    /** Client only: the forming's clank has sounded; the last tick the working loop played. */
    boolean settled;
    long lastLoop = Long.MIN_VALUE;

    public FormLook look() { return look; }

    public MachinePanel.Kind state() { return state; }

    /** The mark a stopped machine wears, or null when it works or idles. */
    @Nullable
    public Why why() { return why; }

    public long formedAt() { return formedAt; }

    public List<BlockPos> fitted() { return fitted; }

    /**
     * The upgrades against the frame as this body last read them (every {@link #UPGRADE_TICKS}), or null before the
     * first read. A behaviour that wants the upgrades' stats takes them from here, so one search serves the body
     * and the machine (#2614).
     */
    @Nullable
    public UpgradeSearch.Result upgrades() {
        return upgrades==null || attachedTo==null ? upgrades : RackBanks.apply(attachedTo,upgrades);
    }
    private FormedMasterBlockEntity attachedTo;

    public boolean moving(FormedMasterBlockEntity master, long now) {
        var data = master.data();
        if (data.getBoolean(HandProcess.MARKER))
            return state == MachinePanel.Kind.WORKING && data.getLong("stroke_ready") > now;
        return state == MachinePanel.Kind.WORKING || state == MachinePanel.Kind.IDLE && data.getLong("work_motion_until") > now;
    }

    public int grade() { return grade; }

    public boolean settled() { return settled; }

    public void settle() { settled = true; }

    /** True once per {@code every} ticks, for the client's working loop and hot smoke. */
    public boolean loopDue(long now, int every) {
        if (lastLoop != Long.MIN_VALUE && now - lastLoop < every) return false;
        lastLoop = now;
        return true;
    }

    /** The machine just formed at {@code now}: its look from the definition, its grade from its cores. */
    void formed(FormedMasterBlockEntity master, long now) {
        formedAt = now;
        settled = false;
        relook(master);
    }

    /** Copies the definition's look again (a reload may have changed it). True when it changed. */
    boolean relook(FormedMasterBlockEntity master) {
        FormLook now = FormTable.INSTANCE.look(master.definition());
        int g = grade(master);
        boolean changed = !now.equals(look) || g != grade;
        look = now;
        grade = g;
        return changed;
    }

    /** Sets the state and its mark; true when either changed. Behaviours with no panel source, and GameTests, call this. */
    public boolean set(MachinePanel.Kind kind, @Nullable Why mark) {
        Why m = kind == MachinePanel.Kind.WORKING || kind == MachinePanel.Kind.IDLE ? null : mark;
        if (kind == state && m == why) return false;
        state = kind;
        why = m;
        return true;
    }

    /** Settings can change mid-stroke. Refresh the pose before sending the change, without an upgrade search. */
    public boolean refreshState(FormedMasterBlockEntity master) {
        var source = MachinePanels.source(master).orElse(null);
        if (source == null) return false;
        var reading = source.state(master);
        if (reading == null) return false;
        boolean changed = set(reading.kind(), mark(reading));
        changed |= BatchClock.sync(master, source, reading.kind());
        changed |= ProcessFeed.observe(master.data(),master.level().getGameTime(),state==MachinePanel.Kind.WORKING);
        return changed;
    }

    /**
     * Reads the state from the machine's panel source, and with {@code upgrades} the upgrades that count; true when
     * anything a client draws changed. Server side.
     */
    boolean read(FormedMasterBlockEntity master, boolean upgrades) {
        boolean changed = refreshState(master);
        changed |= geometry(master);
        if (!upgrades) return changed;
        BlockPos c = master.controllerPos();
        List<BlockPos> now = new ArrayList<>();
        attachedTo = master;
        this.upgrades = MachinePanels.legacy(master); // the field the behaviours read; the parameter only says whether to
        for (UpgradeSearch.Found f : this.upgrades.found()) now.add(new BlockPos(f.pos().x() - c.getX(), f.pos().y() - c.getY(), f.pos().z() - c.getZ()));
        if (!now.equals(fitted)) {
            fitted = List.copyOf(now);
            changed = true;
        }
        return changed;
    }

    /** The mark a panel state stands for: a wanted thing is missing; starved is empty, blocked full, hot heat. */
    @Nullable
    static Why mark(MachinePanel.State s) {
        if (!s.wanted().isEmpty()) return Why.MISSING;
        return switch (s.kind()) {
            case STARVED -> Why.EMPTY;
            case BLOCKED -> Why.FULL;
            case HOT -> Why.HEAT;
            case WORKING, IDLE -> null;
        };
    }

    /** The act the machine's cores lift it to, from the blocks its frame was built of. */
    static int grade(FormedMasterBlockEntity master) {
        int act = MultiblockTable.INSTANCE.get(master.definition()).map(MultiblockDefinition::upgrades)
                .orElse(MultiblockDefinition.UpgradeSpec.DEFAULT).act();
        List<Integer> acts = new ArrayList<>();
        for (BlockState s : master.originals().values()) {
            OptionalInt a = UpgradeTable.INSTANCE.coreAct(s);
            if (a.isPresent()) acts.add(a.getAsInt());
        }
        return UpgradeSearch.grade(act, acts);
    }

    /** Each cell's own dust as the frame draws in or comes apart (server: everyone near sees it). */
    static void dust(net.minecraft.server.level.ServerLevel level, BlockPos controller, java.util.Map<BlockPos, BlockState> cells) {
        // Bound particle packets for multi-chunk frames.
        int stride = Math.max(1, (cells.size() + 95) / 96);
        int index = 0;
        for (var entry : cells.entrySet()) {
            if (index++ % stride != 0) continue;
            BlockPos offset = entry.getKey();
            BlockState state = entry.getValue();
            if (state.isAir()) continue;
            net.minecraft.world.phys.Vec3 c = net.minecraft.world.phys.Vec3.atCenterOf(controller.offset(offset));
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                    c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.05);
        }
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        if (!look.isEmpty()) t.put("look", look.save());
        if (stroke != StrokeTrack.NONE) t.putIntArray("stroke", stroke.keys());
        if (!badges.isEmpty()) {
            var mounts = new net.minecraft.nbt.ListTag();
            for (var badge : badges) {
                CompoundTag b = new CompoundTag();
                b.putLong("pos", badge.at().asLong());
                b.putString("role", badge.role());
                b.putString("block", badge.block());
                b.putString("face", badge.face().getSerializedName());
                mounts.add(b);
            }
            t.put("mounts", mounts);
        }
        t.putString("state", state.name());
        if (why != null) t.putString("why", why.name());
        t.putLong("formed_at", formedAt);
        long[] at = new long[fitted.size()];
        for (int i = 0; i < at.length; i++) at[i] = fitted.get(i).asLong();
        t.put("fitted", new LongArrayTag(at));
        t.putInt("grade", grade);
        return t;
    }

    void load(CompoundTag t) {
        var mounts = new ArrayList<Badge>();
        for (var element : t.getList("mounts", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var b = (CompoundTag) element;
            var face = net.minecraft.core.Direction.byName(b.getString("face"));
            if (face != null) mounts.add(new Badge(BlockPos.of(b.getLong("pos")), b.getString("role"), b.getString("block"), face));
        }
        badges = List.copyOf(mounts);
        stroke = StrokeTrack.of(t.getIntArray("stroke"));
        profile = null;
        look = t.contains("look") ? FormLook.load(t.getCompound("look")) : FormLook.NONE;
        state = parse(MachinePanel.Kind.class, t.getString("state"), MachinePanel.Kind.IDLE);
        why = parse(Why.class, t.getString("why"), null);
        long at = t.contains("formed_at") ? t.getLong("formed_at") : Long.MIN_VALUE;
        if (at != formedAt) settled = false;
        formedAt = at;
        List<BlockPos> f = new ArrayList<>();
        for (long l : t.getLongArray("fitted")) f.add(BlockPos.of(l));
        fitted = List.copyOf(f);
        grade = t.getInt("grade");
    }

    @Nullable
    private static <E extends Enum<E>> E parse(Class<E> type, String name, @Nullable E fallback) {
        if (name.isEmpty()) return fallback;
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }
}
