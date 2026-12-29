package exile;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/** The key is shared with the client and the settings file. Keep old keys readable across upgrades. */
enum Optimization {
    ARCHIVES("archives", "File-backed mods", "Read nested mods from disk to keep fewer copies in Java.", Rule.SHARED),
    PATHS("modelPaths", "Model paths", "Resolve model files when opened instead of keeping every path.", Rule.SHARED),
    AZURE("azure", "Animation imports", "Skip duplicate model and animation imports in AzureLib.", Rule.SHARED),
    GEOMETRY("geometry", "GeckoLib meshes", "Pack eligible geometry until the renderer needs its vertices.", Rule.SHARED),
    PUNCHY_GEO("punchyGeometry", "Punchy model loading", "Read unmapped Punchy models only when requested.", Rule.SHARED),
    STREAM("streamGeometry", "Stream models", "Read model JSON in small pieces while loading.", Rule.SHARED),
    COLD_CLIPS("coldClips", "Frontier animations", "Experimental. Expand bundled clips on first use. Requires Animation keys.", Rule.EXPERIMENTAL),
    KEYS("animationKeys", "Animation keys", "Share identical animation keys without changing timing.", Rule.SHARED),
    DECO("decocraft", "Furniture models", "Skip unused editor images in furniture models.", Rule.SHARED),
    DECO_FACES("decocraftFaces", "Furniture faces", "Share identical texture coordinates on matching furniture faces.", Rule.SHARED),
    DECO_QUADS("decocraftQuads", "Furniture geometry", "Pack finished furniture surfaces into smaller lists.", Rule.SHARED),
    FURNITURE_TRANSFORMS("furnitureTransforms", "Furniture rotations", "Reuse rotation matrices while preparing furniture. Requires Furniture models.", Rule.SHARED),
    FURNITURE_INDEX("furnitureIndex", "Furniture parts", "Experimental. Share repeated names and IDs within furniture models. Requires Furniture models.", Rule.EXPERIMENTAL),
    FURNITURE_COLUMNS("furnitureColumns", "Shared furniture surfaces", "Share identical compressed surfaces between Decocraft finishes. Requires Furniture geometry.", Rule.SHARED),
    ENTRY_RULES("entryRules", "Block registration rules", "Skip regular expression compilation for plain wood and leaf names in Every Compat.", Rule.SHARED),
    FOLDERS("generatedFolders", "Generated resource folders", "Reuse folder lookups when Moonlight generates resources.", Rule.SHARED),
    GEN_NAMES("generatedNames", "Generated file names", "Experimental. Keep fewer names after loading. Full listings can temporarily use more memory.", Rule.EXPERIMENTAL),
    VARIANTS("exactVariants", "Block model variants", "Reuse exact matches when loading block state models.", Rule.SHARED),
    CHISEL_SAMPLES("chiselSamples", "Chiseled block samples", "Experimental. Reuse the block list when Chisels & Bits creates its example item.", Rule.EXPERIMENTAL),
    REGISTRY("registryNames", "Registry names", "Reuse names during Carry On rule checks.", Rule.SHARED),
    PUNCHY("punchy", "Model exports", "Compress the backup copy of Punchy model data.", Rule.SHARED),
    ATLAS_UPLOAD("atlasUpload", "Mac texture uploads", "Experimental. Send large sprites in smaller groups of rows on Apple GPUs.", Rule.EXPERIMENTAL),
    ATLAS_ROWS("atlasRows", "Atlas layout", "Experimental. Repack texture rows. Sodium may show seams.", Rule.EXPERIMENTAL),
    SNAPSHOTS("punchySnapshots", "Punchy pose snapshots", "Share equal item poses until the animation editor needs them.", Rule.SHARED),
    POSE_KEYS("poseKeys", "Punchy snapshot names", "Experimental. Store matching item names once until you edit poses. Requires Punchy pose snapshots.", Rule.EXPERIMENTAL),
    PACING("framePacing", "Frame pacing", "Pace terrain work and trim caches under pressure. In multiplayer, Auto can temporarily limit particles and view.", Rule.COMPACT),
    LIGHT("lightEffects", "Light effects", "Lighter menus, particles and sound. Keeps 3D skins. Up to 60 FPS. Applies next launch.", Rule.EXPERIMENTAL),
    CLOSE("closeLauncher", "Close Exilecraft on game start", "Free launcher memory. Minecraft and Prism stay open.", Rule.COMPACT),
    STRINGS("strings", "Share Java strings", "Let Java reuse storage for equal text after collection.", Rule.SHARED),
    SOFT("softRefs", "Expire soft caches sooner", "Let Java reclaim older soft references more quickly.", Rule.COMPACT),
    WORLD_CUES("worldCues", "Load world cues on demand", "Wait for each kind of cue before loading its renderer. Clear active cues at logout.", Rule.SHARED),
    MENU_HEAP("menuHeap", "Return idle memory", "Let G1 return unused heap pages while on the title or server list. Keeps the heap limit.", Rule.COMPACT),
    TERRAIN_START("terrainStart", "Smaller terrain allocations", "Experimental. Grow GPU buffers as terrain fills each region.", Rule.EXPERIMENTAL),
    SOUND_SIZES("soundSizes", "Sound Buffer Memory", "Decode large bundled sounds directly into a single buffer.", Rule.SHARED),
    SOUND_CACHE("soundCache", "Release Unused Sounds", "Free large sounds after a full visit without playback. They may start later next time.", Rule.SHARED),
    STREAM_LONG("streamLongSounds", "Stream long sounds", "Experimental. Decode selected boss and disc tracks during playback.", Rule.EXPERIMENTAL),
    SPARE_BUFFERS("spareBuffers", "Limit spare terrain buffers", "Keep up to 12 MiB of spare terrain buffers between uploads and release them on renderer shutdown.", Rule.COMPACT),
    VEIL_BUFFERS("veilBuffers", "Veil textures", "Grow Veil textures on first use and release old lighting and effect buffers on reload.", Rule.SHARED),
    CAVE_SWAP("caveSwap", "Effect Buffer Memory", "Reduce buffer memory for menu blur, outlines, Alex’s Caves, Lodestone, WATUT and Seamless Loading Screen.", Rule.SHARED),
    CAVE_EFFECTS("caveEffects", "Defer cave effects", "Experimental. Expand buffers on first use and release them at the menu.", Rule.EXPERIMENTAL),
    WORKERS("workers", "Four Java processors", "Report four processors to Java to limit parallel workers.", Rule.COMPACT),
    FALLBACK("fallbackText", "Fallback translations", "Share matching text with the English fallback dictionary.", Rule.SHARED),
    PANORAMAS("panoramaCopies", "Skip menu copies", "Keep menu panoramas out of the block texture atlas.", Rule.SHARED),
    LIGHT_SECTIONS("lightSections", "Moving structure lighting", "Check lit sections directly when Sable updates nearby lighting.", Rule.SHARED),
    SABLE_PROPERTIES("sableProperties", "Block physics", "Share identical Sable properties across block states.", Rule.SHARED),
    PROPERTY_LAYOUTS("propertyLayouts", "Property layouts", "Reuse matching property indexes across blocks.", Rule.SHARED),
    CHAIR_ROTATIONS("chairRotations", "Chair rotations", "Experimental. Reuse matching chair shapes across wood types in Macaw's Furniture.", Rule.EXPERIMENTAL),
    SHAPE_CACHES("shapeCaches", "Block shapes", "Share matching collision and lighting data across block states.", Rule.SHARED),
    WALL_SHAPES("wallShapes", "Wall shapes", "Experimental. Share matching wall outlines and collision shapes during loading.", Rule.EXPERIMENTAL),
    VOLTAIC_TURNS("voltaicTurns", "Machine shapes", "Reuse quarter turns when loading machine collision shapes.", Rule.SHARED),
    VOLTAIC_BATCHES("voltaicBatches", "Batch machine boxes", "Experimental. Simplify eligible machine shapes once per quarter turn. Requires Machine shapes.", Rule.EXPERIMENTAL),
    VOXEL_JOINS("voxelJoins", "Shape unions", "Reduce temporary objects when combining block shapes.", Rule.SHARED),
    HULL_SETTINGS("hullSettings", "Submarine hulls", "Read hull rules one block at a time and share matching strength settings.", Rule.SHARED),
    INGREDIENT_CHECKS("ingredientChecks", "Recipe book checks", "Check simple ingredients without expanding entire item tags during login.", Rule.SHARED),
    TEMPLATE_POSITIONS("templatePositions", "Structure coordinates", "Share local positions and use smaller maps when loading structure blocks.", Rule.SHARED),
    RECIPE_ROWS("recipeRows", "Recipe lookups", "Keep small JEI ingredient and category indexes compact as recipes load.", Rule.SHARED),
    LEDGER_ITEMS("ledgerItems", "Ledger discovery", "Load JEI catalogue items as you discover them.", Rule.SHARED),
    RECIPE_TEXT("recipeText", "Data pack text", "Share repeated text while loading recipes, loot tables and advancements.", Rule.SHARED),
    TAG_SETS("tagSets", "Registry tags", "Share matching tag lists while joining a world or reloading data.", Rule.SHARED),
    STATE_IDS("stateIds", "Block state IDs", "Look up block states without a second large table.", Rule.SHARED),
    CHUNKS("chunkBuffers", "Smaller chunk buffers", "Start terrain mesh buffers smaller and grow when needed.", Rule.SHARED),
    INLAYS("inlays", "On-demand armor inlays", "Upload Tinkers trim overlays when first worn.", Rule.SHARED),
    GUIDE("guideLayers", "Guide backgrounds", "Share identical guide layers until a resource pack changes them.", Rule.SHARED),
    DAMAGE("damageSheets", "Boss damage", "Draw each damage stage when it first appears.", Rule.SHARED),
    SPRITES("spriteMips", "Release static mipmaps", "Rebuild lower resolution copies of static sprites on demand.", Rule.SHARED),
    UPLOAD("uploadOnly", "Release painted pixels", "Free map and crafted artwork pixels after uploading them.", Rule.COMPACT),
    LAYERS("layers", "Skin layer cache", "Keep up to 8 MiB of recently used layers between paints.", Rule.COMPACT),
    MESHES("meshes", "Defer meshes", "Unpack seldom-used CelesTech meshes on demand.", Rule.COLD),
    LOCATIONS("locations", "Resource lists", "Store FancyMenu paths in a smaller lookup table.", Rule.COLD),
    TOOLTIPS("tooltips", "Item tooltips", "Create tooltip maps only when item attributes are read.", Rule.SHARED),
    SKY("sky", "Sky rendering", "Reduce allocations while rendering the sky.", Rule.COLD),
    SLOT_NAMES("slotNames", "Accessory checks", "Only format accessory slot names for failed checks.", Rule.SHARED),
    SLOT_ORDER("slotOrder", "Accessory sorting", "Use one buffer for sorted equipment scans.", Rule.SHARED),
    INSTRUMENTS("instrumentScan", "Instrument checks", "Look for the whole instrument set in one pass through worn and carried items.", Rule.SHARED),
    SCOPE_PROBE("scopeProbe", "Menu buttons", "Reuse lookups for buttons and sliders on the same menu layer.", Rule.SHARED),
    FASTENERS("fastenerScan", "Fairy Lights", "Skip unrelated block entities when collecting light connections.", Rule.SHARED),
    DIMENSION_NAME("dimensionName", "Season checks", "Reuse the dimension name when checking seasonal effects.", Rule.SHARED),
    AIR_SCAN("airScan", "Acoustic scanning", "Reuse search data during AmbientSounds checks.", Rule.SHARED),
    CONTACTS("particleContacts", "Particle collisions", "Use less temporary memory when Sable checks particles near ships.", Rule.SHARED),
    CULLING("culling", "Visibility checks", "Reuse checks for hidden entities.", Rule.SHARED),
    BIOME_COLORS("biomeColors", "Biome Colors", "Use less temporary memory when Alex’s Caves blends fog, light and sky colors.", Rule.SHARED),
    SKY_KEYS("skyKeys", "Sky textures", "Reuse the names of CelesTech sky textures.", Rule.SHARED),
    VERTEX("vertex", "Vertex data", "Reduce temporary objects when drawing CelesTech models.", Rule.SHARED),
    PATCH("emptyPatch", "Item data", "Reuse empty item data where supported.", Rule.SHARED),
    PREFIX("modelPrefix", "Model names", "Avoid rebuilding Species model names.", Rule.SHARED),
    HUD("hud", "HUD drawing", "Combine matching runs of interface pixels.", Rule.SHARED),
    TINTS("tints", "Seasonal tints", "Skip empty colour lookups while keeping seasonal changes.", Rule.SHARED),
    TEXTURES("textures", "Smaller textures", "Reduce eligible block and item textures. Fine detail may soften.", Rule.COMPACT),
    EFFECTS("effects", "Smaller effects", "Use smaller particles and fluid frames with the same timing.", Rule.COMPACT),
    MIPS("mips", "Limit mipmaps", "Use at most two extra levels of block textures.", Rule.COMPACT),
    DISTANCE("distance", "Short view", "Cap view, chunk requests and local simulation at the low preset distances.", Rule.COMPACT),
    SHADERS("shaders", "Pause shaders", "Keep your saved shader pack off until a later launch.", Rule.COMPACT),
    VORTEX("vortex", "Simpler lighting", "Skip optional submarine lighting effects.", Rule.COMPACT),
    MATERIAL_MODELS("materialModels", "Tinkers part models", "Experimental. Keep recent parts and release older, unused models.", Rule.EXPERIMENTAL),
    SMALL_ATLASES("smallAtlases", "Smaller sprite sheets", "Experimental. Repack icons and particles without resizing them.", Rule.EXPERIMENTAL),
    SHRINK_ATLAS("shrinkAtlas", "Shrink sheets on reload", "Experimental. Release unused texture space after pack changes.", Rule.EXPERIMENTAL),
    FRAME_STRIPS("frameStrips", "Repeated animation frames", "Experimental. Store matching frames once and keep their timing.", Rule.EXPERIMENTAL),
    TARGETS("shareTargets", "Share frame buffers", "Experimental. Reuse idle drawing buffers between scenes.", Rule.EXPERIMENTAL),
    LARGE_SPRITES("largeSprites", "Oversized textures", "Experimental. Standard with Smaller textures on Auto. Limit large bundled block and item sprites to 256 px where possible. May soften detail.", Rule.EXPERIMENTAL),
    CLOUD_VECTORS("cloudVectors", "Cloud shading", "Batch cloud grid calculations for CPU vector instructions.", Rule.SHARED),
    FLOCK_INSTANCES("flockInstances", "GPU flocks", "Experimental. Animate migrating birds on compatible GPUs without shader packs.", Rule.EXPERIMENTAL),
    GPU_TIMERS("gpuTimers", "GPU measurements", "Experimental. Sample terrain, entity, particle and sky rendering costs where supported.", Rule.EXPERIMENTAL),
    TITLE("title", "Animated menus", "Use FancyMenu and Drippy instead of the static screens.", Rule.FEATURE),
    FIRST("firstPerson", "First-person animation", "Use Punchy hand animations instead of the default hands.", Rule.FEATURE),
    THIRD("thirdPerson", "Third-person animation", "Use Punchy Moves. The Fluid & Foolish pack stays installed.", Rule.FEATURE),
    IRIS("iris", "Shader support", "Load Iris and both bridges. Turning this off is experimental.", Rule.FEATURE),
    HORIZONS("horizons", "Distant Horizons", "Load distant terrain support. The in-game switch controls drawing.", Rule.FEATURE),
    PHYSICS("soundPhysics", "Sound physics", "Simulate echoes and sound through walls.", Rule.FEATURE),
    RAIN("rain", "Particle Rain", "Draw weather with particle effects.", Rule.FEATURE),
    PARTICLES("particular", "Particular", "Add small environmental particles.", Rule.FEATURE),
    EXPLOSIONS("explosions", "Explosion effects", "Draw additional explosion particles. Damage stays the same.", Rule.FEATURE),
    FOOTSTEPS("footsteps", "Presence Footsteps", "Play surface-specific footsteps.", Rule.FEATURE),
    AMBIENCE("ambience", "AmbientSounds", "Play extra layers of environmental sound.", Rule.FEATURE),
    CRITTERS("critters", "Cosy Critters", "Show cosmetic wildlife effects.", Rule.FEATURE),
    PERCEPTION("perception", "Perception", "Show extra sensory effects.", Rule.FEATURE),
    SKINS("skins", "3D skin layers", "Draw the outer layer of skins with depth.", Rule.FEATURE),
    ANIMATIONS("animations", "Better Animations", "Add extra creature animations.", Rule.FEATURE),
    ITEMS("items", "ItemPhysic Lite", "Animate dropped items. Pickup rules stay the same.", Rule.FEATURE),
    UI("immersiveUi", "Immersive UI", "Animate inventory interactions.", Rule.FEATURE),
    TRAINS("trains", "Train perspective", "Move the camera with Create trains.", Rule.FEATURE),
    LOAD("seamless", "Seamless loading", "Keep the last scene visible during transitions.", Rule.FEATURE),
    ATTACHMENT_NAMES("attachmentNames", "Weapon attachments", "Reuse common part names when drawing Superb Warfare weapons.", Rule.SHARED),
    FURNITURE_PAGES("furniturePages", "Furniture pages", "Pack large Decocraft models in sections. Saves memory until first draw. Requires Furniture geometry.", Rule.SHARED);

    enum Rule { SHARED, COLD, COMPACT, EXPERIMENTAL, FEATURE }
    enum Choice { AUTO, ON, OFF }
    final String key, title, hint;
    final Rule rule;
    Optimization(String key, String title, String hint, Rule rule) {
        this.key=key; this.title=title; this.hint=hint; this.rule=rule;
    }

    enum Gpu { UNKNOWN, LOW, MEDIUM, HIGH, ULTRA }
    record Machine(long ramMiB, int threads, Gpu gpu, boolean dedicated) {
        Machine(long ramMiB,int threads) { this(ramMiB,threads,Gpu.UNKNOWN); }
        Machine(long ramMiB,int threads,Gpu gpu) { this(ramMiB,threads,gpu,false); }
        static Gpu readGpu(Path path,long ramMiB) { return fromHint(path,ramMiB,0).gpu; }
        static Machine fromHint(Path path,long ramMiB,int threads) {
            var unknown=new Machine(ramMiB,threads);
            try {
                if (!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS) || Files.size(path)>64 ||
                        Files.getLastModifiedTime(path).toMillis()<System.currentTimeMillis()-30L*86400000L)
                    return unknown;
                var lines=Files.readAllLines(path);
                boolean card=lines.size()==3 && lines.getLast().equals("dedicated");
                if ((lines.size()==2 || card) && ramMiB>0 && Long.toString(ramMiB).equals(lines.getFirst()))
                    return new Machine(ramMiB,threads,Gpu.valueOf(lines.get(1)),card);
            } catch (IOException | IllegalArgumentException ignored) { }
            return unknown;
        }
        static Machine detect() {
            return fromHint(Target.HOME.resolve(".exilecraft/render-tier"), MemoryMode.systemMiB(),
                    Runtime.getRuntime().availableProcessors());
        }
    }
    boolean auto(MemoryMode profile, Machine machine) {
        if (rule==Rule.EXPERIMENTAL) return false;
        if (rule==Rule.SHARED) return true;
        if (rule==Rule.FEATURE) {
            // Preserve presentation until the live benchmark clears a specific exclusion.
            if (this==HORIZONS) return profile.resolve(machine.ramMiB)!=MemoryMode.COMPACT;
            return true;
        }
        if (this==WORKERS && machine.threads>0 && machine.threads<4) return false;
        if (this==MIPS || this==DISTANCE || this==VORTEX || this==SHADERS)
            return GraphicsPolicy.cap(this,profile,machine);
        if (profile.resolve(machine.ramMiB)==MemoryMode.COMPACT) return true;
        // Leave visual detail alone in Standard. Reduce caches on memory- or CPU-limited PCs.
        return rule==Rule.COLD && ((machine.ramMiB>0 && machine.ramMiB<=12288)
                || (machine.threads>0 && machine.threads<=4));
    }

    Optimization requires() {
        return switch(this) {
            case PUNCHY, PUNCHY_GEO -> FIRST;
            case SNAPSHOTS -> PUNCHY;
            case POSE_KEYS -> SNAPSHOTS;
            case DECO_FACES, DECO_QUADS -> DECO;
            case VOLTAIC_BATCHES -> VOLTAIC_TURNS;
            case AIR_SCAN -> AMBIENCE;
            case FURNITURE_COLUMNS, FURNITURE_PAGES -> DECO_QUADS;
            case FURNITURE_INDEX, FURNITURE_TRANSFORMS -> DECO;
            case SKY, SHADERS -> IRIS;
            case LOCATIONS, SCOPE_PROBE -> TITLE;
            case COLD_CLIPS -> KEYS;
            case GEN_NAMES -> FOLDERS;
            default -> null;
        };
    }

    /** Store only explicit overrides. Auto is recalculated before every registration. */
    record Options(Map<Optimization,Choice> overrides) {
        static final Options AUTO=new Options(Map.of());
        Options { overrides=Map.copyOf(overrides); }
        Choice choice(Optimization option) { return overrides.getOrDefault(option,Choice.AUTO); }
        Options with(Optimization option, Choice value) {
            var result=new EnumMap<Optimization,Choice>(Optimization.class);
            result.putAll(overrides);
            if (value==Choice.AUTO) result.remove(option);
            else result.put(option,value);
            return new Options(result);
        }
        boolean automatic(Optimization option, MemoryMode profile, Machine machine) {
            if (choice(LIGHT)==Choice.ON && profile.resolve(machine.ramMiB)==MemoryMode.COMPACT) {
                switch (option) {
                    case TITLE, PHYSICS, RAIN, PARTICLES, EXPLOSIONS -> { return false; }
                    default -> { }
                }
            }
            return option.auto(profile,machine);
        }
        boolean enabled(Optimization option, MemoryMode profile, Machine machine) {
            if (option==LIGHT && profile.resolve(machine.ramMiB)!=MemoryMode.COMPACT) return false;
            if(option.requires()!=null && !enabled(option.requires(),profile,machine)) return false;
            return switch (choice(option)) {
                case AUTO -> automatic(option,profile,machine);
                case ON -> true;
                case OFF -> false;
            };
        }
        static boolean valid(Path path) {
            try {
                if(Files.notExists(path,LinkOption.NOFOLLOW_LINKS)) return true;
                if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS) || Files.size(path)>4096) return false;
                var seen=new HashSet<String>();
                for(String line:Files.readAllLines(path)) {
                    if(line.isBlank()) continue;
                    String[] parts=line.split("=", -1);
                    if(parts.length!=2 || !seen.add(parts[0]) || !Set.of("on","off").contains(parts[1])
                            || Arrays.stream(values()).noneMatch(o->o.key.equals(parts[0]))) return false;
                }
                return true;
            } catch(IOException ignored) { return false; }
        }
        static Options read(Path path) {
            try {
                if (!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS) || Files.size(path)>4096) return AUTO;
                var lines=Files.readAllLines(path);
                var result=AUTO;
                for (var o:values()) {
                    boolean yes=lines.contains(o.key+"=on"), no=lines.contains(o.key+"=off");
                    if (yes!=no) result=result.with(o,yes ? Choice.ON : Choice.OFF);
                }
                return result;
            } catch (IOException ignored) { return AUTO; }
        }
        void save(Path path) throws IOException {
            if(!valid(path)) throw new IOException("Unknown or conflicting optimization choices. Check "+path);
            MemoryMode.write(path,Arrays.stream(values()).filter(o->choice(o)!=Choice.AUTO)
                    .map(o->o.key+(choice(o)==Choice.ON?"=on":"=off")).collect(Collectors.joining("\n")));
        }

        // Send only deviations from unconfigured game defaults, even when all controls are Auto.
        Flags resolve(MemoryMode mode, Machine machine) { return resolve(mode,machine,true); }
        Flags resolve(MemoryMode mode, Machine machine, boolean supported) {
            var flags=new EnumMap<Optimization,Boolean>(Optimization.class);
            for (var option:values()) {
                if (option==CLOSE) continue; // Only the launcher acts on this preference.
                if (!supported && (option.rule==Rule.FEATURE || option.requires()!=null
                        || option.rule==Rule.EXPERIMENTAL || option==PACING || option==CLOUD_VECTORS)) continue;
                boolean enabled=enabled(option,mode,machine);
                if (option.rule==Rule.FEATURE && option!=TITLE) continue;
                boolean baseline=option==TITLE || option.rule==Rule.SHARED ||
                        (option.rule!=Rule.EXPERIMENTAL && mode.resolve(machine.ramMiB)==MemoryMode.COMPACT);
                if (enabled!=baseline || option==TEXTURES && choice(option)==Choice.OFF)
                    flags.put(option,enabled);
            }
            return new Flags(flags);
        }
    }

    /** A separate signature protects hand-edited profile arguments from future launcher updates. */
    record Flags(Map<Optimization,Boolean> flags) {
        static final Flags EMPTY=new Flags(Map.of());
        static final String MARKER=" -Dexilecraft.tuning=";
        Flags { flags=Map.copyOf(flags); }
        String args() {
            if(flags.isEmpty()) return "";
            StringBuilder signature=new StringBuilder(MARKER), args=new StringBuilder();
            for (var o:values()) if(flags.containsKey(o)) {
                if(signature.length()>MARKER.length()) signature.append(',');
                boolean value=flags.get(o);
                signature.append(value?'+':'-').append(o.key);
                args.append(" -Dexilecraft.optimize.").append(o.key).append('=').append(value);
            }
            return signature.append(args).toString();
        }
        static Flags parse(String args) {
            int at=args.indexOf(MARKER);
            if(at<0) return EMPTY;
            String raw=args.substring(at+MARKER.length()).split("\\s",2)[0];
            // A full set of manual choices can exceed 1 KiB. Keep the input bounded.
            if(raw.length()>2048) return EMPTY;
            var tokens=Arrays.asList(raw.split(","));
            var result=new EnumMap<Optimization,Boolean>(Optimization.class);
            for(var o:values()) {
                if(o==CLOSE || (o.rule==Rule.FEATURE && o!=TITLE)) continue;
                if(tokens.contains("+"+o.key)) result.put(o,true);
                if(tokens.contains("-"+o.key)) result.put(o,false);
            }
            return new Flags(result);
        }
    }
}
