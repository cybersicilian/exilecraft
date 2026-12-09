#!/usr/bin/env bun
// skald check <file.skald>...          parse, lower and check; print diagnostics; exit 1 on an error
// skald build <file.skald> [-o out]    the same, then write the IR as JSON (stdout without -o)
import { compile, formatDiagnostics, hasErrors } from "./core/compile.ts";
import { realm } from "./vocab/realm.ts";

const VOCABULARIES = [realm];
const USAGE = "usage: skald check <file.skald>... | skald build <file.skald> [-o <out.json>]";

async function main(argv: string[]): Promise<number> {
  const [command, ...args] = argv;
  if (command === "check" && args.length > 0) {
    let failed = false;
    for (const path of args) {
      const result = compile(await Bun.file(path).text(), VOCABULARIES);
      if (result.diagnostics.length > 0) console.error(formatDiagnostics(path, result.diagnostics));
      failed ||= hasErrors(result);
    }
    return failed ? 1 : 0;
  }
  if (command === "build" && (args.length === 1 || (args.length === 3 && args[1] === "-o"))) {
    const [path, , out] = args;
    if (path === undefined) return usage();
    const result = compile(await Bun.file(path).text(), VOCABULARIES);
    if (result.diagnostics.length > 0) console.error(formatDiagnostics(path, result.diagnostics));
    if (hasErrors(result) || result.ir === null) return 1;
    const json = `${JSON.stringify(result.ir, null, 2)}\n`;
    if (out === undefined) process.stdout.write(json);
    else await Bun.write(out, json);
    return 0;
  }
  return usage();
}

function usage(): number {
  console.error(USAGE);
  return 2;
}

process.exit(await main(process.argv.slice(2)));
