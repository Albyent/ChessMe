"""Legal lead-ins for all chapter diagrams, replayed from the initial position."""
import chess

SPANISH = "e4 e5 Nf3 Nc6 Bb5 a6 Ba4 Nf6 O-O Be7 Re1 b5 Bb3 O-O"
KINGS_INDIAN = "d4 Nf6 c4 g6 Nc3 Bg7 e4 d6 Nf3 O-O Be2 e5 O-O Nc6 d5 Ne7"
STARTS = {
    'london_ch1': '',
    'london_ch2': 'd4 d5 Bf4 Nf6 e3',
    'london_ch3': 'd4 d5 Bf4 Nf6 e3 c5 c3',
    'london_ch4': 'd4 Nf6 Bf4 g6',
    'london_ch5': 'd4 d5 Bf4',
    'london_ch6': 'd4 d5 Bf4 Nf6 e3 c5 c3 Nc6 Nf3 e6 Nbd2 Be7 Bd3 O-O O-O b6',
    'italian_ch1': 'e4 e5 Nf3 Nc6 Bc4 Bc5',
    'italian_ch2': 'e4 e5 Nf3 Nc6 Bc4 Nf6',
    'italian_ch3': 'e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6',
    'italian_ch4': 'e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6 d3 d6 O-O O-O Re1 h6',
    'italian_ch5': 'e4 e5 Nf3 Nc6 Bc4',
    'vienna_ch1': '',
    'vienna_ch2': 'e4 e5 Nc3 Nf6 f4',
    'vienna_ch3': 'e4 e5 Nc3 Nf6 f4 d5',
    'vienna_ch4': 'e4 e5 Nc3 Nc6',
    'vienna_ch5': 'e4 e5 Nc3 Nc6 Bc4 Nf6 d3',
    'qg_ch1': '',
    'qg_ch2': 'd4 d5 c4 dxc4',
    'qg_ch3': 'd4 d5 c4 e6 Nc3 Nf6',
    'qg_ch4': 'd4 d5 c4 e6 Nc3 Nf6 Bg5',
    'qg_ch5': 'd4 d5 c4 c6',
    'ruy_ch1': 'e4 e5 Nf3 Nc6',
    'ruy_ch2': SPANISH,
    'ruy_ch3': 'e4 e5 Nf3 Nc6 Bb5 a6',
    'ruy_ch4': 'e4 e5 Nf3 Nc6 Bb5 Nf6',
    'ruy_ch5': SPANISH,
    'caro_ch1': 'e4',
    'caro_ch2': 'e4 c6 d4 d5 e5',
    'caro_ch3': 'e4 c6 d4 d5 Nc3',
    'caro_ch4': 'e4 c6 d4 d5 exd5',
    'caro_ch5': 'e4 c6 d4 d5 f3',
    'sic_ch1': 'e4',
    'sic_ch2': 'e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3',
    'sic_ch3': 'e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6 Be3 e6 f3 Be7 Qd2 O-O O-O-O Nc6 h4 Bd7 h5 Rc8 Qe2 Ne5 g4 Qa5 Bh3',
    'sic_ch4': 'e4 c5 c3',
    'sic_ch5': 'e4 c5 Bc4',
    'fr_ch1': 'e4',
    'fr_ch2': 'e4 e6 d4 d5 e5',
    'fr_ch3': 'e4 e6 d4 d5 Nc3',
    'fr_ch4': 'e4 e6 d4 d5 e5 c5 c3 Nc6 Nf3 Qb6 Be2 Nh6 O-O',
    'fr_ch5': 'e4 e6 d4 d5 Nd2',
    'kid_ch1': 'd4',
    'kid_ch2': KINGS_INDIAN + ' Re1',
    'kid_ch3': 'd4 Nf6 c4 g6 Nc3 Bg7 e4 d6 f3',
    'kid_ch4': 'd4 Nf6 c4 g6 Nc3 Bg7 Nf3 O-O g3 d6 Bg2',
    'kid_ch5': KINGS_INDIAN + ' Re1 Ne8 b4 f5 a4 f4 b5 g5 Ba3',
    'slav_ch1': 'd4 d5 c4',
    'slav_ch2': 'd4 d5 c4 c6 Nf3 Nf6 Nc3 dxc4 a4',
    'slav_ch3': 'd4 d5 c4 c6 cxd5',
    'nimzo_ch1': 'd4 Nf6 c4 e6 Nc3',
    'nimzo_ch2': 'd4 Nf6 c4 e6 Nc3 Bb4 e3 O-O a3',
    'nimzo_ch3': 'd4 Nf6 c4 e6 Nc3 Bb4 Qc2',
}

def start_board(key):
    b=chess.Board()
    for san in STARTS[key].split():
        b.push_san(san)
    return b
