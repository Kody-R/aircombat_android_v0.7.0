"""Validate all manifest-listed transfer kit files and runtime data projections."""
import hashlib
import json
from pathlib import Path
root = Path(__file__).resolve().parents[1]
kit = root / 'reference' / 'transfer-kit'
manifest = json.loads((kit / 'MANIFEST.json').read_text())
for name, expected in manifest['files'].items():
    data = (kit / name).read_bytes()
    assert hashlib.sha256(data).hexdigest() == expected['sha256'], name
    assert len(data) == expected['bytes'], name
for path in (kit / 'data' / 'portable').glob('*.json'):
    assert path.read_bytes() == (root / 'app/src/main/assets/data' / path.name).read_bytes(), path.name
print(f"PASS: {len(manifest['files'])} manifest hashes and runtime projections")
