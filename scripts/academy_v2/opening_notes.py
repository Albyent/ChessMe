"""Instruction attached to the exact SAN played in each opening example."""
import chess
from .common import wif
from .opening_starts import start_board, STARTS

# Chapter, heading, observation, plan, and one explanation for each named move.
TEXT = """london_ch1|Developing the London bishop|Which bishop would e3 shut in?|Watch e5. Compare developing the f1 bishop with adding support to d4.|d4 The pawn controls c5 and e5. The queen protects it along the d-file.|d5 Black claims the same space. The c1 bishop now has a route out before e3.|Bf4 The bishop controls e5 and looks along the diagonal toward c7.|Nf6 Black develops and adds control of e4.|e3 The e-pawn supports d4 and clears the path from f1 to d3.|e6 Black reinforces d5. The c8 bishop now has fewer options.|Nf3 The knight joins the bishop and d4 pawn in controlling e5.
london_ch2|Meeting pressure on d4|How can White reinforce the center without exchanging on c5?|Count the defenders of d4 after each pawn move. If the c-pawn advances again, check e4.|c5 Black attacks d4 with a pawn from the flank.|c3 Both c3 and e3 now support d4. The b1 knight can still develop via d2.|Nc6 Black adds a knight attack on d4.|Nd2 The knight covers e4, which matters if Black advances the c-pawn.|e6 Black supports d5. White can develop the g1 knight or the bishop on f1.
london_ch3|Two ways to meet pressure|What did the c1 bishop stop defending when it went to f4?|Check b2 before developing. When bishops meet on the diagonal, compare an exchange with a retreat.|Qb6 The queen attacks b2 along the file. The c5 pawn blocks its diagonal toward d4.|Qb3 White defends b2 and offers a queen exchange. The a-pawn can recapture on b3.|Nc6 The knight adds pressure on d4. Both queens remain on the b-file.|Nd2 White develops a knight and keeps both pawn defenders of d4.
london_ch4|Taking space against a fianchetto|Black has yet to occupy d5. Can White support a second central pawn?|Check whether a bishop exchange on h6 helps. Before castling long, look for attacks on the queenside.|Nc3 The knight controls e4. Here White chooses active development over an early c3.|Bg7 Black develops the bishop behind the g6 pawn. The f6 knight still limits its scope.|e4 White takes the center with two pawns. The c3 knight guards e4.|d6 Black controls e5 and opens a path for the c8 bishop.|Qd2 The queen lines up behind the f4 bishop and clears d1 for possible queenside castling.
london_ch5|Testing a symmetrical London|Which pawn did Black leave behind by developing the c8 bishop?|Check how Black defends b7. Before taking it, look for traps against the queen.|Bf5 The bishop leaves b7 undefended. White first needs to clear the queen’s path.|c4 The pawn attacks d5 and vacates c2 for the queen.|e6 Black reinforces d5. Look along the diagonal from d1 to b3.|Qb3 The queen attacks b7 directly. The white pawn on c4 blocks the diagonal to d5.
london_ch6|An outpost on e5|If Black exchanges on e5, which white pawn should take back?|Check how the opponent meets a threat on h7. Keep an escape square for the queen.|Ne5 The knight occupies a square protected by the d4 pawn and f4 bishop.|Nxe5 The c6 knight captures. Compare recapturing with a pawn or a bishop.|dxe5 The pawn attacks the f6 knight and opens the d-file above d3.|Nd7 The knight retreats and attacks e5. It no longer guards h7.|Qh5 The queen attacks h7 and the d3 bishop guards that square. Check whether Black can chase the queen.
italian_ch1|Preparing a central break|What would support d4 after the bishop develops to c4?|Castle when safe, then check if d4 can be played without losing e4.|c3 The c-pawn prepares to recapture on d4 and takes c3 away from the b1 knight.|Nf6 The knight attacks e4, giving White a reason to reconsider an immediate break.|d3 The pawn guards e4 and opens the diagonal for the c1 bishop.
italian_ch2|The Two Knights attack|Which square near the black king can White attack twice?|After the response on d5, check the safety of f7 and the position of the c4 bishop.|Ng5 The knight and bishop both attack f7. The black queen’s diagonal toward g5 is blocked by the knight on f6.|d5 Black cuts off the bishop and attacks it with the d-pawn.|exd5 The white pawn now blocks the bishop. Compare a knight capture on d5 with a knight attack on c4.
italian_ch3|Opening the center|Can a central advance gain time against the c5 bishop?|If Black gives a bishop check, compare blocking with a knight or a bishop.|d4 White challenges e5 and attacks c5.|exd4 Black removes the d-pawn. The pawn on c3 is ready to recapture.|cxd4 White has pawns on d4 and e4. The d4 pawn attacks the bishop on c5.
italian_ch4|A route from b1 to g3|Which back-rank square did Re1 free for a knight?|Check the route to g3 and compare the pressure on f5 with Black’s queenside play.|Nbd2 The b1 knight heads for f1. The c3 pawn prevents the usual development to c3.|a6 Black controls b5 and can consider advancing the b-pawn.|Nf1 The knight vacates d2 for the c1 bishop. From g3 it could control f5 and h5.
vienna_ch1|Keeping the f-pawn free|Which knight can develop without blocking the f-pawn?|Compare the reply to a capture on f4 with the reply to a break on d5.|e4 White takes central space and opens the f1 bishop’s diagonal.|e5 Black contests the center and controls d4.|Nc3 The knight protects e4. The f-pawn still has a clear path to f4.|Nf6 Black attacks e4. White can now challenge the black e-pawn.|f4 White attacks e5 and weakens the diagonal to the king. Black can take or strike back with d5.
vienna_ch2|When Black accepts the Vienna Gambit|Which pawn can advance with an attack on the f6 knight?|Develop with an eye on h4. Consider d4 to release the c1 bishop toward f4.|exf4 The black e-pawn takes on f4 and leaves e5 free.|e5 The pawn attacks the knight. The c3 knight covers d5 and e4, limiting Black’s retreats.|Ng8 The knight returns home. White has gained time but still needs to develop and secure the king.
vienna_ch3|A counterstrike on d5|Black counters in the center. Can White capture with an attack on a knight?|Count attackers and defenders of e4. If the knight takes on c3, compare both pawn recaptures.|fxe5 The pawn attacks the f6 knight and clears the f-file above f2.|Nxe4 Black takes a central pawn and attacks c3.|Qf3 White puts pressure on e4 and f7. The queen now occupies the g1 knight’s usual square.
vienna_ch4|Pressure on g7|Who defends g7 after the bishop leaves f8?|Look for counterplay against f2 before spending another turn with the queen.|Bc4 White develops with pressure on f7.|Bc5 Black mirrors the bishop move and attacks f2. The king on e8 does not defend g7.|Qg4 The queen attacks g7. Check Black’s possible defenses before taking a pawn.
vienna_ch5|Delaying the f-pawn advance|White has supported e4 with d3. What can the f-pawn do now?|Develop the kingside and watch for a central counterattack before advancing again.|Bc5 Black aims the bishop at f2.|f4 White challenges e5 before placing a knight on f3. Moving the pawn also exposes the king’s diagonal.|d6 Black adds a pawn defender to e5. White can develop the g1 knight and prepare to castle.
qg_ch1|The Queen’s Gambit|How can White challenge d5 without moving the e-pawn?|If Black captures, compare recovering the pawn with building the center.|d4 White takes central space and opens a diagonal for the c1 bishop.|d5 Black blocks the advance of the d-pawn and controls e4.|c4 White offers a flank pawn to challenge a central pawn. Black can take it or reinforce d5.
qg_ch2|Recovering the c4 pawn|Black has taken on c4. Which bishop could recover the pawn?|Develop the g1 knight and check whether a central advance is safe.|e3 The pawn protects d4 and clears the f1 bishop’s route to c4.|Nf6 Black controls e4 but leaves c4 available.|Bxc4 White recovers the pawn and develops the bishop toward f7.
qg_ch3|The exchange on d5|Which file may become useful after the c-pawn leaves it?|Compare a queenside pawn advance with a central break. Finish development before committing.|cxd5 White exchanges the c-pawn for Black’s d-pawn.|exd5 Black recaptures toward the center. The c-file is half-open for White.|Bg5 The bishop looks through the f6 knight toward the queen on d8. This is a relative pin.
qg_ch4|The Elephant Trap|The f6 knight appears pinned. What forcing move could interrupt White’s calculation?|Check for a bishop check on b4 before taking a second time on d5.|Nbd7 A second knight supports f6. The bishop on f8 still has a clear diagonal to b4.|e3 White supports d4 and opens the f1 bishop’s diagonal instead of grabbing a pawn.|Be7 The bishop now stands between f6 and the queen. Recount the defenders of d5.
qg_ch5|Developing against the Slav|The c6 pawn protects d5. How can White increase the pressure?|After a capture on c4, compare a4 to prevent expansion with developing to regain the pawn.|Nf3 White reinforces d4 and controls e5.|Nf6 Black adds a defender to d5.|Nc3 White develops toward the center and adds a second attack on d5.
ruy_ch2|Preparing d4 in the Spanish|Which move could support d4 and give the b3 bishop a retreat?|Check the timing of d4. With c3 occupied, the b1 knight can develop via d2.|c3 White supports d4 and clears c2 for the b3 bishop.|d6 Black protects e5 and opens a diagonal for the c8 bishop.|h3 White controls g4, making a bishop pin from there less attractive. This costs a turn.
ruy_ch3|The Spanish Exchange|What does White give up to change Black’s pawn structure?|Look for a safe central exchange. Weigh the doubled c-pawns against Black’s two bishops.|Bxc6 White gives up the light-squared bishop for the c6 knight.|dxc6 Black doubles the c-pawns and clears the d-file for the queen.|O-O White secures the king. Taking e5 at once would allow a queen counterattack on d4.
ruy_ch4|A quiet reply to the Berlin|How can White protect e4 without exchanging queens?|Prepare to castle. Look for a moment to play d4 with the c-pawn in support.|d3 White reinforces e4 and opens a route for the c1 bishop.|Bc5 Black develops and puts pressure on f2.|c3 White prepares d4, which would attack both e5 and the c5 bishop.
ruy_ch5|Testing the Spanish queenside|Which black pawn can White challenge from the edge?|Watch for a pawn advance against the bishop. Compare taking on b5 with central play.|a4 White attacks b5. The a6 pawn currently protects it.|Bb7 Black develops the c8 bishop. The knight on c6 limits its diagonal.|d3 White reinforces e4 and leaves the tension on the queenside."""
TEXT += """
caro_ch1|Preparing a challenge to e4|How can Black support d5 without closing in the c8 bishop?|If e5 closes the center, look for a useful square for the c8 bishop before playing e6.|c6 Black controls d5. The b8 knight will need a different route for now.|d4 White occupies the center with two pawns.|d5 The d-pawn attacks e4. If White takes, the c-pawn can recapture.
caro_ch2|Outside the pawn chain|Which bishop should Black consider developing before playing e6?|Look for a way to undermine d4. If the bishop is attacked, plan its retreat.|Bf5 Black develops the bishop outside the future pawn chain.|Nf3 White protects both central pawns and prepares further development.|e6 Black reinforces d5. A later c5 can challenge the base of White’s pawn chain.
caro_ch3|Developing with an attack|Can Black develop a bishop while attacking the piece that recaptures?|If the knight attacks the bishop, find a safe retreat. Then consider how to develop both knights.|dxe4 Black trades the d-pawn for White’s e-pawn. Which piece will recapture on e4?|Nxe4 White recaptures with the c3 knight. The knight now stands on a square the bishop can attack.|Bf5 The bishop attacks the knight on e4. Check how the knight can move with a threat of its own.
caro_ch4|Pressure on the d4 pawn|After the exchange, which square becomes available to the b8 knight?|Develop the kingside and watch the central pawns. If White plays c4, reassess d4 after exchanges.|cxd5 Black restores a pawn on d5 and vacates c6.|Bd3 The bishop looks toward h7. The queen on d1 no longer guards d4 through d3.|Nc6 The knight attacks d4. White can reinforce the pawn with c3.
caro_ch5|The Fantasy Variation|What diagonal did White weaken by moving the f-pawn?|Look for checks on the e1–h4 diagonal, and verify that a knight cannot take the checking piece.|dxe4 Black draws a white pawn away from the f-file if White recaptures with it.|fxe4 White restores a broad center. The g1 knight can now use f3.|e5 The e-pawn challenges d4 and clears the d8 queen’s route to h4.
sic_ch1|Creating a half-open file|Which central square does the c5 pawn challenge?|If White plays d4, examine the exchange on d4 and the resulting c-file.|c5 Black contests d4 with a flank pawn.|Nf3 The knight supports d4 and attacks e5 if Black advances there.|d6 Black controls e5 and frees the c8 bishop. White can now choose whether to open the center.
sic_ch2|Controlling b5 in the Najdorf|Why spend time on a rook pawn in the opening?|Watch the square left weak by the e-pawn. Consider developing a bishop to cover it.|a6 Black controls b5 and prepares a possible queenside expansion.|Be2 White develops the bishop and clears the way for castling.|e5 The pawn attacks the d4 knight. Black’s c-pawn has gone and the e-pawn can no longer challenge a white piece on d5.
sic_ch3|An exchange sacrifice on c3|The white king is on c1. Which defender can Black remove along the c-file?|Count forcing replies before sacrificing. Compare the exposed king with the material given up.|Rxc3 Black exchanges a rook for a knight if White takes back.|bxc3 White’s b-pawn leaves the b-file and joins the c2 pawn on the c-file.|Qxa2 Black takes a pawn and threatens to enter on a1. Calculate White’s checks and defenses before assuming the attack works.
sic_ch4|Challenging the Alapin|How does the pawn on c3 change a queen recapture on d5?|Watch for d4. After a pawn exchange, check whether the new d-pawn has a neighboring pawn.|d5 Black directly attacks e4.|exd5 White accepts the exchange. The c3 pawn still blocks the b1 knight.|Qxd5 Black can recapture with the queen because White cannot gain time with an immediate Nc3.
sic_ch5|Meeting an early Bc4|How can Black blunt the bishop’s pressure on f7?|When the bishop moves, check the exchanges on d5 before choosing a recapture.|e6 The pawn blocks the bishop’s diagonal and supports a break on d5.|Nf3 White develops and puts pressure on e5.|d5 Black attacks the bishop on c4 and the e4 pawn. White can respond by exchanging in the center.
fr_ch1|The French center|Which pawn will support Black’s attack on e4?|If White advances to e5, look for a way to challenge d4 from the flank.|e6 The e-pawn supports d5 but restricts the c8 bishop.|d4 White takes space with two central pawns.|d5 Black challenges e4. Compare the structures after an exchange and an advance.
fr_ch2|Attacking a pawn chain|The e5 pawn is supported by d4. Which pawn should Black attack first?|Compare adding pressure on d4 with developing the kingside. Check the b2 pawn too.|c5 Black attacks d4 with a pawn from the flank.|c3 White reinforces the base of the chain and blocks the b1 knight’s usual square.|Nc6 The knight adds a second attack on d4. Count White’s defenders before exchanging.
fr_ch3|The Winawer pin|Which white piece helps defend e4 and also shields the king?|If a3 attacks the bishop, weigh an exchange on c3 against a retreat.|Bb4 The knight on c3 is pinned to the king on e1. The d2 square is empty.|e5 White moves the attacked pawn forward and gains space.|c5 Black challenges the pawn supporting e5. The pin still limits the c3 knight.
kid_ch1|Preparing the fianchetto|How can Black contest the center with pieces?|Develop the dark-squared bishop, secure the king and then compare the central pawn breaks.|Nf6 The knight controls e4 and d5.|c4 White controls d5 and gains queenside space.|g6 Black makes room on g7 for the bishop. The knight on f6 will initially block part of its diagonal.
kid_ch2|Clearing the f-pawn’s path|Which black piece prevents a two-square f-pawn advance?|Look at White’s queenside play before committing another pawn on the kingside.|Ne8 The knight vacates f6 so the pawn can go from f7 to f5.|Be3 White develops the bishop and controls c5.|f5 Black attacks e4. Compare advancing again with opening the f-file through an exchange.
kid_ch3|Meeting the Sämisch|White has reinforced e4 with f3. Where can Black challenge the center?|After d5, compare gaining space on the queenside with putting pressure on the center.|O-O Black secures the king before opening lines.|Be3 The bishop reinforces d4. White has yet to commit the king to either side.|c5 Black strikes at d4. White can advance, exchange or maintain the tension.
kid_ch4|Challenging the fianchetto|How can Black press d4 before committing a central pawn?|If White gains space with d5, look for a safe retreat for the knight on c6.|Nc6 The knight attacks d4 and supports a pawn advance to e5.|O-O White secures the king. The f3 knight still limits the g2 bishop’s diagonal.|e5 The pawn attacks d4. Advancing the d-pawn would attack the knight on c6.
slav_ch1|Supporting d5 with the c-pawn|Which pawn defends d5 while leaving the c8 bishop a way out?|Before developing the c8 bishop, check what happens to b7 and d5 after Qb3.|c6 Black prepares to recapture on d5 with a pawn and keeps the e-pawn at home.|Nf3 White reinforces d4 and controls e5.|Nf6 Black adds a defender to d5. The c8 bishop is still free to move along the diagonal.
slav_ch2|Developing before e6|White has used a4 to discourage b5. How can Black develop while the c8 diagonal is open?|Develop the kingside. Check whether a bishop move can pin the c3 knight.|Bf5 The bishop controls e4 and stands outside the coming pawn chain.|e3 White frees the f1 bishop to recover the pawn on c4.|e6 Black opens the f8 bishop’s diagonal and controls d5.
slav_ch3|An open c-file|What changes when Black recaptures with the c-pawn?|Develop the queenside and look for a useful rook on the c-file once the path clears.|cxd5 Both c-pawns are gone. The c-file is open for either side to use.|Nc3 The knight attacks d5 and occupies the open file for now.|Nf6 Black develops and defends d5 without committing the e-pawn.
nimzo_ch1|Restricting the c3 knight|Which knight would otherwise help White occupy e4?|Compare challenging d4 with changing White’s pawn structure on c3.|Bb4 The bishop pins the knight on c3 to the king on e1. The f6 knight controls e4.|e3 White reinforces d4 and opens the f1 bishop’s diagonal.|O-O Black secures the king and keeps the choice between a central advance and an exchange on c3.
nimzo_ch2|The cost of doubled pawns|The bishop is attacked. What changes if it takes the knight?|Can White advance the doubled pawns? Compare restraining them with attacking d4.|Bxc3+ Black gives up a bishop for a knight and checks the king.|bxc3 White now has doubled c-pawns and the bishop pair. The pawn on c3 supports d4.|c5 Black attacks d4 and obstructs the c4 pawn. Whether the doubled pawns matter depends on later exchanges.
nimzo_ch3|A queen recapture on c3|How does the queen on c2 change an exchange on c3?|If White recaptures with the queen, challenge the center before White completes development.|O-O Black castles while keeping the pressure on c3.|a3 White attacks the bishop. The queen can recapture on c3 without doubling pawns.|Bxc3+ Black exchanges with check. Compare a queen recapture here with a pawn recapture in the previous example."""

# Each row follows the drill order. The SAN key prevents notes drifting to another move.
PRACTICE = """london_ch1|Bf4 Develop the c1 bishop to a square that controls e5.|c3 Support d4 with the c-pawn while keeping the center closed.
london_ch2|c3 Reinforce d4 with the c-pawn.|e4 Black has pushed past d4. Challenge d5 with the e-pawn.
london_ch3|Qb3 Offer a queen trade while defending b2.|Bg3 Retreat the attacked bishop to a square where the h-pawn can recapture.
london_ch4|e4 Occupy the center with a second pawn, using the c3 knight’s support.|Qd2 Line up the queen behind the f4 bishop and clear d1 for castling.
london_ch5|c4 Attack d5 with a pawn and clear the queen’s route to b3.|Qb3 Attack the undefended b7 pawn with your queen.
london_ch6|Ne5 Use the knight to occupy the square supported by d4 and the f4 bishop.|Qh5 Bring the queen to the h-file to attack h7.
italian_ch1|c3 Support a future d4 with a pawn that could recapture there.
italian_ch2|Nxf7 Sacrifice the knight on the weak pawn near the king. After the reply give a queen check that attacks d5.
italian_ch3|d4 Attack the c5 bishop with a central pawn.
italian_ch4|Nbd2 Start the b1 knight’s route toward f1.
vienna_ch1|f4 Challenge the e5 pawn with the f-pawn.
vienna_ch2|e5 Gain time by advancing a central pawn against the knight.
vienna_ch3|fxe5 Capture a pawn with an attack on the knight.
vienna_ch4|Qg4 Move the queen to the g-file to attack the loose pawn.
vienna_ch5|f4 Challenge e5 before developing the g1 knight.
qg_ch1|c4 Challenge d5 with a flank pawn.
qg_ch2|axb5 Remove the pawn on b5. After the recapture attack the rook on a8 along a diagonal.
qg_ch3|cxd5 Exchange the c-pawn to change Black’s central structure.
qg_ch4|e3 Defend d4 with a pawn and open the f1 bishop’s diagonal.
qg_ch5|Nc3 Develop the queenside knight with pressure on d5.
ruy_ch2|c3 Prepare d4 and clear a retreat square for the b3 bishop.
ruy_ch3|O-O Secure your king before considering a capture on e5.
ruy_ch4|d3 Protect e4 with a pawn while releasing the c1 bishop.
ruy_ch5|a4 Challenge the b5 pawn with a rook pawn.
caro_ch1|d5 Challenge White’s e-pawn with the pawn supported by c6.
caro_ch2|Bf5 Develop the c8 bishop to control e4 before playing e6.|c5 Strike at the pawn supporting e5 with your c-pawn.
caro_ch3|Bf5 Develop the c8 bishop with an attack on the knight.
caro_ch4|Nc6 Develop the b8 knight and attack d4.
caro_ch5|e5 Attack d4 with the e-pawn and open the queen’s route to h4.
sic_ch1|cxd4 Exchange your c-pawn for White’s d-pawn.
sic_ch2|a6 Deny the knights b5 with a rook pawn.
sic_ch3|Rxc3 Sacrifice a rook for the knight near the king. After the recapture take a pawn with the queen.
sic_ch4|d5 Challenge e4 with the d-pawn while c3 is occupied.
sic_ch5|d5 Advance a pawn to attack both the c4 bishop and e4.
fr_ch1|d5 Challenge e4 with a pawn supported by e6.
fr_ch2|c5 Attack the base of White’s central pawn chain with your c-pawn.
fr_ch3|Bb4 Pin the knight that defends e4 to its king.
kid_ch1|Bg7 Complete the fianchetto on the kingside.
kid_ch2|Ne8 Clear the way for the f-pawn by moving the knight back to the king’s starting square.
kid_ch3|c5 Challenge d4 with a flank pawn.
kid_ch4|e5 Attack d4 with a pawn supported by the c6 knight.
slav_ch1|c6 Support d5 with the c-pawn.
slav_ch2|Bf5 Place the c8 bishop outside the pawn chain where it controls e4.
slav_ch3|Nf6 Defend d5 by developing the kingside knight.
nimzo_ch1|Bb4 Pin the c3 knight to the king.
nimzo_ch2|Bxc3+ Exchange the attacked bishop for a knight with check.
nimzo_ch3|O-O Secure the king while keeping the pin on c3."""

BRANCH_NOTES = {
    ('london_ch1', 2): ('What if e3 comes first?', 'The pawn on e3 limits the c1 bishop. It can still develop, but the direct route to f4 is closed.'),
    ('london_ch2', 1): ('What if White captures?', 'After dxc5 the d4 pawn is gone. Black can develop and try to recover the pawn with the f8 bishop.'),
    ('london_ch2', 4): ('What if Black pushes to c4?', 'White can strike with e4. In this line the f1 bishop eventually recovers the pawn on c4.'),
    ('london_ch3', 1): ('What if the queens come off?', 'After axb3 White has doubled b-pawns and a half-open a-file for the rook.'),
    ('italian_ch2', 2): ('What if Black takes on d5?', 'Nxf7 attacks the queen and the rook. After the king accepts, Qf3+ also attacks the knight on d5.'),
    ('italian_ch5', 1): ('What if White takes on e5?', 'The queen attacks e5 and g2. After Nxf7 the queen takes g2 and attacks the rook on h1.'),
    ('qg_ch2', 1): ('Can Black hold the pawn?', 'The exchanges clear b7 and c6. The queen on f3 then attacks the rook on a8.'),
    ('qg_ch4', 1): ('Why is the pawn dangerous?', 'The bishop check forces Qd2. Black captures the queen with check and then takes the bishop on d8, coming out a piece ahead for a pawn.'),
    ('ruy_ch3', 1): ('What if White takes e5?', 'The queen on d4 attacks both the e5 knight and the e4 pawn.'),
    ('caro_ch2', 1): ('What if e6 comes first?', 'Black attacks the center, but the e6 pawn restricts the c8 bishop. Compare the move order.'),
    ('caro_ch5', 2): ('What if White captures?', 'The pawn’s departure from f2 allows the queen on h4 to check along the diagonal to e1.'),
}

# These six exercises continue a model position or explore an alternate reply.
# Generate the starting boards from the branch, including turn, castling rights and clocks.
EXTENSIONS = [
    ('london_ch1', 7, 1, 'c5 c3', 'How can White meet a pawn attack on d4?', 'The pawn on c3 adds another defender to d4.'),
    ('london_ch3', 0, 1, 'Nc6 Nf3 e6 Bd3 Bd6 Bg3', 'What if Black develops before moving the queen?', 'After the retreat to g3, a bishop exchange there could open the h-file if White recaptures with the h-pawn.'),
    ('caro_ch2', 3, 1, 'Be2 c5', 'How can Black undermine the center?', 'The c-pawn attacks the base of White’s chain on d4.'),
    ('sic_ch1', 3, 0, 'd4 cxd4 Nxd4', 'What if White plays d4?', 'The exchange gives Black a half-open c-file. White has an active knight on d4.'),
    ('kid_ch1', 3, 0, 'Nc3 Bg7', 'Where does the f8 bishop go?', 'The bishop develops to g7. Its full diagonal will be available only if the path clears.'),
]

def annotate(chapters):
    notes = {}
    for row in TEXT.splitlines():
        key, title, intro, plan, *steps = row.split('|')
        notes[key] = title, intro, plan, steps
    practice = {a[0]:a[1:] for a in (line.split('|') for line in PRACTICE.splitlines())}
    reviewed = {'italian_ch5', 'kid_ch5', 'fr_ch4', 'fr_ch5', 'ruy_ch1'}
    assert set(notes) == set(practice) == set(chapters) - reviewed
    assert set(STARTS)==set(chapters)
    for key, c in chapters.items():
        c["start_fen"]=start_board(key).fen()
        frames = c['frames']
        if key in notes:
            title, intro, hint, steps = notes[key]
            c.update(title=title, subtitle=intro, sparring_coach_hint=hint)
            frames[0].update(headline='Read the position', body=intro)
            assert len(steps) == len(frames)-1, key
            model=chess.Board(c["start_fen"])
            for f, step in zip(frames[1:],steps):
                san,text=step.split(' ',1)
                assert model.parse_san(san).uci()==f['move_uci'],(key,san,f['move_uci'])
                model.push_san(san)
                f['body']=text
            c['key_ideas']=[frames[-1]['body'],hint]
        c['sparring_goal']='Play four moves and meet the opponent’s replies, or finish with a win or draw.'
        b=chess.Board(c['start_fen'])
        positions=[]
        for i,f in enumerate(frames):
            u=f['move_uci']
            f.update(highlights=[],arrows=[[u[:2],u[2:4],'CANDIDATE']] if u else [])
            if u:b.push_uci(u)
            positions.append(b.copy(stack=False))
            for w in f['what_ifs']:
                if key=='qg_ch4':
                    w['moves_uci']=w['moves_uci'][:6]+['d1d2','b4d2','e1d2','e8d8']
                label,note=BRANCH_NOTES[key,i]
                w.update(label=label,commentary=note,arrows=[],highlights=[])
        c['sparring_fen']=b.fen()
        for name,index,drill,seq,label,note in EXTENSIONS:
            if key!=name:continue
            branch=positions[index].copy()
            moves=[]
            solution=c['drills'][drill]['solution_uci']
            for san in seq.split():
                moves.append(branch.push_san(san).uci())
            assert solution[0] in moves
            frames[index]['what_ifs'].append(wif(label,False,moves,note))
        # Carry the exact position from the displayed line, including the move clocks.
        lines = [(positions[0], [f['move_uci'] for f in frames[1:]])]
        for i, frame in enumerate(frames):
            for w in frame['what_ifs']:
                lines.append((positions[i-int(w['from_prev'])], w['moves_uci']))
        for d in c['drills']:
            solution = d['solution_uci']
            for origin, line in lines:
                board = origin.copy()
                for i, u in enumerate(line):
                    if line[i:i+len(solution)] == solution and board.turn == (c['side']=='White'):
                        d['fen'] = board.fen()
                        break
                    board.push_uci(u)
                else:
                    continue
                break
            else:
                raise ValueError((key, "Missing drill demonstration", d['fen'], solution))

        if key in practice:
            assert len(c['drills'])==len(practice[key])
            for d,task in zip(c['drills'],practice[key]):
                san,prompt=task.split(' ',1)
                b=chess.Board(d['fen'])
                moves=[chess.Move.from_uci(u) for u in d['solution_uci']]
                assert b.san(moves[0])==san,(key,san,moves[0])
                explanation=next((f['body'] for f in frames if f['move_uci']==d['solution_uci'][-1]),None)
                if not explanation:
                    explanation=next(w['commentary'] for f in frames for w in f['what_ifs'] if d['solution_uci'][-1] in w['moves_uci'])
                theme=chess.piece_name(b.piece_type_at(moves[0].from_square))
                d.update(title=c['title'],prompt=prompt,success_body=b.variation_san(moves)+' · '+explanation,
                         explanation=f'Look for a {theme} move. '+c['subtitle'],arrows=[],highlights=[])
                d['refutations']={u:f'{b.san(b.parse_uci(u))} follows another plan. {prompt}' for u in d['refutations']}
