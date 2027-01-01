"""Keep the words, diagrams, and practice positions on the same opening line."""
from .common import fr,dr,wif
from .vision import setup
from .edition import model

def chapters_review(chapters):
    ch={c['id']:c for c in chapters}
    def revise(key,title,intro,steps,prompt,hint,ideas):
        c=ch[key]
        c.update(title=title,subtitle=intro,key_ideas=ideas,sparring_coach_hint=hint,
                 sparring_goal="Play four moves against the engine. "+hint)
        assert len(steps)+1==len(c['frames'])
        for f,text in zip(c['frames'],[intro]+steps):
            f.update(body=text,highlights=[],arrows=[])
            if f['move_uci']:f['arrows']=[[f['move_uci'][:2],f['move_uci'][2:4],'CANDIDATE']]
        c['frames'][0]['headline']="What to look for"
        d=c['drills'][0]
        d.update(title=title,prompt=prompt,success_body=ideas[0],explanation=hint,refutations={},arrows=[],highlights=[])
    c=ch['italian_ch5']
    base="e4 e5 Nf3 Nc6 Bc4"
    model(c,setup(base),[('Nd4',''),('Nxd4',''),('exd4','')])
    c['frames'][1]['what_ifs']=[wif("What if White takes e5?",False,['f3e5','d8g5','e5f7','g5g2'],
      "After Nxe5, the queen attacks the knight and g2. Grabbing f7 lets the queen enter on g2.")]
    c['drills']=[dr("Trade knights",setup(base+" Nd4"),"",['f3d4'])]
    c['sparring_fen']=setup(base+" Nd4 Nxd4 exd4 O-O")
    revise('italian_ch5',"The Blackburne Shilling trap","Look for Black’s queen sortie before taking e5.",
           ["The knight moves a second time. It sets a trap but leaves White a simple exchange.",
            "White trades the advanced knight. The e5 pawn must leave its file if Black recaptures.",
            "Black takes back with the e-pawn. Castling is one straightforward way to continue."],
           "Exchange the knight that just jumped to d4.","Before taking a pawn, look for queen attacks on g2.",
           ["Nxd4 removes the advanced knight without exposing the f3 knight to a queen attack.","After …exd4, consider castling and attacking the center later."])
    revise('kid_ch5',"A kingside pawn storm","Watch how advancing one pawn makes room for the next.",
           ["The g-pawn attacks the f3 knight.","The knight retreats to d2. The f3 square is now empty.",
            "Black advances the f-pawn to f3, attacking the bishop on e2 and pawn on g2."],
           "Attack the knight on f3 with the g-pawn.","Check which defender you can displace with a pawn.",
           ["The push …g4 attacks the knight on f3.","After Nd2 the f-pawn can advance with threats against e2 and g2."])
    revise('fr_ch4',"Developing the French bishop","The e6 pawn limits the bishop on c8. Look for a different diagonal.",
           ["Bd7 gets the bishop off its home square. It may later move to b5 if c6 is clear.",
            "The knight on a3 now controls b5. Black can shift attention to the center.",
            "The c-pawn captures on d4. If White recaptures with the c-pawn, the c-file opens."],
           "Develop the c8 bishop one step along its open diagonal.","Compare improving the bishop with opening the c-file.",
           ["Bd7 develops the bishop. The king and f8 bishop still separate the rooks.","After …cxd4, consider whether the newly open file is useful."])
    revise('fr_ch5',"The French Tarrasch","Pressure d4 before White consolidates the center.",
           ["The c-pawn attacks d4.","White exchanges on d5.","Black recaptures. The c5 pawn still stands beside the d-pawn. Only a later exchange may leave an isolated pawn."],
           "Challenge the d4 pawn with your c-pawn.","Watch the structure after each central exchange.",
           ["The break …c5 puts pressure on d4.","If the c-pawn disappears, reassess whether the d-pawn is isolated."])
    revise('ruy_ch1',"Pressure on the c6 knight","Attack the knight that defends e5.",
           ["Bb5 attacks the c6 knight. The pawn on d7 is between it and the king, so the knight is not pinned.",
            "The a6 pawn attacks the bishop. White can retreat or exchange on c6.",
            "Ba4 keeps pressure on c6. If Black later plays …b5, the bishop can often retreat to b3."],
           "Retreat the bishop while keeping its diagonal toward c6.","Trace the diagonal from the bishop to the e8 king.",
           ["Ba4 maintains pressure on the knight without exchanging the bishop.","The d7 pawn prevents an immediate absolute pin."])
    for c in chapters:
        for d in c['drills']:
            d['explanation']=c['sparring_coach_hint']
        c['title']=c['title'].replace('Crushing ','Meeting ').replace('Destroying ','Meeting ').replace('Refuting ','Facing ').replace('Punishing ','Meeting ').replace('!!','').replace('!','')
    from .opening_notes import annotate
    annotate(ch)
