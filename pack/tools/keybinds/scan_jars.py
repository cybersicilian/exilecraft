#!/usr/bin/env python3
"""Read each key binding's conflict context out of the mods' bytecode (#205, #234).

    python3 pack/tools/keybinds/scan_jars.py pack-run/client/mods     # writes contexts.tsv beside this file

A binding built as ``new KeyMapping(name, KeyConflictContext.GUI, ...)`` is GUI-only and never clashes with an
in-game key on the same button; one built without a context is UNIVERSAL. Only bindings whose name and context are
constants in the constructor call are found; the rest stay "unknown" and keybinds.py treats them as in-game, which is
the cautious reading. Exile Core's runtime report (logs/exile-keys.tsv, read with keybinds.py --report) is exact and
replaces this file's guesses.

    python3 pack/tools/keybinds/scan_jars.py --missing pack-run/client/mods   # bindings in the jars that defaults.txt lacks

``--missing`` (#2219) finds every KeyMapping a mod builds with a constant name, not only the ones already in
defaults.txt, and prints a ``name:key`` line (the mod's constant default, when it is one) for each that defaults.txt
does not list, so a mod added later cannot hide its clashes from keybinds.py. Review the lines, append them to
defaults.txt, then rerun this scan and keybinds.py. It writes nothing.

Needs javap (any JDK). Reads jars only; runs no mod code.
"""
import os, re, subprocess, sys, tempfile, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "contexts.tsv")
LDC = re.compile(r"ldc(?:_w)?\s+#\d+\s+// String (\S+)$")
CTX = re.compile(r"getstatic\s+#\d+\s+// Field net/neoforged/neoforge/client/settings/KeyConflictContext\.(\w+)")
NEW = re.compile(r"invokespecial\s+#\d+\s+// Method net/minecraft/client/KeyMapping\.\"<init>\":\((\S*)\)V")


def names():
    out = set()
    for line in open(os.path.join(HERE, "defaults.txt")):
        if line.strip() and not line.startswith("#"):
            out.add(line.split(":", 1)[0])
    return out


def scan_class(data_path, wanted):
    """name -> context for each KeyMapping constructed in one class file."""
    text = subprocess.run(["javap", "-c", "-p", data_path], capture_output=True, text=True).stdout
    found, last_name, last_ctx = {}, None, None
    for line in text.splitlines():
        m = LDC.search(line)
        if m:
            if m.group(1) in wanted:
                last_name, last_ctx = m.group(1), None
            continue
        m = CTX.search(line)
        if m and last_name:
            last_ctx = m.group(1)
            continue
        m = NEW.search(line)
        if m and last_name:
            has_ctx = "IKeyConflictContext" in m.group(1)
            found[last_name] = (last_ctx or "custom") if has_ctx else "UNIVERSAL"
            last_name = None
    return found


NEW_KM = re.compile(r"new\s+#\d+\s+// class net/minecraft/client/KeyMapping$")
INT = re.compile(r"^\s*\d+:\s+(?:bipush|sipush)\s+(-?\d+)|^\s*\d+:\s+iconst_(\d)$|ldc(?:_w)?\s+#\d+\s+// int (-?\d+)")
TYPE = re.compile(r"InputConstants\$Type\.(\w+)")

# GLFW key codes to options.txt names, for the keys mods bind by default.
GLFW = {**{c: f"key.keyboard.{chr(c).lower()}" for c in range(65, 91)},
        **{c: f"key.keyboard.{chr(c)}" for c in range(48, 58)},
        **{290 + i: f"key.keyboard.f{i + 1}" for i in range(12)},
        32: "key.keyboard.space", 256: "key.keyboard.escape", 258: "key.keyboard.tab", 259: "key.keyboard.backspace",
        262: "key.keyboard.right", 263: "key.keyboard.left", 264: "key.keyboard.down", 265: "key.keyboard.up",
        96: "key.keyboard.grave.accent", 44: "key.keyboard.comma", 46: "key.keyboard.period", 47: "key.keyboard.slash",
        59: "key.keyboard.semicolon", 39: "key.keyboard.apostrophe", 91: "key.keyboard.left.bracket",
        93: "key.keyboard.right.bracket", 92: "key.keyboard.backslash", 45: "key.keyboard.minus", 61: "key.keyboard.equal",
        -1: "key.keyboard.unknown"}


def scan_all(data_path):
    """Every KeyMapping built with a constant name in one class file: name -> (context, default key name or '?')."""
    text = subprocess.run(["javap", "-c", "-p", data_path], capture_output=True, text=True).stdout
    found, cur = {}, None
    for line in text.splitlines():
        if NEW_KM.search(line):
            cur = {"name": None, "ctx": None, "code": None, "type": "KEYSYM"}
            continue
        if cur is None:
            continue
        m = LDC.search(line)
        if m:
            cur["name"] = cur["name"] or m.group(1)
            continue
        m = CTX.search(line)
        if m:
            cur["ctx"] = m.group(1)
            continue
        m = TYPE.search(line)
        if m:
            cur["type"] = m.group(1)
            continue
        m = INT.search(line)
        if m:
            cur["code"] = int(next(g for g in m.groups() if g is not None))
            continue
        m = NEW.search(line)
        if m:
            if cur["name"] and cur["name"].startswith(("key.", "keybind", "keybinds")) or cur["name"] and "key" in cur["name"]:
                if cur["type"] == "MOUSE":
                    default = {0: "key.mouse.left", 1: "key.mouse.right", 2: "key.mouse.middle"}.get(cur["code"], "?")
                else:
                    default = GLFW.get(cur["code"], "?")
                has_ctx = "IKeyConflictContext" in m.group(1)
                found[cur["name"]] = ((cur["ctx"] or "custom") if has_ctx else "UNIVERSAL", default)
            cur = None
    return found


def missing(mods):
    """Print name:default for every binding in the jars that defaults.txt does not list."""
    have, out = names(), {}
    with tempfile.TemporaryDirectory() as tmp:
        for jar in sorted(os.listdir(mods)):
            if not jar.endswith(".jar"):
                continue
            with zipfile.ZipFile(os.path.join(mods, jar)) as z:
                for n in z.namelist():
                    if not n.endswith(".class"):
                        continue
                    b = z.read(n)
                    if b"net/minecraft/client/KeyMapping" not in b:
                        continue
                    p = os.path.join(tmp, "c.class")
                    open(p, "wb").write(b)
                    for name, (ctx, key) in scan_all(p).items():
                        if name not in have:
                            out[name] = (key, ctx, jar)
    for name in sorted(out):
        key, ctx, jar = out[name]
        print(f"{name}:{key}\t# {ctx}, {jar}")
    print(f"# {len(out)} bindings in the jars are missing from defaults.txt (a '?' default is not a constant: read it from the game report)", file=sys.stderr)


def main():
    if len(sys.argv) == 3 and sys.argv[1] == "--missing":
        return missing(sys.argv[2])
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    mods, wanted, result = sys.argv[1], names(), {}
    with tempfile.TemporaryDirectory() as tmp:
        for jar in sorted(os.listdir(mods)):
            if not jar.endswith(".jar"):
                continue
            with zipfile.ZipFile(os.path.join(mods, jar)) as z:
                for n in z.namelist():
                    if not n.endswith(".class"):
                        continue
                    b = z.read(n)
                    if b"net/minecraft/client/KeyMapping" not in b or not any(k.encode() in b for k in wanted):
                        continue
                    p = os.path.join(tmp, "c.class")
                    open(p, "wb").write(b)
                    for name, ctx in scan_class(p, wanted).items():
                        result[name] = (ctx, jar)
    with open(OUT, "w") as f:
        f.write("# binding\tcontext\tjar  (scan_jars.py; unknown means read as in-game)\n")
        for name in sorted(wanted):
            ctx, jar = result.get(name, ("unknown", ""))
            f.write(f"{name}\t{ctx}\t{jar}\n")
    print(f"{len(result)} of {len(wanted)} bindings read; wrote {os.path.relpath(OUT)}")


if __name__ == "__main__":
    main()
