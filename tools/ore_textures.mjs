// Node >=22. Set --check to verify the tracked sprites without writing.
// Only the two pilot minerals are registered. Other designs stay in the sample sheet.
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
  ["55421","53321","53321","42211","11110"], // cube
  ["0000000035320","0345523432100","5432210000000","1000000000000"], // seam
  ["004532","053210","031000","341000","210000","110000"], // fracture
  ["52","21"], // grain
];
const shapes = {
  prism:[[1,2,0],[10,1,4],[6,7,0],[12,10,4],[1,11,4]],
  blade:[[1,2,1],[6,1,4],[11,4,1],[6,6,1],[2,10,1],[10,12,4]],
  grain:[[1,1,2],[6,3,4],[11,2,2],[2,8,2],[7,11,2],[12,9,4]],
  split:[[2,1,3],[11,2,4],[1,8,4],[6,6,3],[9,11,3]],
  cube:[[1,1,5],[10,3,5],[5,9,5],[1,12,4]],
  band:[[1,2,6],[3,7,6],[0,11,6]],
  vein:[[9,0,7],[6,5,7],[2,10,7],[1,3,3],[11,10,4]],
  sand:Array.from({length:15},(_,i)=>[(i*7+i*i)%13+1,1+Math.floor(i/3)*3,i%6===0?4:8]),
};
const ores=readFileSync(new URL("minerals.txt",import.meta.url),"utf8").trim().split(/\r?\n/).map(s=>s.split(" "));
assert.equal(ores.length,35);
assert.equal(new Set(ores.map(o=>o[0])).size,35);
function shades(hex) {
  const rgb=hex.match(/../g).map(x=>parseInt(x,16));
  return [0,...[-.59,-.31,0,.32,.68].map(t=>rgb.reduce((v,c)=>v*256+
    Math.round(t>0 ? c+(255-c)*t : c*(1+t)),0)*256+255)];
}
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
function emit(path,pixels,width=16,height=16) {
  assert.equal(pixels.length,width*height);
  const stride=width*4+1, rows=Buffer.alloc(height*stride);
  pixels.forEach((color,i)=>{
    assert.ok(Number.isInteger(color));
    if(path.startsWith("block/")) assert.equal(color&255,255);
    rows.writeUInt32BE(color,1+i*4+Math.floor(i/width));
  });
  const png=Buffer.concat([Buffer.from("89504e470d0a1a0a","hex"),
    chunk("IHDR",Buffer.concat([uint(width),uint(height),Buffer.from([8,6,0,0,0])])),
    chunk("IDAT",deflateSync(rows,{level:0})),chunk("IEND")]);
  const file=path.startsWith("../") ? new URL("../"+path.replace(/^(\.\.\/)+/,"")+".png",import.meta.url) : new URL(path+".png",root);
  if(check) assert.ok(readFileSync(file).equals(png),path);
  else {
    mkdirSync(new URL(".",file),{recursive:true});
    writeFileSync(file,png);
  }
}

// Each cell contains stone, deepslate and an inventory item. Keep art options out of the game registry.
const width=5*56,height=7*20;
const sheet=Array(width*height).fill(0x201f28ff);
const silhouettes=new Set();
for (const [i,[key,label,shape,hex]] of ores.entries()) {
  const colors=shades(hex), name=key==="phosphate_rock"?"phosphate":key;
  const offsets=shapes[shape].map(([x,y,j],k)=>{
    const w=heights[j][0].length,h=heights[j].length;
    return [Math.max(0,Math.min(16-w,x+((i*7+k*3)%11%3-1))),
      Math.max(0,Math.min(16-h,y+((i*3+k)%13%3-1))),j];
  });
  if(i%2) offsets.forEach(d=>d[0]=16-heights[d[2]][0].length-d[0]);
  const item=raw.flatMap(row=>[...row].map(c=>c==="."?0:colors[c]));
  inlay(item,[[2,3,offsets[0][2]],[shape==="band"?1:10,1,offsets[2][2]],[1,10,4]],colors);
  const normal=matrix(false), deep=matrix(true);
  for (const pixels of [normal,deep]) inlay(pixels,offsets,colors);
  silhouettes.add(normal.map(c=>colors.includes(c)?1:0).join(""));
  for (const [n,pixels] of [normal,deep,item].entries()) {
    const path=["block/"+name+"_ore","block/deepslate_"+name+"_ore","item/raw_"+name][n];
    if(i<6) emit(path,pixels);
    else if(process.argv.includes("--export")) emit("../build/ore-candidates/"+path,pixels);
    pixels.forEach((c,p)=>{
      if(c) sheet[(Math.floor(i/5)*20+2+Math.floor(p/16))*width+(i%5)*56+n*18+2+p%16]=c;
    });
  }
}
assert.equal(silhouettes.size,35,"two ores share an identical stone silhouette");
emit("../docs/ores",sheet,width,height);
console.log("Checked "+ores.length+" mineral designs");
