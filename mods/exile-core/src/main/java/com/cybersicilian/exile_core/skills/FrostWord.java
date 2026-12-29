package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

final class FrostWord {
    private static final String KEY = "exile_frost_glass";
    private FrostWord() {}
    static boolean cold(ServerLevel l, BlockPos b) {
        return RoomClimates.outdoor(l, b).tempC() <= 0;
    }
    static boolean write(PerkAction c) {
        String word = label(c.h).strip().split("\\s+")[0];
        if (word.isBlank() || word.codePointCount(0, word.length()) > 16)
            return false;
        var text = EntityType.TEXT_DISPLAY.create(c.l);
        if (text == null)
            return false;
        var old = c.l.getEntitiesOfClass(Display.TextDisplay.class, new AABB(c.b).inflate(.1),
                d -> d.getPersistentData().contains(KEY) && d.getPersistentData().getLong(KEY) == c.b.asLong());
        CompoundTag tag = text.saveWithoutId(new CompoundTag());
        tag.putString(
                "text", Component.Serializer.toJson(Component.literal(word).withColor(0xc9f4ff), c.l.registryAccess()));
        tag.putInt("background", 0);
        tag.putInt("line_width", 200);
        tag.putBoolean("shadow", true);
        var scale = new net.minecraft.nbt.ListTag();
        float size = Math.min(1.2f, 4.5f / word.length());
        for (int i = 0; i < 3; i++) scale.add(net.minecraft.nbt.FloatTag.valueOf(size));
        tag.getCompound("transformation").put("scale", scale);
        text.load(tag);
        text.getPersistentData().putLong(KEY, c.b.asLong());
        var dir = Vec3.atLowerCornerOf(c.face.getNormal());
        text.setPos(c.b.getCenter().add(dir.scale(.51)).add(0, -.1, 0));
        text.setYRot(c.face.toYRot());
        if (!c.l.addFreshEntity(text))
            return false;
        old.forEach(Display.TextDisplay::discard);
        return true;
    }
    static void init() {
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> {
            if (!(e.getEntity() instanceof Display.TextDisplay text) || !(text.level() instanceof ServerLevel l)
                    || text.tickCount % 100 != 0 || !text.getPersistentData().contains(KEY))
                return;
            var b = BlockPos.of(text.getPersistentData().getLong(KEY));
            if (l.hasChunkAt(b) && (!name(l.getBlockState(b)).contains("glass") || !cold(l, b)))
                text.discard();
        });
    }
}
