import importlib.util, pathlib, os, subprocess
p=pathlib.Path(__file__).resolve().parents[1]/'tools'/'studio-bridge.py'
spec=importlib.util.spec_from_file_location('bridge',p); b=importlib.util.module_from_spec(spec);spec.loader.exec_module(b)
count=0
def check(label,cond):
    global count
    assert cond,label;count+=1;print('PASS',label)
def query(s,lang='TS',cursor=None):
    return b.dispatch('language-service',{'source':s,'language':lang,'cursor':len(s.encode('utf-16-le'))//2 if cursor is None else cursor})
r=query("const thing = { alpha: 1, beta: 'x' }; thing.")
check('semantic object members', {'alpha','beta'} <= {e['name'] for e in r['entries']})
s='const thing = { alpha: 1, beta: 2 }; thing.al';r=query(s)
check('prefix replacement',any(e['name']=='alpha' and e['start']==len(s)-2 and e['end']==len(s) for e in r['entries']))
r=query('const x: number = "wrong";')
check('type error',any(d['code']==2322 for d in r['diagnostics']))
r=query('const a = "hello"; a.toU','JS')
check('standard library members',any(e['name']=='toUpperCase' for e in r['entries']))
s='const emoji="😀"; const v={value:1}; v.va';r=query(s)
check('UTF-16 replacement',any(e['name']=='value' and e['start']==len(s.encode('utf-16-le'))//2-2 for e in r['entries']))
try:query('x',cursor=10)
except ValueError:check('invalid cursor blocked',True)
else:check('invalid cursor blocked',False)
print(f'{count}/{count} language service checks passed')
source="import { obj } from './helper'; obj."
r=b.dispatch('language-service',{'source':source,'language':'TS','cursor':len(source),'active':'main.ts','files':{'helper.ts':'export const obj={alpha: 1, beta: "x"};'}})
check('cross-file completion',{'alpha','beta'}<={e['name'] for e in r['entries']} and r['files']==2)
source="import { num } from './helper'; const a: string = num;"
r=b.dispatch('language-service',{'source':source,'language':'TS','cursor':len(source),'active':'main.ts','files':{'helper.ts':'export const num=123;'}})
check('cross-file diagnostic',any(d['code']==2322 for d in r['diagnostics']))
try:b.dispatch('language-service',{'source':'x','language':'TS','cursor':1,'active':'main.ts','files':{'../escape.ts':'x'}})
except RuntimeError:check('workspace traversal blocked',True)
else:check('workspace traversal blocked',False)
print(f'{count}/{count} total language service checks passed')

source="import { obj } from './helper'; const n = obj.alpha;"
r=b.dispatch('language-service',{'source':source,'language':'TS','cursor':source.index('alpha')+2,'active':'main.ts','files':{'helper.ts':'export const obj={alpha: 1, beta: "x"};'}})
check('hover type',r['hover'] is not None and 'alpha' in r['hover']['display'])
check('cross-file definition',any(x['file']=='helper.ts' for x in r['definitions']))
check('cross-file references',any(x['file']=='helper.ts' for x in r['references']))
print(f'{count}/{count} total extended language service checks passed')
