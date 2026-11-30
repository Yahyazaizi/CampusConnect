#!/usr/bin/env python3
"""Contrôles statiques du Lot 4 (SANS Android SDK) : XML bien formés, références @string/@color/@drawable/@style/@layout,
identifiants ViewBinding utilisés dans le Java, syntaxe Java. NE REMPLACE PAS aapt/javac Android : seul `./gradlew assembleDebug` fait foi.
Usage : python3 _migration/verification_jvm/check_ui.py   (depuis la racine du projet)"""
import os, re, subprocess, sys, glob, tempfile
import xml.etree.ElementTree as ET
ROOT=os.path.abspath(os.path.join(os.path.dirname(__file__),'..','..'))
RES=os.path.join(ROOT,'app/src/main/res'); UI=os.path.join(ROOT,'app/src/main/java/com/campusconnect/app/ui'); MAIN=os.path.join(ROOT,'app/src/main/java/com/campusconnect/app/MainActivity.java')
def UIJ(): return sorted(glob.glob(UI+'/*.java'))+([MAIN] if os.path.exists(MAIN) else [])
errs=[]
# 1. bien formés + inventaire
defined={k:set() for k in ['string','color','drawable','style','layout','id','dimen','attr','mipmap','xml','plurals','array','bool','integer']}
files=glob.glob(RES+'/**/*.xml',recursive=True); trees={}
for f in files:
    try: trees[f]=ET.parse(f)
    except ET.ParseError as e: errs.append(f'XML mal formé {os.path.relpath(f,ROOT)}: {e}')
for f,t in trees.items():
    rel=os.path.relpath(f,RES); d=rel.split(os.sep)[0].split('-')[0]
    if d in ('layout','drawable','mipmap','xml','color'): defined[d if d!='color' else 'color'].add(os.path.splitext(os.path.basename(f))[0])
    if d=='drawable' or d=='mipmap': defined['drawable'].add(os.path.splitext(os.path.basename(f))[0])
    if d=='values':
        for el in t.getroot():
            n=el.get('name')
            if not n: continue
            tag=el.tag
            if tag=='item' and el.get('type'): tag=el.get('type')
            defined.setdefault(tag,set()).add(n.replace('.','_') if tag=='style' else n)
            if tag=='style': defined['style'].add(n)
    for el in t.getroot().iter():
        for k,v in el.attrib.items():
            m=re.match(r'@\+id/(\w+)',v)
            if m: defined['id'].add(m.group(1))
# 2. références
ext={'style':re.compile(r'^(Widget|Theme|TextAppearance|ThemeOverlay|ShapeAppearance|Base)\.(Material|AppCompat|MaterialComponents|Material3)')}
for f,t in trees.items():
    for el in t.getroot().iter():
        vals=list(el.attrib.values())+([el.text] if el.text else [])
        for v in vals:
            for m in re.finditer(r'@(string|color|drawable|style|layout|dimen|mipmap|xml)/([\w.]+)',v or ''):
                kind,name=m.groups()
                if name in defined[kind] or name.replace('.','_') in defined[kind]: continue
                if kind=='style' and ext['style'].match(name): continue
                if kind=='color' and name in ('white','black','transparent'): continue
                errs.append(f'Référence introuvable @{kind}/{name} dans {os.path.relpath(f,ROOT)}')
            for m in re.finditer(r'@id/(\w+)',v or ''):
                if m.group(1) not in defined['id']: errs.append(f'@id/{m.group(1)} introuvable dans {os.path.relpath(f,ROOT)}')
# 3. ViewBinding
def snake(cls): return re.sub(r'(?<!^)(?=[A-Z])','_',cls[:-len('Binding')]).lower()
def camel(i): p=i.split('_'); return p[0]+''.join(x.title() for x in p[1:])
def layout_ids(name):
    f=os.path.join(RES,'layout',name+'.xml')
    if not os.path.exists(f): return None
    ids=set(); incl={}
    for el in ET.parse(f).getroot().iter():
        v=el.attrib.get('{http://schemas.android.com/apk/res/android}id')
        if v and v.startswith('@+id/'):
            ids.add(camel(v[5:]))
            if el.tag=='include': incl[camel(v[5:])]=el.attrib.get('layout','').replace('@layout/','')
    return ids,incl
for jf in UIJ():
    src=open(jf,encoding='utf-8').read()
    cls=set(re.findall(r'\b(\w+Binding)\b',src))-{'ViewBinding'}
    cls={c for c in cls if c not in ('ViewDataBinding',)}
    if not cls: continue
    allids=set(); incl={}
    for c in cls:
        r=layout_ids(snake(c))
        if r is None: errs.append(f'{os.path.basename(jf)}: layout introuvable pour {c} ({snake(c)}.xml)'); continue
        allids|=r[0]; incl.update(r[1])
    for m in re.finditer(r'\b(?:binding|b)\.(\w+)(?:\.(\w+))?',src):
        a,b=m.groups()
        if a.startswith('get'): continue
        if a not in allids: errs.append(f'{os.path.basename(jf)}: binding.{a} absent des layouts {sorted(snake(c)+".xml" for c in cls)}')
        elif b and a in incl:
            inner=layout_ids(incl[a])
            if inner and b not in inner[0] and b!='getRoot': errs.append(f'{os.path.basename(jf)}: binding.{a}.{b} absent de {incl[a]}.xml')
# 3b. références R.xxx.yyy dans le Java UI
for jf in UIJ():
    src=open(jf,encoding='utf-8').read()
    for m in re.finditer(r'(?<![\w.])(?:com\.campusconnect\.app\.)?R\.(string|id|style|drawable|layout|color)\.(\w+)',src):
        kind,name=m.groups()
        ok = name in defined[kind] or name in {n.replace('.','_') for n in defined[kind]}
        if not ok: errs.append(f'{os.path.basename(jf)}: R.{kind}.{name} introuvable')
# 4. syntaxe Java (erreurs hors « symbole/paquet introuvable »)
out=tempfile.mkdtemp()
jfs=UIJ()
r=subprocess.run(['javac','--release','17','-encoding','UTF-8','-proc:none','-d',out,'-Xmaxerrs','100000']+jfs,capture_output=True,text=True)
for line in r.stderr.splitlines():
    if re.search(r'\.java:\d+: error:',line) and not re.search(r'cannot find symbol|does not exist|cannot access|static import only|package .* not|incompatible types|cannot be applied|has private access|method .* in class|not abstract|does not override|cannot infer|unreported|invalid method ref|bad operand|is not public|no suitable|already defined|cannot be dereferenced|lambda expression not expected here',line):
        errs.append('Syntaxe/erreur Java : '+line.strip())
print(f'{len(files)} XML, {len(jfs)} fichiers Java UI analysés')
for e in errs: print('ERREUR',e)
print('RESULTAT :', 'OK' if not errs else f'{len(errs)} problème(s)')
sys.exit(1 if errs else 0)
