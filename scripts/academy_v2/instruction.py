"""Exercise prompts describe a concrete task. The move is revealed only on request."""
import chess
from .principles import PRINCIPLES

PROMPTS = """Capture the knight on e5 with your knight.
Develop the kingside knight toward the center.
Start the exchange on e5 with a pawn. Finish the sequence after the recapture.
Escape check by taking the checking queen.
Approach with your king, leaving Black a legal move. Then give mate.
Castle on the kingside.
Use your knight to take a rook with check.
Find a queen capture that gives checkmate.
Alternate checks with your rooks to give mate in two.
Complete kingside development by castling.
Use a pawn to attack the bishop and prepare d4.
Develop a knight with an attack on e5.
Block the queen’s attack on f7 by developing a knight.
Deliver checkmate with your rook.
Check the king with a knight fork. Take the queen after the king moves.
Use a bishop check to expose the rook behind the king. Then capture it.
Uncover your rook’s attack while giving check with the bishop.
Capture on the back rank and finish the mate with the rook from the d-file.
Look beyond an exchange of rooks. Can the capture itself give mate?
Start the b-pawn running before the king can catch it.
Start with a rook capture and follow the king with a central queen check.
Capture the defender on the eighth rank and finish the mate after the block.
Take the queen. If the rook recaptures, exploit the exposed back rank.
Insert a bishop check before taking the queen.
Use the c-pawn to attack the bishop on b3.
Force a rook next to its own king, then finish with a knight.
Open the center with a pawn attack on the bishop.
Try the bishop sacrifice on h7. Follow with a knight check and bring the queen into the attack.
Occupy the sixth-rank key square on the d-file.
Promote with a queen check. Black will have to answer before advancing the g-pawn.
Use a knight to occupy the central outpost on e5.
Place a knight on the central square that Black’s c- and e-pawns can no longer challenge.
Activate the bishop on the a3–f8 diagonal.
Bring the queenside rook to the d-file with an attack on the queen.
Invade the seventh rank and attack c7.
Use the London structure to support a knight on e5.
Activate the rook on the e-file beside the isolated pawn.
Advance the b-pawn to challenge the base on c6.
Attack the d4 pawn with a flank pawn.
Use a pawn to control b5 and prepare queenside expansion.
Control g4 with a pawn before starting play on the other wing.
Start the pawn attack by advancing the g-pawn two squares.
Close the center and attack the knight on c6.
Create counterplay by bringing a rook to the second rank.
Give up the exchange on c3. After the recapture, strike in the center.
Use the pawn on c3 to support a break that attacks the bishop.
Find the quiet queen move that threatens mate on g7. Finish after the rook reply.
Bring your king toward the central pawns via the e-file.
Recapture with the pawn that clears the f-file for the rook.
Exchange rooks, then centralize your king on the fourth rank.
Bring the king to a sixth-rank key square while keeping the e-pawn safe.
Start the breakthrough with the middle pawn. Deflect the second defender before advancing the remaining passer.
Prepare a rook shield on the fourth rank.
Check the king from behind on the e-file.
Capture the opposing rook and keep the advanced pawn under control.
Move your rook behind the a-pawn.
Place your king in front of the d-pawn on the sixth rank.
Capture the kingside pawn with the bishop.
Give a queen check from the c-file to interrupt the promotion threat.
Move the king into the rook pawn’s promotion corner.""".splitlines()

INTRO = [
    ("Capture the rook at the far end of the bishop’s diagonal.", "Give up the queen for a rook with check, then look for mate."),
    ("Use a central queen check to attack the rook on h8.", "Give check by placing the rook on the d-file."),
    ("Move the knight to the g-file to increase pressure.", "Remove the defender on f6 before taking on e4."),
    ("Block the check with your bishop.", "Stop the threat by delivering checkmate with your rook."),
    ("Use the rook to capture on f2.", "Give two queen checks, moving one step diagonally toward the center for the second check."),
    ("Capture en passant before the chance expires.", "Promote with check and use the rook after Black captures."),
    ("Take on c5 with the bishop.", "Use the knight first, then recapture with check."),
    ("Give a rook check that leaves no escape.", "Start with a queen capture and finish on the back rank."),
    ("Deliver the finishing queen check on the eighth rank.", "Use two queen checks to give mate."),
    ("Start the exchange on d5 with the pawn, then recapture with the knight.", "Force the king back with a queen check and finish with a rook capture."),
]

def teach(lesson):
    m=lesson['masterclass']
    key=lesson['id']
    index=10*int(key[1])+int(key[3:])-1
    principle,question=PRINCIPLES[key]
    for i,d in enumerate(m['drills']):
        b=chess.Board(d['fen'])
        moves=[chess.Move.from_uci(u) for u in d['solution_uci']]
        san=b.variation_san(moves)
        if i==0:d['prompt']=PROMPTS[index]
        elif index<10:d['prompt']=INTRO[index][i-1]
        if i==0 or index<10:
            d['title']="Find the move" if len(moves)==1 else "Calculate the line"
            d['success_body']=san+"  ·  "+principle
        if key=='t5_03' and i==0: d['title']="Build the bridge"
        if i==0 and key=='t2_10':d['success_body']="The queen checks along the eighth rank. Black can escape to a7, so the game continues."
        d['explanation']=principle
        d['refutations']={move: "Compare the reply to this move with the example. "+question for move in d['refutations']}
        if len(moves)==1 and san.endswith('#'):
            d["objective"]="MATE"
        else:
            d["objective"]="REHEARSE"
    if key=='t2_10':
        m['contrast']['good_explanation']="Promotion with check gives White time to handle the g-pawn. The black king still has a move."
    if key=='t1_09':
        m['drills'][0]['success_body']="Rxd8# wins immediately. The black king has no way to leave the back rank or block the check."
    if key=='t2_03':
        m['frames'][2]['body']="Black takes the rook. This is a mistake. With the d8 rook drawn away, a queen check on the back rank now forces mate."
    if key=='t3_08':
        m['frames'][2]['body']="This rook move gives White time to continue the minority attack. Black could instead look for immediate counterplay."
    if key=='t0_03':
        m['contrast']['good_explanation']="Nc3 develops a second knight. There are several winning moves in this position. Compare how each affects the center."
    if key=='t1_06':
        m['contrast']['why_options'][m['contrast']['correct_option_index']]="Add an attacker, then calculate the replies. A relative pin can be broken if the tactics work."
    if key=='t1_02':
        m['contrast']['why_options'][m['contrast']['correct_option_index']]="A second move can delay development. Spend that time when a concrete threat or gain justifies it."
    if key=='t3_03':
        m['contrast']['why_options'][m['contrast']['correct_option_index']]="Activate the bishop outside its pawn chain, open a diagonal, or exchange it for a useful enemy piece."
    if key=='t5_04':
        m['contrast']['why_options'][m['contrast']['correct_option_index']]="Once the pawn has advanced far enough to deprive the attacking king of shelter, switch to checks from behind."
    c=m['contrast']
    c['why_correct_feedback']=c['why_options'][c['correct_option_index']]

def second_review(lesson):
    key=lesson['id']
    m=lesson['masterclass']; c=m['contrast']; frames=m['frames']
    def describe(*texts):
        assert len(texts)==len(frames)-1
        for frame,text in zip(frames[1:],texts):frame['body']=text
    if key=='t5_04':
        c.update(bad_refutation_uci=['e5d6'],
                 bad_explanation="After …Rh5+ White wins with Kd6, approaching the promotion square while the e-pawn limits Black’s king. Kf6 instead lets Black draw.",
                 good_explanation="The check comes from behind. The pawn on e6 deprives White’s king of shelter. Accurate rook checks can hold the draw.")
        describe("The rook on h6 controls the sixth rank and keeps the white king from advancing there.",
                 "White advances the pawn. It now occupies a square that could have sheltered its own king.",
                 "Black switches to the first rank. The next check can come from behind, along the file the white king occupies.")
    if key=='t5_10':
        c.update(bad_refutation_uci=['g6h7'],bad_explanation="After …Kf8 White wins with Kh7, keeping the black king away from h8. Pushing h6 immediately would give Black time to draw.",
                 good_explanation="The bishop on f3 can never attack h8. By occupying the promotion corner Black can stop the pawn or secure stalemate.",
                 why_question="When can a lone king hold against a bishop and a rook pawn?")
        describe("Black reaches the corner. The light-squared bishop cannot give check on h8.",
                 "The pawn covers g7. Black still has g8, so this is not stalemate.",
                 "The king stays close. If White gives a bishop check on d5, the king can return to h8. Pushing the pawn to h7 then leaves Black stalemated.")
    if key=='t1_06':
        c.update(good_explanation="Re1 pins the queen to the king. Black can play …Qxe1+ and White replies Kxe1. With only the kings left, White has saved a draw.",
                 why_question="How can you put more pressure on a pinned piece?")
        describe("The bishop attacks f6. Behind the knight sits the queen on d8, so this is a relative pin. The knight may still move legally.",
                 "The pawn attacks the bishop. Compare exchanging on f6 with keeping the bishop.",
                 "Bh4 maintains pressure on f6. If you want to use d5, calculate what happens if the knight abandons the queen.")
    if key=='t1_07':
        c.update(good_explanation="The bishop checks directly from c6. Moving it uncovers a rook attack on the e7 queen. The queen cannot leave the e-file if that would expose the king.",
                 why_question="Why must the king move in response to double check?")
        describe("The bishop gives check on h7. Leaving d3 also opens the d-file for the white queen. That second threat is a discovered attack.",
                 "The king takes the bishop. Follow the d-file from d1 to the black queen on d5.",
                 "White captures the queen. Only the bishop gave check. In a double check, both pieces attack the king.")
    if key=='t2_04':
        c.update(good_explanation="Bxh7+ checks with the bishop and uncovers the queen’s attack along the d-file. In the example, …Kxh7 allows Qxd5.",
                 bad_explanation="Be4 clears the d-file without check. Black gets the first capture on d1. Compare who gets to move after the bishop leaves d3.")
        describe("After the pawn capture, calculate both an immediate knight exchange and an intermediate move.",
                 "Black recaptures. Before trading knights, look for a way to add pressure with another piece.",
                 "Bb5 attacks the c6 knight. Moving that knight could expose the king on e8, so reassess the threats before exchanging.")
    if key=='t4_01':
        c['good_explanation']="The pawn on h3 attacks g4 and opens h2 for the king. A knight can still jump to g4, but White could take it. Black’s own e6 pawn already blocks the c8 bishop."
        describe("The h-pawn controls g4 and vacates h2. Check whether h2 is safe before relying on it as an escape.",
                 "Black prepares to develop the c8 bishop on b7. Look at the other black knight, on c6.",
                 "The pawn on a3 controls b4. The knight can still jump there, but now it risks being captured.")
    if key=='t0_08':
        c['good_explanation']="The bishop on d3 protects the queen on h7. The queen covers h8 and g7. The rook on f8 and pawn on f7 occupy the other escape squares."
        c['why_options'][c['correct_option_index']]="The queen covers h8 and g7 and the bishop protects her. Black’s own pieces occupy f8 and f7."
        frames[1]['what_ifs'][0]['commentary']="Qxh7 is mate. The bishop protects the queen, and the king has no free, safe square."
        describe("White lines up the queen and bishop against h7. What would happen if Black ignored the threat?",
                 "The pawn on g6 interrupts the bishop’s diagonal and attacks the queen. Look for another way to support an attack on h7.",
                 "The queen moves next to h7 but still needs protection to capture there.",
                 "Black develops the bishop, leaving White time to bring in the knight.",
                 "The knight now protects h7. Check the possible king escapes before declaring mate.")
    if key=='t3_10':
        describe("The a-pawn now controls b5, discouraging a knight jump there. The d6 and e6 pawns still cover central squares.",
                 "White’s pawn on f4 supports e5. Trace the files before deciding on a central break.",
                 "The queen frees d8 for a rook. Black’s own pawn on d6 blocks the queen’s diagonal and is the piece that controls e5.")
        c['good_explanation']="The a6 pawn controls b5, supports a future …b5 and gives the queen a safer route to c7."
    if key=='t3_05':
        describe("The rook attacks c7 and f7 from the seventh rank. White’s pawn on h3 has left h2 available to the king.",
                 "The rook on c8 protects c7. Can White create a second target?",
                 "White brings the king toward the center. The active rook gives options, but this position still requires accurate play.")
        c['good_explanation']="Re7 attacks c7 and f7. White can play actively because h2 is available as a possible escape square."
    if key=='t4_04':
        describe("The rook attacks b2 and f2. Black’s h6 pawn has vacated h7, giving the king room to escape a back-rank check.",
                 "The white rook defends b2. Before taking any pawn, check whether the invading rook could be trapped.",
                 "The king steps toward the center. Black still needs to watch for checks and protect the queenside pawns.")
        c.update(good_explanation="Re2 creates pressure on b2 and f2. The h6 pawn has left h7 available to the black king.",
                 bad_explanation="Rb8 gives White time to play Rd7 and attack along the seventh rank. Compare the more active rook on e2.")
    if key=='t4_05':
        describe("The rook takes the knight on c3. Calculate the material cost and the lines that will open after the recapture.",
                 "The b-pawn recaptures. It leaves the b-file and joins the other white c-pawn.",
                 "The d-pawn challenges e4. Black has activity and targets for the exchange, and still has to make them count.")
        c.update(good_explanation="Rxc3 gives up the exchange for pressure near the white king. The example shows how …d5 adds central counterplay.",
                 bad_explanation="Qc7 preserves material. Compare the time White has for a kingside advance with the forcing capture on c3.")
    if key=='t4_09':
        describe("Before developing the bishop, decide how you would reply to an exchange on e3.",
                 "Black captures on e3. Pause and count all legal recaptures before choosing.",
                 "The pawn on e3 supports d4. The f-file is now half-open for White, but the knight on f3 still blocks the f1 rook.")
        c.update(good_explanation=frames[-1]['body'],bad_explanation="Kh1 delays the recapture. The black bishop on e3 may be able to escape.")
    if key=='t2_08':
        describe("The bishop checks on h7. Calculate both accepting and declining the sacrifice.",
                 "The king takes the bishop. The pawn on e5 controls f6, making it harder to bring a defender there.",
                 "The knight gives check on g5. Trace Black’s king moves before bringing the queen into the attack.",
                 "This retreat illustrates a losing line. The king can also try g6, which offers more resistance.",
                 "The queen now attacks h7 with support from the g5 knight. Check the defensive resources before counting a win.")
    if key=='t2_10':
        describe("White promotes first. Black can also promote with check along the first rank. Count the forcing moves after promotion.",
                 "The new queen checks the white king. White must deal with the check before using the queen on h8.",
                 "The king leaves the first rank. Recalculate the available checks for both queens.")
        c['why_question']="What can upset a simple count of moves in a pawn race?"
        c['why_options'][c['correct_option_index']]="Promotion with check or control of the other promotion square can gain a crucial tempo."
        c['bad_explanation']="The knight promotion gives no check. Black can promote the g-pawn immediately."
    c['why_correct_feedback']=c['why_options'][c['correct_option_index']]

def check_answers(exams,placement):
    goals={
        't0_05':"Give checkmate in one move.",
        't0_06':"Castle to put the king behind the kingside pawns.",
        't1_01':"Protect e4 with a pawn and open a diagonal for the c1 bishop.",
        't1_02':"Develop a knight with an attack on the e5 pawn.",
        't1_03':"Defend e5 by developing the queenside knight.",
        't2_06':"Open the center with a pawn attack on the c5 bishop.",
        't3_01':"Use a knight to occupy e5.",
        't3_02':"Plant a knight on the d5 outpost.",
        't3_03':"Activate the bishop on the a3–f8 diagonal.",
        't3_04':"Bring the queenside rook to the open d-file.",
        't3_05':"Invade the seventh rank with the rook and attack c7.",
        't3_06':"Recapture on e5 with a pawn.",
        't3_07':"Advance the b-pawn to challenge the c6 pawn.",
        't4_01':"Use a pawn to control g4 and give the king an escape on h2.",
        't4_02':"Start the kingside pawn storm with a two-square g-pawn advance.",
        't4_03':"Close the center with a pawn attack on the c6 knight.",
        't4_07':"Move the king toward the center using the e-file.",
        't5_02':"Break through the pawn chain and create a passed pawn."
    }
    feedback={
        't0_03':"The queen on d8 guards d5, but exd5 trades a pawn for a knight even if Black recaptures.",
        't1_03':"Nc6 develops a knight and protects e5. Other ways to defend the pawn also exist.",
        't4_02':"The g-pawn advances with support from the f3 and h3 pawns. Check Black’s counterplay before pushing again.",
        't5_04':"Re1+ checks from behind. Accurate rook play holds the draw."
    }
    for x in exams:
        key=x['id'].removeprefix('exam_')
        if key in goals:
            side='White' if chess.Board(x['fen']).turn else 'Black'
            x['prompt']=side+" to move. "+goals[key]
            if key!='t0_05':x['acceptable_uci']=[]
        if key in feedback:x['concept_reveal']=feedback[key]
        if key=='t5_06':x['acceptable_uci']=sorted(set(x['acceptable_uci']+['b2c1','b2a1','b2b1','b2a2','b2c2']))
    for x in placement:
        x['explanation']={
            'diag_05':"Re1 pins the queen. After …Qxe1+ Kxe1 only the kings remain. White has saved a draw.",
            'diag_08':"Bxh7+ gives check and uncovers a queen attack on d5. After …Kxh7 White takes the queen in return for the sacrificed bishop.",
            'diag_15':"The rook on e2 attacks b2 and f2. The black pawn on h6 has vacated h7, giving the king a potential escape square."
        }.get(x['id'],x['explanation'])

def repair_replies(lessons):
    replies={
        't2_02':("gxf6","The g7 pawn recaptures on f6. White has given up a queen for a knight. Check pawn recaptures as well as queen moves."),
        't2_05':("c3","White can play c3, freeing c2 as a possible retreat and preparing d4. Compare the immediate …c4, which attacks the bishop and restricts its diagonal."),
        't3_01':("exd5","The e6 pawn recaptures on d5. White has given up a knight for a pawn."),
        't3_09':("Bd3","Bd3 develops a piece and looks toward h7. The early …f6 weakens Black’s kingside before development is complete."),
        't4_03':("Nxg4","The f6 knight can take on g4. The pawn advance has exposed White’s own king without first closing the center."),
        't4_07':("Rd8","Black can bring a rook to d8, attacking the white queen on d2. Re7 misses the immediate mating plan.")
    }
    for l in lessons:
        if l['id'] not in replies:continue
        c=l['masterclass']['contrast'];b=chess.Board(c['fen']);b.push_uci(c['bad_move_uci'])
        san,text=replies[l['id']]
        c.update(bad_refutation_uci=[b.parse_san(san).uci()],bad_explanation=text)
