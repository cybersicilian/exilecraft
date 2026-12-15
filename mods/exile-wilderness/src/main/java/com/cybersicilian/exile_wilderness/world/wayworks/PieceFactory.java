package com.cybersicilian.exile_wilderness.world.wayworks;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/** Optional mod linkage. Names come from the Java adapters only, never from
 * world data. Bind once per signature. No invocation of a structure generator. */
final class PieceFactory {
    private PieceFactory() {}
    private record Signature(Class<?> type,String name,List<Class<?>> args) {}
    private static final Map<Signature,Executable> EXECUTABLES=new ConcurrentHashMap<>();
    private static final Map<Signature,Field> FIELDS=new ConcurrentHashMap<>();
    private static final Map<Class<?>,Class<?>> BOXES=Map.of(int.class,Integer.class,long.class,Long.class,
            double.class,Double.class,float.class,Float.class,boolean.class,Boolean.class);

    static Class<?> type(String path) {
        try {
            return Class.forName(path,false,PieceFactory.class.getClassLoader());
        } catch (ClassNotFoundException ex) {
            throw new IllegalStateException("Missing piece library "+path,ex);
        }
    }

    static Object field(Object object,String name) {
        var key=new Signature(object.getClass(),name,List.of());
        var f=FIELDS.computeIfAbsent(key,k->{
            for (Class<?> c=k.type;c!=null;c=c.getSuperclass()) {
                try {
                    var found=c.getDeclaredField(name);
                    found.setAccessible(true);
                    return found;
                } catch (NoSuchFieldException ignored) {}
            }
            throw new IllegalStateException("Missing piece setting "+k);
        });
        try { return f.get(object); }
        catch (IllegalAccessException ex) { throw new IllegalStateException(key.toString(),ex); }
    }

    static StructurePiece piece(String path,Object... args) {
        return (StructurePiece)call(type(path).asSubclass(StructurePiece.class),"<init>",args);
    }

    private static Executable bind(Signature key) {
        boolean ctor=key.name.equals("<init>");
        for (Class<?> c=key.type;c!=null;c=ctor ? null : c.getSuperclass()) {
            Executable[] options=ctor ? c.getDeclaredConstructors() : c.getDeclaredMethods();
            Executable match=null;
            outer: for (var member : options) {
                if (member.isSynthetic() || (!ctor && !member.getName().equals(key.name))) continue;
                var types=member.getParameterTypes();
                if (types.length!=key.args.size()) continue;
                for (int i=0;i<types.length;i++) {
                    var actual=key.args.get(i);
                    if (actual==Void.class ? types[i].isPrimitive() :
                            !BOXES.getOrDefault(types[i],types[i]).isAssignableFrom(actual)) continue outer;
                }
                if (match!=null) throw new IllegalStateException("Ambiguous piece binding "+key);
                match=member;
            }
            if (match!=null) {
                match.setAccessible(true);
                return match;
            }
        }
        // Mod interfaces supply defaults for spawn distance and landmark elevation.
        if (!ctor) {
            for (Method method : key.type.getMethods()) {
                if (!method.isDefault() || !method.getName().equals(key.name)) continue;
                var types=method.getParameterTypes();
                if (types.length!=key.args.size()) continue;
                boolean fits=true;
                for (int i=0;i<types.length;i++)
                    if (!BOXES.getOrDefault(types[i],types[i]).isAssignableFrom(key.args.get(i))) fits=false;
                if (fits) return method;
            }
        }
        throw new IllegalStateException("Unsupported piece binding "+key);
    }

    static Object call(Object receiver,String method,Object... args) {
        Class<?> owner=receiver instanceof Class<?> c ? c : receiver.getClass();
        var key=new Signature(owner,method,Arrays.stream(args)
                .<Class<?>>map(arg->arg==null ? Void.class : arg.getClass()).toList());
        var member=EXECUTABLES.computeIfAbsent(key,PieceFactory::bind);
        try {
            if (member instanceof Constructor<?> ctor) return ctor.newInstance(args);
            return ((Method)member).invoke(receiver,args);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Wayworks piece "+key,ex);
        }
    }

    static int surface(GenerationContext ctx,int x,int z,Heightmap.Types map) {
        return ctx.chunkGenerator().getFirstFreeHeight(x,z,map,ctx.heightAccessor(),ctx.randomState());
    }

    static BlockPos center(GenerationContext ctx) {
        int x=ctx.chunkPos().getMiddleBlockX(),z=ctx.chunkPos().getMiddleBlockZ();
        return new BlockPos(x,surface(ctx,x,z,Heightmap.Types.WORLD_SURFACE_WG),z);
    }

    static BoundingBox bounds(BlockPos pos,int radius,int down,int up) {
        return BoundingBox.fromCorners(pos.offset(-radius,-down,-radius),pos.offset(radius,up,radius));
    }
}
