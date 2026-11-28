#!/usr/bin/env python3
"""Check every packaged source file and write a reproducible SHA-256 inventory."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET
from project_tools import ROOT, source_files

inventory = ROOT / "docs/results/source-inventory.json"
rows = []
errors = []
for path in sorted(source_files(ROOT)):
    if path == inventory:
        continue  # An inventory cannot include its own hash.
    relative = path.relative_to(ROOT).as_posix()
    data = path.read_bytes()
    checks = ["readable", "sha256"]
    try:
        if path.suffix in {".png", ".jpg"}:
            signature = b"\x89PNG\r\n\x1a\n" if path.suffix == ".png" else b"\xff\xd8\xff"
            assert data.startswith(signature), "image signature does not match extension"
            checks.append("image-signature")
        else:
            text = data.decode("utf8")
            checks.append("utf8")
            if path.suffix == ".json":
                json.loads(text)
                checks.append("json-parse")
            elif path.suffix == ".xml":
                ET.fromstring(text)
                checks.append("xml-parse")
            elif path.suffix == ".sh":
                subprocess.run(["bash", "-n", str(path)], check=True, capture_output=True)
                checks.append("shell-syntax")
            elif path.suffix in {".js", ".mjs"}:
                subprocess.run(["node", "--check", str(path)], check=True, capture_output=True)
                checks.append("javascript-syntax")
            elif path.suffix == ".py":
                compile(text, relative, "exec")
                checks.append("python-syntax")
            elif path.suffix == ".md":
                for link in re.findall(r"\]\(([^)]+)\)", text):
                    link = link.split("#")[0].strip("<>")
                    if not link or re.match(r"[a-zA-Z]+:", link):
                        continue
                    target = (path.parent / link).resolve()
                    if target == ROOT / ".local/access.txt":
                        continue  # Generated during first startup, never distributed.
                    assert target.exists(), f"broken local link: {link}"
                checks.append("local-links")
    except Exception as error:
        errors.append(f"{relative}: {error}")
    rows.append({"path":relative, "bytes":len(data), "sha256":hashlib.sha256(data).hexdigest(), "checks":checks})
if errors:
    raise SystemExit("\n".join(errors))
inventory.parent.mkdir(parents=True, exist_ok=True)
inventory.write_text(json.dumps({"scope":"Every distributed file except this inventory. Syntax/integrity checks are not a claim of complete runtime coverage.", "files":rows}, indent=2) + "\n")
print(f"PASS: {len(rows)} distributed files checked; inventory: {inventory.relative_to(ROOT)}")
