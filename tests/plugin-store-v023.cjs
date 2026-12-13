const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict'),path=require('node:path'),crypto=require('node:crypto');
const root=path.resolve(__dirname,'../plugin-store');const catalog=JSON.parse(fs.readFileSync(path.join(root,'index.json'),'utf8'));let n=0;
function check(label,f){f();n++;console.log('PASS',label)}
function run(name,input){const out=[];vm.runInNewContext(fs.readFileSync(path.join(root,'plugins',name),'utf8'),{input,print:x=>out.push(String(x))},{timeout:1000});return out.join('\n')}
for(const e of catalog.plugins)check('hash '+e.name,()=>assert.equal(crypto.createHash('sha256').update(fs.readFileSync(path.join(root,'plugins',e.name))).digest('hex'),e.sha256));
check('sort lines',()=>assert.equal(run('sort-lines.js','b\na\nc'),'a\nb\nc'));
check('sort JSON recursively',()=>assert.equal(run('json-sort.js','{"b":{"z":2,"a":3},"a":1}'),'{\n  "a": 1,\n  "b": {\n    "a": 3,\n    "z": 2\n  }\n}'));
check('URL encode',()=>assert.equal(run('url-encode.js','a b&😀'),'a%20b%26%F0%9F%98%80'));
console.log(`${n}/${n} plugin catalogue and script checks (Node VM)`);
