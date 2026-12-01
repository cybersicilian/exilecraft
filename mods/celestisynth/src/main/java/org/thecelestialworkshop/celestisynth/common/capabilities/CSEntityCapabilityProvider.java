package org.thecelestialworkshop.celestisynth.common.capabilities;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.thecelestialworkshop.celestisynth.Celestisynth;

import java.util.Optional;

/** Upstream's entity capability as a NeoForge data attachment; the static API keeps upstream's call sites. */
public final class CSEntityCapabilityProvider {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Celestisynth.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CSEntityCapability>> STATE = ATTACHMENT_TYPES.register("entity_state",
            () -> AttachmentType.serializable(holder -> new CSEntityCapability((LivingEntity) holder)).build());

    private CSEntityCapabilityProvider() {
    }

    public static @Nullable CSEntityCapability unwrap(LivingEntity entity) {
        return entity.getData(STATE);
    }

    /** The entity's state, created on first use (upstream's capability was on every living entity). */
    public static Optional<CSEntityCapability> get(LivingEntity entity) {
        return Optional.of(entity.getData(STATE));
    }

    /** The state only if something already set it: for per-tick readers, so untouched mobs carry no attachment. */
    public static Optional<CSEntityCapability> existing(LivingEntity entity) {
        return entity.getExistingData(STATE);
    }
}
