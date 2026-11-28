#!/usr/bin/env python3
"""Clean reproducible output or create a source ZIP; Python 3 standard library only."""
import argparse
import os
from pathlib import Path
import shutil
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent.parent
GENERATED = (
    ".local/m2", ".local/npm", "terraform/.terraform",
    "frontend/reliability-dashboard/node_modules",
    "frontend/reliability-dashboard/dist",
    "backend/reliability-platform/target", "services/target",
    "services/user-service/target", "services/order-service/target",
    "services/payment-service/target",
)
SOURCE_ROOTS = (
    "README.md", ".env.example", ".gitignore", ".gitattributes", "docker-compose.yml", "docker-compose.audit.yml",
    ".github", "backend", "frontend", "services", "scripts",
    "docs", "monitoring", "kubernetes", "terraform",
)
SKIP_DIRS = {
    ".git", ".local", ".terraform", "node_modules", "target", "dist", "modernize",
    "__pycache__", ".pytest_cache", ".idea", ".vscode", ".codex", ".agents",
}


def excluded(path):
    name = path.name
    return (
        name in SKIP_DIRS
        or name in {".DS_Store", "secrets.local.yaml", "access.txt"}
        or (name.startswith(".env") and name != ".env.example")
        or ".tfstate" in name
        or (".tfvars" in name and not name.endswith(".example"))
        or name.endswith((".log", ".pem", ".key", ".pyc", ".zip", ".jar", ".class", ".sqlite", ".db"))
        or name.endswith(".tfplan")
    )


def files_under(path):
    """Do not follow symlinks, including directory symlinks."""
    if path.is_symlink():
        return
    if path.is_file():
        yield path
    elif path.is_dir():
        for parent, dirs, names in os.walk(path, followlinks=False):
            dirs[:] = sorted(d for d in dirs if not (Path(parent) / d).is_symlink())
            for name in sorted(names):
                file = Path(parent) / name
                if file.is_file() and not file.is_symlink():
                    yield file


def safe_target(root, relative):
    path = root / relative
    # Refuse even an in-project symlink ancestor: cleanup only owns literal paths.
    return not any(p.is_symlink() for p in (path, *path.parents) if p != root.parent)


def clean(root, apply=False):
    root = root.resolve()
    candidates = [root / rel for rel in GENERATED if safe_target(root, rel)]
    candidates = [p for p in candidates if p.exists()]
    for parent, dirs, names in os.walk(root, followlinks=False):
        dirs[:] = [d for d in dirs if d not in SKIP_DIRS and d != "releases"
                   and not (Path(parent) / d).is_symlink()]
        if ".DS_Store" in names:
            path = Path(parent) / ".DS_Store"
            if not path.is_symlink():
                candidates.append(path)
    total = 0
    for path in candidates:
        size = sum(p.stat().st_size for p in files_under(path))
        total += size
        print(f'{"Remove" if apply else "Would remove"}: {path.relative_to(root)} ({size / 1024**2:.1f} MiB)')
        if apply:
            if path.is_dir():
                shutil.rmtree(path)
            else:
                path.unlink()
    print(f'{"Removed" if apply else "Reclaimable"}: {total / 1024**2:.1f} MiB')
    return total


def source_files(root):
    for name in SOURCE_ROOTS:
        start = root / name
        if start.is_symlink():
            continue
        if start.is_file() and not excluded(start):
            yield start
        elif start.is_dir():
            for parent, dirs, names in os.walk(start, followlinks=False):
                dirs[:] = sorted(d for d in dirs if not excluded(Path(d))
                                 and not (Path(parent) / d).is_symlink())
                for name in sorted(names):
                    path = Path(parent) / name
                    if not excluded(path) and not path.is_symlink() and path.is_file():
                        yield path


def package(root):
    root = root.resolve()
    output_dir = root / "releases"
    if output_dir.is_symlink():
        raise ValueError("releases must not be a symlink")
    output_dir.mkdir(exist_ok=True)
    output = output_dir / "cloudproject-source.zip"
    # Atomic replacement avoids incomplete archives and never follows an old ZIP symlink.
    handle, temporary = tempfile.mkstemp(suffix=".zip", dir=output_dir)
    os.close(handle)
    try:
        with zipfile.ZipFile(temporary, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
            count = 0
            for path in source_files(root):
                archive.write(path, "cloudproject/" + path.relative_to(root).as_posix())
                count += 1
        os.replace(temporary, output)
    finally:
        if os.path.exists(temporary):
            os.unlink(temporary)
    print(f"Packaged {count} files: {output} ({output.stat().st_size / 1024:.1f} KiB)")
    return output


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    cleanup = commands.add_parser("clean", help="Preview removal of known caches/build output")
    cleanup.add_argument("--apply", action="store_true", help="Actually remove the listed output")
    commands.add_parser("package", help="Create releases/cloudproject-source.zip")
    args = parser.parse_args()
    if args.command == "clean":
        clean(ROOT, args.apply)
    else:
        package(ROOT)


if __name__ == "__main__":
    main()
