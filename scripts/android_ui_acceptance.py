"""Run both independent UI journeys; propagate real subprocess return codes."""
import subprocess
import sys
from pathlib import Path

def main():
    directory = Path(__file__).resolve().parent
    results = {}
    for script in ("android_compact_smoke.py", "android_ui_smoke.py"):
        result = subprocess.run([sys.executable, str(directory / script)], check=False)
        results[script] = result.returncode
        print(f"ANDROID_ACCEPTANCE_RESULT {script}={result.returncode}", flush=True)
    return 0 if all(code == 0 for code in results.values()) else 1

if __name__ == "__main__":
    sys.exit(main())
