#!/usr/bin/env python3
"""Vérifie (sans Gradle) la cohérence du catalogue de versions : TOML valide, chaque `libs.xxx.yyy` des fichiers *.gradle.kts
existe dans [libraries]/[plugins], chaque version.ref existe, et chaque artefact importé par le Java est déclaré EXPLICITEMENT.
Usage : python3 _migration/verification_jvm/check_gradle_catalog.py [chemin/vers/build.gradle.kts]"""
import re,sys,glob,tomllib,os
root=os.path.abspath(os.path.join(os.path.dirname(__file__),'..','..'))
cat=tomllib.load(open(root+'/gradle/libs.versions.toml','rb'))
vers=cat.get('versions',{}); libs=cat.get('libraries',{}); plugins=cat.get('plugins',{})
bad=[]
for n,l in list(libs.items())+list(plugins.items()):
    if isinstance(l,dict) and 'version' in l and isinstance(l['version'],dict) and l['version'].get('ref') not in vers: bad.append(('version.ref inconnu',n,l['version'].get('ref')))
def acc(n): return n.replace('-','.').replace('_','.')
known={acc(n) for n in libs}; known_pl={acc(n) for n in plugins}
files=[sys.argv[1]] if len(sys.argv)>1 else [root+'/app/build.gradle.kts',root+'/build.gradle.kts']
refs=[]
for f in files:
    txt=open(f,encoding='utf8').read()
    txt=re.sub(r'//[^\n]*','',txt)
    for m in re.finditer(r'libs\.plugins\.([\w.]+)',txt):
        if m.group(1) not in known_pl: bad.append(('plugin inconnu',f,m.group(1)))
    for m in re.finditer(r'libs\.(?!plugins\.|versions\.)([\w.]+)',txt):
        refs.append(m.group(1))
        if m.group(1) not in known: bad.append(('alias inconnu',os.path.basename(f),m.group(1)))
print('catalogue: %d versions, %d bibliothèques, %d plugins | références libs.* analysées: %d'%(len(vers),len(libs),len(plugins),len(refs)))
print('ANOMALIES:',bad if bad else 'aucune')
# artefacts déclarés explicitement (groupe:artefact) vs exigés par le Java
declared={}
for n,l in libs.items():
    if 'group' in l: declared[acc(n)]=l['group']+':'+l['name']
explicit={declared[r] for r in refs if r in declared}
need={'androidx.activity:activity','androidx.core:core','androidx.lifecycle:lifecycle-viewmodel','androidx.lifecycle:lifecycle-runtime','androidx.fragment:fragment','androidx.appcompat:appcompat','com.google.android.material:material','androidx.recyclerview:recyclerview','androidx.constraintlayout:constraintlayout','androidx.swiperefreshlayout:swiperefreshlayout','androidx.navigation:navigation-fragment','androidx.navigation:navigation-ui','androidx.lifecycle:lifecycle-livedata'}
miss=sorted(need-explicit)
print('artefacts exigés par le Java NON déclarés explicitement:',miss if miss else 'aucun  ✔')
sys.exit(1 if bad or miss else 0)
