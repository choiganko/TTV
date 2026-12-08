"""Download release assets, verify SHA-256, and restore GGUF files (stdlib only)."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import shutil
import urllib.request
import zipfile

def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(8 * 1024 * 1024), b''):
            h.update(chunk)
    return h.hexdigest()

def safe_name(name):
    p = PurePosixPath(name)
    if p.is_absolute() or '..' in p.parts or '\\' in name or ':' in name:
        raise ValueError(f'Unsafe archive member: {name}')
    return p

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--model', choices=['Q8_0', 'Q4_K_M', 'Q5_K_M', 'F16', 'legacy-lora'], default='Q8_0')
    parser.add_argument('--all', action='store_true', help='Download all four GGUF variants and historical adapter')
    parser.add_argument('--output', type=Path, default=Path.home() / 'ttv')
    parser.add_argument('--cache', type=Path, help='Release archive cache directory')
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    manifest = json.loads((root / 'models/manifest.json').read_text(encoding='utf-8'))
    selected = {a['model'] for a in manifest['assets']} if args.all else {args.model}
    output = args.output.expanduser().resolve()
    cache = (args.cache or output / '.downloads').expanduser().resolve()
    output.mkdir(parents=True, exist_ok=True)
    cache.mkdir(parents=True, exist_ok=True)
    for asset in manifest['assets']:
        if asset['model'] not in selected:
            continue
        archive = cache / asset['name']
        if not archive.exists() or digest(archive) != asset['sha256']:
            print('Downloading:', asset['name'], flush=True)
            temporary = archive.with_suffix(archive.suffix + '.download')
            with urllib.request.urlopen(asset['url'], timeout=120) as response, temporary.open('wb') as target:
                shutil.copyfileobj(response, target, length=1024 * 1024)
            if temporary.stat().st_size != asset['size'] or digest(temporary) != asset['sha256']:
                raise ValueError(f'Download checksum mismatch: {asset["name"]}')
            temporary.replace(archive)
        with zipfile.ZipFile(archive) as z:
            for member in z.infolist():
                relative = safe_name(member.filename)
                target = output.joinpath(*relative.parts)
                if member.is_dir():
                    target.mkdir(parents=True, exist_ok=True)
                    continue
                target.parent.mkdir(parents=True, exist_ok=True)
                temporary = target.with_name(target.name + '.extracting')
                with z.open(member) as source, temporary.open('wb') as destination:
                    shutil.copyfileobj(source, destination, length=1024 * 1024)
                temporary.replace(target)
        print('Verified archive:', asset['name'], flush=True)
    for model in manifest['models']:
        if model['id'] not in selected:
            continue
        target = output / model['filename']
        if model.get('parts'):
            for part in model['parts']:
                part_path = output / part['filename']
                if part_path.stat().st_size != part['size'] or digest(part_path) != part['sha256']:
                    raise ValueError(f'Invalid part: {part["filename"]}')
            temporary = target.with_suffix(target.suffix + '.restoring')
            with temporary.open('wb') as destination:
                for part in model['parts']:
                    with (output / part['filename']).open('rb') as source:
                        shutil.copyfileobj(source, destination, length=1024 * 1024)
            temporary.replace(target)
        if target.stat().st_size != model['size'] or digest(target) != model['sha256']:
            raise ValueError(f'Model checksum mismatch: {model["filename"]}')
        print('Model ready:', target, flush=True)

if __name__ == '__main__':
    main()
