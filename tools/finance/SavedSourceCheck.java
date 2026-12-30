package com.cybersicilian.exile_core.sim;

import com.cybersicilian.exile.rules.sim.AnnalWire;
import static com.cybersicilian.exile_core.sim.SimSetup.SavedSource.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** The real saved-data codec, using only constructed in-memory test records. */
public final class SavedSourceCheck {
    private static SimData read(CompoundTag tag) throws ReflectiveOperationException {
        var loader=SimData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);
        loader.setAccessible(true);
        return (SimData)loader.invoke(null,tag,null);
    }
    private static void check(CompoundTag tag,SimSetup.SavedSource expected) throws ReflectiveOperationException {
        var saved=read(tag);
        assert !saved.isDirty();
        assert SimSetup.SavedSource.of(saved)==expected;
        assert !saved.isDirty();
        var roundTrip=saved.save(new CompoundTag(),null);
        assert SimSetup.SavedSource.of(read(roundTrip))==expected;
    }
    public static void main(String[] args) throws ReflectiveOperationException {
        var blank=new CompoundTag();
        blank.putInt("taken",-1);
        check(blank,UNLINKED);
        var remote=blank.copy();
        remote.putString("token","synthetic-host");
        check(remote,HOSTED);
        var occupied=blank.copy();
        occupied.putString("home","synthetic-folder");
        check(occupied,HOSTED);
        var local=blank.copy();
        local.putString("token",AnnalWire.ID);
        check(local,ANNAL);
        System.out.println("PASS simulation NBT round trip, offline host, new world and local adapter");
        var old=blank.copy();
        old.putInt("taken",0);
        check(old,HOSTED);
        var pending=blank.copy();
        var messages=new ListTag();
        var message=new CompoundTag();
        message.putInt("turn",1);
        message.putByteArray("says",new byte[0]);
        messages.add(message);
        pending.put("owed",messages);
        check(pending,HOSTED);
        System.out.println("PASS legacy turn, incomplete identity and unacknowledged outbox stay non-local");
    }
}
