# Compatibility entry point. Always audit the actual packaged content.
if __name__ == "__main__":
    import subprocess, sys
    from pathlib import Path
    raise SystemExit(subprocess.call([sys.executable, str(Path(__file__).resolve().parents[1]/"verify_academy.py"), "--packaged"]))
