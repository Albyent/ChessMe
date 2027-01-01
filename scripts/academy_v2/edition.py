"""Editorial corrections and lesson-specific transfer exercises for the offline edition."""
import re, chess
from .common import dr,fr
from .principles import PRINCIPLES
from .instruction import teach, second_review

def clean(text):
    text=text.replace('`','').replace('!!','!').replace('100% ','').replace('100%','').replace('ZERO','no').replace(' ALWAYS ', ' often ')
    text=re.sub(r'(?i)\b(?:always|never) (?:start a trade|capture with the cheapest piece first)[^.!]+[.!]', 'Check the full exchange first.',text)
    text=re.sub(r'(?i)\b(?:unstoppable|eternal|effortless|permanent|unbreakable|guaranteed|deadly|unstoppably|instantly|absolutely|massive|brutal|devastating|legendary|ruthless|magical|dream)\s+','',text)
    text=re.sub(r'\b[A-Z]{4,}\b',lambda m:m[0].lower() if m[0] not in ('FIDE','USCF','FEN','WCAG') else m[0],text)
    return re.sub(' +',' ',text).strip()

def line(b,sans): return [b.push_san(m).uci() for m in sans.split()]
def model(mc,fen,steps):
    b=chess.Board(fen)
    mc['start_fen']=fen
    mc['frames']=[fr(None,"","Read the position","")]
    for san,comment in steps:
        move=b.parse_san(san)
        label=b.fullmove_number
        name=b.san(move)
        mc['frames'].append(fr(move.uci(),name,b.variation_san([move]),comment,
                                [[move.uci()[:2],move.uci()[2:4],"CANDIDATE"]]))
        b.push(move)
def quiz(mc,fen,good,bad,why,reason):
    b=chess.Board(fen)
    u=b.parse_san(good)
    c=mc["contrast"]
    c.update(fen=fen,good_move_uci=u.uci(),good_move_san=b.san(u),good_explanation=why,
             bad_move_san=b.san(b.parse_san(bad.split()[0])),bad_explanation=reason)
    first,*reply=line(b,bad)
    c.update(bad_move_uci=first,bad_refutation_uci=reply)
def why(c,prompt,answer,a,b):
    c.update(why_question=prompt,why_options=[a,answer,b],correct_option_index=1,why_correct_feedback=answer)
def edition(lessons,chapters,exams):
    by_id={x["id"]:x["masterclass"] for x in lessons}
    # Match the actual task to both the position and the side under instruction.
    m=by_id['t4_08']
    model(m,m['drills'][0]['fen'],[('Ke2','The king starts toward the center while c4 protects d5.'),('a5','Black creates a second race on the a-file.'),('Kd3','Now the king can help the c-pawn or turn toward the a-file.')])
    m=by_id['t5_01']
    m['sparring'].update(fen=m['drills'][0]['fen'],user_side="White",goal="Move the king to a key square and preserve the win before pushing the e-pawn.")
    m=by_id['t5_03']
    m['start_fen']=m['start_fen'].replace("1K1k4","1K2k3")
    m['sparring']['fen']=m['sparring']['fen'].replace("1K1k4","1K2k3")
    quiz(m,m['start_fen'],'Rc4','Rb2 Rxb2','Rc4 keeps the black king cut off. The rook can block a check on b4 when the white king gets close enough to protect it.','After Rb2 Rxb2 the win is gone. Black can give up the rook for the pawn and draw.')
    b=chess.Board(m['start_fen'])
    seq=line(b,"Rc4 Rb2 Ka7 Ra2+ Kb6 Rb2+ Ka6 Ra2+ Kb5 Rb2+ Rb4")
    model(m,m['start_fen'],list(zip("Rc4 Rb2 Ka7 Ra2+ Kb6 Rb2+ Ka6 Ra2+ Kb5 Rb2+ Rb4".split(),[
        "The rook cuts off the black king and prepares a shield on b4. This is one winning method.",
        "The rook waits behind the pawn. See how the white king can leave the promotion square.",
        "The pawn can now advance, but Black gets a check first.",
        "Black checks from behind. The rook on c4 is waiting to help.",
        "Stay close to the pawn and make the defending rook switch files.",
        "The rook follows the king. The pawn is still protected.",
        "Step off the b-file while keeping the pawn defended.",
        "Another check. Look for a square from which the king can protect b4.",
        "The king now protects b4. The pawn on b7 is two ranks away, so check the immediate threats.",
        "The rook attacks along the b-file. White can finally interpose.",
        "The bridge is complete. If Black takes the rook, the king can recapture and the pawn can promote."])))
    m['drills']=[dr("Build the bridge",m['start_fen'],"Prepare a rook shield on the fourth rank.",seq[:1],success_body="Rc4 prepares to block a check on b4."),
                 dr("Shelter from checks","4k3/1P6/8/1K6/2R5/8/1r6/8 w - - 10 6","Block the check with a protected rook.",["c4b4"],success_body="The king protects b4. The white pawn is one step from promotion."),
                 dr("Walk out of the checks","4k3/1P6/K7/8/2R5/8/r7/8 w - - 8 5","Bring the king within reach of b4, then build the bridge.",seq[-3:],success_body="Kb5 and Rb4 let the rook act as a shield.")]
    m=by_id['t5_05']
    vancura="R7/6k1/P4r2/2K5/8/8/8/8 b - - 1 1"
    model(m,vancura,[("Rf5+","Keep checking from a distance as the king tries to advance."),("Kd6","The king gets closer. Black needs to keep the a-pawn under observation."),("Rf6+","The rook checks again on the pawn’s rank. A rook move away from a8 could leave the pawn loose.")])
    m['sparring'].update(fen=vancura,user_side="Black",goal="Defend the rook pawn with side checks. Keep drawing chances against the approaching king.",coach_plan_hint="Keep checking distance. If the pawn moves, consider switching behind it.")
    m['drills'][0].update(prompt="Win the opposing rook without letting its pawn win the game.",success_body="Rxa1 takes the rook and places yours behind the pawn. White can still secure a draw.",refutations={})
    m['contrast']['good_explanation']="Rxa1 captures White’s rook. The black rook can then check from behind. The advanced pawn gives White enough counterplay to draw."
    why(m['contrast'],"Why check a king from the side in a Vančura defense?","To keep checking distance while the attacking rook is tied to the pawn.","To bring your king to the opposite corner.","To trade rooks immediately, regardless of the pawn race.")
    m=by_id['t5_06']
    quiz(m,m['drills'][0]['fen'],'Ra1','Rh7','The rook attacks the pawn from behind, with the king close enough to help.','Rh7 leaves the a-pawn free to advance and gives up the theoretical win.')
    m=by_id['t5_07']
    f="3b4/8/4k3/8/3PP3/3B4/4K3/8 b - - 0 1"
    model(m,f,[("Kd6","The king occupies a dark square that White’s light-squared bishop cannot attack."),("Bc4","The bishop joins the pawns. Black must be ready for e5."),("Bf6","The dark-squared bishop now watches e5 and d4.")])
    quiz(m,f,'Kd6','Bh4','The king blocks the d-pawn and stays near the other passer.','Bh4 moves away from the center and gives White time to reorganize. Compare the immediate blockade.')
    m['drills']=[dr("Occupy the blockade",f,"Place your king in front of the d-pawn on the sixth rank.",["e6d6"],success_body="White’s bishop cannot challenge your king on d6.")]
    m['sparring'].update(fen=f,user_side="Black",goal="Keep the connected passers blockaded. Maintain the draw or win.",coach_plan_hint="Keep the king in front. Your bishop can watch the other pawn.")
    why(m['contrast'],"Why does the color of the bishops matter?","White’s bishop cannot drive a king from a dark blockade square.","Opposite-colored bishops make every ending a draw.","The bishop can switch square colors by moving two squares.")
    m=by_id['t5_09']
    m['frames'][0]['headline']="A bishop pawn can save the game"
    m['frames'][1]['body']="This is a theoretical draw. The queen can stop the c-pawn temporarily, but the white king is far away. Watch for stalemate if the pawn falls."
    m['frames'][2]['body']="The black king stays beside its pawn. A check alone does not guarantee a win."
    m['frames'][3]['body']="The queen checks again. Compare this with the central pawn in the next position, where White can win."
    m=by_id['t0_03']
    why(m['contrast'],"Before taking an attacked pawn, what should you calculate?","The legal recaptures, forcing replies and final material balance.","Only the number of attackers.","Whether a queen is available to capture first.")
    m=by_id['t2_01']
    why(m['contrast'],"Why examine checks early in your calculation?","The opponent must escape check, limiting the replies to consider.","Every check wins material.","A check means the opponent must move the king.")
    for l in lessons:
        lid=l['id'];m=l['masterclass']; principle,question=PRINCIPLES[lid]
        c=m['contrast']
        l['subtitle']=question
        l['title']=l['title'].replace(" ('PP on the PP')","").replace("Silman's 7 Imbalances: How GMs Build a Plan","Seven imbalances and how to build a plan").replace("Minor Piece Endgames: Bishop vs. Knight & Two Bishops Mate","Minor piece endings • Bishop against knight")
        m['triggers']=[question,principle,"Replay the position from the other side. Find the reply you would least like to face."]
        m['frames'][0].update(headline="What to look for",body=principle)
        c['good_move_san']=chess.Board(c['fen']).san(chess.Move.from_uci(c['good_move_uci']))
        c['bad_move_san']=chess.Board(c['fen']).san(chess.Move.from_uci(c['bad_move_uci']))
        for k in ('why_question','why_correct_feedback','bad_explanation','good_explanation'): c[k]=clean(c[k])
        c['why_options']=[clean(x) for x in c['why_options']]
        if lid in ('t0_09','t1_04'):
            c['bad_explanation']="This move still wins with accurate play, but it misses the demonstrated technique. Compare the two resulting positions."
        if lid=='t0_05': m['frames'][4]['body']="Black has only one legal move. A repeated check is not itself a draw. It can lead to a claim by repetition."
        if lid=='t0_03':
            m['frames'][1].update(headline="Compare captures",body="The pawn captures on d5. A pawn can be an economical first attacker, but calculate the reply before deciding.")
        for d in m['drills']:
            for k in ('title','prompt','success_body'): d[k]=clean(d[k])
        # Keep exemplar, replay a specific part of the model, then transfer to the other color.
        if len(m['drills'])<3:
            first=m['drills'][0]
            b=chess.Board(m['start_fen'])
            moves=[f["move_uci"] for f in m["frames"] if f.get("move_uci")]
            # Replay a known, explicitly named training line, without claiming uniqueness.
            if len(moves)%2==0: moves=moves[:-1]
            if lid in ("t2_03","t4_08"): moves=moves[:3]
            start=chess.Board(first["fen"]); reverse=start.mirror()
            inv=[]
            for u in first["solution_uci"]:
                move=chess.Move.from_uci(u)
                inv.append(chess.Move(chess.square_mirror(move.from_square),chess.square_mirror(move.to_square),move.promotion).uci())
            def side(b): return 'White' if b.turn else 'Black'
            m['drills'].append(dr("Recall the example",b.fen(),f"{side(b)} to move. Reproduce the example from the lesson. "+question,moves,success_body=principle))
            m['drills'].append(dr("Change sides",reverse.fen(),f"{side(reverse)} to move. Recreate the first exercise with the colors reversed. "+question,inv,success_body=principle))
        for k,d in enumerate(m['drills']):
            d['title']=re.sub(r'^Drill \d+: ','',d['title'])
            d['objective']='REHEARSE' if k or l['tier']>=3 else 'SOLVE'
            d['explanation']=principle
        sp=m['sparring']
        if sp['objective_type']=='SOLID_PLAY': sp['target_cp']=-100
        if lid=="t4_04": sp['user_side']="Black"
        if lid=="t4_09":
            practice=chess.Board(m['start_fen'])
            for frame in m['frames'][1:]: practice.push_uci(frame['move_uci'])
            sp.update(fen=practice.fen(),user_side="White")
        if lid=="t5_07":
            c['bad_explanation']="Bh4 also draws with accurate defense. Kd6 illustrates the immediate blockade."
        if lid in ("t0_07","t0_10","t3_05","t3_06","t4_02","t4_08","t5_08"): sp.update(objective_type="SOLID_PLAY",target_cp=-100)
        sp['coach_plan_hint']=question
        if sp['objective_type']=='CHECKMATE': sp['goal']="Deliver checkmate. Watch for stalemate as you take away escape squares."
        elif sp['objective_type']=='HOLD_DRAW': sp['goal']="Hold the position for the required moves, or finish with a draw or win."
        elif sp['objective_type']=='SOLID_PLAY': sp['goal']="Play the position without falling more than a pawn behind in the engine evaluation."
        else: sp['goal']=f"Win the game or reach +{sp['target_cp']/100:.2f} from your side after the required moves."
        teach(l)
        second_review(l)
    for item in lessons+chapters:
        a=item.get('masterclass',item)
        b=chess.Board(a['start_fen'])
        for idx,f in enumerate(a['frames']):
            if f.get('move_uci'):
                move=b.parse_uci(f['move_uci'])
                f['move_san']=b.san(move)
                f['headline']=b.variation_san([move])
                b.push(move)
            f['headline']=clean(f['headline']);f['body']=clean(f['body'])
            for w in f.get('what_ifs',[]):w['commentary']=clean(w['commentary'])
    for x in exams:
        i=x['id']
        x['prompt']=clean(x['prompt']).replace("exact winning","winning").replace("Claim the draw.","Find a drawing move.")
        if i=='exam_t5_05': x['concept_reveal']="Rxa1 captures White’s rook. From behind the pawn the defending rook has enough checking distance to draw."
        if i=='exam_t5_07': x.update(prompt="White to move. Capture a pawn with the bishop.",acceptable_uci=[])
        if i=='exam_t3_08': x.update(prompt="Black to move. Attack the base of the central pawn chain with a pawn break.",acceptable_uci=[])
        if i=='exam_t4_06': x.update(prompt="White to move. Challenge e5 with a central pawn.",acceptable_uci=[])
        if i=='exam_t5_03': x.update(prompt="White to move. Prepare a rook shield on the fourth rank.",acceptable_uci=[])
        if i=='exam_t5_04': x.update(prompt="Black to move. Give a rear check on the e-file.",acceptable_uci=[])
        if i=='exam_t4_01': x['concept_reveal']="The h3 pawn controls g4 and vacates h2. Check that h2 is safe before using it."
        if i=='exam_t1_07': x['concept_reveal']="The bishop gives check while the rook attacks the e7 queen. The queen is pinned to the king."
