"""Independent legality and analysis of every ply. Cached by position + engine build."""
import argparse, atexit, concurrent.futures, hashlib, json, os, re, sqlite3, subprocess, sys, time
from pathlib import Path
import chess

ROOT = Path(__file__).resolve().parents[1]
DB = ROOT / "core/database/src/main/assets/databases/chessme_content.db"
SF = Path(os.environ.get("STOCKFISH", ROOT/".assets-cache/stockfish/stockfish-linux-x64"))
CACHE = ROOT/".assets-cache"
def positions(db):
    """Yield all tested lines with explicit perspective for solver moves."""
    for pid,fen,moves in db.execute("SELECT id,fen,moves_uci FROM puzzles"):
        yield "puzzle/"+pid,fen,moves.split(),1
    if 'alternatives_json' in [r[1] for r in db.execute("pragma table_info(puzzles)")]:
        for pid,fen,moves,raw in db.execute("select id,fen,moves_uci,alternatives_json from puzzles where alternatives_json!='{}'"):
            for ply,extras in json.loads(raw).items():
                b=chess.Board(fen)
                for move in moves.split()[:int(ply)+1]: b.push_uci(move)
                for u in extras: yield "additional/"+pid,b.fen(),[u],0
    for table,column in [('lessons','masterclass_json'),('opening_chapters','payload_json')]:
        for name,raw in db.execute(f"SELECT id,{column} FROM {table}"):
            a=json.loads(raw)
            if table=='opening_chapters':
                from academy_v2.opening_starts import STARTS
                yield from pgn_line('setup/'+name,STARTS[name])
            b=chess.Board(a['startFen'])
            if not b.is_valid(): raise ValueError((name,a['startFen'],b.status()))
            for i,f in enumerate(a['frames']):
                prev=b.fen()
                if f['moveUci']:
                    yield f'{name}/frame/{i}',prev,[f['moveUci']],0
                    b.push_uci(f['moveUci'])
                for j,w in enumerate(f['whatIfs']):
                    yield f'{name}/branch/{i}/{j}',prev if w['fromPrev'] else b.fen(),w['movesUci'],None
            if 'contrast' in a:
                c=a['contrast']
                yield name+'/contrast',c['fen'],[c['goodMoveUci']],0
                yield name+'/mistake',c['fen'],[c['badMoveUci']]+c['badRefutationUci'],1
            for i,d in enumerate(a['drills']):
                yield f'{name}/drill/{i}',d['fen'],d['solutionUci'],0
                for alt in d.get("acceptableUci",[]): yield f'{name}/alt/{i}',d['fen'],[alt],0
                for bad in d['refutations']: yield f'{name}/refute/{i}',d['fen'],[bad],None
            yield name+'/spar',a['sparring']['fen'] if 'sparring' in a else a['sparringFen'],[],None
    for table in ['placement_questions','tier_exams']:
        for name,raw in db.execute("SELECT id,payload_json FROM "+table):
            d=json.loads(raw)
            yield name+'/question',d['fen'],d['solutionUci'],0
            for alt in d['acceptableUci']: yield name+'/alternative',d['fen'],[alt],0
    yield from pgn_line('trap/caro_kann', '1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Nd7 5. Qe2 Ngf6 6. Nd6#')
    for name,pgn in db.execute('select id,pgn from eco_openings'):
        yield from pgn_line('eco/'+str(name),pgn)
    for name,pgn,drills in db.execute('select id,main_line_pgn,drill_lines_json from opening_courses'):
        yield from pgn_line('course/'+name,pgn)
        for d in json.loads(drills): yield from pgn_line('course/'+name+'/'+d['name'],d['pgn'])
    if db.execute("select count(*) from sqlite_master where name='vision'").fetchone()[0]:
        for name,raw in db.execute("select id,payload_json from vision"):
            d=json.loads(raw)
            yield "gym/"+name,d["fen"],d["movesUci"],None
def pgn_line(name,pgn):
    b=chess.Board()
    for t in re.sub(r"\d+\.+","",pgn).split(): b.push_san(t.strip('!?'))
    yield name,chess.STARTING_FEN,[m.uci() for m in b.move_stack],None
def collect(db):
    checks={}
    for label,fen,moves,offset in positions(db):
        b=chess.Board(fen)
        if not b.is_valid(): raise ValueError((label,fen,b.status()))
        for i in range(len(moves)+1):
            key=b.fen()
            node=checks.setdefault(key,dict(legal=None,moves=[],decisions={}))
            if i==len(moves): break
            u=moves[i]
            if u not in node['moves']: node['moves'].append(u)
            if offset is not None and i%2==offset:
                node['decisions'].setdefault(u,[]).append(label+"@"+str(i))
            try: b.push_uci(u)
            except ValueError: raise ValueError((label,i,u,key))
    return checks
def send(cmd):
    sf.stdin.write(cmd+'\n');sf.stdin.flush()
def read(last):
    while True:
        line=sf.stdout.readline()
        if not line: raise RuntimeError("Stockfish exited")
        if line.startswith(last): return
        yield line
def initialize():
    global sf
    sf=subprocess.Popen([str(SF)],text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.DEVNULL)
    atexit.register(sf.terminate)
    send("uci")
    if not any('id name Stockfish 19' in x for x in list(read("uciok"))): raise ValueError("Require Stockfish 19")
    send("setoption name Hash value 24")
    send("setoption name Threads value 1")
    send("isready"); list(read('readyok'))
def analyse(args):
    fen,required,depth=args
    send('position fen '+fen);send('go perft 1')
    legal=sorted(x.partition(':')[0] for x in read('Nodes searched:') if ': 1' in x)
    if legal!=sorted(m.uci() for m in chess.Board(fen).legal_moves): raise ValueError(('Stockfish disagreement',fen,legal))
    out={'legal':len(legal),'score':{},'depth':depth}
    if not required: return fen,out
    def run(dp, only=None):
        send('ucinewgame');send('setoption name MultiPV value '+('1' if only else '3'))
        send('position fen '+fen)
        send('go depth '+str(dp)+(' searchmoves '+only if only else ''))
        results={}
        for line in read('bestmove'):
            if ' pv ' not in line or ' score ' not in line: continue
            parts=line.split()
            m=parts.index("score")
            score=int(parts[m+2])
            if parts[m+1]=='mate': score=(1 if score>0 else -1)*(100000-abs(score))
            results[int(parts[parts.index('multipv')+1])]=(parts[parts.index('pv')+1],score)
        if not results: raise RuntimeError(fen)
        return dict(results.values())
    pvs=run(depth)
    for u in required:
        if u not in pvs: pvs.update(run(depth,u))
    out['score']=pvs
    return fen,out
def audit(db,workers=5):
    checks=collect(db)
    CACHE.mkdir(exist_ok=True)
    path=CACHE/('sf19-'+hashlib.sha256(SF.read_bytes()).hexdigest()[:12]+'.jsonl')
    cache={}
    if path.exists():
        for line in path.read_text().splitlines():
            try: k,v=json.loads(line);cache[k]=v
            except ValueError: continue
    todo=[]
    for k,n in checks.items():
        d=n['decisions']; c=cache.get(k)
        depth=12 if d else 0
        if not c or c['depth']<depth or d.keys()-c['score'].keys(): todo.append((k,list(d),depth))
    print(len(checks),"positions,",len(todo),"uncached,",sum(bool(n['decisions']) for n in checks.values()),"solver/model decisions",flush=True)
    def process(items):
        if not items: return
        with path.open('a') as f, concurrent.futures.ProcessPoolExecutor(workers,initializer=initialize) as pool:
            for i,(k,v) in enumerate(pool.map(analyse,items,chunksize=8,buffersize=100)):
                cache[k]=v
                print(json.dumps([k,v]),file=f)
                if i%500==0: f.flush();print(i,"/",len(items),flush=True)
    process(todo)
    deep=[]
    for k,n in checks.items():
        v=cache[k]; scores=v['score']
        decisions=n['decisions']
        rival=any(any(label.startswith("puzzle/") for label in labels) and
                  any(m!=u and (250<=sc<99999 or abs(scores[u]-sc)<=40 and sc!=99999)
                      for m,sc in scores.items()) for u,labels in decisions.items())
        if decisions and v['depth']<17 and (rival or any(max(scores.values())-scores[u]>60 for u in decisions)):
            deep.append((k,list(n['decisions']),17))
    print(len(deep),'for deeper review',flush=True)
    process(deep)
    flagged=[]
    for k,n in checks.items():
        s=cache[k]['score']
        for u,labels in n['decisions'].items():
            if max(s.values())-s[u]>60: flagged.append((labels,k,u,s))
    (CACHE/'decision-review.json').write_text(json.dumps(flagged,indent=1))
    print("Review candidates:",len(flagged),flush=True)
    return checks,cache,flagged
def alternatives(db,cache):
    result={}
    table=json.loads((ROOT/'scripts/data/syzygy.json').read_text())
    for pid,fen,moves,themes in db.execute("select id,fen,moves_uci,themes from puzzles"):
        b=chess.Board(fen)
        for step,u in enumerate(moves.split()):
            if step%2:
                node=cache[b.fen()]
                if node['depth']>=17:
                    scores=node['score']; tb=table.get(b.fen())
                    for m,v in scores.items():
                        if m==u:continue
                        # Keep a mate-in-N objective exact. A non-mating combination must remain clearly
                        # winning, or retain the same result with a near-identical evaluation.
                        if 'mate' in themes.split(): ok=v>=scores[u] and v>99000
                        else: ok=v>=300 or (v>=scores[u]-25 and v>=max(scores.values())-40)
                        if tb and tb['moves'].get(m)!=tb['moves'].get(u):ok=False
                        if ok:
                            result.setdefault(pid,{}).setdefault(str(step-1),[]).append(m)
            b.push_uci(u)
    return result

if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('--db',type=Path,default=DB)
    args.add_argument('--workers',type=int,default=5)
    a=args.parse_args()
    db=sqlite3.connect(a.db)
    _,cache,_=audit(db,a.workers)
    out=alternatives(db,cache)
    (CACHE/'alternatives.json').write_text(json.dumps(out,sort_keys=True,indent=1)+'\n')
    print(len(out),"puzzles with additional continuations")
