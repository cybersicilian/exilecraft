package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.Holders;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The capture substrate stays with the catch. A dressed jar keeps the exhibit's terrain on the jar. */
public final class Diorama {
    static final String GROUND = "exile_caught_over";
    private static final String FLOOR = "exile_terrarium_floor", VOICE = "exile_terrarium_voice";
    private Diorama() {}

    public static void habitat(LivingEntity animal, ItemStack catchItem) {
        var at = animal.blockPosition();
        for (int i=0; i<8 && animal.level().hasChunkAt(at); i++, at=at.below()) {
            var floor = animal.level().getBlockState(at);
            if (floor.isAir() || floor.hasBlockEntity() || floor.getBlock().asItem() == net.minecraft.world.item.Items.AIR) continue;
            String key = BuiltInRegistries.BLOCK.getKey(floor.getBlock()).toString();
            CustomData.update(DataComponents.CUSTOM_DATA,catchItem,t -> t.putString(GROUND,key));
            return;
        }
    }

    private static String resident(ItemStack item) {
        var net = item.get(CritterNet.NETTED.get());
        if (net != null) return net.entity().copyTag().getString("id");
        var key = BuiltInRegistries.ITEM.getKey(item.getItem());
        String bottle = "bottled_butterfly_";
        return key.getPath().startsWith(bottle) ? key.getNamespace()+":"+key.getPath().substring(bottle.length()) : "";
    }

    static boolean dress(ServerPlayer p, ItemFrame frame, ItemStack held) {
        if (!frame.getItem().is(Holders.CRITTER_JAR.get()) || !(held.getItem() instanceof BlockItem sample)
                || ((CuratedFrames.Mount)frame).exile$fixed()) return false;
        var jar = frame.getItem().copy();
        Block block = sample.getBlock();
        var terrain = block.defaultBlockState();
        if (terrain.hasBlockEntity()) return false;
        String floor = BuiltInRegistries.BLOCK.getKey(block).toString();
        var residents = HolderItem.lines(jar).lines();
        for (int i=0; i<Math.min(4,residents.size()); i++) {
            var line = residents.get(i);
            var item = line.item();
            String animal = resident(item);
            if (animal.isBlank()) continue;
            String ground = PerkAction.tag(item).getString(GROUND);
            boolean butterfly = PerkAction.name(item).startsWith("bottled_butterfly_");
            if (!(floor.equals(ground) || butterfly && (terrain.is(BlockTags.FLOWERS) || terrain.is(BlockTags.LEAVES)))) continue;
            if (floor.equals(PerkAction.tag(jar).getString(FLOOR)) && animal.equals(PerkAction.tag(jar).getString(VOICE))) return false;
            CustomData.update(DataComponents.CUSTOM_DATA,jar,t -> {
                t.putString(FLOOR,floor);
                t.putString(VOICE,animal);
            });
            frame.setItem(jar,false);
            com.cybersicilian.exile_core.house.ChunkStamps.mark(p.serverLevel(),frame.blockPosition());
            held.consume(1,p);
            call(frame);
            return true;
        }
        return false;
    }

    public static BlockState floor(ItemStack jar) {
        var data = jar.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);
        if (!data.contains(FLOOR)) return null;
        var id = ResourceLocation.tryParse(data.getUnsafe().getString(FLOOR));
        return id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).map(Block::defaultBlockState).orElse(null);
    }

    /** A habitat represents its subject only as long as the resident is still in the jar. */
    public static ResourceLocation subject(ItemStack jar) {
        if (!jar.is(Holders.CRITTER_JAR.get()) || floor(jar) == null) return null;
        String voice = PerkAction.tag(jar).getString(VOICE);
        var id = ResourceLocation.tryParse(voice);
        if (id == null || HolderItem.lines(jar).lines().stream().noneMatch(line -> resident(line.item()).equals(voice))) return null;
        return id;
    }

    static void call(ItemFrame frame) {
        if (!frame.level().hasNearbyAlivePlayer(frame.getX(),frame.getY(),frame.getZ(),12)) return;
        var id = subject(frame.getItem());
        if (id == null) return;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null || !(type.create(frame.level()) instanceof net.minecraft.world.entity.Mob mob)) return;
        mob.setPos(frame.position());
        var sound = ((com.cybersicilian.exile_core.mixin.CritterCall)mob).exile$call();
        if (sound == null) sound = BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(null);
        if (sound != null) frame.playSound(sound,0.35f,1f);
        else if (id.getNamespace().equals("butterflies")) frame.playSound(net.minecraft.sounds.SoundEvents.PARROT_FLY,0.15f,1.8f);
    }
}
