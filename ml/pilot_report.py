"""Create a local, de-identified practice summary from a trusted Android pilot export."""
import argparse
import hashlib
import json
from pathlib import Path
from statistics import mean
from pilot import METHODS, BINS, check, number, summarize


def fmt(v):
    return '—' if v is None else f'{v:.3f}'


def render(book):
    result = summarize(book)
    lines = ['# Practice analysis · visible coarse fraction', '',
             'Unvalidated practice data. No laboratory balance decision or FM. '
             'Signed bias is image minus reference. Errors are in percentage points (pp).',
             '', f"Corrections retained in the private source: {result['correction_count']}. "
             'Only current links contribute. Missing observations are shown as —.',
             '', '## Capture and comparison coverage', '',
             '| Method | Started | First accepted | Saved | Eligible photos | Comparable specimens | MAE (pp) | Paired MAE (pp) |',
             '| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |']
    labels = dict(zip(METHODS, ['Controlled tray', 'Quick photo']))
    for method in METHODS:
        rows = [r for r in result['rows'] if r['method'] == method]
        summary = result['methods'][method]
        counts = [sum(r[key] for r in rows) for key in ('started','first_accepted')]
        counts.append(sum(bool(a.get('reportId')) for a in book['attempts'] if a['protocol'] == method))
        counts.extend([sum(r['eligible'] for r in rows), summary['n']])
        lines.append('| ' + ' | '.join([labels[method], *map(str, counts), fmt(summary['mae_pp']),
                                         fmt(summary['paired_mae_pp'])]) + ' |')
    lines.extend(['', f"Paired specimens: {result['paired_n']}. Started counts unique logged repeat slots. "
                  'Unlogged attempts cannot be inferred. Pooled errors are withheld for mixed cohorts.',
                  '', '## Per-specimen results', '',
                  '| Code | Method | Retained MAE | Cumulative MAE | Bias by sieve | Repeat SD by sieve |',
                  '| --- | --- | ---: | ---: | --- | --- |'])
    codes = {}
    for r in result['rows']:
        code = codes.setdefault(r['sample'], len(codes)+1)
        def series(key):
            return ', '.join(map(fmt, r.get(key) or [])) or '—'
        lines.append(f"| S{code:02d} | {labels[r['method']]} | {fmt(r['mae_pp'])} | "
                     f"{fmt(r['cumulative_mae_pp'])} | {series('bias_pp')} | {series('sd_pp')} |")
    lines.extend(['', 'Sieve order in mm: ' + ', '.join(str(b/1000) for b in BINS) + '. '
                  'Latest practice revision per specimen. Pan is excluded from both comparison denominators. '
                  'Repeated photographs are averaged within each specimen before pooling. '
                  'Codes are local to this report. Review before sharing.'])
    for method in METHODS:
        attempts = [a for a in book['attempts'] if a['protocol'] == method]
        for key in ('setupSeconds','processingSeconds'):
            times = [a[key] for a in attempts if a.get(key) is not None]
            check(all(map(number,times)), 'Invalid timing')
            if times:
                lines.append(f"\n{labels[method]} · {key} · mean {mean(times):.2f} s across {len(times)} logged attempts.")
    return '\n'.join(lines)+'\n'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('book', type=Path)
    parser.add_argument('--out', type=Path, required=True)
    args = parser.parse_args()
    raw = args.book.read_bytes()
    text = render(json.loads(raw.decode('utf-8-sig')))
    args.out.parent.mkdir(parents=True,exist_ok=True)
    with args.out.open('x',encoding='utf8') as f:
        f.write(text)
    print('Private input SHA-256', hashlib.sha256(raw).hexdigest())


if __name__ == '__main__':
    main()
