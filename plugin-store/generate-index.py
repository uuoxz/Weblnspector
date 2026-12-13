#!/usr/bin/env python3
"""Generate a deterministic public catalogue. Does not publish anything."""
import argparse, hashlib, json, pathlib, re, os, subprocess, sys
p=argparse.ArgumentParser();p.add_argument('repository',help='OWNER/REPOSITORY');p.add_argument('--ref',default='main');a=p.parse_args()
if not re.fullmatch(r'[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+',a.repository) or not re.fullmatch(r'[A-Za-z0-9_.-]+',a.ref):p.error('Invalid GitHub repository or ref')
root=pathlib.Path(__file__).resolve().parent
META={
 'clock':('utilities','Clock','Часы','Formats the current date/time without network or file access.','Форматирует текущие дату и время без доступа к сети и файлам.'),
 'json-pretty':('json','JSON Pretty','JSON Форматирование','Pretty-prints JSON input.','Форматирует JSON с отступами.'),
 'json-sort':('json','JSON Sort','JSON Сортировка','Sorts top-level JSON object keys.','Сортирует ключи JSON-объекта.'),
 'sort-lines':('text','Sort Lines','Сортировка строк','Sorts text lines.','Сортирует строки текста.'),
 'text-stats':('text','Text Stats','Статистика текста','Counts characters, words and lines.','Считает символы, слова и строки.'),
 'unique-lines':('text','Unique Lines','Уникальные строки','Removes duplicate text lines.','Удаляет повторяющиеся строки.'),
 'url-encode':('web','URL Encode','URL Кодирование','Percent-encodes text for URLs.','Кодирует текст для URL.'),
}
entries=[]
for file in sorted((root/'plugins').glob('*.js')):
 data=file.read_bytes();assert 0<len(data)<=32000
 category,en,ru,desc_en,desc_ru=META.get(file.stem,('utilities',file.stem.replace('-',' ').title(),file.stem.replace('-',' ').title(),'Open-source utility plugin.','Плагин с открытым исходным кодом.'))
 sha=hashlib.sha256(data).hexdigest();source=f'https://raw.githubusercontent.com/{a.repository}/{a.ref}/plugin-store/plugins/{file.name}'
 entries.append(dict(name=file.name,title=en,title_ru=ru,description=desc_en,description_ru=desc_ru,version='1.0.0',category=category,source=source,sha256=sha,permissions=[],changelog=['1.0.0 — initial public release'],versions=[dict(version='1.0.0',source=source,sha256=sha)]))
(root/'index.json').write_text(json.dumps({'format':2,'generatedFrom':a.ref,'plugins':entries},indent=2,ensure_ascii=False)+'\n')
key=os.environ.get('WI_PLUGIN_SIGNING_KEY','').strip()
if key: subprocess.check_call([sys.executable,str(root/'sign-catalogue.py'),str(root/'index.json'),'--private-key',key])
print(f'Generated {len(entries)} entries'+(' and signed them.' if key else ' (unsigned; safe auto-update remains disabled).'))
