'use strict';
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const wanted=require('./package.json').dependencies;
function packageJson(name){
  try{return require.resolve(name+'/package.json');}catch(_){
    let p=require.resolve(name);for(let i=0;i<12;i++){const candidate=path.join(path.dirname(p),'package.json');if(fs.existsSync(candidate)){const meta=JSON.parse(fs.readFileSync(candidate,'utf8'));if(meta.name===name)return candidate;}const parent=path.dirname(path.dirname(p));if(parent===path.dirname(p))break;p=parent;}throw new Error('Cannot locate package.json for '+name);
  }
}
for(const [name,version] of Object.entries(wanted)){
  const p=packageJson(name),dir=path.dirname(p),meta=JSON.parse(fs.readFileSync(p,'utf8'));
  assert.equal(meta.version,version,`${name} version`);
  const license=meta.license||['LICENSE','LICENSE.md','LICENSE.txt','COPYING'].find(n=>fs.existsSync(path.join(dir,n)));
  assert(license,`${name} license metadata/file missing`);
  console.log(`PASS ${name}@${meta.version} · ${meta.license||license}`);
}
