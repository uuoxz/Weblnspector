"""Explicit, opt-in Git operations on ONE trusted repository selected at bridge startup."""
import os, pathlib, re, subprocess, tempfile, threading
from urllib.parse import urlsplit

MAX_OUTPUT = 256 * 1024
LOCK = threading.Lock()

def run(repo, args, timeout=40):
    env = {k:v for k,v in os.environ.items() if not k.startswith('GIT_')}
    env.update(GIT_TERMINAL_PROMPT='0', GIT_LITERAL_PATHSPECS='1', GIT_EDITOR='false', GIT_SEQUENCE_EDITOR='false')
    # Trusted local config/credential helpers still apply. Disable hooks and external diff.
    cmd = ['git','-C',str(repo),'-c','core.hooksPath=/dev/null','-c','protocol.allow=never','-c','protocol.https.allow=always','-c','http.followRedirects=false','-c','submodule.recurse=false','-c','commit.gpgsign=false','-c','push.gpgSign=false','-c','push.followTags=false','-c','core.fsmonitor=false',*args]
    with tempfile.TemporaryFile() as output:
        p = subprocess.run(cmd, env=env, stdin=subprocess.DEVNULL, stdout=output, stderr=subprocess.STDOUT, timeout=timeout)
        output.seek(0); raw=output.read(MAX_OUTPUT+1)
    result = raw[:MAX_OUTPUT].decode('utf-8','replace')
    if p.returncode: raise RuntimeError(result[:4000] or f'Git exit {p.returncode}')
    return result + ('\n[Output truncated]' if len(raw)>MAX_OUTPUT else '')

def validate_repo(root):
    repo=pathlib.Path(root).expanduser().resolve(strict=True)
    if not repo.is_dir(): raise ValueError('Repository must be a directory')
    actual=pathlib.Path(run(repo,['rev-parse','--show-toplevel']).strip()).resolve()
    if actual!=repo: raise ValueError('Select repository root, not a subdirectory')
    return repo

def remote(repo, push=False):
    args=['remote','get-url']+(['--push'] if push else [])+['--all','origin']
    values=run(repo,args).splitlines()
    if len(values)!=1: raise ValueError('Exactly one origin URL required')
    u=urlsplit(values[0]);
    if u.scheme!='https' or u.netloc!='github.com' or not re.fullmatch(r'/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/?',u.path) or u.query or u.fragment:
        raise ValueError('Only credential-free https://github.com/owner/repo origin is allowed')
    return values[0]

def branch(repo):
    b=run(repo,['symbolic-ref','--short','HEAD']).strip()
    if not b or b.startswith('-') or '\n' in b: raise ValueError('Select an attached branch')
    return b

def literal_path(repo, path):
    if not isinstance(path,str) or not path or len(path)>1024 or '\x00' in path or '\n' in path: raise ValueError('Invalid path')
    p=pathlib.PurePosixPath(path)
    if p.is_absolute() or any(s in ('.','..','.git') for s in p.parts) or not p.parts: raise ValueError('Use a repository-relative file path')
    f=repo.joinpath(*p.parts)
    if not f.resolve().is_relative_to(repo) or f.is_dir(): raise ValueError('Select one file within the repository')
    return str(p)

def dispatch(repo, p):
    if repo is None: raise ValueError('Git disabled. Start bridge with --git-repo PATH to a trusted repository.')
    with LOCK:
        op=p.get('operation'); b=branch(repo)
        if op=='status':
            try: origin=remote(repo)
            except Exception: origin='No supported HTTPS GitHub origin'
            return {'branch':b,'origin':origin,'repo':str(repo),'text':run(repo,['status','--short','--branch','--untracked-files=normal'])}
        if op=='diff': return {'text':run(repo,['diff','--no-ext-diff','--no-textconv','--stat'])+'\n'+run(repo,['diff','--no-ext-diff','--no-textconv'])}
        if op=='staged': return {'text':run(repo,['diff','--cached','--no-ext-diff','--no-textconv'])}
        if op=='log': return {'text':run(repo,['log','-20','--oneline','--no-decorate'])}
        if op=='stage': return {'text':run(repo,['add','--',literal_path(repo,p.get('path'))]) or 'File staged'}
        if op=='commit':
            msg=p.get('message');
            if not isinstance(msg,str) or not msg.strip() or len(msg)>2000 or '\x00' in msg: raise ValueError('Enter a commit message')
            return {'text':run(repo,['commit','--no-gpg-sign','-m',msg])}
        if op in ('pull','push'):
            url=remote(repo,op=='push')
            if p.get('branch')!=b or p.get('origin')!=url: raise ValueError('Branch or origin changed; refresh status and review again')
            if op=='pull':
                if run(repo,['status','--porcelain']).strip(): raise ValueError('Pull requires a clean working tree')
                return {'text':run(repo,['pull','--ff-only','--no-rebase','--no-autostash','--no-recurse-submodules',url,'refs/heads/'+b])}
            return {'text':run(repo,['push','--porcelain','--no-follow-tags','--recurse-submodules=no',url,'HEAD:refs/heads/'+b])}
        raise ValueError('Unknown Git operation')
