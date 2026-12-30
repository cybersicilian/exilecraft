package com.cybersicilian.exile_commons.law.fence;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** A served sentence earns one private commission. The fence pays the premium through its normal sale. */
public final class FenceJob {
    public static final String ID = "exile_commons:fence_job";
    public static final int BONUS = 4;
    private FenceJob() {}

    private static String key(ServerPlayer p) { return "exile_fence_job_" + Characters.id(p); }

    private static CompoundTag saved(ServerPlayer p) {
        var root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static void post(ServerPlayer p, UUID town) {
        if (!ExileSkills.has(p,"doing_time.connections") || Fences.fenceIn(p.serverLevel(),town).isEmpty()) return;
        var job = new CompoundTag();
        job.putUUID("town",town);
        saved(p).put(key(p),job);
    }

    public static boolean posted(ServerPlayer p, UUID town) {
        if (!ExileSkills.has(p,"doing_time.connections")) return false;
        var job = saved(p).getCompound(key(p));
        return job.hasUUID("town") && job.getUUID("town").equals(town)
                && Fences.fenceIn(p.serverLevel(),town).isPresent();
    }

    public static boolean taken(ServerPlayer p) { return saved(p).getCompound(key(p)).hasUUID("fence"); }

    public static boolean take(ServerPlayer p, UUID town) {
        if (!posted(p,town) || taken(p)) return false;
        var fence = Fences.fenceIn(p.serverLevel(),town);
        if (fence.isEmpty()) return false;
        saved(p).getCompound(key(p)).putUUID("fence",fence.get());
        return true;
    }

    static long price(ServerPlayer p, UUID town, UUID fence, long base, boolean sold) {
        if (base <= 0 || base > Long.MAX_VALUE-BONUS || !posted(p,town)) return base;
        var record = saved(p);
        var job = record.getCompound(key(p));
        if (!job.hasUUID("fence") || !job.getUUID("fence").equals(fence)
                || Fences.fenceIn(p.serverLevel(),town).filter(fence::equals).isEmpty()) return base;
        if (sold) record.remove(key(p));
        return base + BONUS;
    }
}
