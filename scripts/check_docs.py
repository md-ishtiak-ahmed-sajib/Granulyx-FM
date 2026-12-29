"""Check repository Markdown links, anchors and the feature acceptance index."""
import re
from pathlib import Path
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
DOCUMENTS = [ROOT / name for name in ('README.md','CHANGELOG.md','AGENTS.md','TASKS.md','ml/README.md')] + sorted((ROOT/'docs').rglob('*.md'))


def anchors(path):
    text = path.read_text(encoding='utf-8')
    result = set(re.findall(r'<a\s+id="([^"]+)"',text))
    counts = {}
    for heading in re.findall(r'^#{1,6}\s+(.+)$',text,re.M):
        slug = re.sub(r'[^\w\- ]','',heading.lower().strip()).replace(' ','-')
        index=counts.get(slug,0); counts[slug]=index+1
        result.add(slug if index==0 else f'{slug}-{index}')
    return result


def main():
    failures=[]; links=0
    for path in DOCUMENTS:
        text=path.read_text(encoding='utf-8')
        for target in re.findall(r'\]\(([^)]+)\)',text):
            target=target.strip().strip('<>')
            parsed=urlsplit(target)
            if parsed.scheme: continue
            linked=(path.parent/unquote(parsed.path)).resolve() if parsed.path else path
            links+=1
            if not linked.is_relative_to(ROOT) or not linked.is_file(): failures.append(f'{path.relative_to(ROOT)}: missing {target}')
            elif parsed.fragment and linked.suffix=='.md' and unquote(parsed.fragment) not in anchors(linked): failures.append(f'{path.relative_to(ROOT)}: missing anchor {target}')
    expected={'camera':'CAM','calibration':'CAL','image-analysis':'PIPE','particle-segmentation':'SEG','gradation':'GRAD','fm-calculation':'FM','results':'RES','history':'HIST','export':'EXP','settings':'SET','help-and-tour':'HELP','laboratory-comparison':'LAB','draft-recovery':'DRAFT','sample-manager':'SAMPLE','capture-checklist':'LIVE','particle-inspector':'PART','repeatability':'REPEAT','backup-restore':'BACKUP','tray-verification':'TRAY','projects-notes':'PROJ','reanalysis':'REAN','storage-cleaner':'CLEAN','quick-photo':'QUICK'}
    sections=['Purpose and user flow','Inputs and outputs','Interfaces and ownership','Failure states','Persistence impact','Validation','Current and future status']
    for name,prefix in expected.items():
        path=ROOT/f'docs/features/{name}.md'; text=path.read_text(encoding='utf-8')
        for section in sections:
            if f'## {section}' not in text: failures.append(f'{name}: missing {section}')
        for index in range(1,5):
            if f'- {prefix}-{index}:' not in text: failures.append(f'{name}: missing {prefix}-{index}')
    matrix=(ROOT/'docs/screen-tour-verification.md').read_text(encoding='utf-8')
    contextual=re.findall(r'^\| (CT-\d{2}) \|',matrix,re.M)
    if len(contextual)!=11 or set(contextual)!={f'CT-{index:02}' for index in range(1,12)}:
        failures.append('Contextual-tour matrix must contain CT-01 through CT-11 once each.')
    print(f'Checked {len(DOCUMENTS)} documents, {links} local links, {len(expected)*4} feature acceptance IDs and {len(contextual)} contextual checks.')
    if failures: raise SystemExit('\n'.join(failures))
    print('Documentation links and feature structure pass.')


if __name__=='__main__': main()
