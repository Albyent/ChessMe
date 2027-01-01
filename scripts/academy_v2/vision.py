"""Square tasks. Every displayed sequence is derived from actual legal moves."""
import chess
from collections import deque

def setup(pgn):
    b=chess.Board()
    for san in pgn.split(): b.push_san(san)
    return b.fen()
def task(name,fen,prompt,target,why,kind,sans="",evidence="",hint=""):
    b=chess.Board(fen)
    moves=[b.push_san(m).uci() for m in sans.split()]
    return dict(id=name,fen=fen,prompt=prompt,target=target,explanation=why,kind=kind,
                movesUci=moves,evidence=evidence.split(),hint=hint)
ITALIAN=setup("e4 e5 Nf3 Nc6 Bc4 Bc5")
BLOCKED=setup("e4 e5 Nf3 Nc6 Bc4 Bc5 d3 Nf6 O-O")
PIN=setup("e4 e5 Nf3 Nc6 Bc4 Bc5 d3 Nf6 O-O d6 c3")
VISION=[
task("t1",ITALIAN,"Which pawn near Black’s king does the bishop on c4 attack?","f7",
     "Follow c4–d5–e6–f7. The king is the only defender of f7. A bishop alone cannot win the pawn safely.","attack",evidence="c4 e8",hint="Trace the bishop’s diagonal toward the king."),
task("t2",setup("e4 e5 Nf3 Nc6 Bc4 Nf6"),"Which undefended white pawn is attacked by the knight on f6?","e4",
     "The f6 knight attacks e4. White can play d3, adding a pawn defender. An attack alone does not prove that a capture wins material.","loose","d3","f6 d3", "Follow the knight’s L-shaped jumps toward the center."),
task("t3",BLOCKED,"Which black pawn blocks the c8 bishop’s route to g4?","d7",
     "The bishop cannot jump over d7. Moving the d-pawn can open the diagonal, but it costs a turn.","block","d6","c8 d6","Start on c8 and trace the path one square at a time."),
task("t4",PIN,"Where can Black’s c8 bishop move to pin the f3 knight to the white queen?","g4",
     "After …Bg4, the bishop looks through f3 and e2 toward the queen on d1. This is a relative pin. The knight can legally move, but doing so exposes the queen.","pin","Bg4","f3 d1","Look beyond the knight toward d1. Which diagonal is open from c8?"),
task("t5",setup("e4 e5 Nf3 Nc6 Nc3 Nf6 Bc4 d5"),"Which white pawn is attacked twice and defended once?","e4",
     "The pawn on d5 and knight on f6 attack e4. The knight on c3 defends it. Count first, then calculate the exchanges.","count",evidence="d5 f6 c3",hint="Check the central pawn attacked by the last pawn advance."),
task("t6","3r2k1/5ppp/8/8/8/8/5PPP/3QR1K1 w - - 0 1","On which square can White capture a rook and give checkmate?","d8",
     "Qxd8# controls the eighth rank. The black king’s own pawns occupy all three escape squares on the seventh rank.","mate","Qxd8#","g8","Find a capture that controls the back rank."),
task("t7",setup("e4 e5 Bc4 Nc6 Qf3 Nf6"),"Which white piece protects e4 against the knight on f6?","f3",
     "The queen on f3 guards e4 diagonally. Check every defender before calling a pawn loose.","defender",evidence="e4 f6",hint="Trace the diagonals leaving e4."),
task("t8",setup("e4 e5 Bc4 Bc5 d3 d6 Nc3 Nf6"),"Which black pawn protects the bishop on c5?","d6",
     "Black’s pawns capture toward lower ranks. The pawn on d6 covers both c5 and e5.","pawn",evidence="c5 e5",hint="Look one rank above the bishop."),
task("m1",setup("e4 e5 Nf3 Nc6 Bc4 Nf6"),"Which square holds the black knight attacked by both bishop and queen at the end?","d5",
     "The queen on f3 gives check and attacks d5. The bishop on c4 attacks d5 along the diagonal to the king on f7.","double","Ng5 d5 exd5 Nxd5 Nxf7 Kxf7 Qf3+","c4 f3 f7","Track the knight that recaptures on the fifth rank."),
task("m2","3r2k1/5ppp/8/8/3q4/8/2Q2PPP/3R2K1 w - - 0 1","Where can the queen deliver mate on the next move?","d8",
     "The rook on d8 can no longer be protected. The queen takes it and covers the entire back rank.","finish","Rxd4 Rxd4 Qc8+ Rd8 Qxd8#","g8","Imagine the rook blocking the check. Can you capture it?"),
task("m3",ITALIAN,"On which square is the black bishop attacked by the pawn fork?","c5",
     "The d4 pawn attacks c5 and e5. Black still gets a reply, so check for a counterattack before counting material.","fork","Nxe5 Nxe5 d4","e5 d4","The new pawn attacks diagonally forward."),
task("m4","6k1/5ppp/8/8/8/3B4/5PPP/3Q2K1 w - - 0 1","Which square did the black king visit before returning to g8?","h7",
     "The bishop captured the pawn on h7. The king took the bishop there and returned to g8 after the queen’s check.","track","Bxh7+ Kxh7 Qh5+ Kg8","h5 g8","Track the king rather than the queen."),
]
ROUTES=[("b1","e5","c3"),("g1","d6","f3"),("a1","e4","c2"),("h1","d5","f2"),("c3","g7","e4")]
def validate(d):
    b=chess.Board(d["fen"]); assert b.is_valid()
    u=d['movesUci']; t=chess.parse_square(d['target']); kind=d['kind']
    assert d['prompt'] and d['hint'] and d['explanation']
    for sq in d['evidence']: chess.parse_square(sq)
    a=b.copy()
    for move in u:a.push_uci(move)
    if kind=="pin":
        assert b.piece_at(chess.C8)==chess.Piece.from_symbol('b') and b.turn==chess.BLACK
        assert u==['c8g4'] and t==chess.G4 and a.piece_at(chess.F3).symbol()=='N'
        assert a.piece_at(chess.D1).symbol()=='Q' and not a.piece_at(chess.E2)
        assert chess.F3 in a.attacks(t) and not a.is_pinned(chess.WHITE,chess.F3)
        a.remove_piece_at(chess.F3); assert chess.D1 in a.attacks(t)
    elif kind=="block": assert t==chess.D7 and b.piece_at(t).symbol()=='p' and chess.Move.from_uci('c8g4') not in b.legal_moves
    elif kind=="attack": assert t in b.attacks(chess.C4) and set(b.attackers(False,t))=={chess.E8} and b.piece_at(t).symbol()=='p'
    elif kind=="loose": assert b.piece_at(t).symbol()=='P' and not b.attackers(True,t) and chess.F6 in b.attackers(False,t) and chess.D3 in a.attackers(True,t)
    elif kind=="count": assert set(b.attackers(False,t))=={chess.D5,chess.F6} and set(b.attackers(True,t))=={chess.C3}
    elif kind in ('mate','finish'): assert a.is_checkmate() and a.peek().to_square==t
    elif kind=="defender": assert set(b.attackers(True,chess.E4))=={t}
    elif kind=="pawn": assert {chess.C5,chess.E5}==set(b.attacks(t)) and b.piece_at(t).symbol()=='p'
    elif kind=="double": assert a.is_check() and a.piece_at(t).symbol()=='n' and {chess.F3,chess.C4}<=set(a.attackers(True,t))
    elif kind=="fork": assert a.piece_at(t).symbol()=='b' and {t,chess.E5}==set(a.attacks(chess.D4))
    elif kind=="track": assert chess.Move.from_uci(u[1]).to_square==t and a.king(False)==chess.G8
    else: raise ValueError(kind)
def routes():
    for start,end,block in ROUTES:
        blocked=set(map(chess.parse_square,[block,"a8","h8"]))
        q=deque([(chess.parse_square(start),0)])
        while q:
            s,n=q.popleft()
            if s in blocked:continue
            if s==chess.parse_square(end):
                yield dict(startSq=start,targetSq=end,blockedSq=block,parHops=n)
                break
            blocked.add(s)
            q.extend((sq,n+1) for sq in chess.SquareSet(chess.BB_KNIGHT_ATTACKS[s]))
        else: raise ValueError("Unreachable route")
