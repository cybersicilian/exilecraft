package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile_core.lockpick.LockRecord;
import com.cybersicilian.exile_core.lockpick.Locks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DoorBlock;

final class FieldVisits {
    private FieldVisits() {}

    static boolean watch(PerkAction c) {
        var door = Locks.key(c.l, c.b);
        if (RoomUses.occupants(c.l, door).isEmpty()) return false;
        FeatKit.pin(c.p, "case", door);
        c.data.putLong("watchSince", c.now);
        return c.buff("watchHome", 600);
    }

    static void observe(ServerPlayer p) {
        var door = FeatKit.pin(p, "case");
        var d = state(p);
        long elapsed = p.level().getGameTime() - d.getLong("watchSince");
        if (door == null || !p.blockPosition().closerThan(door, 16)
                || !(p.level().getBlockState(door).getBlock() instanceof DoorBlock)) {
            d.remove("watchHome");
            return;
        }
        if (elapsed < 100 || elapsed % 60 >= 20) return;
        var inside = RoomUses.occupants(p.serverLevel(), door);
        if (inside.isEmpty() || inside.get().stream().anyMatch(e -> e instanceof Player || e instanceof Mob m && town(m)))
            return;
        Cue.mark(p, door);
        tell(p, p, "∅");
        d.remove("watchHome");
    }

    static boolean knock(PerkAction c, boolean askingIn) {
        var door = Locks.key(c.l, c.b);
        var lock = Locks.at(c.l, door).orElse(null);
        if (lock != null && lock.player() || askingIn && (lock == null || !lock.nightly())) return false;
        sound(c.p, SoundEvents.WOODEN_DOOR_CLOSE, 1.4f);
        var inside = RoomUses.occupants(c.l, door);
        if (inside.isEmpty()) return false;
        for (var e : inside.get()) {
            if (!(e instanceof Mob resident) || !town(resident) || resident.isSleeping()) continue;
            if (askingIn) {
                if (!lock.owner().equals(resident.getUUID())) continue;
                var invitations = c.data.getCompound("invitations");
                invitations.putUUID(address(c.p, door), lock.owner());
                c.data.put("invitations", invitations);
                Cue.say(resident, Component.translatableWithFallback("exile_core.invitation", "Come in!"));
            } else {
                if (!ready(resident, "sample", 24000)) continue;
                var item = c.o.is(Items.BUCKET) ? Items.MILK_BUCKET : Items.SUGAR;
                if (item == Items.MILK_BUCKET) c.o.shrink(1);
                give(c.p, new ItemStack(item));
            }
            resident.getLookControl().setLookAt(c.p);
            return true;
        }
        return false;
    }

    private static String address(ServerPlayer p, BlockPos door) {
        return p.level().dimension().location() + "/" + door.asLong();
    }

    static boolean invited(ServerPlayer p, BlockPos at, LockRecord lock) {
        if (lock.player() || !lock.nightly() || !has(p, "vampire.invitation")
                || !(p.level().getBlockState(at).getBlock() instanceof DoorBlock)) return false;
        var invitations = state(p).getCompound("invitations");
        var key = address(p, Locks.key(p.level(), at));
        return invitations.hasUUID(key) && lock.owner().equals(invitations.getUUID(key));
    }
}
