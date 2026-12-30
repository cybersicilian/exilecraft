package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.client.PuppetRenderer;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Only transmit the wall and species. No summoned entity, saved display or per-frame traffic. */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public record ShadowPuppet(BlockPos wall, Direction face, ResourceLocation beast) implements CustomPacketPayload {
    private static final Type<ShadowPuppet> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "shadow_puppet"));
    private static final StreamCodec<FriendlyByteBuf, ShadowPuppet> CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeBlockPos(msg.wall);
                buf.writeEnum(msg.face);
                buf.writeResourceLocation(msg.beast);
            },
            buf -> new ShadowPuppet(buf.readBlockPos(), buf.readEnum(Direction.class), buf.readResourceLocation()));

    @Override public Type<ShadowPuppet> type() { return TYPE; }

    @SubscribeEvent
    public static void init(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> PuppetRenderer.show(msg)));
    }

    static boolean cast(PerkAction c) {
        if (!c.face.getAxis().isHorizontal() || !c.s.isFaceSturdy(c.l, c.b, c.face)) return false;
        String name = c.h.has(DataComponents.CUSTOM_NAME) ? PerkAction.label(c.h) : "wolf";
        String path = name.strip().toLowerCase(Locale.ROOT).replace(' ', '_');
        var key = ResourceLocation.tryParse(path);
        if (key == null) return false;
        var types = BuiltInRegistries.ENTITY_TYPE;
        if (!types.containsKey(key) && !path.contains(":"))
            key = types.keySet().stream().filter(id -> id.getPath().equals(path)).sorted().findFirst().orElse(key);
        var kind = types.getOptional(key);
        if (kind.isEmpty() || kind.get().getCategory() != MobCategory.CREATURE) return false;
        var center=c.b.getCenter().add(net.minecraft.world.phys.Vec3.atLowerCornerOf(c.face.getNormal()).scale(.6));
        for(var animal : PerkAction.near(c.p,net.minecraft.world.entity.animal.Animal.class,16))
            if(animal.getType()==kind.get() && FeatKit.wild(animal) && !animal.isLeashed())
                animal.getNavigation().moveTo(center.x,center.y,center.z,1.2);
        var msg = new ShadowPuppet(c.b.immutable(), c.face, key);
        for (var viewer : c.l.players())
            if (viewer.distanceToSqr(c.b.getCenter()) <= 32 * 32) ToClient.send(viewer, msg);
        return c.say(name);
    }
}
