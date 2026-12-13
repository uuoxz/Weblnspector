import pathlib, tempfile, subprocess, json, html.parser
root=pathlib.Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as tmp:
 subprocess.run(['python3',str(root/'plugin-store/render-pages.py'),tmp],check=True)
 p=pathlib.Path(tmp);index=json.loads((p/'index.json').read_text());source=(p/'index.html').read_text()
 class Parser(html.parser.HTMLParser):
  def __init__(self):super().__init__();self.cards=0;self.links=[]
  def handle_starttag(self,t,a):
   if t=='article':self.cards+=1
   if t=='a':self.links.append(dict(a).get('href'))
 parser=Parser();parser.feed(source);assert parser.cards==len(index['plugins']);print('PASS card count')
 assert all(x['source'] in parser.links for x in index['plugins']);print('PASS source links')
 assert 'Content-Security-Policy' in source and "default-src 'none'" in source;print('PASS restrictive CSP')
 assert 'dataset.search' in (p/'search.js').read_text();print('PASS search handler present')
print('4/4 catalogue rendering checks; not a live publication')
