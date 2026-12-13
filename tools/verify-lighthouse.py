#!/usr/bin/env python3
import hashlib,pathlib,zipfile,sys
root=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/assets/lighthouse'
expected='09259e4d7dbd1a04a3aa51e23bd7c21b0e0e7715c087c6701d4fa99a69799c8d'
names=['lighthouse-dt-bundle.js','host.js','adapter.js','third-party-web.js','LICENSE-Apache-2.0.txt','CHROMIUM-NOTICES.txt']
def verify(read):
 for name in names:
  data=read(name)
  assert data,name+' missing/empty'
  if name==names[0]:assert hashlib.sha256(data).hexdigest()==expected,'Lighthouse engine checksum mismatch'
  if name=='third-party-web.js':assert hashlib.sha256(data).hexdigest()=='93747399eabe422b83be63a55e2783b98a8f0d25760e0ad4d31de453ee2cbbfc','Third party dataset checksum mismatch'
  print('PASS',name,len(data))
if len(sys.argv)>1:
 with zipfile.ZipFile(sys.argv[1]) as z:verify(lambda name:z.read('assets/lighthouse/'+name))
else:verify(lambda name:(root/name).read_bytes())
