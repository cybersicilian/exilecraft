package com.cybersicilian.exile_core.skills;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block that remembers who set it down, so a perk of theirs can work on it while they are away (#2421): the placer's
 * id under a key of the block's own in the block entity's persistent data, and beside it the last answer read for each
 * perk while they were on. Turrets (Siegecraft's Ammo Chain) and breakers (Engineering's Fuse Box) use it.
 */
public final class PlacerPerk {
    private PlacerPerk() {}

    /** Records {@code p} as the one who set {@code be} down, under {@code key}. */
    public static void remember(BlockEntity be, ServerPlayer p, String key) {
        be.getPersistentData().putUUID(key, p.getUUID());
        be.setChanged();
    }

    /**
     * Whether the player recorded under {@code key} holds {@code perk}: read from them while they are on, and the
     * remembered answer while they are away. False for a block nobody was recorded on.
     */
    public static boolean has(ServerLevel level, BlockEntity be, String key, String perk) {
        CompoundTag d = be.getPersistentData();
        if (!d.hasUUID(key)) return false;
        UUID owner = d.getUUID(key);
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p == null) return d.getBoolean(perk);
        boolean has = ExileSkills.has(p, perk);
        if (d.getBoolean(perk) != has) {
            d.putBoolean(perk, has);
            be.setChanged();
        }
        return has;
    }
}
