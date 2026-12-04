package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile.rules.LookAtRules;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.BitSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.WailaPlugin;

/**
 * The look-at panel reads what your character knows (Ian, 2026-12-03; docs/look-at-panel.md). Each look, the server
 * sends which lines of the table ({@link LookAtTable}) the looker reads, from their skills and Observation's bonus, or
 * every line in Creative and Spectator; the client ({@link LookAtMask}) shows an unread line as its icon, a ? and the
 * icon of the skill that would read it. The first look at each kind of block or creature trains Observation.
 * Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class LookAtJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "look_at");
    /** The first look at a kind: one row in {@code act_xp/niche.json} pays Observation. */
    static final ResourceLocation LOOK = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "look");
    /** Observation's bonus: the fraction off every level a line needs (skills/observation.json). */
    static final String EASE = "observation.skill_needed_read";
    /** The per-character list of kinds already looked at ({@link NicheMakes#firstTime}). */
    static final String LOOKS = "looks";
    /** Each looker's last kind, so a held look does not search the list every request. */
    private static final Map<UUID, String> LAST = new ConcurrentHashMap<>();
    private static volatile boolean checked;

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Reads.BLOCK, Block.class);
        registration.registerEntityDataProvider(Reads.ENTITY, Entity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(LookAtMask.ForBlock.INSTANCE, Block.class);
        registration.registerEntityComponent(LookAtMask.ForEntity.INSTANCE, Entity.class);
        registration.addBeforeRenderCallback(LookAtFit.INSTANCE);
        // The pack never names its mods to the player (Ian, 2026-12-04): Jade's mod-name line goes, whatever its config says.
        registration.addTooltipCollectedCallback((box, accessor) -> box.getTooltip().remove(JadeIds.CORE_MOD_NAME));
    }

    /** The table lines the looker reads, as bits by line index. */
    static BitSet known(ServerPlayer p) {
        LookAtRules rules = LookAtTable.rules();
        if (p.isCreative() || p.isSpectator()) return rules.everything();
        return rules.known(id -> Skill.byId(id).map(s -> ExileSkills.level(p, s)).orElse(0), ExileSkills.bonus(p, EASE));
    }

    /** Pays Observation the first time this character looks at {@code kind} ("block:minecraft:stone", "mob:..."). */
    static void looked(ServerPlayer p, String kind) {
        if (kind.equals(LAST.put(p.getUUID(), kind))) return;
        if (NicheMakes.firstTime(p, LOOKS, kind)) NicheActs.credit(p, LOOK, null, 0);
    }

    @Nullable
    static String kind(Accessor<?> a) {
        if (a instanceof BlockAccessor b) return "block:" + BuiltInRegistries.BLOCK.getKey(b.getBlock());
        if (a instanceof EntityAccessor e) return "mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
        return null;
    }

    /** The server's half: one per accessor kind, sharing the uid the client reads. */
    static final class Reads<A extends Accessor<?>> implements StreamServerDataProvider<A, byte[]> {
        static final Reads<BlockAccessor> BLOCK = new Reads<>();
        static final Reads<EntityAccessor> ENTITY = new Reads<>();

        private Reads() {}

        @Override
        @Nullable
        public byte[] streamData(A accessor) {
            if (!(accessor.getPlayer() instanceof ServerPlayer p) || p.level().isClientSide) return null;
            if (!checked) {
                checked = true;
                LookAtTable.checkSkills();
            }
            String kind = kind(accessor);
            if (kind != null) looked(p, kind);
            return known(p).toByteArray();
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, byte[]> streamCodec() { return ByteBufCodecs.BYTE_ARRAY.cast(); }

        @Override
        public ResourceLocation getUid() { return UID; }
    }
}
