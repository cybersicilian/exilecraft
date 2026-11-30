#!/usr/bin/env python3
"""Read each key binding's conflict context out of the mods' bytecode (#205, #234).

    python3 pack/tools/keybinds/scan_jars.py pack-run/client/mods     # writes contexts.tsv beside this file

A binding built as ``new KeyMapping(name, KeyConflictContext.GUI, ...)`` is GUI-only and never clashes with an
in-game key on the same button; one built without a context is UNIVERSAL. Only bindings whose name and context are
constants in the constructor call are found; the rest stay "unknown" and keybinds.py treats them as in-game, which is
the cautious reading. Exile Core's runtime report (logs/exile-keys.tsv, read with keybinds.py --report) is exact and
replaces this file's guesses.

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


def main():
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
