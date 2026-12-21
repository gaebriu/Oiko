// Downloads Material Symbols Rounded (FILL 1, wght 600, 24 px) and writes them as vector drawables.
// Run from the project root: node design/tools/icons.mjs
import { writeFileSync } from "node:fs";

const icons = [
  "account_balance_wallet", "receipt_long", "flag", "add", "south_west", "north_east", "swap_horiz",
  "balance", "edit", "delete", "archive", "unarchive", "more_vert", "arrow_back", "close", "check",
  "backspace", "calendar_today", "notes", "lock", "download", "upload", "settings", "language",
  "drag_indicator", "search", "expand_more", "chevron_right",
];
const out = "app/src/main/res/drawable";

for (const name of icons) {
  const url = `https://fonts.gstatic.com/s/i/short-term/release/materialsymbolsrounded/${name}/wght600fill1/24px.svg`;
  const res = await fetch(url);
  if (!res.ok) throw new Error(`${name}: HTTP ${res.status}`);
  const svg = await res.text();
  const paths = [...svg.matchAll(/<path d="([^"]+)"/g)].map((m) => m[1]);
  if (!svg.includes('viewBox="0 -960 960 960"') || paths.length === 0) throw new Error(`${name}: unexpected SVG`);
  const body = paths.map((d) => `        <path android:fillColor="@android:color/white" android:pathData="${d}" />`).join("\n");
  writeFileSync(`${out}/ic_${name}.xml`,
`<?xml version="1.0" encoding="utf-8"?>
<!-- Material Symbols Rounded, FILL 1, wght 600 (Apache License 2.0) -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp"
    android:viewportWidth="960" android:viewportHeight="960"
    android:autoMirrored="${["arrow_back", "chevron_right", "backspace"].includes(name)}">
    <group android:translateY="960">
${body}
    </group>
</vector>
`);
  console.log("ok", name);
}
