"""Package sources and the tested executable without local secrets or caches."""
from pathlib import Path
import hashlib,json,os,zipfile

root=Path(__file__).resolve().parent.parent
release=root/'release';release.mkdir(exist_ok=True)
jar=root/'backend'/'target'/'lab-reserve-1.0.0.jar'
probe=root/'backend'/'target'/'classes'/'edu'/'ustb'/'lab'/'Healthcheck.class'
if not jar.exists() or not probe.exists():raise SystemExit('Build the application first.')
archive=release/'zhixing-lab-1.0.0.zip'
skip={'node_modules','target','dist','.run','.git','release','test-results','playwright-report','.idea','.tools'}
files=[]
for directory,dirs,names in os.walk(root):
    dirs[:]=[d for d in dirs if d not in skip and not (Path(directory)==root/'backend'/'src'/'main'/'resources' and d=='static')]
    for name in names:
        if name=='.env' or name.endswith(('.log','.tsbuildinfo','.zip','.tar','.tar.gz')):continue
        files.append(Path(directory)/name)
files.extend([jar,probe])
with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
    for path in sorted(files):z.write(path,'lab-reserve/'+path.relative_to(root).as_posix())
with zipfile.ZipFile(archive) as z:
    assert z.testzip() is None
    assert 'lab-reserve/.env' not in z.namelist()
    assert z.read('lab-reserve/backend/target/lab-reserve-1.0.0.jar')==jar.read_bytes()
    assert all('/.run/' not in n and '/node_modules/' not in n for n in z.namelist())
def digest(path):
    h=hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda:stream.read(1024*1024),b''):h.update(block)
    return h.hexdigest()
checksums={archive.name:digest(archive),'backend/target/'+jar.name:digest(jar)}
offline=release/'zhixing-lab-images-1.0.0.tar.gz'
if offline.exists():checksums[offline.name]=digest(offline)
(release/'checksums.sha256').write_text(''.join(v+'  '+k+'\n' for k,v in checksums.items()),encoding='utf-8')
(release/'build-info.json').write_text(json.dumps({'version':'1.0.0','archive':archive.name,'files':len(files),'bytes':archive.stat().st_size,'sha256':checksums[archive.name],'javaTarget':17,'springBoot':'3.5.16','jdbc':'org.opengauss:opengauss-jdbc:6.0.0-og','verification':'docs/VALIDATION.md'},ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({'archive':str(archive),'files':len(files),'bytes':archive.stat().st_size},ensure_ascii=False))
