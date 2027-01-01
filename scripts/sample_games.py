"""Rebuild a small public, reproducible sample. Never store players or games."""
import io, json, re, urllib.request, zstandard
from collections import defaultdict
from pathlib import Path

SOURCE = "https://database.lichess.org/standard/lichess_db_standard_rated_2025-11.pgn.zst"
TARGET = 250000
output = Path(__file__).parent/"data"/"opening_sample.json"
counts = defaultdict(lambda: [0,0,0])
# Movetext in these standard exports occupies one line, with inline eval/clock comments.
request = urllib.request.Request(SOURCE, headers={"Range":"bytes=0-134217727"})
with urllib.request.urlopen(request, timeout=75) as r, zstandard.ZstdDecompressor().stream_reader(r) as stream:
    for line in io.TextIOWrapper(stream):
        if not line.startswith("1. "): continue
        result = line.split()[-1]
        if result not in ("1-0","1/2-1/2","0-1"): continue
        index = ("1-0","1/2-1/2","0-1").index(result)
        moves = re.sub(r"\{[^}]*\}|\d+\.+|[!?]", "",line).split()[:-1][:20]
        if not moves: continue
        for ply in range(len(moves)+1):
            counts[" ".join(moves[:ply])][index]+=1
        if sum(counts[""]) % 25000 == 0: print(sum(counts[""]), flush=True)
        if sum(counts[""]) == TARGET: break
if sum(counts[""]) != TARGET: raise RuntimeError("Truncated input")
sample = {"source":SOURCE,"selection":"First 250,000 completed rated standard games with moves, November 2025. Exact move order, up to 20 plies. All speeds. Counts in W/D/B order. Minimum 100 games.", "lines":{k:v for k,v in counts.items() if sum(v)>=100}}
output.write_text(json.dumps(sample,indent=1,sort_keys=True)+"\n")
