#!/usr/bin/env python3
import pathlib, tempfile, subprocess, sys, importlib.util, http.server, threading, json, urllib.request, urllib.error
root=pathlib.Path(__file__).resolve().parents[1];sys.path.insert(0,str(root/'tools'))
import git_studio as g
spec=importlib.util.spec_from_file_location('bridge',root/'tools'/'studio-bridge.py');b=importlib.util.module_from_spec(spec);spec.loader.exec_module(b)
count=0
def check(label,condition):
    global count
    assert condition,label;count+=1;print('PASS',label,flush=True)
def rejected(f):
    try:f()
    except (ValueError,RuntimeError):return True
    return False
with tempfile.TemporaryDirectory() as d:
    repo=pathlib.Path(d)/'repo';repo.mkdir();subprocess.run(['git','init','-q','-b','main',str(repo)],check=True)
    def local(*args):return subprocess.check_output(['git','-C',str(repo),*args],text=True)
    local('config','user.name','WebInspector test');local('config','user.email','test@example.invalid')
    local('remote','add','origin','https://github.com/example/repo.git')
    p=repo/'a.txt';p.write_text('one\n')
    r=g.validate_repo(repo)
    def call(op,**args):return g.dispatch(r,{'operation':op,**args})
    check('opt-in disabled',rejected(lambda:g.dispatch(None,{'operation':'status'})))
    check('status untracked', '?? a.txt' in call('status')['text'])
    check('origin and branch',call('status')['origin']=='https://github.com/example/repo.git' and call('status')['branch']=='main')
    check('stage one file',call('stage',path='a.txt')['text']=='File staged')
    check('staged diff','+one' in call('staged')['text'])
    check('commit actual','initial' in call('commit',message='initial')['text'])
    check('log actual','initial' in call('log')['text'])
    p.write_text('two\n');check('working diff','+two' in call('diff')['text'])
    check('reject dirty pull',rejected(lambda:call('pull',branch='main',origin='https://github.com/example/repo.git')))
    check('reject stale branch',rejected(lambda:call('push',branch='other',origin='https://github.com/example/repo.git')))
    check('reject traversal',rejected(lambda:call('stage',path='../x')))
    check('reject absolute path',rejected(lambda:call('stage',path=str(p))))
    (repo/'sub').mkdir();check('reject directory',rejected(lambda:call('stage',path='sub')))
    check('reject arbitrary command',rejected(lambda:call('reset')))
    check('reject commit empty',rejected(lambda:call('commit',message=' ')))
    local('remote','set-url','origin','ssh://git@github.com/example/repo.git');check('reject SSH remote',rejected(lambda:call('push',branch='main',origin='ssh://git@github.com/example/repo.git')))
    server=http.server.ThreadingHTTPServer(('127.0.0.1',0),b.Handler);server.token='x'*43;server.git_repo=r;threading.Thread(target=server.serve_forever,daemon=True).start()
    def request(token):
        req=urllib.request.Request(f'http://127.0.0.1:{server.server_port}/git',json.dumps({'operation':'status'}).encode(),{'Authorization':'Bearer '+token,'Content-Type':'application/json'})
        try:
            with urllib.request.urlopen(req,timeout=5) as response:return response.status,json.load(response)
        except urllib.error.HTTPError as e:return e.code,json.load(e)
    try:
        check('Git endpoint denies unauthenticated',request('bad')[0]==403)
        check('Git endpoint status',request(server.token)[1]['branch']=='main')
    finally:server.shutdown();server.server_close()
print(f'{count}/{count} Git checks passed (no remote network writes)')
