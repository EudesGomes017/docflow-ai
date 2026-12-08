"""Validate project Markdown structure, local references, the index and ADR metadata."""

import re
from datetime import date
from pathlib import Path
from urllib.parse import unquote, urlsplit


ROOT = Path(__file__).resolve().parents[2]
DOCS = ROOT / "docs"
INDEX = DOCS / "README.md"
SKILL = ROOT / ".agents/skills/technical-documentation"
LINK = re.compile(r"\[[^\]\n]*\]\(([^)\n]+)\)")
FENCE = re.compile(r"^\s*(`{3,}|~{3,})(.*)$")
ADR_STATUS = {"Proposed", "Accepted", "Deprecated", "Superseded"}
ADR_SECTIONS = {"Contexto", "Decisão", "Alternativas", "Consequências", "Referências"}


def validate_markdown(path):
    fence = None
    references = set()
    errors = []
    lines = path.read_text(encoding="utf-8-sig").splitlines()
    for number, line in enumerate(lines, start=1):
        match = FENCE.match(line)
        if match:
            marker, info = match.groups()
            if fence is None:
                fence = marker
            elif marker.startswith(fence) and not info.strip():
                fence = None
            continue
        if fence is not None:
            continue
        for link in LINK.findall(line):
            uri = urlsplit(link.strip().strip("<>"))
            if uri.scheme or uri.netloc or not uri.path:
                continue
            target = (path.parent / unquote(uri.path)).resolve()
            if not target.is_relative_to(ROOT) or not target.exists():
                errors.append(f"{path.relative_to(ROOT)}:{number}: referência inválida {uri.path}")
            references.add(target)
    if fence is not None:
        errors.append(f"{path.relative_to(ROOT)}: bloco de código sem fechamento")
    return lines, references, errors


def validate_adr(path, lines):
    issues = []
    match = re.fullmatch(r"(\d{4})-[a-z0-9]+(?:-[a-z0-9]+)*", path.stem)
    if not match or not lines or not lines[0].startswith(f"# ADR {match[1]} — "):
        issues.append("identificador e título devem corresponder ao nome do arquivo")
    status = next((line.removeprefix("- Status: ") for line in lines if line.startswith("- Status: ")), "")
    if status not in ADR_STATUS:
        issues.append("status inválido")
    try:
        date.fromisoformat(next(line.removeprefix("- Data: ") for line in lines if line.startswith("- Data: ")))
    except (StopIteration, ValueError):
        issues.append("data ausente ou inválida")
    missing = ADR_SECTIONS - {line[3:] for line in lines if line.startswith("## ")}
    if missing:
        issues.append(f"seções ausentes {', '.join(sorted(missing))}")
    return [f"{path.relative_to(ROOT)}: {issue}" for issue in issues]


def main():
    if not INDEX.is_file():
        raise SystemExit("docs/README.md ausente")
    paths = sorted(set(DOCS.rglob("*.md")) | set(SKILL.rglob("*.md")) | {ROOT / "README.md", ROOT / "AGENTS.md"})
    errors = []
    index_links = set()
    for path in paths:
        lines, links, problems = validate_markdown(path)
        errors.extend(problems)
        if path == INDEX:
            index_links = links
        elif path.parent == DOCS / "adr":
            errors.extend(validate_adr(path, lines))
    for path in DOCS.rglob("*.md"):
        if path != INDEX and path not in index_links:
            errors.append(f"{path.relative_to(ROOT)}: falta referência no índice")
    if errors:
        raise SystemExit("\n".join(errors))
    print(f"Documentação validada: {len(paths)} arquivos Markdown")


if __name__ == "__main__":
    main()
