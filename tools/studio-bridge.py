#!/usr/bin/env python3
"""Opt-in local tooling for Android. No cloud, no remote binding or shell execution."""
import argparse, hmac, http.server, json, os, pathlib, secrets, shutil, subprocess, tempfile, threading
from urllib.parse import urlsplit

LANGUAGES = {'HTML':'html','CSS':'css','JS':'javascript','JSON':'json'}
PARSERS = {'HTML':'html','CSS':'css','JS':'babel','JSON':'json'}
MAX = 8 * 1024 * 1024
LOCK = threading.BoundedSemaphore(2)

def analyze(source, language):
    from tree_sitter import Language, Parser
    import importlib
    grammar = importlib.import_module('tree_sitter_' + LANGUAGES[language])
    parser = Parser(Language(grammar.language()))
    data = source.encode('utf-8'); tree = parser.parse(data)
    # Convert byte offsets to UTF-16 once, rather than repeatedly decoding prefixes.
    offsets = {0: 0}; b = u = 0
    for ch in source:
        b += len(ch.encode('utf-8')); u += 2 if ord(ch)>65535 else 1; offsets[b]=u
    tokens=[]; errors=[]; folds=[]; symbols=set(); stack=[tree.root_node]
    while stack:
        node=stack.pop(); start=offsets[node.start_byte]; end=offsets[node.end_byte]; t=node.type
        if (node.is_error or node.is_missing) and len(errors)<200:
            errors.append({'start':start,'end':end,'message':('Missing ' if node.is_missing else 'Syntax error: ')+t,'line':node.start_point.row+1})
        if node.is_named and node.end_point.row>node.start_point.row and t in ('statement_block','class_body','object','array','element','rule_set','block','comment','function_declaration') and len(folds)<1000:
            folds.append({'start':start,'end':end,'label':t})
        if t in ('identifier','property_identifier','tag_name','class_name','id_name','property_name') and len(symbols)<1000:
            symbols.add(data[node.start_byte:node.end_byte].decode('utf-8'))
        color = 'comment' if 'comment' in t else 'string' if t in ('string','string_fragment','attribute_value','quoted_attribute_value','template_string') else 'number' if t in ('number','integer','float_value') else 'symbol' if t in ('identifier','property_identifier','tag_name','property_name') else 'keyword' if not node.is_named and t.isalpha() else None
        if color and end>start and len(tokens)<24000:tokens.append({'start':start,'end':end,'kind':color})
        if color not in ('string','comment'):stack.extend(reversed(node.children))
    return {'engine':'Tree-sitter','tokens':tokens,'errors':errors,'folds':folds,'symbols':sorted(symbols)}

def run_tool(args,source,timeout=45):
    if not shutil.which(args[0]):raise RuntimeError('Missing tool: '+args[0])
    result=subprocess.run(args,input=source,text=True,capture_output=True,timeout=timeout,check=False)
    if result.returncode:raise RuntimeError(result.stderr[-2000:] or 'Tool failed')
    return result.stdout

def dispatch(action,p,git_repo=None):
    if action=='git':
        import git_studio
        return git_studio.dispatch(git_repo,p)
    if action in ('analyze','format','emmet'):
        source=p.get('source','');language=p.get('language','HTML')
        if not isinstance(source,str) or len(source)>2_000_000 or language not in LANGUAGES:raise ValueError('Invalid source/language')
        if action=='analyze':return analyze(source,language)
        if action=='format':return {'text':run_tool(['prettier','--parser',PARSERS[language],'--no-config','--no-editorconfig'],source)}
        if len(source)>250:raise ValueError('Abbreviation too long')
        return {'text':run_tool(['node',str(pathlib.Path(__file__).with_name('emmet-expand.mjs'))],source)}
    if action=='language-service':
        source=p.get('source','');cursor=p.get('cursor');language=p.get('language')
        if not isinstance(source,str) or len(source)>200000 or type(cursor) is not int or not 0<=cursor<=len(source.encode('utf-16-le'))//2 or language not in ('JS','TS'):raise ValueError('Invalid language-service input')
        return json.loads(run_tool(['node',str(pathlib.Path(__file__).with_name('ts-language.cjs'))],json.dumps({'source':source,'cursor':cursor,'language':language,**{k:p[k] for k in ('active','files') if k in p}}),20))
    if action=='typescript':
        source=p.get('source','')
        if not isinstance(source,str) or len(source)>32000:raise ValueError('Invalid TypeScript source')
        return {'text':run_tool(['node',str(pathlib.Path(__file__).with_name('ts-transpile.mjs'))],source)}
    if action=='lighthouse':
        url=p.get('url','');parsed=urlsplit(url);port=int(p.get('port',9222))
        if parsed.scheme not in ('http','https') or not parsed.hostname or parsed.username or parsed.password or len(url)>4096 or not 1<=port<=65535:raise ValueError('Invalid audit URL/port')
        with tempfile.TemporaryDirectory(prefix='wi-audit-') as d:
            path=pathlib.Path(d)/'report.json'
            # Attach only to a user-started debugging Chrome on the same host.
            run_tool(['lighthouse',url,'--hostname=127.0.0.1',f'--port={port}','--output=json',f'--output-path={path}','--only-categories=performance,accessibility,best-practices,seo','--no-enable-error-reporting','--quiet'],'',180)
            if path.stat().st_size>16*1024*1024:raise ValueError('Report exceeds 16 MiB')
            return json.loads(path.read_text())
    raise ValueError('Unknown tool')

class Handler(http.server.BaseHTTPRequestHandler):
    def log_message(self,*args):pass
    def reply(self,status,data):
        body=json.dumps(data,ensure_ascii=False).encode();self.send_response(status);self.send_header('Content-Type','application/json');self.send_header('Cache-Control','no-store');self.send_header('Content-Length',str(len(body)));self.end_headers();self.wfile.write(body)
    def do_POST(self):
        if self.headers.get('Host')!=f'127.0.0.1:{self.server.server_port}' or not hmac.compare_digest(self.headers.get('Authorization',''),'Bearer '+self.server.token) or self.headers.get('Origin'):
            self.reply(403,{'error':'Unauthorized'});return
        if not LOCK.acquire(blocking=False):self.reply(429,{'error':'Tools busy'});return
        try:
            n=int(self.headers.get('Content-Length','0'));
            if not 0<n<=MAX: raise ValueError('Invalid size')
            p=json.loads(self.rfile.read(n));self.reply(200,dispatch(self.path.removeprefix('/'),p,getattr(self.server,'git_repo',None)))
        except Exception as e:self.reply(400,{'error':str(e)[:2500]})
        finally:LOCK.release()

def main():
    ap=argparse.ArgumentParser();ap.add_argument('--port',type=int,default=8765);ap.add_argument('--git-repo',help='Opt in to one trusted Git repository root');args=ap.parse_args()
    server=http.server.ThreadingHTTPServer(('127.0.0.1',args.port),Handler);server.token=secrets.token_urlsafe(32)
    if args.git_repo:
        import git_studio
        server.git_repo=git_studio.validate_repo(args.git_repo)
        print('Git enabled for trusted repository:',server.git_repo,flush=True)
    print(f'WebInspector local bridge: 127.0.0.1:{args.port}\nSession token: {server.token}',flush=True);server.serve_forever()
if __name__=='__main__':main()
