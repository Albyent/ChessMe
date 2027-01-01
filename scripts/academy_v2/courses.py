"""Each entry has two plans and a concrete question to test against the board."""
GUIDES = {}
for row in """caro_kann|Look for a way to develop the c8 bishop before playing …e6.|Compare an early …c5 with preparing that break first.|After 1.e4 c6 2.d4 d5 3.Nc3 dxe4 4.Nxe4 Nd7 5.Qe2, why is …Ngf6 dangerous? The e7 pawn is pinned and 6.Nd6 is mate.
ruy_lopez|Prepare c3 and d4 to challenge the center.|After castling and moving the rook, consider a knight route via d2 and f1.|Before taking e5, check for a counterattack on e4 by the queen.
sicilian_defense|Exchanging the c-pawn for the d-pawn opens the c-file for Black.|Look for a moment to strike at the center with …d5.|After an early queen check, can you block by developing a piece?
queens_gambit|The c-pawn challenges d5 without committing the e-pawn.|If Black takes, compare recovering the pawn immediately with building a center.|When Black tries to hold c4 with …b5, calculate a4 before trying to recapture.
vienna_gambit|After …exf4, e5 attacks the f6 knight.|Against …d5 calculate the capture on e5 and the reply on e4.|The f-pawn has moved. Check for queen checks on h4 before choosing a quiet move.
italian_game|The c4 bishop and a knight on g5 can combine against f7.|Compare d3 and c3 with preparing a quick d4.|When a knight jumps to d4, check the threats on c2 and f3 before taking e5.
french_defense|Challenge the base of an advanced white pawn chain with …c5.|Against a pawn on e5, consider …f6 once the king is safe.|Can the c8 bishop leave the pawn chain through d7 or b7?
london_system|Develop the c1 bishop before closing its diagonal with e3.|Consider supporting a knight on e5 with the d4 pawn.|If …Qb6 attacks b2, check whether Qb3 is legal. Developing a knight to c3 alone does not defend b2.
kings_indian|Castle and look for a central strike with …e5 or …c5.|With a locked center, compare …f5 with queenside counterplay.|Will the c-file open against you before your attack reaches the white king?
english_opening|The c4 pawn controls d5 while the d-pawn stays flexible.|A bishop on g2 can support queenside play along the long diagonal.|Before b4, ask which black pieces and pawns can take there.
scotch_game|Use d4 to open central lines before Black finishes developing.|After …exd4, compare recapturing with a knight to gambiting the pawn.|After Nxd4, can …Bc5 add pressure on the knight?
scandinavian|Challenge the e4 pawn immediately with …d5.|After exd5 choose between a queen recapture and …Nf6.|Where can the queen go if Nc3 develops with tempo?
petrov_defense|Attack e4 instead of defending e5 immediately.|After Nxe5, drive the knight back with …d6 before taking on e4.|If you copy Nxe5 with …Nxe4, calculate Qe2 and the pressure on the e-file.
slav_defense|Use the c6 pawn to support d5 and leave the c8 bishop a route out.|Consider …dxc4 when the c4 pawn can be held or the bishop developed.|Does moving the bishop leave b7 or d5 vulnerable to Qb3?
nimzo_indian|Pin the c3 knight to reduce White’s control of e4.|Compare …c5 and …d5 against the white center.|Before …Bxc3+, see whether White can recapture with a piece and avoid doubled pawns.
catalan|Use the g2 bishop to exert pressure along the long diagonal.|After …dxc4, compare recovering the pawn with increasing activity.|If Black plays …b5 to hold c4, can a4 undermine the pawn chain?
sicilian_najdorf|Control b5 with …a6 and prepare queenside expansion.|Compare …e5 and …e6 by looking at control of d5.|After …e5, can White establish a knight on d5?
sicilian_dragon|Place the bishop on g7 and consider pressure on c3.|Use the half-open c-file when White castles long.|What changes on the dark squares if White exchanges the g7 bishop?
sicilian_alapin|Prepare d4 with the c3 pawn.|After …Nf6 consider e5 and then d4.|After …d5 and exd5 Qxd5, the pawn on c3 prevents Nc3 from gaining time.
qgd_classical|Meet c4 with …e6 to reinforce d5.|Develop the c8 bishop by opening the center or preparing …b6.|Before winning a pawn on d5, check for a bishop check on b4.
grunfeld|Challenge d4 with …d5 despite the attack from c4.|After central exchanges, combine …c5 with pressure from the g7 bishop.|How many times is d4 attacked after the f6 knight moves?
pirc_defense|Develop the g7 bishop and let White commit the center.|Compare …e5 and …c5 as ways to challenge d4.|If White plays e5, where will the f6 knight go?
dutch_defense|Use …f5 to control e4.|Compare supporting the pawn with …e6 and developing the bishop on g7.|Moving the f-pawn opens the e8–h5 diagonal. Look for checks before another pawn move.
reti_opening|Use c4 to attack d5 from the flank.|Keep the choice of d4 or a kingside fianchetto open.|If Black advances …d4, can e3 challenge the pawn before it is supported?
kings_gambit|Offer the f-pawn to draw Black’s e-pawn away from the center.|After …exf4, Nf3 develops and guards h4.|Before opening more lines, calculate …Qh4+ and its effect on castling.
evans_gambit|Offer b4 to displace the c5 bishop.|After …Bxb4, c3 attacks the bishop and prepares d4.|Before attacking f7, count Black’s defenders and check for a counterattack on e4.
benoni_defense|Exchange the e-pawn for White’s d-pawn to create an uneven pawn structure.|Consider …b5 to activate the queenside majority.|Can White break with e5 while you prepare queenside play?
philidor_defense|Support e5 with …d6 and prepare kingside development.|Consider opening the center with …exd4 if the position becomes cramped.|Moving the c8 bishop to g4 can leave b7 loose. Check for Qb3.
four_knights|Develop both knights and compare Bb5 with d4.|Watch the e4 and e5 pawns after each exchange.|Before taking on e5, look for a knight fork on the center squares.
trompowsky|The bishop on g5 attacks the f6 knight before White plays Nf3.|Compare a bishop retreat with exchanging on f6 to change the pawn structure.|If …Ne4 attacks the bishop, which retreat keeps pressure on the center?""".splitlines():
    key,first,second,question=row.split('|')
    GUIDES[key]=([first,second],[question])
