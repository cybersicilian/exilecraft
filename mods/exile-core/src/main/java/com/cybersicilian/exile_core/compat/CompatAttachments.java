package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.EngineeringLedger;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.cif.TrapWater;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.core.UUIDUtil;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The compat package's own attachments, kept apart from {@code ExileAttachments} so merges stay small. */
public final class CompatAttachments {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    static final Codec<EngineeringLedger> LEDGER_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().fieldOf("machines").forGetter(l -> List.copyOf(l.machinesBuilt())),
            Codec.STRING.listOf().fieldOf("recipes").forGetter(l -> List.copyOf(l.recipesRun())),
            Codec.LONG.listOf().fieldOf("positions").forGetter(l -> List.copyOf(l.paidPositions()))
    ).apply(i, EngineeringLedger::of));

    /** A player's Engineering firsts: machines built, recipes first run, positions already paid. Kept through death. */
    public static final Supplier<AttachmentType<EngineeringLedger>> ENGINEERING = TYPES.register("engineering_ledger",
            () -> AttachmentType.builder(EngineeringLedger::new).serialize(LEDGER_CODEC).copyOnDeath().build());

    /** On a machine's block entity: the character who placed it ({@code Characters.id}), so its first runs pay them. */
    public static final Supplier<AttachmentType<UUID>> MACHINE_OWNER = TYPES.register("machine_owner",
            () -> AttachmentType.builder(() -> Util.NIL_UUID).serialize(UUIDUtil.CODEC).build());

    /** Per chunk: Fish Traps' nets not yet on a contraption, and the fish left for traps ({@code compat/cif}, #1062). */
    public static final Supplier<AttachmentType<TrapWater>> TRAP_WATER = TYPES.register("trap_water", TrapWater::type);

    private CompatAttachments() {}
}
