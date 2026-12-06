function word_to_u32(w) {
  let x = 0;
  for (let i = 0; w.$ === "WCon"; i++) {
    x |= Number(w.head) << i;
    w = w.tail;
  }
  return x >>> 0;
}

function u32_to_word(x) {
  let w = {$: "WNil"};
  for (let i = 31; i >= 0; i--) {
    w = {$: "WCon", head: ((x >>> i) & 1) === 1, tail: w};
  }
  return w;
}

function cmp_new(a, b) {
  return {$: a < b ? "LT" : a === b ? "EQ" : "GT"};
}

function tup_new(a, b) {
  return {$: "Tuple", fst: a, snd: b};
}

function nat_divmod(a, b) {
  return tup_new(b && Math.trunc(a / b), b ? a % b : a);
}

function nat_chk(n) {
  if (n > 281474976710655) {
    throw "curve: a Nat past the largest immediate 2^48-1";
  }
  return n;
}

function nat_in(n) {
  if (!Number.isInteger(n) || n < 0 || n > 2 ** 53) {
    throw "curve: expected a Nat host number: an integer from 0 to 2^53";
  }
  return n;
}

function f32_show(x) {
  let s = "nan";
  for (let p = 1; x === x && p <= 9 && f32_round(s) !== x; p += 1) {
    s = String(Number(x.toExponential(p - 1)));
  }
  return (Object.is(x, -0) ? "-0" : s).replace("Infinity", "inf");
}

function f32_bits(x) {
  return new Uint32Array(new Float32Array([x]).buffer)[0];
}

function f32_from_bits(u) {
  return new Float32Array(new Uint32Array([u]).buffer)[0];
}

function f32_read(s) {
  const re = /^[\t\n\v\f\r ]*[+-]?((\d+(?:\.\d*)?|\.\d+)(e[+-]?\d+)?|inf(inity)?|nan)$/i;
  return re.test(s) ? {$: "Some", value: f32_round(
    s.replace(/inf\w*/i, "Infinity"))} : {$: "None"};
}

const f32_round = function f32_round(s) {
  const d = Number(s), a = Math.abs(d), f = Math.fround(a), g = 2 * a - Math.min(f, 340282366920938500000000000000000000000);
  if (g === f || Math.fround(g) !== g || g === 1 / 0)
    return Math.sign(d) * f;
  let k = 0;
  while (a * 2 ** k % 1 !== 0)
    k += 1;
  const [, i, r, e] = /(\d*)\.?(\d*)(?:e([+-]?\d+))?$/i.exec(s), n = Number(e ?? 0) - r.length, x = BigInt(i + r) * 2n ** BigInt(k) * 10n ** BigInt(Math.max(n, 0)), y = BigInt(a * 2 ** k) * 10n ** BigInt(Math.max(-n, 0));
  return Math.sign(d) * (x === y || x > y !== g > f ? f : g);
};

const char_new = function char_new(c) {
  return c < 55296 ? String.fromCharCode(c) : c >= 57344 && c <= 1114111 ? String.fromCodePoint(c) : String.fromCharCode(56320, c >>> 22, c >>> 11 & 2047, c & 2047);
};

function char_len(s, at = 0) {
  const c = s.codePointAt(at);
  return c === 0xDC00 ? 4 : c > 0xFFFF ? 2 : 1;
}

function char_code(s) {
  return s.length < 4 ? s.codePointAt(0)
    : (s.charCodeAt(1) << 22 | s.charCodeAt(2) << 11 | s.charCodeAt(3)) >>> 0;
}

function string_contains(s, p) {
  // A match starts at a Char, not inside a packed U32 code.
  for (let at = 0; at <= s.length; at += char_len(s, at)) {
    if (s.startsWith(p, at)) {
      return true;
    }
  }
  return false;
}

function str_out(s) {
  return s.replace(/\uDC00[^]{3}/gu, "\uFFFD");
}

function str_in(s) {
  return s.replace(/\p{Cs}/gu, "\uFFFD");
}

// Array
// =====

function array_new(d, v, lgs) {
  if (d > 31 - lgs) {
    throw "curve: an array past the deepest block class 31 (depth + log2 words per cell)";
  }
  return Array(2 ** d).fill(v);
}

function array_node(a, b) {
  if (a.length !== b.length) {
    throw "curve: runtime fail-stop";
  }
  return a.concat(b);
}

function array_swap(a, i, v) {
  const old = a[i &= a.length - 1];
  a[i] = v;
  return tup_new(a, old);
}

// Run
// ===

function run_tail(f, x) {
  return {$: "$JMP", f: f.j?.f === f ? f.j : f, x};
}

function run_clo(j) {
  const f = (x) => run_loop(j(x));
  f.j = j;
  j.f = f;
  return f;
}

function run_loop(r) {
  while (r !== null && typeof r === "object" && r.$ === "$JMP") {
    r = r.f(r.x);
  }
  return r;
}

function run_lib(f, n) {
  return (...a) => a.length < n ? run_lib((...b) => f(...a, ...b), n - a.length)
    : run_loop(f(...a));
}

// A deep def runs on the JS stack to depth 1024, then as its generator,
// which yields each call it awaits and returns a value or its tail call.
let run_depth = 0;
const RUN_GEN = Object.getPrototypeOf(function* () {}).prototype;

function run_deep(g) {
  const st = [];
  for (let v; ;) {
    const r = g.next(v);
    v = r.value;
    if (!r.done) {
      st.push(g);
      g = v;
    } else if (RUN_GEN.isPrototypeOf(v)) {
      g = v;
    } else if (st.length === 0) {
      return v;
    } else {
      v = run_loop(v);
      g = st.pop();
    }
  }
}

// Effect
// ======

const $0eff = Object.create(null);
const io_file_append = new Set();

function io_eff(k, run) {
  if (arguments.length > 2) {
    throw new Error("curve: " + k + " takes no need: an effect that waits parks itself");
  }
  if (k in $0eff) {
    throw new Error("curve: two effects register " + k);
  }
  $0eff[k] = run;
}
// Program
// =======

function $ir_eval(_c_0, _f_0) {
  if (run_depth > 1023) {
    return run_deep($gen_ir_eval(_c_0,_f_0));
  }
  run_depth++;
  try {
    if (_c_0.$ === "Fact") {
      const _id_0 = _c_0["id"];
      return $ir_ask(_f_0, _id_0);
    } else if (_c_0.$ === "Not") {
      const _c_1 = _c_0["c"];
      return $ir_not3($$ir_eval(_c_1, _f_0));
    } else if (_c_0.$ === "All") {
      const _a_0 = _c_0["a"];
      const _b_0 = _c_0["b"];
      return $ir_and3($$ir_eval(_a_0, _f_0), $$ir_eval(_b_0, _f_0));
    } else {
      const _a_1 = _c_0["a"];
      const _b_1 = _c_0["b"];
      return $ir_or3($$ir_eval(_a_1, _f_0), $$ir_eval(_b_1, _f_0));
    }
  }
  finally {
    run_depth--;
  }
}

function* $gen_ir_eval(_c_0, _f_0) {
  if (_c_0.$ === "Fact") {
    const _id_0 = _c_0["id"];
    return $ir_ask(_f_0, _id_0);
  } else if (_c_0.$ === "Not") {
    const _c_1 = _c_0["c"];
    return $ir_not3((yield $gen_ir_eval(_c_1,_f_0)));
  } else if (_c_0.$ === "All") {
    const _a_0 = _c_0["a"];
    const _b_0 = _c_0["b"];
    return $ir_and3((yield $gen_ir_eval(_a_0,_f_0)), (yield $gen_ir_eval(_b_0,_f_0)));
  } else {
    const _a_1 = _c_0["a"];
    const _b_1 = _c_0["b"];
    return $ir_or3((yield $gen_ir_eval(_a_1,_f_0)), (yield $gen_ir_eval(_b_1,_f_0)));
  }
}

function $ir_patch_ask(_o_0, _base_0, _k_0) {
  if (run_depth > 1023) {
    return run_deep($gen_ir_patch_ask(_o_0,_base_0,_k_0));
  }
  run_depth++;
  try {
    if (_o_0.$ === "Base0") {
      return _base_0;
    } else {
      const _i_0 = _o_0["k"];
      const _v_0 = _o_0["v"];
      const _rest_0 = _o_0["rest"];
      return $ir_pick($$Nat_is_eq(_i_0, _k_0), _v_0, $$ir_patch_ask(_rest_0, _base_0, _k_0));
    }
  }
  finally {
    run_depth--;
  }
}

function* $gen_ir_patch_ask(_o_0, _base_0, _k_0) {
  if (_o_0.$ === "Base0") {
    return _base_0;
  } else {
    const _i_0 = _o_0["k"];
    const _v_0 = _o_0["v"];
    const _rest_0 = _o_0["rest"];
    return $ir_pick($$Nat_is_eq(_i_0, _k_0), _v_0, (yield $gen_ir_patch_ask(_rest_0,_base_0,_k_0)));
  }
}

function $ir_ends($0) {
  if (run_depth > 1023) {
    return run_deep($gen_ir_ends($0));
  }
  run_depth++;
  try {
    for (;;) {
      {
        const _f_0 = $0;
        if (_f_0.$ === "Ending") {
          return 1;
        } else if (_f_0.$ === "Lapse") {
          return 0;
        } else if (_f_0.$ === "Beat") {
          const _next_0 = _f_0["next"];
          $0 = _next_0;
          continue;
        } else {
          const _left_0 = _f_0["left"];
          const _right_0 = _f_0["right"];
          const _x_0 = $$ir_ends(_left_0);
          const _x_1 = $$ir_ends(_right_0);
          return nat_chk(_x_0 + _x_1);
        }
      }
    }
  }
  finally {
    run_depth--;
  }
}

function* $gen_ir_ends($0) {
  for (;;) {
    {
      const _f_0 = $0;
      if (_f_0.$ === "Ending") {
        return 1;
      } else if (_f_0.$ === "Lapse") {
        return 0;
      } else if (_f_0.$ === "Beat") {
        const _next_0 = _f_0["next"];
        $0 = _next_0;
        continue;
      } else {
        const _left_0 = _f_0["left"];
        const _right_0 = _f_0["right"];
        const _x_0 = (yield $gen_ir_ends(_left_0));
        const _x_1 = (yield $gen_ir_ends(_right_0));
        return nat_chk(_x_0 + _x_1);
      }
    }
  }
}

function $ir_ask(_f_0, _id_0) {
  if (run_depth > 1023) {
    return run_deep($gen_ir_ask(_f_0,_id_0));
  }
  run_depth++;
  try {
    if (_f_0.$ === "End") {
      return {$: "Dunno"};
    } else {
      const _i_0 = _f_0["id"];
      const _v_0 = _f_0["v"];
      const _rest_0 = _f_0["rest"];
      return $ir_same($$Nat_is_eq(_i_0, _id_0), _v_0, $$ir_ask(_rest_0, _id_0));
    }
  }
  finally {
    run_depth--;
  }
}

function* $gen_ir_ask(_f_0, _id_0) {
  if (_f_0.$ === "End") {
    return {$: "Dunno"};
  } else {
    const _i_0 = _f_0["id"];
    const _v_0 = _f_0["v"];
    const _rest_0 = _f_0["rest"];
    return $ir_same($$Nat_is_eq(_i_0, _id_0), _v_0, (yield $gen_ir_ask(_rest_0,_id_0)));
  }
}

function $ir_not3(_x_0) {
  if (_x_0.$ === "Yes") {
    return {$: "No"};
  } else if (_x_0.$ === "No") {
    return {$: "Yes"};
  } else {
    return {$: "Dunno"};
  }
}

function $ir_and3(_x_0, _y_0) {
  if (_x_0.$ === "Yes") {
    return _y_0;
  } else if (_x_0.$ === "No") {
    return {$: "No"};
  } else {
    if (_y_0.$ === "No") {
      return {$: "No"};
    } else {
      return {$: "Dunno"};
    }
  }
}

function $ir_or3(_x_0, _y_0) {
  if (_x_0.$ === "No") {
    return _y_0;
  } else if (_x_0.$ === "Yes") {
    return {$: "Yes"};
  } else {
    if (_y_0.$ === "Yes") {
      return {$: "Yes"};
    } else {
      return {$: "Dunno"};
    }
  }
}

function $ir_pick(_b_0, _v_0, _rest_0) {
  if (_b_0) {
    return _v_0;
  } else {
    return _rest_0;
  }
}

function $Nat_is_eq(_a_0, _b_0) {
  return $Cmp_is_eq(cmp_new(_a_0, _b_0));
}

function $ir_same(_b_0, _v_0, _rest_0) {
  if (_b_0) {
    return _v_0;
  } else {
    return _rest_0;
  }
}

function $Cmp_is_eq(_c_0) {
  if (_c_0.$ === "EQ") {
    return true;
  } else {
    return false;
  }
}

const $$ir_eval = $ir_eval;
const $$Nat_is_eq = $Nat_is_eq;
const $$ir_patch_ask = $ir_patch_ask;
const $$ir_ends = $ir_ends;
const $$ir_ask = $ir_ask;

// ABI
// ===

function abi_bind(abi, calls) {
  const out = Object.create(null);
  for (const e of abi.exports) {
    const call = calls[e.key];
    const n = e.params.length;
    out[e.key] = (...a) => {
      const at = "curve abi: " + e.key;
      if (a.length !== n) {
        throw new TypeError(at + " takes " + n + " argument(s), got " + a.length);
      }
      const xs = e.params.map(([k, t], i) => abi_value(abi, t, a[i], at + " argument " + k, true));
      return abi_value(abi, e.ret, call(...xs), at + " result", false);
    };
  }
  return Object.freeze(out);
}

function abi_value(abi, t, v, at, inward) {
  if (t.$ !== "fn") {
    abi_data(abi, t, v, at);
    return v;
  }
  if (typeof v !== "function") {
    throw new TypeError(at + ": expected a function, got " + abi_show(v));
  }
  return (...a) => {
    if (a.length !== 1) {
      throw new TypeError(at + ": a Curve function takes 1 argument, got " + a.length);
    }
    const x = abi_value(abi, t.arg, a[0], at + " argument", !inward);
    return abi_value(abi, t.ret, v(x), at + " result", inward);
  };
}

function abi_show(v) {
  return typeof v === "string" ? JSON.stringify(v) : typeof v === "bigint" ? v + "n"
    : typeof v === "number" || typeof v === "boolean" || v == null ? String(v)
    : Array.isArray(v) ? "an array"
    : typeof v === "object" && typeof v.$ === "string" ? "{$: " + JSON.stringify(v.$) + "}"
    : typeof v;
}

function abi_text(v) {
  return typeof v === "string" && (typeof v.isWellFormed === "function"
    ? v.isWellFormed() : !/\p{Cs}/u.test(v));
}

const ABI_LEAF = {
  nat: ["a Nat (a safe integer >= 0)", (v) => Number.isSafeInteger(v) && v >= 0],
  u32: ["a U32 (an integer from 0 to 4294967295)",
    (v) => Number.isInteger(v) && v >= 0 && v <= 4294967295],
  f32: ["an F32 (a number float32 holds exactly)",
    (v) => typeof v === "number" && (v !== v || Math.fround(v) === v)],
  bool: ["a boolean", (v) => typeof v === "boolean"],
  string: ["a well-formed string", abi_text],
  char: ["one code point", (v) => abi_text(v) && v.length !== 0 && v.length === String.fromCodePoint(v.codePointAt(0)).length],
};

function abi_subst(t, args) {
  switch (t.$) {
    case "param": return args[t.i];
    case "array": return { $: "array", of: abi_subst(t.of, args) };
    case "ref": return { $: "ref", fam: t.fam, args: t.args.map((a) => abi_subst(a, args)) };
    case "sum": return { $: "sum", ctrs: t.ctrs.map((c) => ({ tag: c.tag,
      fields: c.fields.map(([k, f]) => [k, abi_subst(f, args)]) })) };
    default: return t;
  }
}

const ABI_ARMS = new WeakMap();

function abi_arms(abi, t) {
  let memo = ABI_ARMS.get(abi);
  if (memo === undefined) {
    ABI_ARMS.set(abi, memo = new Map());
  }
  const key = JSON.stringify(t);
  let arms = memo.get(key);
  if (arms === undefined) {
    const cs = t.$ === "sum" ? t.ctrs : abi.families[t.fam].ctrs.map((c) =>
      abi_subst({ $: "sum", ctrs: [c] }, t.args).ctrs[0]);
    arms = new Map(cs.map((c) => [c.tag, c.fields]));
    memo.set(key, arms);
  }
  return arms;
}

function abi_path(node) {
  let s = "";
  for (; node !== null; node = node.up) {
    s = node.key + s;
  }
  return s;
}

function abi_data(abi, t0, v0, at) {
  const work = [{ t: t0, v: v0, up: null, key: "" }];
  const bad = (node, what) => {
    throw new TypeError(at + abi_path(node) + ": expected " + what + ", got " + abi_show(node.v));
  };
  while (work.length !== 0) {
    const node = work.pop();
    const { t, v } = node;
    const leaf = ABI_LEAF[t.$];
    if (leaf !== undefined) {
      if (!leaf[1](v)) {
        bad(node, leaf[0]);
      }
    } else if (t.$ === "array") {
      if (!Array.isArray(v) || v.length === 0 || (v.length & (v.length - 1)) !== 0) {
        bad(node, "an Array (a JS array whose length is a power of two)");
      }
      for (let i = v.length - 1; i >= 0; i--) {
        work.push({ t: t.of, v: v[i], up: node, key: "[" + i + "]" });
      }
    } else {
      const arms = abi_arms(abi, t);
      const tags = [...arms.keys()].map((k) => JSON.stringify(k)).join(" | ");
      if (typeof v !== "object" || v === null || Array.isArray(v)
        || !Object.hasOwn(v, "$") || !arms.has(v.$)) {
        bad(node, "{$: " + (tags || "never") + "}");
      }
      const fields = arms.get(v.$);
      const lost = fields.find(([k]) => !Object.hasOwn(v, k));
      const extra = Object.keys(v).length === fields.length + 1 && lost === undefined
        ? undefined : Object.keys(v).find((k) => k !== "$" && !fields.some(([f]) => f === k));
      if (lost !== undefined || extra !== undefined) {
        throw new TypeError(at + abi_path(node) + ": " + v.$ + [extra === undefined ? ""
          : " has no field " + JSON.stringify(extra), lost === undefined ? ""
          : " is missing field " + JSON.stringify(lost[0])].filter((x) => x).join(" and"));
      }
      for (let i = fields.length - 1; i >= 0; i--) {
        const [k, f] = fields[i];
        work.push({ t: f, v: v[k], up: node, key: "." + k });
      }
    }
  }
}

const ABI = {"families":[{"k":"ir:Cond","ts":"CurveCond","params":[],"ctrs":[{"tag":"Fact","fields":[["id",{"$":"nat"}]]},{"tag":"Not","fields":[["c",{"$":"ref","fam":0,"args":[]}]]},{"tag":"All","fields":[["a",{"$":"ref","fam":0,"args":[]}],["b",{"$":"ref","fam":0,"args":[]}]]},{"tag":"Any","fields":[["a",{"$":"ref","fam":0,"args":[]}],["b",{"$":"ref","fam":0,"args":[]}]]}]},{"k":"ir:Facts","ts":"CurveFacts","params":[],"ctrs":[{"tag":"Known","fields":[["id",{"$":"nat"}],["v",{"$":"ref","fam":2,"args":[]}],["rest",{"$":"ref","fam":1,"args":[]}]]},{"tag":"End","fields":[]}]},{"k":"ir:Tri","ts":"CurveTri","params":[],"ctrs":[{"tag":"Yes","fields":[]},{"tag":"No","fields":[]},{"tag":"Dunno","fields":[]}]},{"k":"ir:Over","ts":"CurveOver","params":[],"ctrs":[{"tag":"Base0","fields":[]},{"tag":"Set","fields":[["k",{"$":"nat"}],["v",{"$":"u32"}],["rest",{"$":"ref","fam":3,"args":[]}]]}]},{"k":"ir:Flow","ts":"CurveFlow","params":[],"ctrs":[{"tag":"Ending","fields":[["id",{"$":"nat"}]]},{"tag":"Lapse","fields":[]},{"tag":"Beat","fields":[["id",{"$":"nat"}],["next",{"$":"ref","fam":4,"args":[]}]]},{"tag":"Choice","fields":[["left",{"$":"ref","fam":4,"args":[]}],["right",{"$":"ref","fam":4,"args":[]}]]}]}],"exports":[{"key":"ir:eval","params":[["c",{"$":"ref","fam":0,"args":[]}],["f",{"$":"ref","fam":1,"args":[]}]],"ret":{"$":"ref","fam":2,"args":[]}},{"key":"ir:patch_ask","params":[["o",{"$":"ref","fam":3,"args":[]}],["base",{"$":"u32"}],["k",{"$":"nat"}]],"ret":{"$":"u32"}},{"key":"ir:ends","params":[["f",{"$":"ref","fam":4,"args":[]}]],"ret":{"$":"nat"}}]};

export default abi_bind(ABI, {
  "ir:eval": (...a) => run_loop($ir_eval(...a)),
  "ir:patch_ask": (...a) => run_loop($ir_patch_ask(...a)),
  "ir:ends": (...a) => run_loop($ir_ends(...a)),
});
