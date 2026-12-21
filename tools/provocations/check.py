#!/usr/bin/env python3
"""Exercise the shipped provocation rows against the pure Java rule without Gradle."""
import json
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
rows = json.loads((root / 'mods/exile-core/src/main/resources/data/exile_core/exile/provocations/default.json').read_text())['rows']
assert {r['id'] for r in rows} == {'felling', 'over_hunting', 'deep_drilling'}
statements = []
for r in rows:
    assert 0 < r['warn_at'] < r['spawn_at'] and r['entities'] and r['warning_cue']
    args = ', '.join([json.dumps(r['id']), str(r['min_act']), str(r['warn_at']), str(r['spawn_at']),
                      str(r['cooldown_ticks']) + 'L', json.dumps(r['warning_cue']),
                      'List.of(' + ', '.join(json.dumps(e) for e in r['entities']) + ')',
                      str(r['count']), json.dumps(r.get('drop', ''))])
    statements.append('check(new Row(' + args + '));')
source = '''
import java.util.List;
import com.cybersicilian.exile.rules.ProvocationRules.*;
public class CheckProvocations {
  static void expect(Outcome actual, Outcome expected) {
    if (actual != expected) throw new AssertionError(actual + " != " + expected);
  }
  static void check(Row row) {
    Tracker t = new Tracker();
    expect(t.record(1, row, row.warnAt() - 1, row.minAct(), 0).outcome(), Outcome.QUIET);
    expect(t.record(1, row, 1, row.minAct(), 1).outcome(), Outcome.WARN);
    expect(t.record(1, row, row.spawnAt() - row.warnAt(), row.minAct(), 2).outcome(), Outcome.SPAWN);
    expect(t.record(1, row, row.spawnAt(), row.minAct(), 3).outcome(), Outcome.QUIET);
    Tracker bulk = new Tracker();
    expect(bulk.record(1, row, Integer.MAX_VALUE, row.minAct(), 0).outcome(), Outcome.WARN);
    expect(bulk.record(1, row, 1, row.minAct(), 1).outcome(), Outcome.SPAWN);
    if (row.minAct() > 1) expect(new Tracker().record(1, row, row.spawnAt(), row.minAct() - 1, 0).outcome(), Outcome.QUIET);
    System.out.println(row.id() + ": warning, spawn, cooldown and bulk warning OK");
  }
  public static void main(String[] args) { %s }
}
''' % '\n'.join(statements)
with tempfile.TemporaryDirectory() as tmp:
    harness = Path(tmp) / 'CheckProvocations.java'
    harness.write_text(source)
    rule = root / 'libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/ProvocationRules.java'
    subprocess.run(['javac', '-d', tmp, str(rule), str(harness)], check=True)
    subprocess.run(['java', '-cp', tmp, 'CheckProvocations'], check=True)
