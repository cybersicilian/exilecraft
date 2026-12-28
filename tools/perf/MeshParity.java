import java.util.List;
import java.util.Objects;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;

/** Compare the entire editable geometry, including the sharing of mutable corner vectors. */
final class MeshParity {
    private static void same(float a, float b) {
        assert Float.floatToRawIntBits(a) == Float.floatToRawIntBits(b);
    }

    private static void same(double a, double b) {
        assert Double.doubleToRawLongBits(a) == Double.doubleToRawLongBits(b);
    }

    private static void same(Vec3 a, Vec3 b) {
        same(a.x(), b.x());
        same(a.y(), b.y());
        same(a.z(), b.z());
    }

    private static void same(Vector3f a, Vector3f b) {
        same(a.x(), b.x());
        same(a.y(), b.y());
        same(a.z(), b.z());
    }

    private static int same(GeoCube a, GeoCube b) {
        same(a.pivot(), b.pivot());
        same(a.rotation(), b.rotation());
        same(a.size(), b.size());
        same(a.inflate(), b.inflate());
        assert a.mirror() == b.mirror() && a.quads().length == b.quads().length;
        var corners = new java.util.IdentityHashMap<Vector3f, Vector3f>();
        int vertices = 0;
        for (int j = 0; j < a.quads().length; j++) {
            GeoQuad x = a.quads()[j], y = b.quads()[j];
            if (x == null || y == null) {
                assert x == y;
                continue;
            }
            assert x.direction() == y.direction() && x.vertices().length == y.vertices().length;
            same(x.normal(), y.normal());
            for (int k = 0; k < x.vertices().length; k++) {
                var v = x.vertices()[k];
                var w = y.vertices()[k];
                assert v.position() != w.position();
                var saved = corners.get(v.position());
                if (saved == null) {
                    assert !corners.containsValue(w.position());
                    corners.put(v.position(), w.position());
                } else {
                    assert saved == w.position();
                }
                same(v.position(), w.position());
                same(v.texU(), w.texU());
                same(v.texV(), w.texV());
                vertices++;
            }
        }
        return vertices;
    }

    static int same(List<GeoBone> first, List<GeoBone> second, GeoBone parent) {
        assert first.size() == second.size();
        int vertices = 0;
        for (int i = 0; i < first.size(); i++) {
            GeoBone a = first.get(i), b = second.get(i);
            assert a != b && b.getParent() == parent && a.getName().equals(b.getName());
            same(a.getPivotX(), b.getPivotX());
            same(a.getPivotY(), b.getPivotY());
            same(a.getPivotZ(), b.getPivotZ());
            same(a.getRotX(), b.getRotX());
            same(a.getRotY(), b.getRotY());
            same(a.getRotZ(), b.getRotZ());
            same(a.getScaleX(), b.getScaleX());
            same(a.getScaleY(), b.getScaleY());
            same(a.getScaleZ(), b.getScaleZ());
            same(a.getPosX(), b.getPosX());
            same(a.getPosY(), b.getPosY());
            same(a.getPosZ(), b.getPosZ());
            assert Objects.equals(a.getInflate(), b.getInflate()) && Objects.equals(a.getMirror(), b.getMirror());
            assert Objects.equals(a.getReset(), b.getReset()) && a.isHidden() == b.isHidden();
            assert a.isHidingChildren() == b.isHidingChildren() && a.getCubes().size() == b.getCubes().size();
            for (int j = 0; j < a.getCubes().size(); j++)
                vertices += same(a.getCubes().get(j), b.getCubes().get(j));
            vertices += same(a.getChildBones(), b.getChildBones(), b);
        }
        return vertices;
    }
}
