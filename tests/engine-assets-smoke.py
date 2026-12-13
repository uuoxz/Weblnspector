"""Gate simulation only: not a real APK or genuine bundles."""
import tempfile,pathlib,subprocess,zipfile
root=pathlib.Path(__file__).resolve().parents[1]; script=root/'tools/verify-engine-assets.py'
with tempfile.TemporaryDirectory() as d:
 f=pathlib.Path(d)/'test.apk'
 assets={'typescript.js':1000000,'ts-libs.json':100000,'semantic.js':1000,'lsp.js':1000,'utf8.js':1000,'editor-tools.js':100000,'tree-tools.js':100000,'editor-licenses.txt':100}
 def write(a):
  with zipfile.ZipFile(f,'w',compression=zipfile.ZIP_DEFLATED) as z:
   for n,size in a.items():z.writestr('assets/engines/'+n,b'x'*size)
 def test(a,ok):
  write(a);r=subprocess.run(['python3',str(script),str(f)],capture_output=True);assert (r.returncode==0)==ok,r.stderr
 test(assets,True);print('PASS complete simulated asset set')
 test({k:v for k,v in assets.items() if k!='tree-tools.js'},False);print('PASS missing grammar bundle rejected')
 test({**assets,'editor-tools.js':1},False);print('PASS undersized editor bundle rejected')
print('3/3 engine asset gate simulations')
