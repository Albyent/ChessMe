"""Publish only after the three engines, Syzygy and Kotlin serializers agree."""
import argparse, csv, gzip, json, re, shutil, sqlite3, subprocess, sys, os
from content_gate import ROOT,ASSETS,DATA,DB,RECEIPT,digest,sources,check
from engine_audit import CACHE,SF,alternatives,audit,chess,positions
from academy_v2.vision import validate,routes
import endgames

EXPECTED={'lessons':60,'opening_chapters':52,'opening_courses':30,'eco_openings':3865,
          'placement_questions':16,'tier_exams':48,'woodpecker_sets':3,'puzzles':5500,
          'vision':12,'knight_routes':5}
# These examples teach a particular technique or show an opponent going wrong.
# Unexpected *positions* or moves still stop publication.
REVIEWS={
 't0_03/contrast@0 b1c3':"Developing a knight while substantially ahead. No claim of uniqueness.",
 't0_06/frame/1@0 e1g1':"Example of legal castling. White remains winning.",
 't0_06/frame/4@0 c7d6':"Illustrative reply from a losing position in the castling example.",
 't0_08/frame/4@0 c8e6':"Opponent permits the demonstration. Already losing.",
 't2_01/frame/1@0 d3h7':"Checks-first example. The bishop sacrifice also wins.",
 't2_03/frame/2@0 d8d4':"Deliberate recapture error leading to forced mate.",
 't2_08/frame/4@0 h7g8':"One losing king retreat after the Greek gift.",
 't3_08/frame/2@0 f8c8':"Opponent loses time during the minority attack.",
 'london_ch5/frame/4@0 d1b3':"Repertoire choice to meet pressure on b2, not claimed best.",
 'italian_ch5/frame/1@0 c6d4':"Blackburne Shilling trap shown from the opponent side.",
 'additional/02370@0 d7e6':"Alternate win above +6 at depth 17."
}
def evidence(db):
    assert db.execute("pragma integrity_check").fetchone()==('ok',)
    assert db.execute("pragma user_version").fetchone()==(5,)
    counts={table:db.execute("select count(*) from "+table).fetchone()[0] for table in EXPECTED}
    assert counts==EXPECTED,counts
    def payloads(table):return [json.loads(row[0]) for row in db.execute('select payload_json from '+table)]
    for d in payloads('vision'):validate(d)
    assert payloads('knight_routes')==list(routes())
    lessons=[dict(id=k,tier=t,payload=json.loads(raw)) for k,t,raw in db.execute('select id,tier,masterclass_json from lessons')]
    chapters=payloads('opening_chapters')
    courses=[dict(id=k,pgn=pgn) for k,pgn in db.execute('select id,main_line_pgn from opening_courses')]
    ids={x['id'] for x in lessons}
    for q in payloads('tier_exams'):assert q['linkedLessonId'] in ids,q['id']
    for item in lessons:
        m=item['payload']
        assert len(m['drills'])==3,item['id']
        c=m['contrast']; b=chess.Board(c['fen'])
        assert c['goodMoveUci']!=c['badMoveUci']
        for key in ('good','bad'):assert b.san(b.parse_uci(c[key+'MoveUci']))==c[key+'MoveSan']
        assert 0<=c['correctOptionIndex']<len(c['whyOptions']) and len(c['whyOptions'])==len(set(c['whyOptions']))
        assert c['whyOptions'][c['correctOptionIndex']]==c['whyCorrectFeedback']
        spec=m['sparring']
        if item['id']=='t4_04': assert spec['userSide']=='Black'
        if item['id']=='t4_09':
            b=chess.Board(m['startFen'])
            for frame in m['frames'][1:]:b.push_uci(frame['moveUci'])
            assert b.fen()==spec['fen'] and spec['userSide']=='White'
        if item['id'] in ('t0_07','t0_10','t3_05'):
            assert spec['objectiveType']=='SOLID_PLAY' and spec['targetCp']==-100
        if item['id']=='t5_03':
            for drill in m['drills']:
                b=chess.Board(drill['fen'])
                assert b.pieces(chess.ROOK,True) and b.pieces(chess.ROOK,False)
    from academy_v2.opening_starts import start_board
    for m in chapters:
        board=chess.Board(m['startFen'])
        assert board.fen()==start_board(m['id']).fen(),m['id']
        demonstrated={}
        def record(position,seq):
            b=position.copy(stack=False)
            for i,u in enumerate(seq):
                demonstrated.setdefault(b.fen(),[]).append(seq[i:])
                b.push_uci(u)
        record(board,[f['moveUci'] for f in m['frames'] if f['moveUci']])
        for f in m['frames']:
            prev=board.copy(stack=False)
            if f['moveUci']:board.push_uci(f['moveUci'])
            for w in f['whatIfs']:
                record(prev if w['fromPrev'] else board,w['movesUci'])
        assert m['sparringFen']==board.fen() and not board.is_game_over(),m['id']
        for d in m['drills']:
            solution=d['solutionUci']
            assert any(line[:len(solution)]==solution for line in demonstrated.get(d['fen'],[])),(m['id'],d)
            assert chess.Board(d['fen']).turn==(m['side']=='White'),m['id']
    for m in [l['payload'] for l in lessons]+chapters:
        b=chess.Board(m['startFen'])
        for frame in m['frames']:
            assert frame['body'].strip()
            if frame['moveUci']:
                move=b.parse_uci(frame['moveUci'])
                assert b.san(move)==frame['moveSan']
                b.push(move)
        for d in m['drills']:
            assert d['prompt'] and d['successBody'] and len(d['solutionUci'])%2
            b=chess.Board(d['fen'])
            for u in d['solutionUci']:b.push_uci(u)
            if d['objective']=='MATE':assert b.is_checkmate(),d['title']
    counts.update(lesson_drills=sum(len(x['payload']['drills']) for x in lessons),
                  chapter_drills=sum(len(x['drills']) for x in chapters))
    assert counts['lesson_drills']==180 and counts['chapter_drills']==59
    sample=json.loads((DATA/'opening_sample.json').read_text())['lines']
    assert sum(sample[''])==250000
    def verify_rates(moves,row):
        w=sample.get(moves)
        if not w:assert tuple(row)==(0,0,0,0),row
        else:
            total=sum(w)
            assert total==row[0] and min(w)>=0 and total>=100 and sum(row[1:])==100
            assert all(abs(x*100/total-y)<1 for x,y in zip(w,row[1:]))
    for t,p in [('eco_openings','pgn'),('opening_courses','main_line_pgn')]:
        for pgn,*rates in db.execute(f"select {p},master_games,white_win_pct,draw_pct,black_win_pct from {t}"):
            verify_rates(' '.join(re.sub(r'\d+\.+','',pgn).split()),rates)
    stats=list(db.execute("select * from opening_stats"))
    assert len(stats)==len(sample)-1
    for _,prefix,san,n,w,d,b,p in stats:
        verify_rates((prefix+' '+san).strip(),[n,w,d,b])
        assert abs(p-100*n/sum(sample[prefix])) < 1e-7
    counts['sampled_continuations']=len(stats)
    puzzles={pid:(fen,line,themes) for pid,fen,line,themes in db.execute("select id,fen,moves_uci,themes from puzzles")}
    with (DATA/'puzzles_cc0.csv').open() as f:
        for r in list(csv.DictReader(f))[:5500]:
            fen,line,themes=puzzles[r['PuzzleId']]
            assert (fen,line,themes)==(r['FEN'],r['Moves'],r['Themes'])
            b=chess.Board(fen)
            assert len(line.split())>=2 and not len(line.split())%2
            for u in line.split():b.push_uci(u)
            if 'mate' in themes.split(): assert b.is_checkmate(),r['PuzzleId']
            assert not b.is_stalemate()
    manifest=dict(masterclasses=lessons,opening_chapters=chapters,placement_questions=payloads('placement_questions'),
      tier_exams=payloads('tier_exams'),woodpecker_sets=payloads('woodpecker_sets'),course_lines=courses,
      course_drills=[dict(id=k,drills=json.loads(s)) for k,s in db.execute('select id,drill_lines_json from opening_courses')],
      eco_pgns=[r[0] for r in db.execute('select pgn from eco_openings')])
    return counts,manifest

def review(issues):
    reviews=[]
    for labels,fen,u,scores in issues:
        key=labels[0]+' '+u
        reason=REVIEWS.get(key)
        if labels[0].split('/')[0] in ('t5_03','t5_06','exam_t5_06') and len(chess.Board(fen).piece_map())<=7:
            reason='Exact Syzygy outcome preserved, with a different engine evaluation.'
        assert reason, (labels,u,scores)
        if key in REVIEWS and scores[u] < 0:assert '/frame/' in key
        reviews.append(dict(key=key,fen=fen,score=scores[u],best=max(scores.values()),reason=reason))
    return reviews

def main():
    if not __debug__:raise RuntimeError("Do not disable validation assertions")
    args=argparse.ArgumentParser()
    mode=args.add_mutually_exclusive_group(required=True)
    mode.add_argument('--packaged',action='store_true')
    mode.add_argument('--publish',action='store_true')
    opts=args.parse_args()
    if opts.publish:subprocess.run([sys.executable,'scripts/build_content_db.py'],cwd=ROOT,check=True)
    else:check()
    candidate=CACHE/'candidate.db' if opts.publish else DB
    db=sqlite3.connect(candidate.as_uri()+"?mode=ro",uri=True)
    counts,manifest=evidence(db)
    checks,cache,issues=audit(db)
    bad=endgames.verify(db)
    assert not bad,bad[:10]
    alts=alternatives(db,cache)
    assert alts=={i:json.loads(s) for i,s in db.execute("select id,alternatives_json from puzzles where alternatives_json!='{}'")}
    counts.update(positions=len(checks),decisions=sum(bool(n['decisions']) for n in checks.values()),
                  tablebase_positions=len(endgames.eligible(db)),additional_moves=sum(len(m) for a in alts.values() for m in a.values()),
                  lines=sum(1 for _ in positions(db)))
    reviews=review(issues)
    out=CACHE/'fixtures'
    out.mkdir(exist_ok=True,parents=True)
    (out/'content.json.gz').write_bytes(gzip.compress(json.dumps(manifest,separators=(',',':')).encode(),mtime=0))
    with (out/'legal.tsv.gz').open('wb') as raw,gzip.GzipFile(fileobj=raw,mode='wb',mtime=0) as t:
        for fen in sorted(checks):
            moves=' '.join(sorted(m.uci() for m in chess.Board(fen).legal_moves))
            t.write((fen+'\t'+moves+'\n').encode())
    print("Independent checks",counts,flush=True)
    subprocess.run(['./gradlew','--offline','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1650m -Dfile.encoding=UTF-8','-Pkotlin.compiler.execution.strategy=in-process','-PacademyFixtures='+str(out),
        ':core:chess:test',':core:database:testDebugUnitTest'],cwd=ROOT,check=True)
    if opts.publish:
        for src,dst in [(candidate,DB),(out/'content.json.gz',DATA/'content.json.gz'),(out/'legal.tsv.gz',DATA/'legal.tsv.gz')]:
            tmp=dst.with_suffix('.new');shutil.copyfile(src,tmp);tmp.replace(dst)
        (ASSETS/'edition.txt').write_text(digest(DB)+'\n')
        receipt=dict(database=digest(DB),counts=counts,sources=sources(),engine='Stockfish 19',binary=digest(SF),
                     python_chess=chess.__version__,reviews=reviews)
        RECEIPT.write_text(json.dumps(receipt,sort_keys=True,indent=2)+'\n')
    check()
if __name__=='__main__':main()
