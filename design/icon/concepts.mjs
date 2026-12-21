// Generates the 3 icon concepts (108x108 adaptive canvas) and a comparison sheet.
import { writeFileSync, mkdirSync } from "node:fs";
import { roundedPolygon, roundRect } from "./smooth.mjs";

const BG = "#A9472B"; // terracota
const FG = "#F8E7D5"; // barro claro
const out = new URL("./concepts/", import.meta.url);
mkdirSync(out, { recursive: true });

const concepts = {
  // A · Casa: silhueta de casa com porta em arco.
  a: {
    name: "A · Casa",
    fg: roundedPolygon([
      [54, 30, 7], [77, 49, 5], [77, 78, 7], [60.5, 78, 2], [60.5, 64, 6.5],
      [47.5, 64, 6.5], [47.5, 78, 2], [31, 78, 7], [31, 49, 5],
    ]),
    rule: "nonzero",
  },
  // B · Ómicron: o "ο" de οἶκος debaixo de um telhado.
  b: {
    name: "B · Ómicron",
    fg:
      roundedPolygon([[54, 25, 4], [80.5, 46.5, 3], [75.5, 52.5, 3], [54, 35, 3], [32.5, 52.5, 3], [27.5, 46.5, 3]]) +
      "M54,47a17,17 0 1,1 0,34a17,17 0 1,1 0,-34Z" +
      "M54,56a8,8 0 1,0 0,16a8,8 0 1,0 0,-16Z",
    rule: "evenodd",
  },
  // C · Porta que enche: um arco (porta, nicho) que se enche como um objetivo.
  c: {
    name: "C · Porta que enche",
    fg:
      roundedPolygon([[33, 80, 6], [33, 29, 21], [75, 29, 21], [75, 80, 6]]) +
      roundedPolygon([[40, 73, 1.5], [40, 36, 14], [68, 36, 14], [68, 73, 1.5]]) +
      "M44,59q5,-3.5 10,0t10,0L64,69L44,69Z",
    rule: "evenodd",
  },
};

const layer = (c, fg) => `<path d="${c.fg}" fill="${fg}" fill-rule="${c.rule}"/>`;
const launcherMask = roundRect(0, 0, 108, 108, 36);

// Adaptive icon shows the central 72x72 of the 108 canvas; preview the same crop.
const icon = (c, x, y, size, mask, bg, fg) => {
  const s = size / 72;
  const id = `m${Math.round(x)}_${Math.round(y)}_${size}`;
  const maskPath = mask === "circle" ? `<circle cx="54" cy="54" r="36"/>` : `<path d="${launcherMask}" transform="translate(18 18) scale(${72 / 108})"/>`;
  return `<g transform="translate(${x} ${y}) scale(${s}) translate(-18 -18)">
  <clipPath id="${id}">${maskPath}</clipPath>
  <g clip-path="url(#${id})"><rect width="108" height="108" fill="${bg}"/>${layer(c, fg)}</g></g>`;
};

for (const [k, c] of Object.entries(concepts)) {
  writeFileSync(new URL(`concept-${k}-foreground.svg`, out),
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">${layer(c, FG)}</svg>`);
  writeFileSync(new URL(`concept-${k}-monochrome.svg`, out),
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">${layer(c, "#000")}</svg>`);
  writeFileSync(new URL(`concept-${k}-full.svg`, out),
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108"><rect width="108" height="108" fill="${BG}"/>${layer(c, FG)}</svg>`);
}

// Sheet: launcher squircle 160, circle 96, 48 on light, 48 themed light, 48 themed dark.
const W = 760, rowH = 210;
let body = "";
Object.values(concepts).forEach((c, i) => {
  const y = 30 + i * rowH;
  body += `<text x="20" y="${y + 6}" font-family="sans-serif" font-size="15" fill="#222">${c.name}</text>`;
  body += icon(c, 20, y + 20, 160, "squircle", BG, FG);
  body += icon(c, 210, y + 52, 96, "circle", BG, FG);
  body += icon(c, 336, y + 76, 48, "circle", BG, FG);
  body += `<rect x="410" y="${y + 20}" width="150" height="160" rx="16" fill="#F3F0F7"/>`;
  body += icon(c, 461, y + 76, 48, "circle", "#D9E2FF", "#1A2C55");
  body += `<rect x="580" y="${y + 20}" width="160" height="160" rx="16" fill="#15171C"/>`;
  body += icon(c, 636, y + 76, 48, "circle", "#2B3448", "#C4D3F7");
});
body += `<text x="336" y="${30 + 3 * rowH - 4}" font-family="sans-serif" font-size="12" fill="#666">48 dp</text>`;
body += `<text x="440" y="${30 + 3 * rowH - 4}" font-family="sans-serif" font-size="12" fill="#666">Temático claro</text>`;
body += `<text x="610" y="${30 + 3 * rowH - 4}" font-family="sans-serif" font-size="12" fill="#666">Temático escuro</text>`;
const sheet = `<svg xmlns="http://www.w3.org/2000/svg" width="${W}" height="${30 + 3 * rowH + 10}" viewBox="0 0 ${W} ${30 + 3 * rowH + 10}"><rect width="100%" height="100%" fill="#fff"/>${body}</svg>`;
writeFileSync(new URL("sheet.svg", out), sheet);
console.log("ok");
