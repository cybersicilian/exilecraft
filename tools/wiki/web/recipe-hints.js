/* One non-interactive preview per page, including inside the native dialog layer.
   The control itself always works without hover, including touch and keyboard. */
"use strict";
const RecipeHints = (() => {
  function attach(dialog, {el, btn, icon, fmt}) {
    const tip = el("div", "recipe-hint");
    tip.id = "recipe-hint";
    tip.setAttribute("role", "tooltip");
    let source, timer;
    function hide() {
      clearTimeout(timer);
      source?.removeAttribute("aria-describedby");
      source = null;
      tip.remove();
    }
    function show(button, render) {
      if (!button.isConnected || (dialog.open && !dialog.contains(button))) return;
      function paint(content) {
        if (source !== button || !button.isConnected || dialog.open && !dialog.contains(button)) return;
        tip.replaceChildren(...content);
        (dialog.open ? dialog : document.body).append(tip);
        button.setAttribute("aria-describedby", tip.id);
        place(button);
      }
      const content = render();
      if (!content.then) return paint(content);
      paint([button.getAttribute("aria-label") || button.textContent]);
      content.then(paint, () => paint(["Couldn’t load ingredients. Try again."]));
    }
    function place(button) {
      const r = button.getBoundingClientRect();
      const win = document.documentElement, w = tip.offsetWidth, h = tip.offsetHeight;
      const panel = button.closest(".recipe-dialog, .recipe-pop, .cui")?.getBoundingClientRect();
      let x = Math.min(win.clientWidth - w - 8, r.left + (r.width - w) / 2);
      let y = r.bottom + 7;
      if (panel && panel.right + w + 18 < win.clientWidth) {
        x = panel.right + 9;
        y = Math.min(win.clientHeight - h - 8, r.top + (r.height - h) / 2);
      } else if (panel && panel.left > w + 18) {
        x = panel.left - w - 9;
        y = Math.min(win.clientHeight - h - 8, r.top + (r.height - h) / 2);
      } else if (y + h > win.clientHeight - 8) y = r.top - h - 7;
      tip.style.left = Math.max(8, x) + "px";
      tip.style.top = Math.max(8, y) + "px";
    }
    function start(button, render, wait) {
      if (source === button) return;
      hide();
      source = button;
      if (wait) timer = setTimeout(() => show(button, render), wait);
      else show(button, render);
    }
    // Filter results and advancement previews arrive after the initial render.
    function delegate(selector, render) {
      function observe(type, on) {
        document.addEventListener(type, e => {
          const button = e.target.closest?.(selector);
          if (!button || button.contains(e.relatedTarget)) return;
          if (!on) {
            if (source === button) hide();
          } else if (type === "focusin" ? button.matches(":focus-visible") :
            e.pointerType !== "touch" && !e.buttons) {
            start(button, () => render(button), type === "focusin" ? 0 : 180);
          }
        });
      }
      observe("pointerover", true);
      observe("pointerout", false);
      observe("focusin", true);
      observe("focusout", false);
    }
    function describe(button, render, delay = 160) {
      const stop = () => { if (source === button) hide(); };
      button.addEventListener("pointerenter", e => {
        if (e.pointerType !== "touch" && !e.buttons) start(button, render, delay);
      });
      button.addEventListener("pointerleave", stop);
      button.addEventListener("focus", () => {
        if (button.matches(":focus-visible")) start(button, render, 0);
      });
      button.addEventListener("blur", stop);
      return button;
    }
    document.addEventListener("pointerdown", hide, true);
    document.addEventListener("keydown", e => {
      if (e.key === "Escape" && source && tip.isConnected) {
        e.preventDefault();
        hide();
      }
    }, true);
    window.addEventListener("scroll", () => {
      if (!source?.matches(":hover, :focus-visible")) hide();
      else if (tip.isConnected) {
        const bounds = source.getBoundingClientRect(), list = source.closest(".choice-list, .recipe-pop");
        const clip = list?.getBoundingClientRect() || {top: 0, bottom: innerHeight};
        if (bounds.bottom <= clip.top || bounds.top >= clip.bottom) hide();
        else place(source);
      }
    }, true);
    window.addEventListener("resize", hide);

    function tagName(tag) {
      const pos = tag.id.indexOf(":") + 1;
      return el("span", "tag-name", el("span", "tag-symbol", "#"),
        el("span", "tag-path", el("span", "tag-namespace", tag.id.slice(0, pos)),
          el("wbr"), el("strong", "", tag.id.slice(pos))));
    }
    function examples(tag, slot, amount = "") {
      const all = new Set(tag ? tag.members : slot.options);
      const matches = slot.options.filter(i => !i.missing && all.has(i));
      const fluid = tag ? tag.fluid : slot.options[0]?.fluid;
      const noun = slot.kind || (fluid ? "fluid" : "item");
      const count = fmt(all.size) + " " + noun + (all.size === 1 ? "" : "s");
      const note = matches.length === all.size ? count : fmt(matches.length) + " of " + count + " match this recipe";
      const title = el("div", "hint-head", tag ? tagName(tag) : "Ingredient Choices");
      const list = el("div", "hint-examples");
      const shown = matches.slice(0, 3);
      for (const item of shown) list.append(el("div", "", icon(item), item.name));
      const more = matches.length - shown.length;
      if (more) list.append(el("small", "", "+" + fmt(more) + " more"));
      return [title, el("span", "hint-note", amount ? amount + " · " + note : note), list];
    }
    function tagButton(tag, slot, open, cls = "") {
      const count = fmt(tag.members.length);
      const button = btn("tag-open " + cls, "View #" + tag.id + " (" + count + ")", open,
        tagName(tag), el("span", "tag-size", count));
      button.dataset.tag = tag.id;
      button.setAttribute("aria-haspopup", "dialog");
      return describe(button, () => examples(tag, slot));
    }
    function swapButton(slot, open) {
      const first = slot.options[0], more = fmt(slot.options.length - 1);
      const label = "Choose " + first.name + " or " + more + (slot.options.length === 2 ? " alternative" : " alternatives");
      const button = btn("tag-open choice-swap", label, open, el("span", "tag-symbol", "⇄"),
        icon(first), el("span", "swap-name", first.name), el("span", "tag-size", "+" + more));
      button.setAttribute("aria-haspopup", "dialog");
      return describe(button, () => examples(null, slot));
    }
    return {describe, delegate, hide, examples, tagName, tagButton, swapButton};
  }
  return {attach};
})();
