// The two other candidate surfaces, for the syntax comparison (docs/quest-script.md § The language: Surface).
// S-expressions spell the same tree of lines with parentheses; JSON spells the syntax tree as keyed objects.
import { SkaldError, type Line } from "../src/core/lex.ts";
import type { SourceFile } from "../src/core/syntax.ts";

/** The tree of lines as S-expressions, one per line, indented as the text form is. */
export function toSexpr(lines: Line[], depth = 0): string {
  return lines
    .map((l) => {
      const pad = "  ".repeat(depth);
      const head = `${pad}(${l.words.join(" ")}`;
      return l.children.length === 0 ? `${head})` : `${head}\n${toSexpr(l.children, depth + 1)})`;
    })
    .join("\n");
}

/** Reads S-expressions back into the tree of lines the parser takes. */
export function readSexpr(text: string): Line[] {
  const root: Line = { line: 0, words: [], children: [] };
  const stack: Line[] = [root];
  let line = 1;
  const re = /\n|[()]|[^\s()]+/g;
  for (let m = re.exec(text); m !== null; m = re.exec(text)) {
    const tok = m[0];
    const top = stack[stack.length - 1];
    if (top === undefined) throw new SkaldError(line, "unbalanced `)`");
    if (tok === "\n") line++;
    else if (tok === "(") {
      const node: Line = { line, words: [], children: [] };
      top.children.push(node);
      stack.push(node);
    } else if (tok === ")") {
      if (stack.length === 1) throw new SkaldError(line, "unbalanced `)`");
      stack.pop();
    } else if (top.children.length > 0) throw new SkaldError(line, "words come before nested lists");
    else top.words.push(tok);
  }
  if (stack.length !== 1) throw new SkaldError(line, "unclosed `(`");
  return root.children;
}

/** The syntax tree as JSON, without source positions: what a model in structured-output mode would write. */
export function toJson(file: SourceFile, indent?: number): string {
  return JSON.stringify(file, (k, v: unknown) => (k === "line" ? undefined : v), indent);
}
