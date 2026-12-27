// A progress bar for work in steps of known size. Within a step it moves on at the pace of the steps before (a phone is
// slower than a computer), but never into the next one; or it is told how far the step is (at).
export class Progress {
  /** box: an empty element; steps: [[name, size]]; label: name -> text */
  constructor(box, steps, label) {
    this.steps = steps;
    this.all = steps.reduce((n, [, size]) => n + size, 0);
    this.label = label;
    this.done = 0; this.size = 0; this.worked = 0; this.shown = 0; this.exact = null;
    this.box = box;
    box.classList.remove('wait');
    box.innerHTML = '<p class="what"><span></span><span></span></p><div class="track"><div class="fill"></div></div>';
    [this.text, this.percent] = box.querySelectorAll('span');
    this.fill = box.querySelector('.fill');
    box.setAttribute('role', 'progressbar');
    box.setAttribute('aria-valuemin', 0); box.setAttribute('aria-valuemax', 100);
    box.hidden = false;
    this.timer = setInterval(() => this.draw(), 100);
  }

  /** the step `name` begins (the one before is finished) */
  step(name) {
    const i = this.steps.findIndex(([n]) => n === name), now = performance.now();
    if (i < 0) return;
    if (this.size && this.exact === null) this.worked += now - this.since;          // for the pace
    this.done = this.steps.slice(0, i).reduce((n, [, size]) => n + size, 0);
    this.size = this.steps[i][1];
    this.since = now; this.exact = this.ask = null;
    this.text.textContent = this.label(name);
    this.draw();
  }

  /** how far the present step is, 0..1 */
  at(x) { this.exact = x; this.draw(); }

  /** f() -> {part: 0..1, left: seconds or null}: how far the present step is, asked for again and again */
  follow(f) { this.ask = f; }

  draw() {
    let part = this.exact, left = null;
    if (this.ask && part === null) ({ part, left } = this.ask());
    if (part === null) {
      const pace = this.worked && this.done ? this.worked / this.done : 2500;       // milliseconds per unit of size
      const x = (performance.now() - (this.since || 0)) / (pace * (this.size || 1));
      part = x < 0.7 ? x : 1 - 0.3 * Math.exp(-(x - 0.7) / 0.3);                    // longer than expected: slower and slower
    }
    this.shown = Math.max(this.shown, Math.min(1, (this.done + part * this.size) / this.all));
    const p = Math.round(100 * this.shown);
    this.fill.style.transform = `scaleX(${this.shown})`;
    this.percent.textContent = left > 8 ? `about ${left > 90 ? Math.round(left / 60) + ' min' : Math.ceil(left / 10) * 10 + ' s'} left · ${p} %` : `${p} %`;
    this.box.setAttribute('aria-valuenow', p);
  }

  /** hide: not when another bar has taken over the element */
  stop(hide = true) { clearInterval(this.timer); if (hide) this.box.hidden = true; }
}
