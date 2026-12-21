// Lists a font's variable axes (fvar) and OpenType features (GSUB/GPOS), to confirm wdth range and tnum.
import { readFileSync } from "node:fs";

const buf = readFileSync(process.argv[2]);
const u16 = (o) => buf.readUInt16BE(o), u32 = (o) => buf.readUInt32BE(o);
const tag = (o) => buf.toString("latin1", o, o + 4);
const fixed = (o) => buf.readInt32BE(o) / 65536;

const tables = {};
for (let i = 0, n = u16(4); i < n; i++) tables[tag(12 + i * 16)] = u32(12 + i * 16 + 8);

const fvar = tables.fvar;
const axesAt = fvar + u16(fvar + 4), axisCount = u16(fvar + 8), axisSize = u16(fvar + 10);
for (let i = 0; i < axisCount; i++) {
  const o = axesAt + i * axisSize;
  console.log(`axis ${tag(o)} min=${fixed(o + 4)} default=${fixed(o + 8)} max=${fixed(o + 12)}`);
}
for (const t of ["GSUB", "GPOS"]) {
  if (!tables[t]) continue;
  const fl = tables[t] + u16(tables[t] + 6);
  const feats = new Set();
  for (let i = 0, n = u16(fl); i < n; i++) feats.add(tag(fl + 2 + i * 6));
  console.log(`${t} features: ${[...feats].sort().join(" ")}`);
}
