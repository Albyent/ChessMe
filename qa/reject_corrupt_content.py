"""Run with PYTHONPATH=scripts. Only temporary or in-memory copies are changed."""
import json,tempfile,os,sys,sqlite3
from pathlib import Path
import content_gate as gate
from academy_v2.vision import validate,VISION,BLOCKED
from verify_academy import evidence
gate.check()
with tempfile.TemporaryDirectory() as d:
 src=gate.DB
 gate.DB=Path(d)/"test.db"
 gate.DB.write_bytes(src.read_bytes()+b'!')
 try:gate.check()
 except SystemExit:print("PASS altered database blocked")
 else:raise RuntimeError("altered DB accepted")
for i,change in [(3,dict(fen=BLOCKED)),(1,dict(fen=BLOCKED)),(5,dict(movesUci=["d1d2"]))]:
 try:validate({**VISION[i],**change})
 except (ValueError,AssertionError):print("PASS corrupt example rejected",VISION[i]['kind'])
 else:raise RuntimeError('invalid example accepted')
db=sqlite3.connect(':memory:')
sqlite3.connect(src.as_uri()+'?mode=ro',uri=True).backup(db)
for table,key,column,edit in [('lessons','t5_03','masterclass_json',lambda m:m['drills'][0].update(fen='4k3/7r/8/8/8/8/8/4K3 w - - 0 1')),('opening_chapters','sic_ch3','payload_json',lambda m:m.update(sparringFen=m['startFen'])),('opening_chapters','kid_ch5','payload_json',lambda m:m['drills'][0].update(fen=BLOCKED))]:
 db.execute('BEGIN')
 item=json.loads(db.execute('SELECT '+column+' FROM '+table+' WHERE id=?',(key,)).fetchone()[0])
 edit(item)
 db.execute('UPDATE '+table+' SET '+column+'=? WHERE id=?',(json.dumps(item),key))
 try:evidence(db)
 except (ValueError,AssertionError):print("PASS corrupt exercise rejected",key)
 else:raise AssertionError('bad exercise accepted')
 db.rollback()
db.execute('update eco_openings set white_win_pct=99,black_win_pct=2')
try:evidence(db)
except AssertionError:print("PASS invented rates rejected")
else:raise AssertionError("invented rates accepted")
