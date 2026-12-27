// Building with several workers at the same time. In the car Safari runs JavaScript without its compiler: one worker needs more than
// eight minutes for a look with own menus there, four of them, with the graphics chip for the drawings, less than one.

/** how many: a phone has two fast cores and four slower ones, and each worker keeps a car in memory */
export const workers = (cores = navigator.hardwareConcurrency || 2) => Math.max(1, Math.min(4, cores - 1));

/**
 * Makes all parts and gives {name: result}. files, designs: [[name, seconds]] (buildParts in build.js); first: the page's own worker, which
 * starts with the files, while the others begin with the designs; more(): one more worker, that knows everything it needs; order(name): the message for it;
 * kept: a Map with what is finished: if a build breaks off, the next one goes on from there; news({log} or {began} or {ended})
 */
export function makeParts({ files, designs, first, more, count, order, kept, news = () => {} }) {
  const open = [files, designs].map((l) => l.filter(([n]) => !kept.has(n))), names = [...files, ...designs].map(([n]) => n);
  const lanes = [], result = () => Object.fromEntries(names.map((n) => [n, kept.get(n)]));
  let left = open[0].length + open[1].length;
  if (!left) return Promise.resolve(result());
  return new Promise((ok, no) => {
    const stop = (end, value) => { for (const l of lanes) { l.stop(); if (l.worker !== first) l.worker.terminate(); } lanes.length = 0; end(value); };
    const lane = (worker, own) => {
      let part = null;
      const next = () => { part = open[own].shift() || open[1 - own].shift() || null; if (part) { news({ began: part[0] }); worker.postMessage(order(part[0])); } };
      const heard = ({ data: m }) => {
        if (m.log) news(m);
        else if (m.error && m.of === 'build') stop(no, new Error(m.error));
        else if (m.done && part && m.done === part[0]) {
          kept.set(m.done, m.result); news({ ended: m.done });
          if (--left) next(); else stop(ok, result());
        }
      };
      // a worker that dies (a phone short of memory): the others do its part
      const died = (e) => {
        e.preventDefault?.();
        const me = lanes.find((l) => l.worker === worker); if (!me) return;
        me.stop(); lanes.splice(lanes.indexOf(me), 1); if (worker !== first) worker.terminate();
        if (part) open[own].unshift(part);
        if (!lanes.length) no(new Error(e.message || 'worker failed')); else for (const l of lanes) l.wake();
      };
      worker.addEventListener('message', heard); worker.addEventListener('error', died);
      lanes.push({ worker, wake: () => { if (!part) next(); }, stop() { worker.removeEventListener('message', heard); worker.removeEventListener('error', died); } });
      next();
    };
    const extra = Math.min(count - 1, left - 1);
    lane(first, 0);
    for (let i = 0; i < extra; i++) lane(more(), 1);
  });
}

/** how far it is and how long it still takes, from the parts' expected seconds and how fast they really go */
export class Pace {
  constructor(parts, kept, lanes, now = performance.now()) {
    this.size = Object.fromEntries(parts); this.all = parts.reduce((n, [, t]) => n + t, 0);
    this.ended = parts.reduce((n, [p, t]) => n + (kept.has(p) ? t : 0), 0); this.lanes = lanes;
    this.running = {}; this.real = 0; this.expected = 0; this.start = now;
  }

  began(name, now = performance.now()) { this.running[name] = now; }

  finished(name, now = performance.now()) {
    this.real += (now - this.running[name]) / 1000; this.expected += this.size[name]; this.ended += this.size[name];
    delete this.running[name];
  }

  /** {part: 0..1, left: seconds, null as long as nothing is finished} */
  at(now = performance.now()) {
    const pace = this.expected ? this.real / this.expected : 1.5;          // at first each worker has to get the car ready, too
    const half = Object.entries(this.running).reduce((n, [p, t]) => n + this.size[p] * Math.min(0.95, (now - t) / 1000 / pace / this.size[p]), 0);
    const todo = this.all - this.ended - half;
    return { part: (this.ended + half) / this.all, left: this.expected ? (todo * pace) / this.lanes : null };
  }
}
