package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.critters.SpecimenCase;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.house.HomeCollections;
import com.cybersicilian.exile_core.house.ChunkStamps;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.OddJobsWaveSixPerks.*;

/** A display belongs to the frame. A find's history stays on its piece when the display is taken down. */
public final class CuratedFrames {
    private static final String OWNER = "exile_pin_owner", EXHIBIT = "exile_exhibit", CARD = "exile_card";
    private static final String CLEAN = "exile_last_dusting";
    private static final FurnitureSpec TROPHY = new FurnitureSpec("exile_core:exhibit", "trophy", 1, "museum", 1);
    private CuratedFrames() {}

    public interface Mount {
        boolean exile$fixed();
        void exile$fix(boolean fixed);
    }

    private static boolean insect(ItemStack piece) {
        return SpecimenCase.held(piece).map(h -> !SpecimenCase.insectTaxa(h.entity()).isEmpty())
                .orElseGet(() -> is(piece, "(bottled_butterfly_.+|(?:.*_)?(bug|butterfly|beetle|moth|firefly|ladybug|dragonfly|grasshopper|cicada|cricket))"));
    }

    public static FurnitureSpec exhibit(ItemFrame frame) {
        return !frame.getItem().isEmpty() && frame.getPersistentData().getBoolean(EXHIBIT) ? TROPHY : null;
    }

    public static void placed(ServerPlayer player, ItemFrame frame) {
        if (!NicheActs.real(player) || frame.getItem().isEmpty()) return;
        var mount = (Mount)frame;
        if (mount.exile$fixed()) return;
        if (has(player,MUSEUM)) {
            frame.getPersistentData().putBoolean(EXHIBIT,true);
            ChunkStamps.mark(player.serverLevel(),frame.blockPosition());
        }
        if (has(player,PINNED) && insect(frame.getItem())) {
            frame.getPersistentData().putUUID(OWNER, Characters.id(player));
            mount.exile$fix(true);
        }
        if (has(player,"curating.dust")) clean(frame);
    }

    static boolean interact(ServerPlayer player, ItemFrame frame, ItemStack held) {
        if (!player.isSecondaryUseActive() || frame.getItem().isEmpty() || !allowed(player,frame.blockPosition())) return false;
        if (!held.isEmpty()) return has(player,DIORAMA) && Diorama.dress(player,frame,held);
        var data = frame.getPersistentData();
        if (data.hasUUID(OWNER)) {
            if (!Characters.id(player).equals(data.getUUID(OWNER))) return false;
            ((Mount)frame).exile$fix(false);
            data.remove(OWNER);
        } else {
            if (((Mount)frame).exile$fixed() || !(has(player,PINNED) && insect(frame.getItem())
                    || has(player,MUSEUM) && !data.getBoolean(EXHIBIT))) return false;
            placed(player,frame);
        }
        Cue.done(player.serverLevel(),frame.blockPosition());
        return true;
    }

    public static void cleared(ItemFrame frame) {
        var data = frame.getPersistentData();
        if (data.getBoolean(CARD)) {
            frame.setCustomName(null);
            frame.setCustomNameVisible(false);
            data.remove(CARD);
        }
        if (data.hasUUID(OWNER)) {
            ((Mount)frame).exile$fix(false);
            data.remove(OWNER);
        }
        if (data.getBoolean(EXHIBIT)) {
            data.remove(EXHIBIT);
            if (frame.level() instanceof ServerLevel level) ChunkStamps.mark(level,frame.blockPosition());
        }
    }

    static boolean card(PerkAction c) {
        var frame = (ItemFrame)c.target;
        if (!allowed(c.p,frame.blockPosition())) return false;
        String origin = CollectionBook.origin(c.p,frame.getItem());
        if (origin.isBlank() && c.h.has(DataComponents.CUSTOM_NAME)) origin = label(c.h);
        if (origin.isBlank()) return c.say("Write the origin on the paper first.");
        frame.setCustomName(Component.literal(label(frame.getItem()) + " · " + origin));
        frame.setCustomNameVisible(true);
        frame.getPersistentData().putBoolean(CARD,true);
        c.h.consume(1,c.p);
        return true;
    }

    private static void clean(ItemFrame frame) {
        ItemStack piece = frame.getItem().copy();
        CustomData.update(DataComponents.CUSTOM_DATA,piece,t -> t.putLong(CLEAN,frame.level().getGameTime()));
        frame.setItem(piece,false);
    }

    static boolean dust(PerkAction c) {
        var frame = (ItemFrame)c.target;
        if (frame.getItem().isEmpty() || !allowed(c.p,frame.blockPosition())) return false;
        clean(frame);
        String key=HomeCollections.displayKey(frame.getItem());
        var doubles=near(c.p,ItemFrame.class,12).stream()
                .filter(other -> other!=frame && c.p.hasLineOfSight(other) && key.equals(HomeCollections.displayKey(other.getItem())))
                .toList();
        doubles.stream().min(java.util.Comparator.comparingDouble(c.p::distanceToSqr))
                .ifPresent(other -> Cue.mark(c.p,other.blockPosition()));
        c.p.displayClientMessage(Component.literal(doubles.isEmpty() ? "✓ No matching frame in sight"
                : "×" + (1+doubles.size()) + " · Same exhibit"),true);
        Cue.motes(c.l,frame.position(),ParticleTypes.CLOUD,4,.1);
        return true;
    }

    public static void withdrawn(ItemStack piece) {
        if (piece.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(CLEAN))
            CustomData.update(DataComponents.CUSTOM_DATA,piece,t -> t.remove(CLEAN));
    }

    public static int light(ItemFrame frame, int light) {
        var data = frame.getItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);
        if (!data.contains(CLEAN)) return light;
        return displayLight(frame.level().getGameTime()-data.getUnsafe().getLong(CLEAN),light);
    }

    // One clean day in full colour. Dust gradually dulls the piece over the next four.
    static int displayLight(long age, int light) {
        int boost = Math.clamp(15 - Math.max(0,age-24000)/6000, 0, 15);
        return Math.clamp((light >> 20 & 15)+boost,0,15)<<20 | Math.clamp((light >> 4 & 15)+boost,0,15)<<4;
    }
}
