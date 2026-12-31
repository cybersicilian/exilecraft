/* One shared description per page. Actionable examples live beside the
   tooltip, so keyboard focus never enters a role=tooltip element. */
"use strict";
const RecipeHints = (() => {
  function attach(dialog, {el, btn, icon, fmt}) {
    const tip = el("div", "recipe-hint");
    const description = el("div", "hint-description");
    description.id = "recipe-hint";
    description.setAttribute("role", "tooltip");
    let source, timer, leaving, restoring;
    const inside = node => tip.contains(node);
    function hide() {
      clearTimeout(timer);
      clearTimeout(leaving);
      if (source) {
        const ids = (source.getAttribute("aria-describedby") || "").split(" ").filter(id => id && id !== description.id);
        if (ids.length) source.setAttribute("aria-describedby", ids.join(" "));
        else source.removeAttribute("aria-describedby");
      }
      source = null;
      tip.remove();
    }
    function leave() {
      clearTimeout(leaving);
      if (!tip.querySelector("a")) return hide();
      leaving = setTimeout(() => {
        if (!tip.matches(":hover, :focus-within")) hide();
      }, 240);
    }
    function back() {
      const button = source;
      hide();
      restoring = true;
      button?.focus({preventScroll: true});
      restoring = false;
    }
    function show(button, render) {
      if (!button.isConnected || (dialog.open && !dialog.contains(button))) return;
      function paint(content) {
        if (source !== button || !button.isConnected || dialog.open && !dialog.contains(button)) return;
        const examples = content.find(node => node?.classList?.contains("hint-examples"));
        description.replaceChildren(...content.filter(child => child !== examples));
        tip.replaceChildren(description);
        if (examples) {
          if (examples.querySelector("a")) {
            description.append(el("span", "chain-live", Array.from(examples.children, child => child.textContent).join(", ")));
            tip.append(examples);
          } else description.append(examples);
        }
        (dialog.open ? dialog : document.body).append(tip);
        const ids = new Set((button.getAttribute("aria-describedby") || "").split(" ").filter(Boolean));
        ids.add(description.id);
        button.setAttribute("aria-describedby", [...ids].join(" "));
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
      const panel = !tip.querySelector("a") && button.closest(".recipe-dialog, .recipe-pop, .cui")?.getBoundingClientRect();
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
      clearTimeout(leaving);
      if (restoring || source === button) return;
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
            if (source === button) leave();
          } else if (type === "focusin" ? button.matches(":focus-visible") :
            e.pointerType !== "touch" && !e.buttons) {
            start(button, () => render(button), type === "focusin" ? 0 : 180);
          }
        });
      }
      // Opening a dialog or filtering results can move a different
      // control under a stationary pointer. Only a real move requests a hint.
      observe("pointermove", true);
      observe("pointerout", false);
      observe("focusin", true);
      observe("focusout", false);
    }
    function describe(button, render, delay = 160) {
      const stop = () => { if (source === button) leave(); };
      button.addEventListener("pointermove", e => {
        if (e.pointerType !== "touch" && !e.buttons) start(button, render, delay);
      });
      button.addEventListener("pointerleave", stop);
      button.addEventListener("focus", () => {
        if (button.matches(":focus-visible")) start(button, render, 0);
      });
      button.addEventListener("blur", stop);
      return button;
    }
    tip.addEventListener("pointerenter", () => clearTimeout(leaving));
    tip.addEventListener("focusin", () => clearTimeout(leaving));
    tip.addEventListener("pointerleave", leave);
    document.addEventListener("pointerdown", e => { if (!inside(e.target)) hide(); }, true);
    document.addEventListener("focusin", e => {
      if (source && !inside(e.target) && !source.contains(e.target)) hide();
    }, true);
    document.addEventListener("keydown", e => {
      if (!source || !tip.isConnected) return;
      if (e.key === "Escape") {
        e.preventDefault();
        if (inside(e.target)) back();
        else hide();
      } else if (e.key === "Tab") {
        const links = tip.querySelectorAll("a");
        if (e.target === source && !e.shiftKey && links.length) {
          e.preventDefault();
          links[0].focus();
        } else if (e.shiftKey && e.target === links[0]) {
          e.preventDefault();
          back();
        } else if (!e.shiftKey && e.target === links[links.length - 1]) {
          back(); // Continue in document order after the original control.
        }
      }
    }, true);
    window.addEventListener("scroll", () => {
      if (!source?.isConnected || (!source.matches(":hover, :focus-visible") && !tip.matches(":hover, :focus-within"))) hide();
      else if (tip.isConnected) {
        const bounds = source.getBoundingClientRect(), list = source.closest(".choice-list, .recipe-pop");
        const clip = list?.getBoundingClientRect() || {top: 0, bottom: innerHeight};
        if (bounds.bottom <= clip.top || bounds.top >= clip.bottom) hide();
        else place(source);
      }
    }, true);
    window.addEventListener("resize", hide);

    function tagName(tag) {
      const symbol = el("span", "tag-symbol", "#");
      symbol.setAttribute("aria-hidden", "true");
      return el("span", "tag-name", symbol, el("strong", "", tag.label || tag.id));
    }
    function tagTitle(tag) {
      const raw = el("small", "tag-path", "#" + tag.id);
      return el("span", "tag-title", tagName(tag), raw);
    }
    function examples(tag, slot, amount = "") {
      const all = new Set(tag ? tag.members : slot.options);
      const matches = slot.options.filter(i => !i.missing && all.has(i));
      const fluid = tag ? tag.fluid : slot.options[0]?.fluid;
      const noun = slot.kind || (fluid ? "fluid" : "item");
      const count = fmt(all.size) + " " + noun + (all.size === 1 ? "" : "s");
      const note = matches.length === all.size ? count : fmt(matches.length) + " of " + count + " match this recipe";
      const title = el("div", "hint-head", tag ? tagTitle(tag) : "Ingredient Choices");
      const list = el("div", "hint-examples");
      const shown = matches.sort((a, b) => Number(!!a.hidden) - Number(!!b.hidden)).slice(0, 3);
      for (const item of shown) {
        const example = el(item.url ? "a" : "div", "", icon(item), item.name);
        if (item.hidden) example.append(el("small", "viewer-hidden", "Hidden from the recipe viewer"));
        if (item.url) example.href = item.url;
        list.append(example);
      }
      const more = matches.length - shown.length;
      if (more) list.append(el("small", "", "+" + fmt(more) + " more"));
      return [title, el("span", "hint-note", amount ? amount + " · " + note : note), list];
    }
    function tagButton(tag, slot, open, cls = "") {
      const count = fmt(tag.members.length);
      const button = btn("tag-open " + cls, (tag.label || "View") + " · #" + tag.id + " (" + count + ")", open,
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
    // The same semantics apply to the graph, native article links and
    // newly inserted rows. Do not force a visit through a preview first.
    delegate("a.item-ref:not(.station-link), a.adv-ref, a.mk-el[data-sprite], a.il:not(.part), a.choice-option, .sugg a, a.item-article", source => {
      const name = source.dataset.name || source.querySelector(".pick-text strong")?.textContent ||
        source.querySelector(".slot + span")?.textContent ||
        source.textContent.trim();
      const scope = source.closest(".preview-name, .tally-name, .swap-option, .pick-option") || source;
      const img = source.dataset.sprite ? el("img", "") : scope.querySelector("img")?.cloneNode();
      if (img) {
        img.loading = "eager";
        img.alt = "";
        if (source.dataset.sprite) img.src = "icons/" + source.dataset.sprite;
      }
      const kind = source.dataset.kind || (source.matches(".item-ref") ? "Item" : source.querySelector(".k")?.textContent);
      return [el("strong", "hint-item", img, name), el("span", "hint-note", kind || "View Item")];
    });
    return {describe, delegate, hide, inside, examples, tagName, tagTitle, tagButton, swapButton};
  }
  return {attach};
})();
