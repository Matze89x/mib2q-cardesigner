// Which release a card is offered: v1.4 is a finished one, v1.4.1 its correction, v1.5-beta2 a test version of what will be v1.5.
// Cards up to v1.8.2 do not know the third number: they are never offered a correction, only the next v1.9.

/** v1.5-beta2 -> [1, 5, 0, 2], v1.8.3 -> [1, 8, 3, Infinity]; a finished version comes after its test versions. What git adds between releases (v1.4-3-gabc) does not count */
const parts = (v) => { const m = /^v(\d+)\.(\d+)(?:\.(\d+))?(?:-beta(\d+))?(?![.\w])/.exec(v || ''); return m && [+m[1], +m[2], +(m[3] || 0), m[4] ? +m[4] : Infinity]; };
export const isBeta = (v) => { const p = parts(v); return !!p && p[3] !== Infinity; };
/** is a newer than b? Anything newer than a card without a version */
export function newer(a, b) {
  const x = parts(a), y = parts(b) || [0, 0, 0, 0];
  if (!x) return false;
  const i = x.findIndex((v, k) => v !== y[k]);
  return i >= 0 && x[i] > y[i];
}
/** the newest of GitHub's releases that is newer than the card's, or null. betas: test versions too */
export function choose(releases, card, betas) {
  return releases.filter((r) => !r.draft && (betas || (!r.prerelease && !isBeta(r.tag_name)))).map((r) => r.tag_name)
    .reduce((best, tag) => (newer(tag, best || card) ? tag : best), null);
}
