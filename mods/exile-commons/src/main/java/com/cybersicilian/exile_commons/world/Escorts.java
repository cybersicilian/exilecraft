package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.work.Escort;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Townsfolk hired to lead someone to a place and walk home (#2764): a cavern town's Delve Guide walking you to the way
 * down, and anyone else a mod sends ahead of a player. The walk's states are {@link Escort}'s, one step a second: they
 * lead, wait when you fall behind, stop at the spot (or where they can get no closer), then walk home, saying each
 * plainly once, with how far it is. Like a hired hand ({@link HiredHands}) they are let off their town's leash while
 * on the job and put back on it after. Saved with the overworld; what the spot is called is a lang key, so the line
 * names it.
 */
public final class Escorts extends SavedData {
    static final String NAME = "exile_commons_escorts";
    private static final int EVERY = 20;
    /** A steady walk, so a player on foot keeps up. */
    private static final double SPEED = 0.6;
    /** Nearer than this the guide paths to the spot itself; farther, to a point on the way there. */
    private static final double NEAR = 24;
    private static final int STRIDE = 16, STRIDE_UP = 7, REPATH = 5;

    /** One walk: who hired it, the spot (in which layer), what the spot is called and how the walk stands. */
    public record Job(UUID employer, ResourceLocation dimension, BlockPos goal, String what, Escort.Walk walk) {
        Job with(Escort.Walk next) {
            return new Job(employer, dimension, goal, what, next);
        }

        /** Blocks across the ground from {@code at} to the spot. */
        public double across(Vec3 at) {
            return Math.hypot(goal.getX() + 0.5 - at.x, goal.getZ() + 0.5 - at.z);
        }

        /** How the walk stands, as the guide would put it: "Leading you to the burrow: 230 blocks to go." */
        public Component line(int blocks) {
            return Component.translatable("exile_commons.escort." + walk.state().name().toLowerCase(Locale.ROOT),
                    Component.translatable(what), blocks);
        }
    }

    /** Walks by the guide's entity id. */
    final Map<UUID, Job> jobs = new HashMap<>();

    public static Escorts get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Escorts::new, Escorts::load, null), NAME);
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % EVERY == 0) tick(e.getServer());
        });
    }

    /** {@code guide}'s walk now, if they are on one. */
    public static Optional<Job> of(MinecraftServer server, UUID guide) {
        return Optional.ofNullable(get(server).jobs.get(guide));
    }

    /**
     * Sends {@code guide} ahead of {@code employer} to {@code goal} in the guide's own layer, the spot called by the
     * lang key {@code what}. False when they are already walking someone or hired for the day.
     */
    public static boolean start(ServerPlayer employer, TownspersonEntity guide, BlockPos goal, String what) {
        MinecraftServer server = employer.getServer();
        Escorts all = get(server);
        if (all.jobs.containsKey(guide.getUUID()) || HiredHands.serving(server, guide.getUUID())) return false;
        double far = Math.hypot(goal.getX() + 0.5 - guide.getX(), goal.getZ() + 0.5 - guide.getZ());
        Job job = new Job(Characters.id(employer), guide.level().dimension().location(), goal, what, Escort.Walk.start(far));
        all.jobs.put(guide.getUUID(), job);
        all.setDirty();
        Cue.say(guide, job.line((int) Math.round(far)));
        return true;
    }

    /** {@code employer} sends their guide home before the spot; false when it isn't their walk. */
    public static boolean release(ServerPlayer employer, TownspersonEntity guide) {
        Escorts all = get(employer.getServer());
        Job job = all.jobs.get(guide.getUUID());
        if (job == null || !job.employer().equals(Characters.id(employer))) return false;
        all.jobs.remove(guide.getUUID());
        all.setDirty();
        HiredHands.goHome(guide);
        return true;
    }

    /** One step of every walk; public for the GameTests. */
    public static void tick(MinecraftServer server) {
        Escorts all = get(server);
        if (all.jobs.isEmpty()) return;
        Iterator<Map.Entry<UUID, Job>> it = all.jobs.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Job> e = it.next();
            Job job = e.getValue();
            TownspersonEntity guide = HiredHands.find(server, e.getKey());
            ServerPlayer boss = Characters.awake(server, job.employer());
            boolean here = guide != null && guide.level().dimension().location().equals(job.dimension());
            double toGoal = here ? job.across(guide.position()) : job.walk().best();
            double toBoss = here && boss != null && boss.level() == guide.level() ? boss.distanceTo(guide) : Double.POSITIVE_INFINITY;
            Escort.Walk next = Escort.step(job.walk(), toGoal, toBoss);
            Job now = job.with(next);
            if (next.state() == Escort.State.HOME) {
                it.remove();
            } else {
                e.setValue(now);
            }
            all.setDirty();
            if (guide == null) continue;
            if (next.state() != job.walk().state()) Cue.say(guide, now.line((int) Math.round(toGoal)));
            act(guide, boss, now);
        }
    }

    /** What the guide does this second in the walk's state. */
    private static void act(TownspersonEntity guide, ServerPlayer boss, Job job) {
        switch (job.walk().state()) {
            case HOME -> HiredHands.goHome(guide);
            case LEAD -> {
                guide.clearRestriction();
                guide.setTarget(null);
                // A fresh leg when the last is walked, and every few seconds in case the town's own goals took the path.
                if (!guide.getNavigation().isDone() && job.walk().steps() % REPATH != 0) return;
                Vec3 spot = Vec3.atBottomCenterOf(job.goal());
                Vec3 to = job.across(guide.position()) <= NEAR ? spot : LandRandomPos.getPosTowards(guide, STRIDE, STRIDE_UP, spot);
                if (to == null) to = spot;
                guide.getNavigation().moveTo(to.x, to.y, to.z, SPEED);
            }
            default -> {
                guide.clearRestriction();
                guide.getNavigation().stop();
                if (boss != null && boss.level() == guide.level()) guide.getLookControl().setLookAt(boss);
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        jobs.forEach((guide, j) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("employer", j.employer());
            t.putString("dim", j.dimension().toString());
            t.putLong("goal", j.goal().asLong());
            t.putString("what", j.what());
            Escort.Walk w = j.walk();
            t.putString("state", w.state().name());
            t.putInt("steps", w.steps());
            t.putInt("stuck", w.stuck());
            t.putDouble("best", w.best());
            t.putInt("away", w.away());
            all.put(guide.toString(), t);
        });
        tag.put("jobs", all);
        return tag;
    }

    private static Escorts load(CompoundTag tag, HolderLookup.Provider registries) {
        Escorts e = new Escorts();
        CompoundTag all = tag.getCompound("jobs");
        for (String key : all.getAllKeys()) {
            CompoundTag t = all.getCompound(key);
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
            Escort.State state;
            try {
                state = Escort.State.valueOf(t.getString("state"));
            } catch (IllegalArgumentException bad) {
                continue;
            }
            if (dim == null) continue;
            e.jobs.put(UUID.fromString(key), new Job(t.getUUID("employer"), dim, BlockPos.of(t.getLong("goal")),
                    t.getString("what"), new Escort.Walk(state, t.getInt("steps"), t.getInt("stuck"), t.getDouble("best"),
                    t.getInt("away"))));
        }
        return e;
    }
}
