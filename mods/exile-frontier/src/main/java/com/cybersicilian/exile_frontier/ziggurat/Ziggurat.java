package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile.rules.ziggurat.ZigguratRun;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.AABB;

/**
 * One ziggurat: where it stands, its seed, its run and its party, and the wards and reward chests of the floor in
 * play. Geometry is {@link ZigguratPlan}'s, placed at {@code (x, baseY, z)}: the centre column, on the plinth top.
 */
public final class Ziggurat {
    /** Blocks the plinth reaches below its top, and the apex shrine above the roof. */
    static final int PLINTH_DEPTH = 8, SHRINE_HEIGHT = 9;

    final int id;
    final int x;
    final int z;
    final long seed;
    /** The plinth top, fixed ({@code sited}) when raising begins so a restart rebuilds at the same height. */
    int baseY;
    boolean sited;
    boolean built;
    /** A collapsed ziggurat's blocks are all gone. */
    boolean razed;
    ZigguratRun run = new ZigguratRun();
    final Set<UUID> party = new HashSet<>();
    /** Game time the gate seals while the party gathers. */
    long sealAt;
    /** Which of the floor in play's trials are done, as {@code ZigguratTrials.bit}s. */
    int trialsDone;
    /** The theme of the floor in play, for its champion's name. */
    String theme = "";
    /** The wards of the floor in play: where each stands and what it does. */
    final List<WardSpot> wards = new ArrayList<>();
    /** Every reward chest placed so far, emptied if the ziggurat is abandoned. */
    final List<BlockPos> chests = new ArrayList<>();
    /** The lit Egress Stone's see-through window onto the foot, while one is open ({@link ZigguratEgressWindow}). */
    final List<UUID> egressWindow = new ArrayList<>();

    public record WardSpot(BlockPos pos, ZigguratPlan.Ward kind) {
    }

    Ziggurat(int id, int x, int z, long seed) {
        this.id = id;
        this.x = x;
        this.z = z;
        this.seed = seed;
    }

    public int id() {
        return id;
    }

    public ZigguratRun run() {
        return run;
    }

    public boolean built() {
        return built;
    }

    public Set<UUID> party() {
        return party;
    }

    /** A block relative to the centre column and the plinth top. */
    public BlockPos at(int dx, int dy, int dz) {
        return new BlockPos(x + dx, baseY + dy, z + dz);
    }

    /** Everything it occupies, plinth to shrine; protection and collapse cover this box. */
    public boolean contains(BlockPos p) {
        int h = ZigguratPlan.plinthHalf();
        int dy = p.getY() - baseY;
        return built && Math.abs(p.getX() - x) <= h && Math.abs(p.getZ() - z) <= h
                && dy >= -PLINTH_DEPTH && dy <= ZigguratPlan.roofY() + SHRINE_HEIGHT;
    }

    /**
     * Inside the walls, anywhere from the first floor up to the roof (rooms, stairs, slabs): where a party member
     * still counts as climbing. The plinth apron and the terraces outside are not.
     */
    public boolean within(BlockPos p) {
        int h = ZigguratPlan.interiorHalf(1);
        int dy = p.getY() - baseY;
        return built && Math.abs(p.getX() - x) <= h && Math.abs(p.getZ() - z) <= h && dy >= 0 && dy <= ZigguratPlan.roofY();
    }

    /** The floor whose room holds this position, or 0 when it is in no room (walls, terraces, outside). */
    public int roomFloor(BlockPos p) {
        if (!built) {
            return 0;
        }
        int floor = ZigguratPlan.floorAt(p.getY() - baseY);
        return floor > 0 && ZigguratPlan.inRoom(floor, p.getX() - x, p.getZ() - z) ? floor : 0;
    }

    /** The room of a floor, as a box. */
    public AABB room(int floor) {
        int h = ZigguratPlan.interiorHalf(floor);
        int y = baseY + ZigguratPlan.floorY(floor);
        return new AABB(x - h, y + 1, z - h, x + h + 1, y + ZigguratPlan.FLOOR_HEIGHT, z + h + 1);
    }

    /** The Egress Stone of a floor: its centre, on the slab. */
    public BlockPos egress(int floor) {
        return at(0, ZigguratPlan.floorY(floor) + 1, 0);
    }

    /** Where the reward chest of a floor appears: just south of its Egress Stone. */
    public BlockPos rewardSpot(int floor) {
        return at(0, ZigguratPlan.floorY(floor) + 1, 2);
    }

    /** The gate's air cells in floor 1's south wall: three wide, four high. */
    public List<BlockPos> gate() {
        List<BlockPos> out = new ArrayList<>();
        int inner = ZigguratPlan.interiorHalf(1), outer = ZigguratPlan.outerHalf(1);
        for (int dz = inner + 1; dz <= outer; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 1; dy <= 4; dy++) {
                    out.add(at(dx, dy, dz));
                }
            }
        }
        return out;
    }

    /** The seal cells over the stair up from a floor. */
    public List<BlockPos> stairSeal(int floor) {
        List<BlockPos> out = new ArrayList<>();
        for (ZigguratPlan.Step s : ZigguratPlan.stairOpening(floor)) {
            out.add(at(s.dx(), ZigguratPlan.floorY(floor) + s.rise(), s.dz()));
        }
        return out;
    }

    /** Where to stand on a floor when put back on it: beside its Egress Stone. */
    public BlockPos standOn(int floor) {
        return at(-2, ZigguratPlan.floorY(floor) + 1, 0);
    }

    /** The point outside the gate at the plinth's edge, where people are put out. */
    public BlockPos foot() {
        return at(0, 1, ZigguratPlan.plinthHalf() - 1);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putInt("x", x);
        t.putInt("z", z);
        t.putLong("seed", seed);
        t.putInt("base_y", baseY);
        t.putBoolean("sited", sited);
        t.putBoolean("built", built);
        t.putBoolean("razed", razed);
        t.putString("state", run.state().name());
        t.putInt("reached", run.reached());
        t.putInt("cleared", run.cleared());
        ListTag p = new ListTag();
        party.forEach(u -> p.add(NbtUtils.createUUID(u)));
        t.put("party", p);
        t.putLong("seal_at", sealAt);
        t.putString("theme", theme);
        t.putInt("trials_done", trialsDone);
        ListTag w = new ListTag();
        for (WardSpot s : wards) {
            CompoundTag e = new CompoundTag();
            e.putLong("pos", s.pos().asLong());
            e.putString("kind", s.kind().name());
            w.add(e);
        }
        t.put("wards", w);
        t.put("chests", new LongArrayTag(chests.stream().mapToLong(BlockPos::asLong).toArray()));
        ListTag window = new ListTag();
        egressWindow.forEach(u -> window.add(NbtUtils.createUUID(u)));
        t.put("egress_window", window);
        return t;
    }

    static Ziggurat load(CompoundTag t) {
        Ziggurat zg = new Ziggurat(t.getInt("id"), t.getInt("x"), t.getInt("z"), t.getLong("seed"));
        zg.baseY = t.getInt("base_y");
        zg.sited = t.getBoolean("sited");
        zg.built = t.getBoolean("built");
        zg.razed = t.getBoolean("razed");
        ZigguratRun.State state;
        try {
            state = ZigguratRun.State.valueOf(t.getString("state"));
        } catch (IllegalArgumentException e) {
            state = ZigguratRun.State.DORMANT;
        }
        zg.run = new ZigguratRun(state, t.getInt("reached"), t.getInt("cleared"));
        for (Tag u : t.getList("party", Tag.TAG_INT_ARRAY)) {
            zg.party.add(NbtUtils.loadUUID(u));
        }
        zg.sealAt = t.getLong("seal_at");
        zg.theme = t.getString("theme");
        zg.trialsDone = t.getInt("trials_done");
        for (Tag e : t.getList("wards", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) e;
            try {
                zg.wards.add(new WardSpot(BlockPos.of(c.getLong("pos")), ZigguratPlan.Ward.valueOf(c.getString("kind"))));
            } catch (IllegalArgumentException ignored) {
                // A ward kind this build doesn't know: it stands inert and still counts once broken.
            }
        }
        for (long l : t.getLongArray("chests")) {
            zg.chests.add(BlockPos.of(l));
        }
        for (Tag u : t.getList("egress_window", Tag.TAG_INT_ARRAY)) {
            zg.egressWindow.add(NbtUtils.loadUUID(u));
        }
        return zg;
    }
}
