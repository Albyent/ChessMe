"""Probe only public training positions. Keep an offline copy of the results."""
import requests
import argparse, json, sqlite3, time, urllib.parse, urllib.request
from engine_audit import DB, ROOT, positions, chess

FILE=ROOT/'scripts/data/syzygy.json'
def eligible(db):
    result={}
    for name,fen,moves,offset in positions(db):
        b=chess.Board(fen)
        for i in range(len(moves)+1):
            if len(b.piece_map())<=7 and not b.castling_rights:
                result.setdefault(b.fen(),[]).append((name,moves[i] if i<len(moves) else '', offset is not None and i%2==offset))
            if i<len(moves): b.push_uci(moves[i])
    return result
def refresh(db):
    records=json.loads(FILE.read_text()) if FILE.exists() else {}
    nodes=eligible(db)
    print("Eligible",len(nodes),"uncached",len(nodes.keys()-records.keys()),flush=True)
    client=requests.Session()
    client.headers['User-Agent']='ChessMe-academy-verifier/3.0'
    # A probe returns every child's exact result. A leaf needs no second probe.
    def need_moves(k): return any(u and solver for name,u,solver in nodes[k])
    todo=sorted(nodes,key=lambda k:(nodes[k][0][0].startswith("puzzle/"),not need_moves(k),k))
    for i,key in enumerate(todo):
        if key in records and (not need_moves(key) or records[key]['moves']): continue
        url='https://tablebase.lichess.ovh/standard?'+urllib.parse.urlencode({'fen':key})
        for attempt in range(5):
            try:
                resp=client.get(url,timeout=20)
                resp.raise_for_status()
                r=resp.json()
                board=chess.Board(key)
                for mv in r['moves']:
                    board.push_uci(mv['uci'])
                    child=board.fen()
                    if child in nodes: records.setdefault(child,dict(outcome=mv['category'],moves={}))
                    board.pop()
                records[key]=dict(outcome=r['category'],moves={m['uci']:m['category'] for m in r['moves']})
                tmp=FILE.with_suffix('.tmp')
                tmp.write_text(json.dumps(records,sort_keys=True,separators=(',',':'))+'\n')
                tmp.replace(FILE)
                if i%25==0: print(i,flush=True)
                time.sleep(.09)
                break
            except (OSError, ValueError) as exc:
                print(exc,flush=True)
                time.sleep(65 if getattr(getattr(exc,'response',None),'status_code',0)==429 else 4)
    return verify(db)
def verify(db):
    records=json.loads(FILE.read_text())
    issues=[]
    for fen,items in eligible(db).items():
        if fen not in records: issues.append(("Missing probe",fen));continue
        entry=records[fen]
        want={"win":"loss","loss":"win","draw":"draw","cursed-win":"blessed-loss","blessed-loss":"cursed-win"}.get(entry['outcome'])
        if not want: issues.append(("Unknown probe",fen));continue
        for name,u,solver in items:
            if solver and u and entry['moves'].get(u)!=want: issues.append((name,u,fen,want,entry['moves'].get(u)))
    return issues
if __name__=='__main__':
    ap=argparse.ArgumentParser()
    ap.add_argument('--db',default=DB);a=ap.parse_args()
    problems=refresh(sqlite3.connect(a.db))
    print(problems)
    if problems: raise SystemExit(1)
