// Node >=22. Set --check to verify the tracked sprites without writing.
// Asset candidates only. Filenames do not register blocks, drops, or properties.
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { crc32, deflateSync } from "node:zlib";
import { strict as assert } from "node:assert";

const root = new URL("../neoforge/src/main/resources/assets/xpotato_core/textures/", import.meta.url);
const check = process.argv.includes("--check");
const palette = hex => hex.split(" ").map(x => parseInt(x + "ff", 16));
const heights = [
  ["03210", "35421", "24310", "01100"], // broad prism
  ["0053", "0542", "3431", "2200", "1000"], // blade
  ["0520", "3442", "2431", "0120"], // nodule
  ["03210", "35241", "20131", "00010"], // split
  ["052", "341", "210"], // chip
];
const ores = [
  ["tin", "36414a 697d86 91a8ab bfd4d3 ecfff4", [[1,2,0],[10,1,4],[6,7,0],[12,10,4],[1,11,4]]],
  ["lead", "222033 403d58 605f83 8788a8 b5bddb", [[2,1,4],[9,2,0],[2,6,0],[8,10,0],[2,12,4]]],
  ["zinc", "313630 5c6451 8c9776 bcc69b e9f2cc", [[2,1,3],[11,2,4],[1,8,4],[6,6,3],[9,11,3]]],
  ["silver", "343048 736e90 aaa6ce dfdefd fffaff", [[1,2,1],[6,1,4],[11,4,1],[6,6,1],[2,10,1],[10,12,4]]],
  ["bauxite", "482525 823d2f b05035 d37d4e f6bf81", [[1,1,2],[6,3,4],[11,2,2],[2,8,2],[7,11,2],[12,9,4]]],
  ["phosphate", "41372c 786147 a6875c d3b87c fff0c1", [[1,3,3],[7,1,2],[11,6,2],[3,10,3],[9,12,4]]],
];
const raw = [
  "................", "......1111......", ".....15543111...", "....1544432541..",
  "..111443324431..", ".1542132213321..", ".14331421122111.", ".13322115541321.",
  "..1221544431321.", ".14115443321121.", ".1331243321321..", ".1223122113221..",
  "..11221133221...", "....11122211....", ".......111......", "................",
];

// Shared matrix with a restrained range so the inclusion silhouettes stay readable.
function matrix(deep) {
  const colors = palette(deep ? "38373f 44444c 505058 56565e 64646a" : "656366 716f70 7c7b7a 858483 92908f");
  let seed = deep ? 78 : 32;
  function roll(n) {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    return Math.floor(seed / 2**32 * n);
  }
  const pixels = Array(256).fill(colors[2]);
  for (let i = 0; i < 65; ++i) {
    const x = roll(16), y = roll(16), width = 1 + roll(deep ? 7 : 4);
    const height = 1 + roll(deep ? 2 : 3);
    const shade = roll(3) + roll(3);
    for (let dy = 0; dy < height; ++dy)
      for (let dx = 0; dx < width; ++dx)
        pixels[((y+dy)%16)*16 + ((x+dx+dy)%16)] = colors[shade];
  }
  return pixels;
}

function inlay(pixels, deposits, colors) {
  for (const [x,y,index] of deposits)
    heights[index].forEach((row,dy) => [...row].forEach((level,dx) => {
      assert.ok(x+dx < 16 && y+dy < 16);
      if (level !== "0") pixels[(y+dy)*16 + x+dx] = colors[level];
    }));
}

function uint(n) {
  const b = Buffer.alloc(4);
  b.writeUInt32BE(n);
  return b;
}
function chunk(tag, data = Buffer.alloc(0)) {
  const payload = Buffer.concat([Buffer.from(tag), data]);
  return Buffer.concat([uint(data.length), payload, uint(crc32(payload))]);
}
function emit(path, pixels) {
  assert.equal(pixels.length, 256);
  const rows = Buffer.alloc(16 * 65);
  pixels.forEach((color, i) => {
    assert.ok(Number.isInteger(color));
    if (path.startsWith("block/")) assert.equal(color & 255, 255);
    rows.writeUInt32BE(color, 1 + i * 4 + (i >> 4));
  });
  const png = Buffer.concat([
    Buffer.from("89504e470d0a1a0a", "hex"),
    chunk("IHDR", Buffer.from([0,0,0,16, 0,0,0,16, 8,6,0,0,0])),
    chunk("IDAT", deflateSync(rows, { level: 0 })), chunk("IEND"),
  ]);
  const file = new URL(path + ".png", root);
  if (check) assert.ok(readFileSync(file).equals(png), path);
  else {
    mkdirSync(new URL(".", file), { recursive: true });
    writeFileSync(file, png);
  }
}

for (const [name, hex, deposits] of ores) {
  const colors = [0, ...palette(hex)];
  for (const deep of [false, true]) {
    const pixels = matrix(deep);
    inlay(pixels, deposits, colors);
    emit("block/" + (deep ? "deepslate_" : "") + name + "_ore", pixels);
  }
  // Use mineral-specific crystal tips so the items also differ in silhouette.
  const item = raw.flatMap(row => [...row].map(c => c === "." ? 0 : colors[c]));
  const tips = {
    tin: [[3,2,0]], lead: [[1,3,0],[9,1,0],[8,11,0]],
    zinc: [[1,1,3],[10,9,3]], silver: [[5,0,1],[10,0,1],[1,3,1]],
    bauxite: [[10,1,2],[1,9,2],[9,10,2]], phosphate: [[1,9,3],[10,3,3]],
  };
  inlay(item, tips[name], colors);
  emit("item/raw_" + name, item);
}
console.log((check ? "Checked " : "Wrote ") + ores.length * 3 + " ore textures");
