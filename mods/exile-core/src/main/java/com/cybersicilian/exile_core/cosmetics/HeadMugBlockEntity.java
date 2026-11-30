package com.cybersicilian.exile_core.cosmetics;

import com.cybersicilian.exile_core.keep.KeepsState;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a placed mug was made from: the head item and, for a player head, its profile. Both travel as the item's
 * components ({@link HeadMugs#HEAD}, {@code minecraft:profile}), so breaking, placing and pick-block keep them.
 */
@KeepsState.Exempt("The head travels as the item's own components, copied by the loot table; nothing else is saved.")
public final class HeadMugBlockEntity extends BlockEntity {
    private static final String HEAD_TAG = "head", PROFILE_TAG = "profile";
    @Nullable private Holder<Item> head;
    @Nullable private ResolvableProfile profile;

    public HeadMugBlockEntity(BlockPos pos, BlockState state) {
        super(HeadMugs.BLOCK_ENTITY.get(), pos, state);
    }

    @Nullable
    public Holder<Item> head() {
        return head;
    }

    @Nullable
    public ResolvableProfile profile() {
        return profile;
    }

    /** Fills in a profile that has only a name or id (from a command, say), as a placed player head does. */
    private void setProfile(@Nullable ResolvableProfile p) {
        profile = p;
        if (p != null && !p.isResolved()) {
            p.resolve().thenAcceptAsync(done -> {
                profile = done;
                setChanged();
            }, SkullBlockEntity.CHECKED_MAIN_THREAD_EXECUTOR);
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (head != null) tag.putString(HEAD_TAG, head.unwrapKey().orElseThrow().location().toString());
        if (profile != null) tag.put(PROFILE_TAG, ResolvableProfile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        head = tag.contains(HEAD_TAG)
                ? BuiltInRegistries.ITEM.getHolder(net.minecraft.resources.ResourceLocation.tryParse(tag.getString(HEAD_TAG)))
                        .<Holder<Item>>map(h -> h).orElse(null)
                : null;
        profile = tag.contains(PROFILE_TAG)
                ? ResolvableProfile.CODEC.parse(NbtOps.INSTANCE, tag.get(PROFILE_TAG)).result().orElse(null)
                : null;
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        head = input.get(HeadMugs.HEAD.get());
        setProfile(input.get(DataComponents.PROFILE));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(HeadMugs.HEAD.get(), head);
        components.set(DataComponents.PROFILE, profile);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(HEAD_TAG);
        tag.remove(PROFILE_TAG);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
}
