import unittest

from mixin_statics import offenders_in

HEAD = "@Pseudo\n@Mixin(targets = \"a.B\", remap = false)\npublic abstract class XMixin {\n"


class MixinStaticsTests(unittest.TestCase):
    def test_public_static_field_is_refused(self):
        self.assertEqual(offenders_in(HEAD + "    public static final int EVERY = 8;\n}\n"), [(4, "EVERY")])

    def test_package_private_static_method_is_refused(self):
        self.assertEqual(offenders_in(HEAD + "    static int count(int a) {\n        return a;\n    }\n}\n"),
                         [(4, "count")])

    def test_private_and_shadowed_statics_pass(self):
        body = ("    private static final int IDLE_EVERY = 5;\n"
                "    @Shadow\n    public static boolean canTake(BlockState state) { throw new AssertionError(); }\n"
                "    @Shadow public static int SIZE;\n"
                "    @Overwrite\n    public static void run() {\n    }\n"
                "    public static class Holder {\n        public static int x = 1;\n    }\n}\n")
        self.assertEqual(offenders_in(HEAD + body), [])

    def test_accessor_interfaces_and_plain_classes_pass(self):
        accessor = "@Mixin(Foo.class)\npublic interface FooAccess {\n    static int[] face() { return null; }\n}\n"
        plain = "public final class SnowBatch {\n    public static final int EVERY = 8;\n}\n"
        self.assertEqual(offenders_in(accessor), [])
        self.assertEqual(offenders_in(plain), [])


if __name__ == "__main__":
    unittest.main()
