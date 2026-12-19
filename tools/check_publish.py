"""Exercise publication and rollback using actual DAO SQL."""
import pathlib, sqlite3, re
src=(pathlib.Path(__file__).resolve().parents[1]/"app/src/main/java/fr/waxy/database/Cache.kt").read_text(encoding="utf8")
def sql(name):
 return re.search(r'@Query\("([^"]+)"\) fun '+name+r'\(',src)[1]
db=sqlite3.connect(":memory:")
db.executescript("""
CREATE TABLE Entry(profile,id,parent,kind,PRIMARY KEY(profile,id));
INSERT INTO Entry VALUES('p','old','','Direct'),('q','other','','Direct'),('staging:p','new','','Direct');
""")
args=dict(p="p",stage="staging:p",all=True)
def publish(fail):
 with db:
  db.execute(sql("clear"),args)
  db.execute(sql("publishEntries"),args)
  if fail: raise RuntimeError()
try: publish(True)
except RuntimeError: pass
assert db.execute("SELECT id FROM Entry WHERE profile='p'").fetchone()==("old",)
publish(False)
assert db.execute("SELECT id FROM Entry ORDER BY profile").fetchall()==[("new",),("other",)]
print("Atomic publish OK")

# A refresh replaces top-level rows and prunes only orphaned episodes.
db.executescript("""
INSERT INTO Entry VALUES('p','disabled','','Séries'),('p','active','','Séries'),
 ('p','ep1','disabled','Episode'),('p','ep2','active','Episode'),
 ('staging:p','active','','Séries');
""")
args["all"]=False
with db:
 db.execute(sql("clear"),args)
 db.execute(sql("publishEntries"),args)
 db.execute(sql("prune"),args)
assert db.execute("SELECT id FROM Entry WHERE profile='p' ORDER BY id").fetchall()==[("active",),("ep2",)]
assert not db.execute("SELECT 1 FROM Entry WHERE profile='staging:p'").fetchall()
print("Filtered refresh OK")
