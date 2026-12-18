"""Exercise the Room SQL with several episodes, profiles and seasons."""
from pathlib import Path
import sqlite3, re

src = (Path(__file__).resolve().parents[1]/"app/src/main/java/fr/waxy/database/Cache.kt").read_text(encoding="utf-8")
def query(name):
    prefix=re.search('val '+name+'="""(.*?)"""',src,re.S)[1]
    return prefix+re.search(r'@Query\('+name+r'\+"""(.*?)"""',src,re.S)[1]

db=sqlite3.connect(":memory:")
db.row_factory=sqlite3.Row
db.executescript("""
CREATE TABLE Entry(profile,id,title,kind,parent,number,adult,PRIMARY KEY(profile,id));
CREATE TABLE Mark(profile,id,time,position,duration,seen,favorite,PRIMARY KEY(profile,id));
CREATE INDEX timeline ON Mark(profile,time);
CREATE INDEX episodes ON Entry(profile,parent);
""")
for p in ["a","b"]:
    for series in ["one","two","hidden"]:
        db.execute("INSERT INTO Entry VALUES(?,?,?,'Séries','',0,?)",(p,series,series,int(series=="hidden")))
        for n in [10001,10002,10003,20001]:
            db.execute("INSERT INTO Entry VALUES(?,?,?,'Épisodes',?,?,0)",(p,series+str(n),"episode",series,n))
    for k in ["Films","Direct"]:
        db.execute("INSERT INTO Entry VALUES(?,?,?,?,'',0,0)",(p,k,k,k))

def mark(id,t,pos=0,p="a"):
    db.execute("INSERT OR REPLACE INTO Mark VALUES(?,?,?,?,1000,?,0)",(p,id,t,pos,int(not pos)))

def recent(parent="",kind="Épisodes"):
    return list(db.execute(query("recent"),dict(p="a",kind=kind,parent=parent,adult=0,grouped=int(kind=="Épisodes" and not parent))))

mark("one10001",1,500)
mark("one10002",5)
mark("one10003",6)
mark("one20001",10,500,"b")
mark("hidden10001",11)
mark("two10001",4)
mark("Direct",12)
mark("Films",13)
assert [r["id"] for r in recent()] == ["one10003","two10001"]
assert [r["id"] for r in recent("one")] == ["one10003","one10002","one10001"]
assert db.execute(query("cards"),dict(p="a",parent="one",number=10003,adult=0)).fetchone()["id"]=="one20001"
assert recent(kind="Films")[0]["id"]=="Films"
assert recent(kind="Direct")[0]["id"]=="Direct"
mark("one10002",20,740)
assert recent()[0]["position"]==740
assert recent()[0]["seriesTitle"]=="one"
print("Recent playback SQL OK")
