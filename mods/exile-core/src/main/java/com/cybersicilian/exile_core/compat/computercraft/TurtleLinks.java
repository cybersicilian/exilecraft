package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.lockpick.Locks;
import dan200.computercraft.shared.turtle.blocks.TurtleBlockEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

/** A compass names an enrollment, never a client-supplied chunk. The block and the server keep matching stamps. */
public final class TurtleLinks extends SavedData {
    private static final String KEY = "exile_turtle_link";
    private final Map<Integer, Link> links = new HashMap<>();

    record Link(UUID character, UUID stamp, GlobalPos source) {
        boolean matches(UUID owner, UUID token) { return character.equals(owner) && stamp.equals(token); }
    }

    private static TurtleLinks get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(TurtleLinks::new, TurtleLinks::load, null), "exile_core_turtle_links");
    }

    static boolean owns(ServerPlayer player, TurtleBlockEntity turtle) {
        var owner = turtle.getAccess().getOwningPlayer();
        return !turtle.isRemoved() && owner != null && player.getGameProfile().getId().equals(owner.getId());
    }

    static boolean access(ServerPlayer player, ServerLevel world, BlockPos pos) {
        return player.isAlive() && !player.isSpectator() && player.mayBuild() && world.isLoaded(pos)
                && !world.isOutsideBuildHeight(pos) && world.getWorldBorder().isWithinBounds(pos)
                && world.mayInteract(player, pos) && !Locks.keepsOut(world, pos, player);
    }

    private static boolean stamped(TurtleBlockEntity turtle, Link link) {
        var tag = turtle.getPersistentData();
        return tag.hasUUID(KEY) && tag.getUUID(KEY).equals(link.stamp);
    }

    public static boolean bound(ItemStack compass) {
        return compass.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().contains(KEY);
    }

    public static boolean available(ServerPlayer player, ItemStack compass, BlockPos pos, boolean erase, boolean apply) {
        if (!compass.is(Items.COMPASS) || compass.getCount() != 1) return false;
        var world = player.serverLevel();
        var state = compass.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var registry = get(world);
        if (erase) {
            if (!state.contains(KEY)) return false;
            if (apply) {
                var binding = state.getCompound(KEY);
                int id = binding.getInt("Id");
                Link link = registry.links.get(id);
                if (link != null && binding.contains("Id", Tag.TAG_INT) && binding.hasUUID("Token")
                        && link.matches(Characters.id(player), binding.getUUID("Token"))) {
                    registry.links.remove(id);
                    registry.setDirty();
                }
                CustomData.update(DataComponents.CUSTOM_DATA, compass, t -> t.remove(KEY));
            }
            return true;
        }
        if (!access(player, world, pos) || !player.mayUseItemAt(pos, Direction.UP, compass)) return false;
        if (!state.contains(KEY)) {
            if (!(world.getBlockEntity(pos) instanceof TurtleBlockEntity turtle) || !owns(player, turtle)
                    || turtle.getComputerID() < 0) return false;
            if (!apply) return true;
            int id = turtle.getComputerID();
            UUID token = UUID.randomUUID();
            registry.links.put(id, new Link(Characters.id(player), token, GlobalPos.of(world.dimension(), pos.immutable())));
            registry.setDirty();
            turtle.getPersistentData().putUUID(KEY, token);
            turtle.setChanged();
            var binding = new CompoundTag();
            binding.putInt("Id", id);
            binding.putUUID("Token", token);
            CustomData.update(DataComponents.CUSTOM_DATA, compass, t -> t.put(KEY, binding));
            return true;
        }
        var binding = state.getCompound(KEY);
        int id = binding.getInt("Id");
        Link link = registry.links.get(id);
        if (!binding.contains("Id", Tag.TAG_INT) || !binding.hasUUID("Token") || link == null
                || !link.matches(Characters.id(player), binding.getUUID("Token")) || !free(world, pos)) return false;
        if (!apply) return true;
        ServerLevel source = world.getServer().getLevel(link.source.dimension());
        BlockPos at = link.source.pos();
        if (source == null || source.isOutsideBuildHeight(at) || !source.getWorldBorder().isWithinBounds(at)) return false;
        // Explicit recall may load this one recorded source. Browsing, movement and view ticks never do.
        source.getChunkAt(at);
        if (!access(player, source, at) || !(source.getBlockEntity(at) instanceof TurtleBlockEntity turtle)
                || turtle.getComputerID() != id || !stamped(turtle, link) || !owns(player, turtle)
                || !free(world, pos) || registry.links.get(id) != link) return false;
        // CC transfers the original brain, upgrades, fuel, inventory and running computer together.
        return turtle.getAccess().teleportTo(world, pos);
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.isEmptyBlock(pos) && level.getBlockEntity(pos) == null
                && level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(pos), e -> !e.isSpectator()).isEmpty();
    }

    /** CC invokes transferStateFrom on the destination before removing the original block. */
    public static void moved(TurtleBlockEntity old, TurtleBlockEntity now) {
        if (!(old.getLevel() instanceof ServerLevel from) || !(now.getLevel() instanceof ServerLevel to)
                || !old.getPersistentData().hasUUID(KEY)) return;
        int id = now.getComputerID();
        var data = get(to);
        Link prior = data.links.get(id);
        if (prior == null || !stamped(old, prior) || !prior.source.equals(GlobalPos.of(from.dimension(), old.getBlockPos())))
            return;
        now.getPersistentData().putUUID(KEY, prior.stamp);
        now.setChanged();
        data.links.put(id, new Link(prior.character, prior.stamp, GlobalPos.of(to.dimension(), now.getBlockPos())));
        data.setDirty();
    }

    static TurtleLinks load(CompoundTag root, HolderLookup.Provider lookup) {
        TurtleLinks out = new TurtleLinks();
        for (var name : root.getAllKeys()) {
            var tag = root.getCompound(name);
            var key = ResourceLocation.tryParse(tag.getString("World"));
            if (key == null || !tag.hasUUID("Owner") || !tag.hasUUID("Token") || !tag.contains("At", Tag.TAG_LONG)) continue;
            try {
                int id = Integer.parseInt(name);
                if (id >= 0) out.links.put(id, new Link(tag.getUUID("Owner"), tag.getUUID("Token"),
                        GlobalPos.of(ResourceKey.create(Registries.DIMENSION, key), BlockPos.of(tag.getLong("At")))));
            } catch (NumberFormatException ignored) {
                // Ignore malformed enrollments, never look up a chunk from one.
            }
        }
        return out;
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider lookup) {
        links.forEach((id, link) -> {
            var data = new CompoundTag();
            data.putUUID("Owner", link.character);
            data.putUUID("Token", link.stamp);
            data.putString("World", link.source.dimension().location().toString());
            data.putLong("At", link.source.pos().asLong());
            root.put(id.toString(), data);
        });
        return root;
    }
}
