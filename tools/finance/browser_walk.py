"""Serial local checks. One Chrome process, fresh contexts for each page."""
from contextlib import contextmanager
import json
import os
import subprocess


@contextmanager
def browser_walk(script):
    if not script:
        yield None
        return
    selected = {s.strip() for s in os.environ.get("FINANCE_SCENARIOS","").split(",") if s.strip()}
    checked = set()
    with subprocess.Popen(["node",script,"--serial"], text=True, stdin=subprocess.PIPE,
                          stdout=subprocess.PIPE) as proc:
        def show(site, scenario):
            if selected and scenario not in selected:
                return
            print(json.dumps([site,scenario]),file=proc.stdin,flush=True)
            response = proc.stdout.readline().strip()
            if response != f"Responsive {scenario} 1320 390 320":
                raise RuntimeError(f"Incomplete browser walk for {scenario}: {response}")
            print(response,flush=True)
            checked.add(scenario)

        try:
            yield show
            if not checked or selected - checked:
                raise RuntimeError(f"Missing browser checks: {selected-checked}")
        finally:
            # EOF exits the read loop and closes this test's temporary profile.
            proc.stdin.close()
    if proc.returncode:
        raise subprocess.CalledProcessError(proc.returncode,proc.args)
