// Port of androidx.graphics.shapes RoundedPolygon corner rounding (radius + smoothing),
// so the icon uses the same squircle curve as the app's shapes.
const sub = (a, b) => [a[0] - b[0], a[1] - b[1]];
const add = (a, b) => [a[0] + b[0], a[1] + b[1]];
const mul = (a, k) => [a[0] * k, a[1] * k];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1];
const len = (a) => Math.hypot(a[0], a[1]);
const dir = (a) => mul(a, 1 / len(a));
const rot90 = (a) => [-a[1], a[0]];
const lerp = (a, b, t) => add(mul(a, 1 - t), mul(b, t));

function lineIntersection(p0, d0, p1, d1) {
  const det = d0[0] * d1[1] - d0[1] * d1[0];
  if (Math.abs(det) < 1e-6) return null;
  const t = ((p1[0] - p0[0]) * d1[1] - (p1[1] - p0[1]) * d1[0]) / det;
  return add(p0, mul(d0, t));
}

// Cubic approximating a circular arc from a to b around center c (short way).
function arc(c, a, b) {
  const ra = sub(a, c), rb = sub(b, c);
  const r = len(ra);
  const cosa = Math.max(-1, Math.min(1, dot(ra, rb) / (r * len(rb))));
  if (cosa > 0.9999) return [a, a, b, b];
  const phi = Math.acos(cosa);
  const h = (4 / 3) * Math.tan(phi / 4) * r;
  const cw = dot(rot90(ra), rb) >= 0 ? 1 : -1;
  const ta = mul(dir(rot90(ra)), cw), tb = mul(dir(rot90(rb)), cw);
  return [a, add(a, mul(ta, h)), sub(b, mul(tb, h)), b];
}

function corner(p0, p1, p2, radius, smoothing) {
  const d1 = dir(sub(p0, p1)), d2 = dir(sub(p2, p1));
  const cos = dot(d1, d2), sin = Math.sqrt(Math.max(0, 1 - cos * cos));
  const expectedRoundCut = sin > 1e-3 ? (radius * (cos + 1)) / sin : 0;
  return { p0, p1, p2, d1, d2, radius, smoothing, expectedRoundCut, expectedCut: (1 + smoothing) * expectedRoundCut };
}

function cornerCubics(k, cut0, cut1) {
  const allowed = Math.min(cut0, cut1);
  if (k.expectedRoundCut < 1e-4 || allowed < 1e-4 || k.radius < 1e-4) return [[k.p1, k.p1, k.p1, k.p1]];
  const actualRoundCut = Math.min(allowed, k.expectedRoundCut);
  const smooth = (c) => c > k.expectedCut ? k.smoothing
    : c > k.expectedRoundCut ? (k.smoothing * (c - k.expectedRoundCut)) / (k.expectedCut - k.expectedRoundCut) : 0;
  const s0 = smooth(cut0), s1 = smooth(cut1);
  const r = (k.radius * actualRoundCut) / k.expectedRoundCut;
  const centerDist = Math.hypot(r, actualRoundCut);
  const center = add(k.p1, mul(dir(mul(add(k.d1, k.d2), 0.5)), centerDist));
  const ci0 = add(k.p1, mul(k.d1, actualRoundCut));
  const ci2 = add(k.p1, mul(k.d2, actualRoundCut));
  const flank = (s, sideStart, ci, other) => {
    const sideDir = dir(sub(sideStart, k.p1));
    const start = add(k.p1, mul(sideDir, actualRoundCut * (1 + s)));
    const p = lerp(ci, mul(add(ci, other), 0.5), s);
    const end = add(center, mul(dir(sub(p, center)), r));
    const tangent = rot90(sub(end, center));
    const anchorEnd = lineIntersection(sideStart, sideDir, end, tangent) ?? ci;
    const anchorStart = mul(add(start, mul(anchorEnd, 2)), 1 / 3);
    return [start, anchorStart, anchorEnd, end];
  };
  const f0 = flank(s0, k.p0, ci0, ci2);
  const f2 = flank(s1, k.p2, ci2, ci0);
  const f2r = [f2[3], f2[2], f2[1], f2[0]];
  return [f0, arc(center, f0[3], f2r[0]), f2r];
}

// pts: [[x, y, radius?], ...] closed polygon. Returns SVG/VectorDrawable path data.
export function roundedPolygon(pts, smoothing = 0.6, defaultRadius = 0) {
  const n = pts.length;
  const P = pts.map((p) => [p[0], p[1]]);
  const ks = P.map((p, i) => corner(P[(i - 1 + n) % n], p, P[(i + 1) % n], pts[i][2] ?? defaultRadius, smoothing));
  const adj = P.map((p, i) => {
    const a = ks[i], b = ks[(i + 1) % n];
    const roundCut = a.expectedRoundCut + b.expectedRoundCut, cut = a.expectedCut + b.expectedCut;
    const side = len(sub(P[(i + 1) % n], p));
    if (roundCut > side) return [side / roundCut, 0];
    if (cut > side) return [1, (side - roundCut) / (cut - roundCut)];
    return [1, 1];
  });
  const cubics = ks.map((k, i) => {
    const cuts = [0, 1].map((d) => {
      const [rr, cr] = adj[(i + n - 1 + d) % n];
      return k.expectedRoundCut * rr + (k.expectedCut - k.expectedRoundCut) * cr;
    });
    return cornerCubics(k, cuts[0], cuts[1]);
  });
  const f = (v) => +v.toFixed(3);
  let d = `M${f(cubics[0][0][0][0])},${f(cubics[0][0][0][1])}`;
  cubics.forEach((cs, i) => {
    for (const c of cs) d += `C${f(c[1][0])},${f(c[1][1])} ${f(c[2][0])},${f(c[2][1])} ${f(c[3][0])},${f(c[3][1])}`;
    const next = cubics[(i + 1) % n][0][0];
    d += `L${f(next[0])},${f(next[1])}`;
  });
  return d + "Z";
}

// Rounded rect helper (squircle at 60%).
export const roundRect = (x, y, w, h, r, s = 0.6) =>
  roundedPolygon([[x, y, r], [x + w, y, r], [x + w, y + h, r], [x, y + h, r]], s);

// Self-check: a 100x100 square with r=50 and no smoothing must stay inside the box and pass through the edge midpoints.
{
  const d = roundRect(0, 0, 100, 100, 50, 0);
  const nums = d.match(/-?\d+(\.\d+)?/g).map(Number);
  console.assert(nums.every((v) => v >= -0.01 && v <= 100.01), "rounded rect escapes its box");
  console.assert(/M50,0/.test(d) || d.includes("50,0"), "circle case should touch the top midpoint");
}
