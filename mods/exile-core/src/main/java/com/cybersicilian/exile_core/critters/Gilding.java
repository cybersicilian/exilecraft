package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Comparator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Gilded critters (#457, Terraria's gold critters): now and then a critter in {@code #exile_core:gildable} spawns
 * gilded. It is named "Gilded <species>", which keeps it from despawning, travels with it into a jar or cage, and is
 * what Entity Texture Features reads on the client to draw it gold ({@code assets/<ns>/etf/random/entity/...}).
 */
public final class Gilding {
    public static final TagKey<EntityType<?>> GILDABLE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "gildable"));
    /** Set in the mob's persistent data, so code can ask without parsing names. */
    public static final String MARK = ExileCore.MODID + ":gilded";
    static final int COMMAND_REACH = 8;

    private static final ModConfigSpec.IntValue ONE_IN;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ONE_IN = b.comment("One natural spawn in this many of a #exile_core:gildable critter is gilded. 0: never.")
                .defineInRange("gilded_one_in", 400, 0, 1_000_000);
        SPEC = b.build();
    }

    private Gilding() {
    }

    public static void init(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_core-critters.toml");
        NeoForge.EVENT_BUS.addListener(Gilding::onSpawn);
        GiltBrushing.init();
        CritterNet.init(modBus);   // the butterfly net catches every critter
        FairySenses.init();   // a fed fairy lends its keeper a sense (#1176)
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(Commands.literal("exile")
                .then(Commands.literal("gild").requires(s -> s.hasPermission(2)).executes(ctx -> gildNearest(ctx.getSource())))));
    }

    public static boolean isGilded(Entity entity) {
        return entity.getPersistentData().getBoolean(MARK);
    }

    /** Gilds a mob: the mark, and the name the client's texture rule and the jar both keep. */
    public static void gild(Mob mob) {
        mob.getPersistentData().putBoolean(MARK, true);
        mob.setCustomName(Component.translatable("exile_core.gilded", mob.getType().getDescription()));
        mob.setPersistenceRequired();
    }

    private static void onSpawn(FinalizeSpawnEvent e) {
        MobSpawnType type = e.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION) return;
        Mob mob = e.getEntity();
        if (!mob.getType().is(GILDABLE) || mob.hasCustomName()) return;
        int oneIn = oneIn();
        if (oneIn > 0 && mob.getRandom().nextInt(oneIn) == 0) gild(mob);
    }

    private static int gildNearest(CommandSourceStack source) {
        AABB box = AABB.ofSize(source.getPosition(), COMMAND_REACH * 2, COMMAND_REACH * 2, COMMAND_REACH * 2);
        return source.getLevel().getEntitiesOfClass(Mob.class, box, m -> m.getType().is(GILDABLE) && !isGilded(m)).stream()
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(source.getPosition())))
                .map(m -> {
                    gild(m);
                    source.sendSuccess(() -> Component.translatable("exile_core.gilded.done", m.getDisplayName()), true);
                    return 1;
                })
                .orElseGet(() -> {
                    source.sendFailure(Component.translatable("exile_core.gilded.none", COMMAND_REACH));
                    return 0;
                });
    }

    static int oneIn() {
        try {
            return ONE_IN.get();
        } catch (IllegalStateException notLoaded) {
            return ONE_IN.getDefault();
        }
    }
}
