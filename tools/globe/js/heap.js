/** A binary min-heap of int values under float keys, for Dijkstra and A*. */
export class FloatHeap {
  constructor(cap = 1024) {
    this.key = new Float64Array(cap);
    this.val = new Int32Array(cap);
    this.n = 0;
  }
  grow() {
    const k = new Float64Array(this.key.length * 2);
    const v = new Int32Array(this.val.length * 2);
    k.set(this.key);
    v.set(this.val);
    this.key = k;
    this.val = v;
  }
  push(k, v) {
    if (this.n === this.key.length) this.grow();
    let i = this.n++;
    while (i > 0) {
      const p = (i - 1) >> 1;
      if (this.key[p] <= k) break;
      this.key[i] = this.key[p];
      this.val[i] = this.val[p];
      i = p;
    }
    this.key[i] = k;
    this.val[i] = v;
  }
  /** The smallest key, before pop. */
  peek() {
    return this.key[0];
  }
  pop() {
    const top = this.val[0];
    const lk = this.key[--this.n];
    const lv = this.val[this.n];
    let i = 0;
    for (;;) {
      let c = 2 * i + 1;
      if (c >= this.n) break;
      if (c + 1 < this.n && this.key[c + 1] < this.key[c]) c++;
      if (this.key[c] >= lk) break;
      this.key[i] = this.key[c];
      this.val[i] = this.val[c];
      i = c;
    }
    this.key[i] = lk;
    this.val[i] = lv;
    return top;
  }
  clear() {
    this.n = 0;
  }
}
