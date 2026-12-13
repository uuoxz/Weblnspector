#!/usr/bin/env python3
"""Sign catalogue entries with ECDSA P-256/SHA-256 using OpenSSL. Private keys are never written to the catalogue."""
import argparse,base64,hashlib,json,pathlib,subprocess,tempfile
p=argparse.ArgumentParser();p.add_argument('index',nargs='?',default=str(pathlib.Path(__file__).with_name('index.json')));p.add_argument('--private-key',required=True);a=p.parse_args()
idx=pathlib.Path(a.index);key=pathlib.Path(a.private_key);data=json.loads(idx.read_text())
# Validate key and export SubjectPublicKeyInfo DER. OpenSSL rejects the wrong key type/curve below.
text=subprocess.check_output(['openssl','pkey','-in',str(key),'-text_pub','-noout'],text=True,stderr=subprocess.STDOUT)
if 'prime256v1' not in text and 'P-256' not in text: raise SystemExit('Signing key must be EC P-256 / prime256v1')
pub=subprocess.check_output(['openssl','pkey','-in',str(key),'-pubout','-outform','DER'])
pub64=base64.b64encode(pub).decode();kid=hashlib.sha256(pub).hexdigest()
def canonical(e):
 perms=','.join(sorted(e.get('permissions',[])))
 return (f"webinspector-plugin-signature-v1\nname={e['name']}\nversion={e['version']}\nsource={e['source']}\nsha256={e['sha256'].lower()}\npermissions={perms}\n").encode()
for e in data['plugins']:
 with tempfile.NamedTemporaryFile() as f:
  f.write(canonical(e));f.flush();sig=subprocess.check_output(['openssl','dgst','-sha256','-sign',str(key),f.name])
 e['authorKey']=pub64;e['authorKeyId']=kid;e['signature']=base64.b64encode(sig).decode()
 for v in e.get('versions',[]):
  # Current format versions inherit the signed top-level release. Historical versions may be signed separately later.
  if v.get('version')==e['version']: v.update(authorKeyId=kid,signature=e['signature'])
data['signatureAlgorithm']='ECDSA-P256-SHA256';idx.write_text(json.dumps(data,indent=2,ensure_ascii=False)+'\n')
print('Signed',len(data['plugins']),'entries with author key',kid)
