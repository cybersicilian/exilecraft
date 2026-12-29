package com.cybersicilian.exile_core.compat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;
import static org.objectweb.asm.Opcodes.*;

/** Share linkage, never the returned supplier, registered item, block or original lambda body. */
public final class RegistrySuppliers {
    private RegistrySuppliers() {}
    private static final int WIDTH = 96;
    private static final String FACTORY = "exile$registryFactory";
    private static final String CREATE = "exile$registryCreate";
    private static final String SUPPLIER = "Ljava/util/function/Supplier;";
    private static final String REG = "net/neoforged/neoforge/registries/Deferred";
    private static final String BSM = "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;";
    private static final Handle META = new Handle(H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory",
            "metafactory", BSM, false);

    // A null owner is a registration helper on the declaring class itself.
    private record Call(int opcode, String owner, String name, String returns) {
        boolean matches(String source, MethodInsnNode call) {
            return call.getOpcode() == opcode && call.itf == (opcode == INVOKEINTERFACE)
                    && call.owner.equals(owner == null ? source : owner) && call.name.equals(name)
                    && call.desc.equals("(Ljava/lang/String;" + SUPPLIER + ")L" + returns + ";");
        }
    }

    private record Target(String mod, String version, int count, String result, Call call) {
        Target(String mod, String version, int count, boolean items, Call call) {
            this(mod, version, count, items ? "Lnet/minecraft/world/item/Item;" : "Lnet/minecraft/world/level/block/Block;", call);
        }

        Target(String mod, String version, int count, boolean items) {
            this(mod, version, count, items, new Call(INVOKEVIRTUAL,
                    REG + (items ? "Register$Items" : "Register$Blocks"), "register", REG + (items ? "Item" : "Block")));
        }
    }

    private static final Call DIRECT = new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder");

    private static Map.Entry<String, Target> direct(String owner, String mod, String version, int count, String result) {
        return Map.entry(owner, new Target(mod, version, count, "L" + result + ";", DIRECT));
    }

    private static final Map<String, Target> TARGETS = Map.ofEntries(
            Map.entry("com/mcwbridges/kikoz/init/BlockInit", new Target("mcwbridges", "3.1.2", 145, false)),
            Map.entry("com/mcwbridges/kikoz/init/ItemInit", new Target("mcwbridges", "3.1.2", 146, true)),
            Map.entry("com/mcwdoors/kikoz/init/BlockInit", new Target("mcwdoors", "1.1.5", 245, false)),
            Map.entry("com/mcwdoors/kikoz/init/ItemInit", new Target("mcwdoors", "1.1.5", 257, true)),
            Map.entry("com/mcwfurnitures/kikoz/init/BlockInit", new Target("mcwfurnitures", "3.4.1", 652, false)),
            Map.entry("com/mcwfurnitures/kikoz/init/ItemInit", new Target("mcwfurnitures", "3.4.1", 654, true)),
            Map.entry("com/mcwholidays/kikoz/init/BlockInit", new Target("mcwholidays", "1.1.2", 334, false)),
            Map.entry("com/mcwholidays/kikoz/init/ItemInit", new Target("mcwholidays", "1.1.2", 335, true)),
            Map.entry("com/mcwlights/kikoz/init/BlockInit", new Target("mcwlights", "1.1.5", 140, false)),
            Map.entry("com/mcwlights/kikoz/init/ItemInit", new Target("mcwlights", "1.1.5", 140, true)),
            Map.entry("com/mcwfences/kikoz/init/BlockInit", new Target("mcwfences", "1.2.1", 180, false)),
            Map.entry("com/mcwfences/kikoz/init/ItemInit", new Target("mcwfences", "1.2.1", 180, true)),
            Map.entry("com/mcwpaths/kikoz/init/BlockInit", new Target("mcwpaths", "1.1.1", 315, false)),
            Map.entry("com/mcwpaths/kikoz/init/ItemInit", new Target("mcwpaths", "1.1.1", 315, true)),
            Map.entry("com/mcwstairs/kikoz/init/BlockInit", new Target("mcwstairs", "1.0.2", 224, false)),
            Map.entry("com/mcwstairs/kikoz/init/ItemInit", new Target("mcwstairs", "1.0.2", 224, true)),
            Map.entry("com/mcwwindows/kikoz/init/BlockInit", new Target("mcwwindows", "2.4.2", 310, false)),
            Map.entry("com/mcwwindows/kikoz/init/ItemInit", new Target("mcwwindows", "2.4.2", 315, true)),
            Map.entry("com/mcwroofs/kikoz/init/BlockInit", new Target("mcwroofs", "2.3.2", 605, false)),
            Map.entry("com/mcwroofs/kikoz/init/ItemInit", new Target("mcwroofs", "2.3.2", 607, true)),
            Map.entry("com/mcwtrpdoors/kikoz/init/BlockInit", new Target("mcwtrpdoors", "1.1.5", 179, false)),
            Map.entry("com/mcwtrpdoors/kikoz/init/ItemInit", new Target("mcwtrpdoors", "1.1.5", 191, true)),
            Map.entry("com/pam/pamhc2crops/setup/ItemRegistration", new Target("pamhc2crops", "1.0.9", 222, true)),
            Map.entry("com/pam/pamhc2foodcore/setup/Registration", new Target("pamhc2foodcore", "1.0.4", 202, true)),
            Map.entry("com/pam/pamhc2foodextended/setup/Registration", new Target("pamhc2foodextended", "1.0.0", 871, true)),
            Map.entry("com/pam/pamhc2trees/init/BlockRegistration", new Target("pamhc2trees", "1.0.9", 100, false)),
            Map.entry("com/pam/pamhc2trees/init/ItemRegistration", new Target("pamhc2trees", "1.0.9", 156, true)),
            Map.entry("com/aetherteam/aether/block/AetherBlocks", new Target("aether", "1.5.10", 70, false,
                    new Call(INVOKESTATIC, null, "register", REG + "Block"))),
            Map.entry("com/aetherteam/aether/item/AetherItems", new Target("aether", "1.5.10", 106, true)),
            Map.entry("com/github/alexmodguy/alexscaves/server/block/ACBlockRegistry", new Target("alexscaves", "1.1.3", 206, false,
                    new Call(INVOKESTATIC, null, "registerBlockAndItem", "java/util/function/Supplier"))),
            Map.entry("com/github/alexmodguy/alexscaves/server/item/ACItemRegistry", new Target("alexscaves", "1.1.3", 188, true,
                    new Call(INVOKEVIRTUAL, "com/github/alexmodguy/alexscaves/server/misc/ACDeferredRegister", "register", "java/util/function/Supplier"))),
            Map.entry("net/satisfy/alpinewhispers/core/registry/ObjectRegistry", new Target("alpinewhispers", "1.0.4", 66, false,
                    new Call(INVOKESTATIC, null, "registerWithItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("dev/obscuria/aquamirae/registry/AquamiraeItems", new Target("aquamirae", "7.2.13", 73, true,
                    new Call(INVOKESTATIC, null, "register", "dev/obscuria/fragmentum/api/registry/Deferred"))),
            Map.entry("net/satisfy/bakery/core/registry/ObjectRegistry", new Target("bakery", "2.1.12", 41, true,
                    new Call(INVOKESTATIC, null, "registerItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("net/satisfy/beachparty/core/registry/ObjectRegistry", new Target("beachparty", "2.1.5", 37, false,
                    new Call(INVOKESTATIC, null, "registerWithItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("systems/alexander/bellsandwhistles/block/ModBlocks", new Target("bellsandwhistles", "0.4.7-1.21.1", 36, false,
                    new Call(INVOKESTATIC, null, "registerBlock", REG + "Block"))),
            Map.entry("net/satisfy/bloomingnature/core/registry/ObjectRegistry", new Target("bloomingnature", "1.1.13", 207, false,
                    new Call(INVOKESTATIC, null, "registerWithItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("net/pixelbank/burnt_dt/block/ModBlocks", new Target("burnt_dt", "1.2.7", 852, false,
                    new Call(INVOKESTATIC, null, "registerBlock", REG + "Holder"))),
            Map.entry("net/satisfy/candlelight/core/registry/ObjectRegistry", new Target("candlelight", "2.1.16", 94, false,
                    new Call(INVOKESTATIC, null, "registerWithItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("com/nukateam/cgs/common/faundation/registry/items/CgsAttachments", new Target("cgs", "1.4.9", 29, true,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("com/accbdd/complicated_bees/registry/ItemsRegistration", new Target("complicated_bees", "1.21.1-3.6.2", 27, true,
                    new Call(INVOKESTATIC, null, "register", REG + "Item"))),
            Map.entry("alabaster/crabbersdelight/common/registry/CDModBlocks", new Target("crabbersdelight", "1.3.1", 33, false,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("alabaster/crabbersdelight/common/registry/CDModItems", new Target("crabbersdelight", "1.3.1", 112, true,
                    new Call(INVOKESTATIC, null, "registerWithTab", "java/util/function/Supplier"))),
            Map.entry("com/baisylia/culturaldelights/item/ModItems", new Target("culturaldelights", "0.19.8", 110, true)),
            Map.entry("com/kyanite/deeperdarker/content/DDBlocks", new Target("deeperdarker", "1.4.1", 58, false,
                    new Call(INVOKESTATIC, null, "register", REG + "Block"))),
            Map.entry("com/kyanite/deeperdarker/content/DDItems", new Target("deeperdarker", "1.4.1", 55, true)),
            Map.entry("dev/flomik/delightfulcreators/item/ModItems", new Target("delightfulcreators", "1.2.1", 49, true,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("com/morallenplay/dropthemeat/registry/ItemRegistry", new Target("dropthemeat", "1.7.2", 55, true)),
            Map.entry("net/mhaks/dustydecorations/block/ModBlocks", new Target("dustydecorations", "2.3.2", 369, false,
                    new Call(INVOKESTATIC, null, "registerBlock", "net/mhaks/dustydecorations/registration/RegistryObject"))),
            Map.entry("tech/alexnijjar/endermanoverhaul/common/registry/ModItems", new Target("endermanoverhaul", "2.0.3", 35, true,
                    new Call(INVOKEINTERFACE, "com/teamresourceful/resourcefullib/common/registry/ResourcefulRegistry", "register", "com/teamresourceful/resourcefullib/common/registry/RegistryEntry"))),
            Map.entry("ianm1647/expandeddelight/common/registry/EDBlocks", new Target("expandeddelight", "0.1.4", 36, false,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("ianm1647/expandeddelight/common/registry/EDItems", new Target("expandeddelight", "0.1.4", 94, true,
                    new Call(INVOKESTATIC, null, "registerWithTab", "java/util/function/Supplier"))),
            Map.entry("net/satisfy/farm_and_charm/core/registry/ObjectRegistry", new Target("farm_and_charm", "1.1.30", 73, true,
                    new Call(INVOKESTATIC, null, "registerItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("com/chenjdy/farmers_spell/init/ModItems", new Target("farmers_spell", "1.0.7.1-1.21.1", 73, true,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("vectorwing/farmersdelight/common/registry/ModBlocks", new Target("farmersdelight", "1.3.4", 130, false,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("vectorwing/farmersdelight/common/registry/ModItems", new Target("farmersdelight", "1.3.4", 184, true,
                    new Call(INVOKESTATIC, null, "registerWithTab", "java/util/function/Supplier"))),
            Map.entry("willatendo/fossilslegacy/server/item/FAItems", new Target("fossilslegacy", "1.4.9", 65, true,
                    new Call(INVOKEVIRTUAL, "willatendo/simplelibrary/server/registry/SimpleRegistry", "register", "willatendo/simplelibrary/server/registry/SimpleHolder"))),
            Map.entry("com/Polarice3/Goety/common/blocks/ModBlocks", new Target("goety", "3.2.3", 254, false,
                    new Call(INVOKESTATIC, null, "register", REG + "Holder"))),
            Map.entry("com/Polarice3/Goety/common/items/ModItems", new Target("goety", "3.2.3", 227, true,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("com/Vivideru/Goety/common/items/VivideruItems", new Target("goety", "3.2.3", 30, true,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("net/v_black_cat/goetydelight/init/ModItems", new Target("goetydelight", "1.5.0-1.21.1-20260911_alpha-7", 118, true)),
            Map.entry("earth/terrarium/handcrafted/common/registry/ModBlocks", new Target("handcrafted", "4.0.3", 267, false,
                    new Call(INVOKEINTERFACE, "com/teamresourceful/resourcefullib/common/registry/ResourcefulRegistry", "register", "com/teamresourceful/resourcefullib/common/registry/RegistryEntry"))),
            Map.entry("earth/terrarium/handcrafted/common/registry/ModItems", new Target("handcrafted", "4.0.3", 285, true,
                    new Call(INVOKEINTERFACE, "com/teamresourceful/resourcefullib/common/registry/ResourcefulRegistry", "register", "com/teamresourceful/resourcefullib/common/registry/RegistryEntry"))),
            Map.entry("net/satisfy/hearth_and_timber/core/registry/ObjectRegistry", new Target("hearth_and_timber", "1.0.5", 172, false,
                    new Call(INVOKESTATIC, null, "registerWithItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("com/iafenvoy/iceandfire/registry/IafBlocks", new Target("iceandfire", "2.2.2", 44, false,
                    new Call(INVOKESTATIC, null, "register", REG + "Block"))),
            Map.entry("com/iafenvoy/iceandfire/registry/IafItems", new Target("iceandfire", "2.2.2", 88, true,
                    new Call(INVOKESTATIC, null, "registerItem", REG + "Item"))),
            Map.entry("com/github/ysbbbbbb/kaleidoscopecookery/init/ModItems", new Target("kaleidoscope_cookery", "1.7.0-neoforge+mc1.21.1", 147, true)),
            Map.entry("net/miauczel/legendary_monsters/block/ModBlocks", new Target("legendary_monsters", "1.21.1", 46, false,
                    new Call(INVOKESTATIC, null, "registerBlock", "java/util/function/Supplier"))),
            Map.entry("net/miauczel/legendary_monsters/item/ModItems", new Target("legendary_monsters", "1.21.1", 132, true)),
            Map.entry("net/satisfy/lilis_pottery/core/registry/ObjectRegistry", new Target("lilis_pottery", "1.0.3", 93, false,
                    new Call(INVOKESTATIC, null, "registerWithItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("net/satisfy/meadow/core/registry/ObjectRegistry", new Target("meadow", "1.4.11", 139, false,
                    new Call(INVOKESTATIC, null, "registerWithItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("com/blakebr0/mysticalagradditions/init/ModItems", new Target("mysticalagradditions", "8.0.15", 31, true,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("com/blakebr0/mysticalagriculture/init/ModBlocks", new Target("mysticalagriculture", "8.0.29", 57, false,
                    new Call(INVOKESTATIC, null, "register", REG + "Holder"))),
            Map.entry("com/blakebr0/mysticalagriculture/init/ModItems", new Target("mysticalagriculture", "8.0.29", 102, true,
                    new Call(INVOKESTATIC, null, "registerGear", REG + "Holder"))),
            Map.entry("com/crispytwig/naturalist/registry/NaturalistRegistry", new Target("naturalist", "2.0.7", 36, true,
                    new Call(INVOKEVIRTUAL, "com/crispytwig/naturalist/platform/registry/DeferredRegister", "register", "com/crispytwig/naturalist/platform/registry/DeferredHolder"))),
            Map.entry("nuclearscience/registers/NuclearScienceItems", new Target("nuclearscience", "0.9.4", 40, true,
                    new Call(INVOKEVIRTUAL, REG + "Register", "register", REG + "Holder"))),
            Map.entry("com/scouter/oceansdelight/items/ODItems", new Target("oceansdelight", "1.0.4", 24, true)),
            Map.entry("com/phantomwing/rusticdelight/block/ModBlocks", new Target("rusticdelight", "1.7.1", 55, false)),
            Map.entry("org/hiedacamellia/seeddelight/registry/ItemRegistry", new Target("seeddelight", "0.1", 40, true,
                    new Call(INVOKESTATIC, null, "registerWithTab", REG + "Item"))),
            Map.entry("com/ninni/spawn/registry/SpawnBlocks", new Target("spawn", "4.0.8-1.21.1", 163, false)),
            Map.entry("com/ninni/spawn/registry/SpawnItems", new Target("spawn", "4.0.8-1.21.1", 238, true,
                    new Call(INVOKESTATIC, null, "register", REG + "Holder"))),
            Map.entry("com/ninni/species/registry/SpeciesBlocks", new Target("species", "4.1", 48, false)),
            Map.entry("com/ninni/species/registry/SpeciesItems", new Target("species", "4.1", 90, true)),
            Map.entry("show/tatd/mod/init/ModBlocks", new Target("trailandtales_delight", "2.40", 52, false)),
            Map.entry("show/tatd/mod/init/ModItems", new Target("trailandtales_delight", "2.40", 94, true)),
            Map.entry("twilightforest/init/TFBlocks", new Target("twilightforest", "4.8.3345", 209, false,
                    new Call(INVOKESTATIC, null, "register", REG + "Block"))),
            Map.entry("twilightforest/init/TFItems", new Target("twilightforest", "4.8.3345", 204, true)),
            Map.entry("quek/undergarden/registry/UGBlocks", new Target("undergarden", "0.9.6", 103, false,
                    new Call(INVOKESTATIC, null, "register", REG + "Block"))),
            Map.entry("quek/undergarden/registry/UGItems", new Target("undergarden", "0.9.6", 99, true)),
            Map.entry("net/satisfy/vinery/core/registry/ObjectRegistry", new Target("vinery", "1.5.6", 86, false,
                    new Call(INVOKESTATIC, null, "registerWithItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("net/satisfy/wildernature/core/registry/ObjectRegistry", new Target("wildernature", "1.1.9", 46, true,
                    new Call(INVOKESTATIC, null, "registerItem", "dev/architectury/registry/registries/RegistrySupplier"))),
            Map.entry("net/satisfy/wok_and_bowl/core/registry/ObjectRegistry", new Target("wok_and_bowl", "1.0.1", 33, true,
                    new Call(INVOKESTATIC, null, "registerItem", "dev/architectury/registry/registries/RegistrySupplier"))),
        // Literal keys on NeoForge DeferredRegister.register(String, Supplier).
        direct("com/Imphuls3/createcafe/core/registry/ItemRegistry", "createcafe", "1.4.3", 21, "net/minecraft/world/item/Item"),
        direct("com/Polarice3/Goety/client/particles/ModParticleTypes", "goety", "3.2.3", 110, "net/minecraft/core/particles/SimpleParticleType"),
        direct("com/Polarice3/Goety/common/blocks/entities/ModBlockEntities", "goety", "3.2.3", 64, "net/minecraft/world/level/block/entity/BlockEntityType"),
        direct("com/Polarice3/Goety/common/effects/GoetyEffects", "goety", "3.2.3", 69, "net/minecraft/world/effect/MobEffect"),
        direct("com/Polarice3/Goety/init/ModAttributes", "goety", "3.2.3", 27, "net/minecraft/world/entity/ai/attributes/Attribute"),
        direct("com/Polarice3/Goety/init/ModPaintings", "goety", "3.2.3", 28, "net/minecraft/world/entity/decoration/PaintingVariant"),
        direct("com/accbdd/complicated_bees/registry/BlockEntitiesRegistration", "complicated_bees", "1.21.1-3.6.2", 40, "net/minecraft/world/level/block/entity/BlockEntityType"),
        direct("com/accbdd/complicated_bees/registry/MenuRegistration", "complicated_bees", "1.21.1-3.6.2", 17, "net/minecraft/world/inventory/MenuType"),
        direct("com/aetherteam/aether/entity/AetherEntityTypes", "aether", "1.5.10", 38, "net/minecraft/world/entity/EntityType"),
        direct("com/bobmowzie/mowziesmobs/server/entity/EntityHandler", "mowziesmobs", "1.8.2", 41, "net/minecraft/world/entity/EntityType"),
        direct("com/brandon3055/draconicevolution/handlers/DESounds", "draconicevolution", "3.1.4.633", 27, "net/minecraft/sounds/SoundEvent"),
        direct("com/brandon3055/draconicevolution/init/DEContent", "draconicevolution", "3.1.4.633", 31, "net/minecraft/world/level/block/entity/BlockEntityType"),
        direct("com/brandon3055/draconicevolution/init/ItemData", "draconicevolution", "3.1.4.633", 42, "net/minecraft/core/component/DataComponentType"),
        direct("com/breakinblocks/neovitae/common/entity/NVEntities", "neovitae", "1.1.54", 22, "net/minecraft/world/entity/EntityType"),
        direct("com/breakinblocks/neovitae/common/menu/NVMenus", "neovitae", "1.1.54", 16, "net/minecraft/world/inventory/MenuType"),
        direct("com/breakinblocks/neovitae/common/recipe/NVRecipes", "neovitae", "1.1.54", 25, "net/minecraft/world/item/crafting/RecipeSerializer"),
        direct("com/crist/celestech/registro/ModBlockEntities", "celestech", "0.601.2", 34, "net/minecraft/world/level/block/entity/BlockEntityType"),
        direct("com/crist/celestech/registro/ModMenus", "celestech", "0.601.2", 33, "net/minecraft/world/inventory/MenuType"),
        direct("com/github/alexmodguy/alexscaves/client/particle/ACParticleRegistry", "alexscaves", "1.1.3", 94, "net/minecraft/core/particles/SimpleParticleType"),
        direct("com/github/alexmodguy/alexscaves/server/block/blockentity/ACBlockEntityRegistry", "alexscaves", "1.1.3", 20, "net/minecraft/world/level/block/entity/BlockEntityType"),
        direct("com/github/alexmodguy/alexscaves/server/entity/ACEntityRegistry", "alexscaves", "1.1.3", 83, "net/minecraft/world/entity/EntityType"),
        direct("com/github/alexmodguy/alexscaves/server/level/feature/ACFeatureRegistry", "alexscaves", "1.1.3", 50, "net/minecraft/world/level/levelgen/feature/Feature"),
        direct("com/github/alexmodguy/alexscaves/server/level/structure/piece/ACStructurePieceRegistry", "alexscaves", "1.1.3", 15, "net/minecraft/world/level/levelgen/structure/pieces/StructurePieceType"),
        direct("com/github/alexthe666/alexsmobs/client/particle/AMParticleRegistry", "alexsmobs", "2.3.0", 22, "net/minecraft/core/particles/SimpleParticleType"),
        direct("com/github/alexthe666/alexsmobs/effect/AMEffectRegistry", "alexsmobs", "2.3.0", 19, "net/minecraft/world/effect/MobEffect"),
        direct("com/github/alexthe666/alexsmobs/entity/AMEntityRegistry", "alexsmobs", "2.3.0", 116, "net/minecraft/world/entity/EntityType"),
        direct("com/github/ysbbbbbb/kaleidoscopecookery/init/ModBlocks", "kaleidoscope_cookery", "1.7.0-neoforge+mc1.21.1", 18, "net/minecraft/world/level/block/entity/BlockEntityType"),
        direct("com/hollingsworth/arsnouveau/setup/registry/DataComponentRegistry", "ars_nouveau", "5.13.5", 22, "net/minecraft/core/component/DataComponentType"),
        direct("com/leclowndu93150/particular/NeoForgeParticles", "particular", "1.6.1", 45, "net/minecraft/core/particles/SimpleParticleType"),
        direct("com/ninni/spawn/registry/SpawnFeatures", "spawn", "4.0.8-1.21.1", 23, "net/minecraft/world/level/levelgen/feature/Feature"),
        direct("com/ninni/species/registry/SpeciesEntities", "species", "4.1", 30, "net/minecraft/world/entity/EntityType"),
        direct("com/ninni/species/registry/SpeciesParticles", "species", "4.1", 37, "net/minecraft/core/particles/SimpleParticleType"),
        direct("com/pam/pamhc2trees/worldgen/ConfiguredFeatures", "pamhc2trees", "1.0.9", 50, "net/minecraft/world/level/levelgen/feature/foliageplacers/FoliagePlacerType"),
        direct("committee/nova/mods/avaritia/init/registry/ModEntities", "avaritia", "1.4.5", 16, "net/minecraft/world/entity/EntityType"),
        direct("de/nightstudio/light_bulb_addon_create_crafts_and__addions/registry/ModBlockEntities", "light_bulb_addon_create_crafts_and__addions", "1.21.1_1.0.10", 20, "net/minecraft/world/level/block/entity/BlockEntityType"),
        direct("de/nightstudio/light_bulb_addon_create_crafts_and__addions/registry/ModItems", "light_bulb_addon_create_crafts_and__addions", "1.21.1_1.0.10", 37, "net/minecraft/world/item/BlockItem"),
        direct("dev/flomik/delightfulcreators/block/ModBlocks", "delightfulcreators", "1.2.1", 19, "net/minecraft/world/level/block/LiquidBlock"),
        direct("dev/flomik/delightfulcreators/fluid/ModFluids", "delightfulcreators", "1.2.1", 38, "net/minecraft/world/level/material/FlowingFluid"),
        direct("dev/flomik/delightfulcreators/fluid/ModFluidsTypes", "delightfulcreators", "1.2.1", 19, "net/neoforged/neoforge/fluids/FluidType"),
        direct("io/redspace/ironsspellbooks/registries/FluidRegistry", "irons_spellbooks", "1.21.1-3.16.4", 16, "net/neoforged/neoforge/fluids/FluidType"),
        direct("io/redspace/ironsspellbooks/registries/MobEffectRegistry", "irons_spellbooks", "1.21.1-3.16.4", 30, "net/minecraft/world/effect/MobEffect"),
        direct("io/redspace/ironsspellbooks/registries/ParticleRegistry", "irons_spellbooks", "1.21.1-3.16.4", 21, "net/minecraft/core/particles/SimpleParticleType"),
        direct("net/miauczel/legendary_monsters/entity/ModEntities", "legendary_monsters", "1.21.1", 57, "net/minecraft/world/entity/EntityType"),
        direct("net/p3pp3rf1y/sophisticatedcore/init/ModCoreDataComponents", "sophisticatedcore", "1.5.43", 58, "net/minecraft/core/component/DataComponentType"),
        direct("quek/undergarden/registry/UGEntityTypes", "undergarden", "0.9.6", 33, "net/minecraft/world/entity/EntityType"),
        direct("quek/undergarden/registry/UGParticleTypes", "undergarden", "0.9.6", 22, "net/minecraft/core/particles/SimpleParticleType"),
        direct("twilightforest/init/TFBlockEntities", "twilightforest", "4.8.3345", 34, "net/minecraft/world/level/block/entity/BlockEntityType"),
        direct("twilightforest/init/TFDataAttachments", "twilightforest", "4.8.3345", 29, "net/neoforged/neoforge/attachment/AttachmentType"),
        direct("twilightforest/init/TFDataComponents", "twilightforest", "4.8.3345", 44, "net/minecraft/core/component/DataComponentType"),
        direct("twilightforest/init/TFFeatures", "twilightforest", "4.8.3345", 47, "net/minecraft/world/level/levelgen/feature/Feature"),
        direct("twilightforest/init/TFParticleType", "twilightforest", "4.8.3345", 27, "net/minecraft/core/particles/SimpleParticleType"),
        direct("vectorwing/farmersdelight/common/registry/ModSounds", "farmersdelight", "1.3.4", 20, "net/minecraft/sounds/SoundEvent")
    );

    public static boolean supported(String className, java.util.function.BiPredicate<String, String> installed) {
        var target = TARGETS.get(className.replace('.', '/'));
        return target != null && installed.test(target.mod, target.version);
    }

    public static boolean apply(ClassNode node) {
        var pin = TARGETS.get(node.name);
        if (pin == null || (node.access & ACC_INTERFACE) != 0) return false;
        String result = pin.result;
        var local = new HashSet<String>();
        MethodNode init = null;
        for (var m : node.methods) {
            if (m.name.startsWith(FACTORY) || m.name.startsWith(CREATE)) return false;
            if (m.name.equals("<clinit>")) init = m;
            if (m.name.startsWith("lambda$static$") && m.desc.equals("()" + result)
                    && m.access == (ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC)) local.add(m.name);
        }
        if (init == null) return false;
        var sites = new ArrayList<InvokeDynamicInsnNode>();
        // Match only local lambdas of the exact return type immediately followed by the pinned overload.
        for (var op : init.instructions) {
            if (!(op instanceof InvokeDynamicInsnNode site) || !site.desc.equals("()" + SUPPLIER)) continue;
            if (!(op.getNext() instanceof MethodInsnNode call) || !pin.call.matches(node.name, call)) continue;
            // Mixed registries may compute a key, pass a constructor reference or supply
            // another type to the same overload. Only the literal, local group is pinned.
            if (!(op.getPrevious() instanceof LdcInsnNode key) || !(key.cst instanceof String)
                    || site.bsmArgs.length != 3 || !(site.bsmArgs[1] instanceof Handle body)
                    || body.getTag() != H_INVOKESTATIC || !node.name.equals(body.getOwner())
                    || !body.getDesc().equals("()" + result) || !body.getName().startsWith("lambda$static$")) continue;
            if (!site.name.equals("get") || !META.equals(site.bsm)
                    || !Type.getMethodType("()Ljava/lang/Object;").equals(site.bsmArgs[0])
                    || !Type.getMethodType("()" + result).equals(site.bsmArgs[2])
                    || body.isInterface() || !local.remove(body.getName())) return false;
            sites.add(site);
        }
        if (sites.size() != pin.count) return false;

        // Very large switch bodies can stall the first repeat call under tiered compilation.
        // Use one capturing lambda per bounded group. Every key and private target stays local.
        for (int base = 0; base < sites.size(); base += WIDTH)
            emit(node, init, result, sites.subList(base, Math.min(base + WIDTH, sites.size())), base / WIDTH);
        return true;
    }

    private static void emit(ClassNode node, MethodNode init, String result,
                             java.util.List<InvokeDynamicInsnNode> sites, int group) {
        int access = ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC;
        var create = new MethodNode(access, CREATE + group, "(I)" + result, null, null);
        var factory = new MethodNode(access, FACTORY + group, "(I)" + SUPPLIER, null, null);
        var first = sites.getFirst();
        factory.visitVarInsn(ILOAD, 0);
        factory.visitInvokeDynamicInsn("get", factory.desc, META, first.bsmArgs[0],
                new Handle(H_INVOKESTATIC, node.name, create.name, create.desc, false), first.bsmArgs[2]);
        factory.visitInsn(ARETURN);
        factory.visitMaxs(1, 1);

        Label[] labels = new Label[sites.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = new Label();
        var bad = new Label();
        create.visitVarInsn(ILOAD, 0);
        create.visitTableSwitchInsn(0, labels.length - 1, bad, labels);
        for (int i = 0; i < labels.length; i++) {
            var site = sites.get(i);
            var body = (Handle) site.bsmArgs[1];
            branch(create, labels[i]);
            create.visitMethodInsn(INVOKESTATIC, node.name, body.getName(), body.getDesc(), false);
            create.visitInsn(ARETURN);
            init.instructions.insertBefore(site, new IntInsnNode(SIPUSH, i));
            init.instructions.set(site, new MethodInsnNode(INVOKESTATIC, node.name, factory.name, factory.desc, false));
        }
        branch(create, bad);
        create.visitTypeInsn(NEW, "java/lang/AssertionError");
        create.visitInsn(DUP);
        create.visitMethodInsn(INVOKESPECIAL, "java/lang/AssertionError", "<init>", "()V", false);
        create.visitInsn(ATHROW);
        create.visitMaxs(2, 1);
        node.methods.add(create);
        node.methods.add(factory);
    }

    private static void branch(MethodNode method, Label label) {
        method.visitLabel(label);
        method.visitFrame(F_NEW, 1, new Object[]{INTEGER}, 0, null);
    }

    private record Pin(String mod, String version, int count, String method, String desc, String eager,
                       String digest, int[] ranges) {
        Pin(String mod, String version, int count, String method, String desc, String eager) {
            this(mod, version, count, method, desc, eager, null, null);
        }
        Pin(String mod, String version, int count, String digest, int... ranges) {
            this(mod, version, count, "<clinit>", "()V", null, digest, ranges);
        }
        Pin(String mod, String version, int count) { this(mod, version, count, null); }
        Pin(String mod, String version, int count, String eager) {
            this(mod, version, count, "<clinit>", "()V", eager);
        }
    }

    public static final class BlockEntities {
        private BlockEntities() {}
        private static final PairFactories PLAN = new PairFactories("exile$blockFactory$", "create",
                "net/minecraft/world/level/block/entity/BlockEntity",
                "Lnet/minecraft/world/level/block/entity/BlockEntityType$BlockEntitySupplier;",
                "net/minecraft/core/BlockPos", "net/minecraft/world/level/block/state/BlockState");
        private static final Map<String, Pin> PINS = Map.ofEntries(
                Map.entry("dev/shadowsoffire/apotheosis/Apoth$Tiles", new Pin("apotheosis", "8.9.0", 4,
                        "dev/shadowsoffire/apotheosis/mobs/BossSpawnerBlock$BossSpawnerTile")),
                Map.entry("com/glodblock/github/extendedae/common/EAESingletons", new Pin("extendedae", "1.21-2.2.43-neoforge", 22, "init", "(Lcom/glodblock/github/extendedae/common/EAERegistryHandler;)V",
                        "com/glodblock/github/extendedae/common/tileentities/TileCrystalAssembler")),
                Map.entry("xfacthd/framedblocks/common/FBContent", new Pin("framedblocks", "10.6.3", 48)),
                Map.entry("blusunrize/immersiveengineering/common/register/IEBlockEntities", new Pin("immersiveengineering", "12.4.2-194", 50)),
                Map.entry("com/blakebr0/mysticalagriculture/init/ModTileEntities", new Pin("mysticalagriculture", "8.0.29", 12)),
                Map.entry("slimeknights/tconstruct/smeltery/TinkerSmeltery", new Pin("tconstruct", "1.21.1-3.12.1-v1.33-dev", 16)),
                Map.entry("slimeknights/tconstruct/tables/TinkerTables", new Pin("tconstruct", "1.21.1-3.12.1-v1.33-dev", 7)),
                Map.entry("committee/nova/mods/avaritia/init/registry/ModTileEntities", new Pin("avaritia", "1.4.5", 6)),
                Map.entry("com/github/jarva/arsadditions/setup/registry/AddonBlockRegistry", new Pin("ars_additions", "1.21.1-21.3.0", 5,
                        "com/github/jarva/arsadditions/common/block/tile/EnchantingWixieCauldronTile")),
                Map.entry("com/hollingsworth/arsnouveau/setup/registry/BlockRegistry", new Pin("ars_nouveau", "5.13.5", 55)),
                Map.entry("com/teamabnormals/blueprint/core/registry/BlueprintBlockEntityTypes", new Pin("blueprint", "8.2.0", 6)),
                Map.entry("vazkii/botania/common/block/block_entity/BotaniaBlockEntities", new Pin("botania", "457-SNAPSHOT", 101)),
                Map.entry("dan200/computercraft/shared/ModRegistry$BlockEntities", new Pin("computercraft", "1.122.0", 2)),
                Map.entry("net/mcreator/createatam/init/CreateThingsAndMiscModBlockEntities", new Pin("create_things_and_misc", "4.1.1", 6)),
                Map.entry("electrodynamics/common/block/subtype/SubtypeMachine", new Pin("electrodynamics", "1.1.1", 71)),
                Map.entry("com/projectreddog/minetorio/registry/ModBlockEntities", new Pin("minetorio", "1.21.1-0.1.0-beta.112", 35,
                        "com/projectreddog/minetorio/machine/CraftingMachineBlockEntity")),
                Map.entry("com/breakinblocks/neovitae/common/blockentity/NVTiles", new Pin("neovitae", "1.1.54", 41)),
                Map.entry("nuclearscience/common/block/subtype/SubtypeNuclearMachine", new Pin("nuclearscience", "0.9.4", 32)),
                Map.entry("rearth/oritech/init/BlockEntitiesContent", new Pin("oritech", "1.2.14", 61,
                        "rearth/oritech/block/entity/processing/PulverizerBlockEntity"))
        );

        public static boolean supported(String name, java.util.function.BiPredicate<String, String> installed) {
            var pin = PINS.get(name.replace('.', '/'));
            return pin != null && installed.test(pin.mod, pin.version);
        }

        public static boolean apply(ClassNode node) {
            return PLAN.apply(node, PINS.get(node.name));
        }
    }

    /** EntityFactory sites verified against class files. Leave LivingEntity subclasses and
     * expensive first links eager. See tools/perf/check-block-suppliers.sh GAME --entities. */
    public static final class Entities {
        private Entities() {}
        private static final PairFactories PLAN = new PairFactories("exile$entityFactory$", "create",
                "net/minecraft/world/entity/Entity",
                "Lnet/minecraft/world/entity/EntityType$EntityFactory;",
                "net/minecraft/world/entity/EntityType", "net/minecraft/world/level/Level");
        private static final Map<String, Pin> PINS = Map.ofEntries(
                Map.entry("com/iafenvoy/iceandfire/registry/IafEntities", new Pin("iceandfire", "2.2.2", 47,
                        "6245897f4c59e9d3cff96f6a57125de132f530a550c1cd3aa10ba80fad68179b",
                        1, 2, 6, 10, 18, 19, 20, 21, 22, 24, 26, 27, 28, 33, 39, 40, 43, 45, 46, 47)),
                Map.entry("com/hollingsworth/arsnouveau/setup/registry/ModEntities", new Pin("ars_nouveau", "5.13.5", 47,
                        "bab4f7d2f22bf794d32082b792f8fa1f1cdb2a2a2f3c4861d10037c1f872c281",
                        0, 1, 2, 3, 6, 7, 9, 11, 12, 14, 20, 21, 23, 25, 31, 32, 34, 39, 44, 47)),
                Map.entry("vazkii/botania/common/entity/BotaniaEntities", new Pin("botania", "457-SNAPSHOT", 18,
                        "ad2d3479476b5f0973b84ea8a44a154d687247eaed120910f33027ea8c70739e",
                        0, 1, 2, 4, 5, 12, 14, 18)),
                Map.entry("net/mcreator/createatam/init/CreateThingsAndMiscModEntities", new Pin("create_things_and_misc", "4.1.1", 10,
                        "3cadb20a91685934bde99c62fd1d329ebf359f4797d6991fbd8d7bae92d46a84",
                        3, 10)),
                Map.entry("rbasamoyai/createbigcannons/index/CBCEntityTypes", new Pin("createbigcannons", "5.11.7", 23,
                        "73eceac09ca903249abfb8cb1af24f1c33d558841c0fcea0bab715cf8429bf2b",
                        1, 18, 19, 21, 22, 23)),
                Map.entry("com/Polarice3/Goety/common/entities/ModEntityType", new Pin("goety", "3.2.3", 311,
                        "1c61b8e3d4d5cf648f41096932c57577ffbd22c57de1a5a924485733890ea647",
                        0, 71, 79, 80, 85, 94, 95, 96, 275, 296, 297, 308, 309, 311)),
                Map.entry("mielon/thesift/entity/ModEntities", new Pin("the_sift", "2.0.6", 20,
                        "51e5ab1682569ddae080dc6d2dd71cd49978bccc78343ffcedc6b00c56e2ca81",
                        6, 7, 9, 11, 16, 20)),
                Map.entry("com/drmangotea/tfmg/registry/TFMGEntityTypes", new Pin("tfmg", "1.3.3a-community", 8,
                        "e367a19a8bd4e1f8375ef4d4414cad8b130087be3421262bfe18cb890c4b10da",
                        0, 8))
        );

        public static boolean supported(String name, java.util.function.BiPredicate<String, String> installed) {
            var pin = PINS.get(name.replace('.', '/'));
            return pin != null && installed.test(pin.mod, pin.version);
        }

        public static boolean apply(ClassNode node) {
            return PLAN.apply(node, PINS.get(node.name));
        }
    }

    /** Deserializers for stored structure starts. Leave non-constructor loaders unchanged. */
    public static final class Pieces {
        private Pieces() {}
        private static final PairFactories PLAN = new PairFactories("exile$pieceFactory$", "load",
                "net/minecraft/world/level/levelgen/structure/StructurePiece",
                "Lnet/minecraft/world/level/levelgen/structure/pieces/StructurePieceType;",
                "net/minecraft/world/level/levelgen/structure/pieces/StructurePieceSerializationContext",
                "net/minecraft/nbt/CompoundTag");
        private static final Map<String, Pin> PINS = Map.ofEntries(
                Map.entry("com/aetherteam/aether/world/structurepiece/AetherStructurePieceTypes",
                        new Pin("aether", "1.5.10", 15,
                                "f5d44b8d9983ad000af97856630326a5a318a3796f16e3c954eb0a9e2d22d548",
                                0, 1, 2, 15)),
                Map.entry("com/ninni/spawn/registry/SpawnStructurePieceTypes",
                        new Pin("spawn", "4.0.8-1.21.1", 6,
                                "eab9b3d8dc4a60589a12dfe9f950dec199e2a940fa3aab655a39e08fc05ad6fd", 0, 6)),
                Map.entry("twilightforest/init/TFStructurePieceTypes",
                        new Pin("twilightforest", "4.8.3345", 174,
                                "76fff86c7d6d36eb93be7f4d0e211ed19d31dae8656136acb982340a062bcb3a",
                                1, 13, 14, 18, 19, 57, 58, 93, 94, 146, 147, 173))
        );

        public static boolean supported(String name, java.util.function.BiPredicate<String, String> installed) {
            var pin = PINS.get(name.replace('.', '/'));
            return pin != null && installed.test(pin.mod, pin.version);
        }

        public static boolean apply(ClassNode node) {
            return PLAN.apply(node, PINS.get(node.name));
        }
    }

    /** Ponder stores these callbacks until it compiles a guide. Keep direct static calls
     * in the original registering class so opening one guide links only its scene code. */
    public static final class Scenes {
        private Scenes() {}
        private static final String API = "net/createmod/ponder/api/";
        private static final String REGISTER = "(L" + API + "registration/PonderSceneRegistrationHelper;)V";
        private static final PairFactories PLAN = new PairFactories("exile$sceneFactory$", "program",
                null, "L" + API + "scene/PonderStoryBoard;", API + "scene/SceneBuilder", API + "scene/SceneBuildingUtil");
        // Retain one original reference per slow class, including the first shared dependencies.
        private static final Set<String> EAGER = Set.of(
                "com/github/ysbbbbbb/kaleidoscopecookery/compat/ponder/scenes/MillstoneScenes",
                "com/github/ysbbbbbb/kaleidoscopecookery/compat/ponder/scenes/RecipeItemScenes",
                "com/pedrorok/hypertube/ponder/scenes/SplitterScenes",
                "com/railwayteam/railways/ponder/scenes/ConductorScenes",
                "com/railwayteam/railways/ponder/scenes/TrainScenes",
                "com/simibubi/create/infrastructure/ponder/scenes/DeployerScenes",
                "com/simibubi/create/infrastructure/ponder/scenes/KineticsScenes",
                "com/simibubi/create/infrastructure/ponder/scenes/ProcessingScenes",
                "petrolpark/mc/library/compat/create/shared/content/kinetics/horseMill/ponder/HorseMillScenes",
                "petrolpark/mc/library/compat/create/shared/content/processing/blender/BlenderScenes",
                "petrolpark/mc/petrolsparts/content/kinetics/PetrolsPartsKineticsScenes",
                "rbasamoyai/createbigcannons/ponder/CannonCraftingScenes"
        );
        private static final Map<String, Pin> PINS = Map.ofEntries(
                Map.entry("plus/dragons/createdragonsplus/client/ponder/CDPPonderScenes",
                        new Pin("create_dragons_plus", "1.11.9", 6, "register", REGISTER, null)),
                Map.entry("dev/ithundxr/createnumismatics/registry/NumismaticsPonderScenes",
                        new Pin("numismatics", "1.1.0+neoforge-mc1.21.1", 11, "register", REGISTER, null)),
                Map.entry("com/simibubi/create/infrastructure/ponder/AllCreatePonderScenes",
                        new Pin("create", "6.0.10", 179, "register", REGISTER, null)),
                Map.entry("plus/dragons/createenchantmentindustry/client/ponder/CEIPonderScenes",
                        new Pin("create_enchantment_industry", "2.4.2", 17, "register", REGISTER, null)),
                Map.entry("plus/dragons/createenchantmentindustry/integration/apothic_enchanting/client/ponder/CEIAPonderScenes",
                        new Pin("create_enchantment_industry", "2.4.2", 5, "register", REGISTER, null)),
                Map.entry("plus/dragons/createintegratedfarming/client/ponder/CIFPonderScenes",
                        new Pin("create_integrated_farming", "1.4.4", 8, "register", REGISTER, null)),
                Map.entry("de/nightstudio/light_bulb_addon_create_crafts_and__addions/client/ponder/ModPonderPlugin",
                        new Pin("light_bulb_addon_create_crafts_and__addions", "1.21.1_1.0.10", 10, "registerScenes", REGISTER, null)),
                Map.entry("com/pedrorok/hypertube/ponder/HypertubesPonderScenes",
                        new Pin("create_hypertube", "0.6.1", 5, "register", REGISTER, null)),
                Map.entry("de/theidler/create_mobile_packages/index/ponder/CMPPonderScenes",
                        new Pin("create_mobile_packages", "0.7.8", 6, "register", REGISTER, null)),
                Map.entry("com/tiestoettoet/create_train_parts/infrastructure/ponder/AllCreateTrainPartsPonderScenes",
                        new Pin("create_train_parts", "0.6.1", 11, "register", REGISTER, null)),
                Map.entry("com/mrh0/createaddition/index/CAPonders",
                        new Pin("createaddition", "1.7.2", 17, "registerScenes", REGISTER, null)),
                Map.entry("rbasamoyai/createbigcannons/ponder/CBCPonderScenes",
                        new Pin("createbigcannons", "5.11.7", 37, "register", REGISTER, null)),
                Map.entry("com/jesz/createdieselgenerators/ponder/CDGPonderPlugin",
                        new Pin("createdieselgenerators", "1.21.1-1.3.16", 10, "registerScenes", REGISTER, null)),
                Map.entry("dev/propulsionteam/propulsionsimulated/ponder/DeltaPonderPlugin",
                        new Pin("createpropulsion", "2.0", 22, "register", REGISTER, null)),
                Map.entry("com/github/ysbbbbbb/kaleidoscopecookery/compat/ponder/init/KitchenBlockPonderScreen",
                        new Pin("kaleidoscope_cookery", "1.7.0-neoforge+mc1.21.1", 8, "register", REGISTER, null)),
                Map.entry("petrolpark/mc/library/compat/create/core/client/ponder/PetrolparkCreatePonderScenes",
                        new Pin("petrolpark", "1.5.14", 14, "register", REGISTER, null)),
                Map.entry("petrolpark/mc/petrolsparts/core/ponder/PetrolsPartsPonderPlugin",
                        new Pin("petrolsparts", "1.3.8", 22, "registerScenes", REGISTER, null)),
                Map.entry("com/railwayteam/railways/ponder/CRPonderIndex",
                        new Pin("railways", "0.2.1+neoforge-mc1.21.1", 7, "register", REGISTER, null))
        );

        public static boolean supported(String name, java.util.function.BiPredicate<String, String> installed) {
            var pin = PINS.get(name.replace('.', '/'));
            return pin != null && installed.test("ponder", "1.0.87+mc1.21.1") && installed.test(pin.mod, pin.version);
        }

        public static boolean apply(ClassNode node) {
            return PLAN.apply(node, PINS.get(node.name), EAGER);
        }
    }

    /** Two exact reference arguments. A null base denotes a static void callback. */
    private record PairFactories(String prefix, String method, String base, String factory, String first, String second) {
        boolean apply(ClassNode node, Pin pin) {
            return apply(node, pin, Set.of());
        }

        boolean apply(ClassNode node, Pin pin, Set<String> preload) {
            if (pin == null || (node.access & ACC_INTERFACE) != 0) return false;
            MethodNode init = null;
            for (var m : node.methods) {
                if (m.name.startsWith(prefix)) return false;
                if (m.name.equals(pin.method) && m.desc.equals(pin.desc)) init = m;
            }
            if (init == null) return false;
            var args = "(L" + first + ";L" + second + ";)";
            var signature = args + (base == null ? "V" : "L" + base + ";");
            var sites = new ArrayList<InvokeDynamicInsnNode>();
            for (var op : init.instructions) {
                if (!(op instanceof InvokeDynamicInsnNode s) || !s.desc.equals("()" + factory)) continue;
                if (base == null) {
                    if (!s.name.equals(method) || !META.equals(s.bsm) || s.bsmArgs.length != 3
                            || !Type.getMethodType(signature).equals(s.bsmArgs[0]) || !s.bsmArgs[0].equals(s.bsmArgs[2])
                            || !(s.bsmArgs[1] instanceof Handle h) || h.getTag() != H_INVOKESTATIC
                            || h.isInterface() || h.getOwner().equals(node.name) || !signature.equals(h.getDesc()))
                        return false;
                    sites.add(s);
                    continue;
                }
                if (s.bsmArgs.length != 3 || !(s.bsmArgs[1] instanceof Handle ctor)
                        || ctor.getTag() != H_NEWINVOKESPECIAL) continue;
                if (!s.name.equals(method) || !META.equals(s.bsm) || !Type.getMethodType(signature).equals(s.bsmArgs[0])
                        || ctor.isInterface() || !ctor.getName().equals("<init>") || !ctor.getDesc().equals(args + "V"))
                    return false;
                // Leave factories with an intermediate return type to the original metafactory.
                if (Type.getMethodType(signature).equals(s.bsmArgs[2])
                        || Type.getMethodType(args + "L" + ctor.getOwner() + ";").equals(s.bsmArgs[2])) sites.add(s);
            }
            if (sites.size() != pin.count) return false;
            if (!preload.isEmpty()) {
                var linked = new HashSet<String>();
                sites.removeIf(site -> {
                    String owner = ((Handle) site.bsmArgs[1]).getOwner();
                    return preload.contains(owner) && linked.add(owner);
                });
                if (sites.isEmpty()) return false;
            }
            // Preserve the original eager lambda for expensive first links and their shared dependencies.
            if (pin.eager != null) {
                sites.removeIf(site -> ((Handle) site.bsmArgs[1]).getOwner().equals(pin.eager));
                if (sites.size() != pin.count - 1) return false;
            }
            if (pin.digest != null && !select(pin, sites)) return false;
            for (int start = 0; start < sites.size(); start += WIDTH)
                emit(node, init, signature, sites.subList(start, Math.min(start + WIDTH, sites.size())), start / WIDTH);
            return true;
        }

        // The ranges are zero-based, end-exclusive and verified against the ordered constructor names.
        // A changed order or target disables the entire owner. Never load an entity to inspect its ancestry.
        private static boolean select(Pin pin, ArrayList<InvokeDynamicInsnNode> sites) {
            var names = new StringBuilder();
            for (var site : sites) names.append(((Handle) site.bsmArgs[1]).getOwner()).append('\0');
            try {
                var sha = java.security.MessageDigest.getInstance("SHA-256");
                var bytes = names.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (!java.util.HexFormat.of().formatHex(sha.digest(bytes)).equals(pin.digest)) return false;
            } catch (java.security.NoSuchAlgorithmException missing) {
                return false;
            }
            if (pin.ranges.length == 0 || pin.ranges.length % 2 != 0) return false;
            int end = 0, cursor = 0;
            for (int i = 0; i < pin.ranges.length; i += 2) {
                int begin = pin.ranges[i];
                if (begin < end) return false;
                end = pin.ranges[i + 1];
                if (end <= begin || end > sites.size()) return false;
                for (int j = begin; j < end; j++) sites.set(cursor++, sites.get(j));
            }
            sites.subList(cursor, sites.size()).clear();
            return true;
        }

        private void emit(ClassNode node, MethodNode init, String signature, java.util.List<InvokeDynamicInsnNode> sites, int group) {
            int access = ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC;
            var select = new MethodNode(access, prefix + "select" + group, "(I)" + factory, null, null);
            var create = new MethodNode(access, prefix + "create" + group, "(I" + signature.substring(1), null, null);
            var sam = Type.getMethodType(signature);
            select.visitVarInsn(ILOAD, 0);
            select.visitInvokeDynamicInsn(method, select.desc, META, sam,
                    new Handle(H_INVOKESTATIC, node.name, create.name, create.desc, false), sam);
            select.visitInsn(ARETURN);
            select.visitMaxs(1, 1);

            var labels = new Label[sites.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = new Label();
            var bad = new Label();
            create.visitVarInsn(ILOAD, 0);
            create.visitTableSwitchInsn(0, labels.length - 1, bad, labels);
            for (int i = 0; i < labels.length; i++) {
                var site = sites.get(i);
                var target = (Handle) site.bsmArgs[1];
                jump(create, labels[i]);
                if (base != null) {
                    create.visitTypeInsn(NEW, target.getOwner());
                    create.visitInsn(DUP);
                }
                create.visitVarInsn(ALOAD, 1);
                create.visitVarInsn(ALOAD, 2);
                if (base == null) {
                    create.visitMethodInsn(INVOKESTATIC, target.getOwner(), target.getName(), target.getDesc(), false);
                    create.visitInsn(RETURN);
                } else {
                    create.visitMethodInsn(INVOKESPECIAL, target.getOwner(), "<init>", target.getDesc(), false);
                    // Check the erased return without resolving every concrete class.
                    create.visitTypeInsn(CHECKCAST, base);
                    create.visitInsn(ARETURN);
                }
                init.instructions.insertBefore(site, new IntInsnNode(SIPUSH, i));
                init.instructions.set(site, new MethodInsnNode(INVOKESTATIC, node.name, select.name, select.desc, false));
            }
            jump(create, bad);
            create.visitTypeInsn(NEW, "java/lang/AssertionError");
            create.visitInsn(DUP);
            create.visitMethodInsn(INVOKESPECIAL, "java/lang/AssertionError", "<init>", "()V", false);
            create.visitInsn(ATHROW);
            create.visitMaxs(4, 3);
            node.methods.add(select);
            node.methods.add(create);
        }

        private void jump(MethodNode m, Label label) {
            m.visitLabel(label);
            m.visitFrame(F_NEW, 3, new Object[]{INTEGER, first, second}, 0, null);
        }
    }
}
