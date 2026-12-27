// No model text or cell values enter the compiler.
import {compileBrowser} from "edict-lang/browser-full";
import {writeFileSync} from "node:fs";
const type = {kind: "basic", name: "Int"};
const params = Array.from({length:12}, (_, i) => ({
  kind:"param", id:"param-"+i, name:"cell"+i, type
}));
const body = params.map((p,i) => ({kind:"ident",id:"ref-"+i,name:p.name}))
  .reduce((left,right,i) => ({kind:"binop", id:"plus-"+i, op:"+", left, right}));
const moduleAst = {kind:"module", id:"mod-sheet", name:"sheet", imports:[],
  definitions:[{kind:"fn", id:"fn-main", name:"main", params, effects:["pure"],
    returnType:type, contracts:[], body:[body]}]};
const result = compileBrowser(moduleAst);
if (!result.ok) throw new Error(JSON.stringify(result.errors));
const m = new WebAssembly.Module(result.wasm);
if (WebAssembly.Module.imports(m).length) throw new Error("unexpected imports");
const sum = new WebAssembly.Instance(m).exports.main;
if (sum.length !== 12 || sum(...params.map((_,i)=>i+1)) !== 78) throw new Error("wrong ABI");
writeFileSync(new URL("sum.wasm", import.meta.url), result.wasm);
