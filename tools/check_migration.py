"""Compare the original table with Room's generated schema after migration."""
import sys
import re
import sqlite3
from pathlib import Path

db = sqlite3.connect(":memory:")
root = Path(__file__).resolve().parents[1]
src = (root / "app/src/main/java/fr/waxy/database/Cache.kt").read_text(encoding="utf-8")
generated = Path(sys.argv[1]) if len(sys.argv)>1 else root / "app/build/verified/generated/source/kapt/platformDebug/fr/waxy/database/Cache_Impl.java"
new = generated.read_text(encoding="utf-8")
tables = re.findall(r'db.execSQL\("(CREATE TABLE IF NOT EXISTS `[^"]+)"\)', new)
assert len(tables) == 4
for sql in tables:
    db.execute(re.sub(r"`added`.*?PRIMARY KEY", "PRIMARY KEY", re.sub(r"`guideUpdated`.*?, ", "", sql)))
db.execute("INSERT INTO Profile VALUES ('p','test','M3U','opaque',100)")
db.execute("INSERT INTO Entry VALUES ('p','film','Titre','Films','','opaque','','','','',0,1)")
db.execute("INSERT INTO Mark VALUES ('p','film',1,123,42000,100000,0)")
for sql in re.findall(r'db.execSQL\("(ALTER TABLE [^"]+)"\)', src):
    db.execute(sql)
db.execute(next(t for t in tables if "`Entry`" in t).replace("`Entry`", "`Expected`"))
assert list(db.execute("pragma table_info(Entry)")) == list(db.execute("pragma table_info(Expected)"))
assert db.execute("""SELECT p.name, e.url, m.favorite, m.position, e.added,e.rating,e.archive,e.backdrop
FROM Profile p JOIN Entry e ON e.profile=p.id JOIN Mark m ON m.profile=e.profile AND m.id=e.id""").fetchone() == ("test","opaque",1,42000,0,0,0,"")
assert db.execute("SELECT guideUpdated FROM Profile").fetchone()==(0,)
print("SQLite v1 -> v2 -> v3 OK: schema, profile, encrypted URL, favorite and progress")
