#!/usr/bin/env python3
"""Verify embedded engine assets. --full requires build-time Prettier/Emmet/Tree-sitter bundles."""
import argparse,pathlib,zipfile,hashlib,json
p=argparse.ArgumentParser();p.add_argument('apk',nargs='?');p.add_argument('--full',action='store_true');a=p.parse_args()
root=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/assets/engines'
core={'typescript.js':1000000,'ts-libs.json':100000,'semantic.js':1000,'lsp.js':1000,'utf8.js':1000}
prepared={'editor-tools.js':100000,'tree-tools.js':100000,'postman-original.js':500000,'editor-licenses.txt':100,'engine-manifest.json':100}
required=core|prepared if a.full or a.apk else core
if a.apk:
 with zipfile.ZipFile(a.apk) as z:
  for name,size in required.items():
   entry='assets/engines/'+name
   try:data=z.read(entry)
   except KeyError:p.error('Missing APK asset: '+entry)
   if len(data)<size:p.error('Incomplete asset: '+entry)
   print(name,len(data),hashlib.sha256(data).hexdigest())
else:
 for name,size in required.items():
  f=root/name
  if not f.is_file() or f.stat().st_size<size:p.error('Missing/incomplete engine: '+name)
  print(name,f.stat().st_size,hashlib.sha256(f.read_bytes()).hexdigest())
 if a.full:
  manifest=json.loads((root/'engine-manifest.json').read_text())
  for name in ['editor-tools.js','tree-tools.js','postman-original.js']:
   actual=hashlib.sha256((root/name).read_bytes()).hexdigest();assert manifest['files'][name]['sha256']==actual,name
