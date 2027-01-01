"""Independent diagram and attack assertions for the shipped opening chapters."""
from pathlib import Path
import json,sqlite3,chess,hashlib,re,collections,sys
path=Path('core/database/src/main/assets/databases/chessme_content.db')
db=sqlite3.connect("file:"+str(path)+"?mode=ro",uri=True)
print('Checked',hashlib.sha256(path.read_bytes()).hexdigest())
count=collections.Counter()
allpos={}
def pathdata(b,moves,history):
 z=b.copy()
 for i,u in enumerate(moves):
  history[z.fen()].append(moves[i:])
  m=z.parse_uci(u)
  assert m in z.legal_moves
  z.push(m)
  assert z.is_valid()
  count['replayed_plies']+=1
 return z
for k,pkg in db.execute("select id,payload_json from opening_chapters"):
 c=json.loads(pkg)
 count['chapters']+=1
 b=chess.Board(c['startFen'])
 scores={col:sum([0,1,3,3,5,9,0][p.piece_type] for p in b.piece_map().values() if p.color==col) for col in [True,False]}
 assert abs(scores[True]-scores[False])<=1,(k,scores)
 assert b.is_valid() and not b.is_game_over()
 seen=collections.defaultdict(list); frames=[]
 pathdata(b,[f['moveUci'] for f in c['frames'][1:]],seen)
 for n,f in enumerate(c['frames']):
  count['frames']+=1
  a=b.copy()
  if f['moveUci']:
   u=f['moveUci'];m=b.parse_uci(u)
   assert f['moveSan']==b.san(m),(k,f)
   for arrow in f["arrows"]:assert arrow["from"]+arrow["to"]==u[:4],(k,arrow,u)
   b.push(m)
  assert b.is_valid() and f['body']
  frames.append(b.copy(stack=False))
  for w in f["whatIfs"]:
   count['branches']+=1
   pathdata(a if w['fromPrev'] else b,w['movesUci'],seen)
 allpos[k]=frames
 assert c['sparringFen']==b.fen(),k
 assert not b.is_game_over()
 for d in c['drills']:
  count['drills']+=1
  x=chess.Board(d['fen']);sol=d['solutionUci']
  assert x.turn==(c['side']=='White')
  assert len(sol)%2==1 and any(v[:len(sol)]==sol for v in seen[x.fen()]),(k,x.fen(),sol)
  pathdata(x,sol,collections.defaultdict(list))
  for u in list(d['acceptableUci'])+list(d['refutations']):assert x.parse_uci(u) in x.legal_moves
  if d['successBody'][:1].isdigit():assert d['successBody'].split(' · ')[0]==x.variation_san([chess.Move.from_uci(u) for u in sol]),(k,d)
def sq(x):return chess.parse_square(x)
def attacks(k,idx,pairs):
 b=allpos[k][idx]
 for token in pairs.split():
  a,z=map(sq,[token[:2],token[2:]])
  assert z in b.attacks(a),(k,idx,token,b.fen())
  count['direct_relationships']+=1
def special(k,idx,notation,flag):
 b=allpos[k][idx]
 assert b.is_pinned(b.piece_at(sq(notation)).color,sq(notation))==flag,k
 count['pins']+=1
for k,i,s in [
 ('london_ch1',1,'d4c5 d4e5 d1d4'),('london_ch1',3,'f4e5 f4c7'),('london_ch1',4,'f6e4'),('london_ch1',5,'e3d4 f1d3'),('london_ch1',6,'e6d5'),('london_ch1',7,'d4e5 f4e5 f3e5'),
 ('london_ch2',1,'c5d4'),('london_ch2',2,'c3d4 e3d4 b1d2'),('london_ch2',3,'c6d4'),('london_ch2',4,'d2e4'),('london_ch2',5,'e6d5'),
 ('london_ch3',1,'b6b2'),('london_ch3',2,'b3b2 a2b3'),('london_ch3',3,'c6d4'),('london_ch3',4,'c3d4 e3d4'),
 ('london_ch4',1,'c3e4'),('london_ch4',3,'c3e4'),('london_ch4',4,'d6e5'),('london_ch4',5,'d2f4'),
 ('london_ch5',2,'c4d5 d1b3'),('london_ch5',3,'e6d5'),('london_ch5',4,'b3b7'),
 ('london_ch6',1,'d4e5 f4e5'),('london_ch6',3,'e5f6'),('london_ch6',4,'d7e5'),('london_ch6',5,'h5h7 d3h7'),
 ('italian_ch1',2,'f6e4'),('italian_ch1',3,'d3e4'),('italian_ch2',1,'g5f7 c4f7 d8f6'),('italian_ch2',2,'d5c4'),('italian_ch3',1,'d4e5 d4c5'),('italian_ch3',3,'d4c5'),('italian_ch4',2,'a6b5'),
 ('vienna_ch1',2,'e5d4'),('vienna_ch1',3,'c3e4'),('vienna_ch1',4,'f6e4'),('vienna_ch1',5,'f4e5'),('vienna_ch2',2,'e5f6 c3d5 c3e4'),('vienna_ch3',1,'e5f6'),('vienna_ch3',2,'e4c3'),('vienna_ch3',3,'f3e4 f3f7'),('vienna_ch4',1,'c4f7'),('vienna_ch4',2,'c5f2'),('vienna_ch4',3,'g4g7'),('vienna_ch5',1,'c5f2'),('vienna_ch5',2,'f4e5'),('vienna_ch5',3,'d6e5'),
 ('qg_ch1',2,'d5e4'),('qg_ch1',3,'c4d5'),('qg_ch2',1,'e3d4 f1c4'),('qg_ch2',2,'f6e4'),('qg_ch2',3,'c4f7'),('qg_ch3',3,'g5f6'),('qg_ch4',1,'d7f6 f8b4'),('qg_ch4',2,'e3d4'),('qg_ch5',1,'f3d4 f3e5'),('qg_ch5',2,'f6d5'),('qg_ch5',3,'c3d5 c4d5'),
 ('ruy_ch1',1,'b5c6 c6e5'),('ruy_ch1',2,'a6b5'),('ruy_ch1',3,'a4c6'),('ruy_ch2',1,'c3d4 b3c2'),('ruy_ch2',2,'d6e5'),('ruy_ch2',3,'h3g4'),('ruy_ch4',1,'d3e4'),('ruy_ch4',2,'c5f2'),('ruy_ch5',1,'a4b5 a6b5'),('ruy_ch5',3,'d3e4'),
 ('caro_ch1',1,'c6d5'),('caro_ch1',3,'d5e4'),('caro_ch2',2,'f3d4 f3e5'),('caro_ch2',3,'e6d5'),('caro_ch3',3,'f5e4'),('caro_ch4',2,'d3h7'),('caro_ch4',3,'c6d4'),('caro_ch5',3,'e5d4 d8h4'),
 ('sic_ch1',1,'c5d4'),('sic_ch1',2,'f3d4 f3e5'),('sic_ch1',3,'d6e5'),('sic_ch2',1,'a6b5'),('sic_ch2',3,'e5d4'),('sic_ch3',0,'c8c3'),('sic_ch3',3,'a2a1'),('sic_ch4',1,'d5e4'),('sic_ch5',3,'d5c4 d5e4'),
 ('fr_ch1',1,'e6d5'),('fr_ch1',3,'d5e4'),('fr_ch2',1,'c5d4'),('fr_ch2',3,'c6d4 c5d4'),('fr_ch3',1,'b4c3 d5e4'),('fr_ch4',2,'a3b5'),('fr_ch5',1,'c5d4'),
 ('kid_ch1',1,'f6e4 f6d5'),('kid_ch1',2,'c4d5'),('kid_ch2',2,'e3c5'),('kid_ch2',3,'f5e4'),('kid_ch3',2,'e3d4'),('kid_ch3',3,'c5d4'),('kid_ch4',1,'c6d4 c6e5'),('kid_ch4',3,'e5d4'),('kid_ch5',1,'g4f3'),('kid_ch5',3,'f3g2 f3e2'),
 ('slav_ch1',1,'c6d5'),('slav_ch1',2,'f3d4 f3e5'),('slav_ch1',3,'f6d5'),('slav_ch2',1,'f5e4'),('slav_ch2',2,'f1c4'),('slav_ch2',3,'e6d5'),('slav_ch3',2,'c3d5'),('slav_ch3',3,'f6d5'),
 ('nimzo_ch1',1,'f6e4 b4c3'),('nimzo_ch1',2,'e3d4'),('nimzo_ch2',2,'c3d4'),('nimzo_ch2',3,'c5d4'),('nimzo_ch3',2,'a3b4 c2c3')
]:attacks(k,i,s)
for k,i,s,f in [('ruy_ch1',1,'c6',False),('fr_ch3',1,'c3',True),('nimzo_ch1',1,'c3',True),('nimzo_ch3',1,'c3',True),('qg_ch3',3,'f6',False)]:special(k,i,s,f)
for k,i,s in [('london_ch5',1,'b7'),('vienna_ch4',2,'g7')]:
 assert not allpos[k][i].attackers(False,sq(s))
print(count)
