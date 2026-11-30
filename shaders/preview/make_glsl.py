#!/usr/bin/env python3
"""Turn an Exile Lantern program into WebGL2 (GLSL ES 3.00) for the offline preview (preview.js)."""
import os, re, sys, json
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import build

def es(prog, dim, extra=(), stage="FSH"):
    file, defines = build.PROGRAMS[prog]
    head = [f"#define DIMENSION {dim}", f"#define {stage}"] + [f"#define {d}" for d in defines] + [f"#define {d}" for d in extra]
    src = "\n".join(head) + "\n" + f'#include "/program/{file}.glsl"\n'
    tmp = os.path.join(build.SHADERS, "_preview_tmp.glsl")
    open(tmp, "w").write(src)
    try:
        out = build.expand(tmp, build.SHADERS)
    finally:
        os.remove(tmp)
    # Comment blocks with directives would confuse nothing in WebGL, but strip the const-bool mipmap line.
    out = re.sub(r"const bool colortex0MipmapEnabled = true;", "", out)
    return "#version 300 es\nprecision highp float;\nprecision highp int;\n" + out

if __name__ == "__main__":
    jobs = {
        "sky_overworld": es("gbuffers_skybasic", 0),
        "final_overworld": es("final", 0),
        "final_nether": es("final", 1),
        "final_end": es("final", 2),
    }
    json.dump(jobs, open(sys.argv[1], "w"))
