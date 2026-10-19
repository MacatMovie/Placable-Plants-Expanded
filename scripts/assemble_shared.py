from pathlib import Path
import hashlib
root=Path(__file__).resolve().parents[1]
vers=list(sorted((root/'versions').iterdir()))
# Files that are byte-identical across all targets are genuinely shared; distinct sources stay target-specific.
relpaths=set()
for v in vers:
 relpaths.update(p.relative_to(v/'src/main/java') for p in (v/'src/main/java').rglob('*.java'))
for rel in sorted(relpaths):
 paths=[v/'src/main/java'/rel for v in vers]
 if all(p.is_file() for p in paths) and len({p.read_bytes() for p in paths})==1:
  target=root/'common/src/main/java'/rel; target.parent.mkdir(parents=True,exist_ok=True)
  target.write_bytes(paths[0].read_bytes())
  for p in paths:p.unlink()
  print('shared:', rel)
# 26.2 and 26.3 inherit 26.1-specific classes with one maintained copy, but their own Gradle/resource metadata.
base=root/'versions/neoforge-26.1.x/src/main/java'
for rel in sorted(relpaths):
 p=base/rel
 if not p.is_file():continue
 targets=[root/f'versions/neoforge-{ver}.x/src/main/java'/rel for ver in ('26.2','26.3')]
 if all(t.exists() and t.read_bytes()==p.read_bytes() for t in targets):
  new=root/'common/src/26x/java'/rel;new.parent.mkdir(parents=True,exist_ok=True)
  new.write_bytes(p.read_bytes());p.unlink()
  for t in targets:t.unlink()
  print('shared 26x:',rel)
for v in vers:
 gradle=v/'build.gradle'
 s=gradle.read_text()
 addition="\n// Shared, single-source Java logic across supported Minecraft targets.\nsourceSets.main.java.srcDir(rootProject.file('../../common/src/main/java'))\n"
 if v.name.startswith('neoforge-26.'):
  addition+="sourceSets.main.java.srcDir(rootProject.file('../../common/src/26x/java'))\n"
 # IMPORTANT rootProject.file relative to the subproject root (workspace versions/xxx)
 gradle.write_text(s+addition)
