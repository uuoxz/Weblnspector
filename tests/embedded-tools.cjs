const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs'),path=require('node:path');
const dir=path.resolve(__dirname,'../app/src/main/assets/engines');const ctx=vm.createContext({});
for(const f of ['typescript.js','semantic.js'])vm.runInContext(fs.readFileSync(path.join(dir,f),'utf8'),ctx,{filename:f});
ctx.libs=JSON.parse(fs.readFileSync(path.join(dir,'ts-libs.json'),'utf8'));
let count=0;function test(name,fn){fn();console.log('PASS '+name);count++}
function transpile(source){ctx.p={source};return vm.runInContext('wiTranspile(p)',ctx)}
function semantic(source,cursor,files={}){ctx.p={source,cursor,language:'TS',active:'main.ts',files};return vm.runInContext('wiSemantic(p,libs)',ctx)}
test('actual compiler version',()=>assert.equal(vm.runInContext('ts.version',ctx),'5.8.3'));
test('transpile typed source without executing it',()=>assert.match(transpile('const n:number=3; throw Error("not executed");').text,/const n = 3/));
test('syntax error',()=>assert.throws(()=>transpile('const x: =')));
test('workspace completion',()=>{const s='import {obj} from "./other"; obj.na';assert(semantic(s,s.length,{'other.ts':'export const obj={name:"hi",count:3}'}).entries.some(e=>e.name==='name'))});
test('standard library completion',()=>{const s='const a = [1,2]; a.ma';assert(semantic(s,s.length).entries.some(e=>e.name==='map'))});
test('type diagnostics',()=>{const s='const n:number="bad";';assert(semantic(s,s.length).diagnostics.some(d=>d.code===2322))});
test('definition across files',()=>{const s='import {obj} from "./other"; obj';assert(semantic(s,s.length-1,{'other.ts':'export const obj=42;'}).definitions.some(d=>d.file==='other.ts'))});
console.log(`${count}/${count} embedded engine JS tests; Android JNI not exercised`);
