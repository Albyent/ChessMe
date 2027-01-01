"""Fast, standard-library-only packaging check. The slow verifier issues the receipt."""
import hashlib, json
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
SCRIPTS=ROOT/'scripts'
DATA=SCRIPTS/'data'
ASSETS=ROOT/'core/database/src/main/assets/databases'
DB=ASSETS/'chessme_content.db'
RECEIPT=DATA/'verified.json'
def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
def sources():
    paths=[*SCRIPTS.glob('academy_v2/*.py'), *SCRIPTS.glob('*.py'),
           *DATA.glob('**/*.tsv'),*DATA.glob('*.csv'),*DATA.glob('*.json'),*DATA.glob('*.gz')]
    return {str(p.relative_to(ROOT)):digest(p) for p in sorted(paths) if p!=RECEIPT}
def check():
    receipt=json.loads(RECEIPT.read_text())
    actual=sources()
    wanted=receipt['sources']
    changed=[name for name in set(wanted)|set(actual) if wanted.get(name)!=actual.get(name)]
    if changed or digest(DB)!=receipt['database'] or (ASSETS/"edition.txt").read_text().strip()!=receipt['database']:
        raise SystemExit("Unverified content or changed inputs. Run python scripts/verify_academy.py --publish. "+str(changed))
    print("Verified ChessMe edition",receipt['database'][:16],receipt['counts'])
if __name__=='__main__':check()
