#!/usr/bin/env python3
from pathlib import Path
import re, sys, xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
def load(path):
    r=ET.parse(path).getroot(); return {x.attrib['name']:x.text or '' for x in r.findall('string')}
en=load(root/'app/src/main/res/values/strings.xml'); ru=load(root/'app/src/main/res/values-ru/strings.xml')
missing_en=sorted(set(ru)-set(en));missing_ru=sorted(set(en)-set(ru))
blank=sorted(k for k in set(en)&set(ru) if not en[k].strip() or not ru[k].strip())
# A strict UI audit: direct literal Text/Button labels must be resource-backed via studioLabel/stringResource,
# except protocol/code/product names and values containing runtime interpolation.
violations=[]
label_source=(root/'app/src/main/java/com/uuoxz/webinspector/StudioLabels.kt').read_text()
resource_labels=set(re.findall(r'^\s*\"([^\"]+)\"\s+to\s+R\.string\.wi_[0-9a-f]+,?\s*$', label_source, re.M))
missing_label_resources=[]
for p in (root/'app/src/main/java/com/uuoxz/webinspector').glob('*.kt'):
    text=p.read_text()
    for no,line in enumerate(text.splitlines(),1):
        for m in re.finditer(r'\bstudioLabel\(\s*"([^"]+)"\s*\)', line):
            if m.group(1) not in resource_labels:
                missing_label_resources.append(f'{p.name}:{no}: {m.group(1)}')
        for m in re.finditer(r'\b(?:Text|Action|ExpressiveButton|Toggle|MotionTile)\(\s*"([^"$]+)"',line):
            value=m.group(1).strip()
            if not value: continue
            if re.fullmatch(r'[A-Z0-9 ./:+_·×–—-]{1,40}',value): continue
            if value.startswith(('http://','https://','ws://','wss://')): continue
            violations.append(f'{p.name}:{no}: {value}')
print(f'en={len(en)} ru={len(ru)} missing_en={len(missing_en)} missing_ru={len(missing_ru)} blank={len(blank)}')
if missing_en: print('MISSING EN:',*missing_en,sep='\n  ')
if missing_ru: print('MISSING RU:',*missing_ru,sep='\n  ')
if blank: print('BLANK:',*blank,sep='\n  ')
print(f'studioLabel literals without Android resource={len(missing_label_resources)}')
for v in missing_label_resources[:200]: print('  '+v)
print(f'direct UI literals={len(violations)}')
for v in violations[:200]: print('  '+v)
if missing_en or missing_ru or blank or missing_label_resources or violations: sys.exit(1)
print('PASS: RU/EN parity, studioLabel resource coverage and direct UI literal audit')
