"""Independent, private analysis of PilotBook v1/v2. No model fitting or lab approval."""
import argparse
import csv
import json
import math
from collections import defaultdict
from itertools import accumulate
from pathlib import Path
from statistics import mean, stdev

BINS = [19000, 12500, 9500, 4750]
METHODS = ('CONTROLLED_TRAY', 'QUICK_REFERENCE')


def check(condition, message):
    if not condition:
        raise ValueError(message)


def number(x):
    return type(x) in (int, float) and math.isfinite(x) and x >= 0


def shares(values):
    check(values and all(map(number, values)), 'Invalid measurement')
    total = sum(values)
    check(math.isfinite(total) and total > 0, 'Invalid total')
    return [v / total for v in values]


def composite(expected, batches):
    """Research-only partition check. Input rows contain absolute coarse bin kg."""
    check(expected and len(set(expected)) == len(expected), 'Bad batch inventory')
    check(len(batches) == len(expected) and {b[0] for b in batches} == set(expected),
          'Missing or duplicate batch')
    for _, masses in batches:
        check(len(masses) == len(BINS), 'Incomplete batch')
        shares(masses)
    return shares([sum(row[i] for _, row in batches) for i in range(len(BINS))])


def validate_corrections(book):
    """Walk the per-specimen audit trail backwards without counting archived rows."""
    history = defaultdict(list)
    for a in book['attempts']:
        history[a['sample']].append(a)
    seen = {item['id'] for item in book['attempts'] + book['sheets']}
    immutable = ('id', 'timestamp', 'sample', 'protocol', 'repeat', 'reason',
                 'setupSeconds', 'processingSeconds')
    for change in reversed(book.get('corrections', [])):
        old, new = change['before'], change['after']
        index, count = change['position'], change['priorCount']
        check(change['id'] and change['id'] not in seen and change['timestamp'] > 0
              and change['reason'].strip() and old['reportId'] and type(index) is int
              and type(count) is int and 0 <= index < count, 'Invalid correction')
        seen.add(change['id'])
        rows = history[old['sample']]
        if new is None:
            check(index <= len(rows) and old['id'] not in seen, 'Invalid reopened link')
            seen.add(old['id'])
            rows.insert(index, old)
        else:
            check(index < len(rows) and rows[index] == new and new['reportId']
                  and old['reportId'] != new['reportId']
                  and all(old.get(k) == new.get(k) for k in immutable), 'Broken replacement chain')
            rows[index] = old
        check(count <= len(rows), 'Incomplete prior history')


def summarize(book):
    check(book['version'] in (1, 2) and (book['version'] == 2 or not book.get('corrections')), 'Unsupported pilot version')
    validate_corrections(book)
    sheets, seen, groups = {}, set(), defaultdict(list)
    for s in book['sheets']:
        check(s['sampleConfirmed'] is True and s['sample'] and s['aperturesUm'] == BINS
              and s['unit'] in ('g', 'kg') and number(s['start']) and s['start'] > 0
              and len(s['retained']) == 5 and s['id'] not in seen, 'Invalid worksheet')
        shares(s['retained'])
        sheets[s['sample']] = s
        seen.add(s['id'])
    closed, sources = set(), set()
    for a in book['attempts']:
        key = a['sample'], a['protocol']
        slot = key + (a['repeat'],)
        check(key[0] and key[1] in METHODS and a['repeat'] in (1, 2, 3)
              and slot not in closed and a['id'] not in seen, 'Invalid attempt or closed repeat')
        seen.add(a['id'])
        if a.get('reportId'):
            for name in ('reportId', 'captureId', 'hash'):
                identity = (name, a[name])
                check(a[name] and identity not in sources, 'Duplicate source')
                sources.add(identity)
            closed.add(slot)
            if a.get('fractions') is not None:
                f = a['fractions']
                check(a['cohort'] and not a.get('blocked') and len(f) == 4
                      and all(map(number, f)) and abs(sum(f)-1) < 1e-7, 'Invalid coarse shares')
            else:
                check(a.get('blocked'), 'Missing eligibility reason')
        else:
            check(a['reason'].strip() and a.get('fractions') is None, 'Invalid rejection')
        groups[key].append(a)

    results = []
    for (sample, method), attempts in groups.items():
        first = {}
        for a in attempts:
            first.setdefault(a['repeat'], bool(a.get('reportId')))
        usable = [a for a in attempts if a.get('fractions') is not None]
        rows = [a['fractions'] for a in usable]
        cohorts = {a['cohort'] for a in usable}
        sheet = sheets.get(sample)
        result = dict(sample=sample, method=method, attempts=len(attempts), started=len(first),
                      first_accepted=sum(first.values()), eligible=len(rows),
                      revision=sheet['id'] if sheet else None, mae_pp=None, sd_pp=None)
        if len(cohorts) == 1:
            result['cohort'] = usable[0]['cohort']
            if len(rows) > 1:
                result['sd_pp'] = [stdev(col)*100 for col in zip(*rows)]
                result['range_pp'] = [100*(max(col)-min(col)) for col in zip(*rows)]
            if sheet and sum(sheet['retained'][:-1]) > 0:
                lab = shares(sheet['retained'][:-1])
                errors = [[100*(x-y) for x,y in zip(row,lab)] for row in rows]
                result.update(mae_pp=mean(abs(v) for row in errors for v in row),
                              cumulative_mae_pp=mean(abs(v) for row in errors for v in accumulate(row)),
                              bias_pp=list(map(mean, zip(*errors))), lab=lab,
                              image=list(map(mean, zip(*rows))))
        results.append(result)
    by_method = {m: {r['sample']: r for r in results if r['method'] == m and r['mae_pp'] is not None}
                 for m in METHODS}
    paired = set.intersection(*(set(d) for d in by_method.values()))
    def pooled(records):
        if len({r['cohort'] for r in records}) != 1:
            return None
        return mean(r['mae_pp'] for r in records)
    return dict(correction_count=len(book.get('corrections', [])), scope='Practice only. Visible coarse. No balance verdict or FM.',
                rows=results, paired_n=len(paired),
                methods={m: dict(n=len(d), mae_pp=pooled(list(d.values())),
                                 paired_mae_pp=pooled([d[s] for s in paired])) for m,d in by_method.items()})


def particle_diagnostics(records):
    """One specimen. M0/M1 diagnostic only. M3 uses an explicit experimental elongation proxy."""
    check(len({r['sample'] for r in records}) == 1 and len({r['particle'] for r in records}) == len(records),
          'Use unique particles from one specimen')
    weights = defaultdict(list)
    for r in records:
        area, minor, major, mass = (float(r[k]) for k in ('area_mm2','minor_mm','major_mm','mass_g'))
        check(all(number(v) and v > 0 for v in (area,minor,major,mass)) and minor <= major,
              'Invalid geometry or mass')
        check(r['calibration_verified'] == 'yes' and r['sample'] and r['particle'], 'Check calibration and identity')
        for model, value in [('measured',mass), ('count',1), ('area',area),
                             ('geometric',area*minor), ('shape_proxy',area*minor*minor/major)]:
            weights[model].append(value)
    reference = shares(weights.pop('measured'))
    return {key: mean(100*abs(a-b) for a,b in zip(shares(values), reference))
            for key,values in weights.items()}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('book', type=Path)
    parser.add_argument('--out', type=Path, required=True)
    parser.add_argument('--particles', type=Path)
    parser.add_argument('--plot', action='store_true')
    args = parser.parse_args()
    result = summarize(json.loads(args.book.read_text(encoding='utf-8-sig')))
    if args.particles:
        with args.particles.open(encoding='utf-8-sig', newline='') as f:
            result['particle_share_mae_pp'] = particle_diagnostics(list(csv.DictReader(f)))
    args.out.mkdir(parents=True, exist_ok=False)
    (args.out/'summary.json').write_text(json.dumps(result, indent=2, allow_nan=False), encoding='utf-8')
    if args.plot:
        import matplotlib
        matplotlib.use('Agg')
        import matplotlib.pyplot as plt
        for i,r in enumerate(result['rows']):
            if r['mae_pp'] is None:
                continue
            fig, ax = plt.subplots()
            for name, style in [('lab','o-'),('image','s--')]:
                ax.semilogx([b/1000 for b in BINS], [100*(1-v) for v in accumulate(r[name])], style,label=name)
            ax.set(ylim=(-1,101), xlabel='Aperture (mm)', ylabel='Passing (% of common coarse mass)',
                   title=f"Practice row {i+1} — {r['method']}")
            ax.legend()
            fig.savefig(args.out/f'row-{i+1}.png')
            plt.close(fig)


if __name__ == '__main__':
    main()
