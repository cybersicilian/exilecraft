// The text surface's lexer: one statement per line, two-space indentation, words split on spaces.
// It reads a file into a tree of lines in one pass; the parser never looks back.

/** A source position, kept on every node so errors point at lines. */
export interface At {
  line: number;
}

/** One line of source: its words and the lines indented under it. */
export interface Line extends At {
  words: string[];
  children: Line[];
}

/** A problem in a source file, at a line. */
export class SkaldError extends Error {
  constructor(
    readonly line: number,
    message: string,
  ) {
    super(`line ${line}: ${message}`);
  }
}

const INDENT = 2;

/** Reads source text into its tree of lines. Blank lines and `#` comment lines are skipped. */
export function readLines(source: string): Line[] {
  const root: Line = { line: 0, words: [], children: [] };
  const open: Line[] = [root];
  source.split("\n").forEach((raw, index) => {
    const line = index + 1;
    const text = raw.replace(/\r$/, "");
    if (text.includes("\t")) throw new SkaldError(line, "tabs are not allowed; indent with two spaces");
    const body = text.trimStart();
    if (body === "" || body.startsWith("#")) return;
    const spaces = text.length - body.length;
    if (spaces % INDENT !== 0) throw new SkaldError(line, `indentation must be a multiple of ${INDENT} spaces`);
    const depth = spaces / INDENT;
    if (depth > open.length - 1) throw new SkaldError(line, "indented more than one level past the line above");
    open.length = depth + 1;
    const node: Line = { line, words: body.trimEnd().split(/ +/), children: [] };
    const parent = open[depth];
    if (parent === undefined) throw new SkaldError(line, "indentation has no parent line");
    parent.children.push(node);
    open.push(node);
  });
  return root.children;
}

/** The keyword of a line: its first word. */
export function keyword(l: Line): string {
  return l.words[0] ?? "";
}

/** The words after the keyword. */
export function rest(l: Line): string[] {
  return l.words.slice(1);
}
