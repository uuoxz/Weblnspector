"""Test release-script gating with simulated Android tools. NOT APK signature verification."""
import os, pathlib, subprocess, tempfile, zipfile
root=pathlib.Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as d:
    d=pathlib.Path(d); sdk=d/'sdk'; bin=d/'bin';bin.mkdir();sdk.mkdir()
    signer=bin/'apksigner'; signer.write_text('#!/bin/sh\nexit "${FAKE_SIGN_STATUS:-0}"\n');signer.chmod(0o755)
    aapt=bin/'aapt2';aapt.write_text('''#!/bin/sh
printf "package: name='%s' versionCode='%s' versionName='%s'\\n" "${FAKE_PACKAGE:-com.uuoxz.webinspector}" "${FAKE_CODE:-21}" "${FAKE_VERSION:-0.21.0}"
''');aapt.chmod(0o755)
    apk=d/'valid.apk'
    with zipfile.ZipFile(apk,'w') as z:z.writestr('AndroidManifest.xml','fake manifest for test only')
    invalid=d/'bad.apk';invalid.write_text('not a ZIP')
    env={**os.environ,'PATH':str(bin)+os.pathsep+os.environ['PATH'],'ANDROID_HOME':str(sdk)}
    def verify(p,ok,**extra):
        r=subprocess.run(['bash',str(root/'tools/verify-apk.sh'),str(p)],cwd=d,env={**env,**extra},capture_output=True,text=True)
        assert (r.returncode==0)==ok,(r.stdout,r.stderr,r.returncode)
    verify(apk,True);print('PASS accepted simulated correct metadata and signer status')
    verify(apk,False,FAKE_SIGN_STATUS='1');print('PASS rejected invalid signature status')
    verify(apk,False,FAKE_PACKAGE='com.example.other');print('PASS rejected wrong package')
    verify(apk,False,FAKE_CODE='18');print('PASS rejected wrong versionCode')
    verify(apk,False,FAKE_VERSION='0.18.0');print('PASS rejected wrong versionName')
    verify(invalid,False);print('PASS rejected corrupt ZIP')
    verify(d/'absent.apk',False);print('PASS rejected missing artifact')
print('7/7 release gate simulations passed; no real APK tested')
