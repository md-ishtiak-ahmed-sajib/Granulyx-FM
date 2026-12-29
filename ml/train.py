"""Audited coarse-specimen calibration. No data are manufactured or silently imputed."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import sys
from collections import Counter
import numpy as np
from scipy.optimize import nnls

ROOT = Path(__file__).resolve().parents[1]
sys.path.append(str(ROOT / '.tools/python-packages'))


def load_json(path):
    with open(path, encoding='utf-8') as stream:
        return json.load(stream)


def rows(path):
    with open(path, encoding='utf-8-sig', newline='') as stream:
        return list(csv.DictReader(stream))


def relative_file(root, value):
    path = (root / value).resolve()
    if not path.is_relative_to(root.resolve()) or not path.is_file():
        raise ValueError(f'Missing or unsafe dataset path: {value}')
    return path


def feature_names(apertures):
    return [f'{group}:{key}' for group in ('count', 'area', 'volume') for key in [*apertures, 'pan']] + ['meanAspectRatio', 'meanSolidity']


def features(report):
    d = report['diagnostics']; particles = report['particles']
    if not particles:
        raise ValueError('No particle features')
    return [*d['countFractions'], *d['areaFractions'], *d['volumeFractions'], np.mean([p['aspectRatio'] for p in particles]), np.mean([p['solidity'] for p in particles])]


def audit(directory):
    directory = Path(directory).resolve()
    metadata = load_json(directory / 'dataset.json')
    apertures = metadata['sieveAperturesUm']
    if apertures != sorted(set(apertures), reverse=True) or not apertures or any(not isinstance(a, int) or a <= 0 for a in apertures):
        raise ValueError('Sieve apertures must be unique descending integer micrometres')
    if not metadata['version'] or metadata['coverage'] != 'VISIBLE_COARSE_ONLY':
        raise ValueError('Only explicitly matched photographed coarse specimens are supported')
    if metadata.get('capture_protocol', 'CONTROLLED_TRAY') not in ('CONTROLLED_TRAY', 'QUICK_REFERENCE'):
        raise ValueError('Unknown capture protocol')
    keys = [str(x) for x in apertures] + ['pan']
    masses = {}
    for row in rows(directory / 'sieves.csv'):
        sample = row['sample_id']; key = row['aperture_um']; unit = row['unit']
        if not sample or key not in keys or unit not in ('g', 'kg'):
            raise ValueError('Unknown sample/sieve/unit; expected explicit g or kg including pan')
        mass = float(row['mass']) / (1000 if unit == 'g' else 1)
        if not np.isfinite(mass) or mass < 0 or key in masses.setdefault(sample, {}):
            raise ValueError('Invalid or duplicate retained mass')
        masses[sample][key] = mass
    for sample, bins in masses.items():
        if set(bins) != set(keys) or sum(bins.values()) <= 0:
            raise ValueError(f'Incomplete mass fractions for {sample}; zero must be explicit')
    captures = rows(directory / 'captures.csv')
    if not captures:
        raise ValueError('No paired captures')
    hashes = {}; ids = set(); x = []; y = []; audit_rows = []
    referenced = [directory / name for name in ('dataset.json', 'sieves.csv', 'captures.csv')]
    for capture in captures:
        sample = capture['sample_id']; capture_id = capture['capture_id']
        if sample not in masses or not capture_id or capture_id in ids:
            raise ValueError('Capture identity is duplicated or lacks laboratory data')
        ids.add(capture_id)
        image = relative_file(directory, capture['image_path']); report_path = relative_file(directory, capture['report_path'])
        digest = hashlib.sha256(image.read_bytes()).hexdigest()
        if digest in hashes:
            raise ValueError('Duplicate photograph; keep a single capture identity per source image')
        hashes[digest] = sample
        report = load_json(report_path)
        if report.get('capture', {}).get('sourceSha256') != digest:
            raise ValueError('Original image hash does not match the saved report; re-export the paired bundle')
        configuration = report['distribution']['configuration']
        provenance = report.get('provenance')
        if report.get('schemaVersion') in (3, 4) and provenance:
            identities_match = provenance.get('sampleUuid') == sample and provenance.get('captureId') == capture_id and report['id'] == capture.get('analysis_id')
        else:
            identities_match = report.get('schemaVersion') in (2, 3) and not provenance and report['sampleId'] == sample and report['id'] == capture_id
        if not identities_match:
            raise ValueError('Report and dataset identities do not match')
        if [s['apertureUm'] for s in configuration['sieves']] != apertures or report['distribution']['coverage'] != metadata['coverage']:
            raise ValueError('Sieve or coverage mismatch')
        protocol = report['calibration']['profile'].get('protocol', 'CONTROLLED_TRAY')
        if protocol != metadata.get('capture_protocol', 'CONTROLLED_TRAY'):
            raise ValueError('Capture protocol mismatch; train a separate compatible artifact')
        if protocol == 'QUICK_REFERENCE':
            error = report['calibration'].get('referenceDimensionError')
            if report.get('schemaVersion') != 4 or not report.get('flatSurfaceConfirmed') or report['calibration'].get('sampleRegion') is None or error is None or not np.isfinite(error) or not 0 <= error <= .02:
                raise ValueError('Quick report lacks verified protocol evidence')
            calibration = report['calibration']; profile = calibration['profile']; region = calibration['sampleRegion']
            corners = calibration.get('observations', [])
            if (profile.get('id') != 'quick-two-marker-v1' or profile.get('version') != 1 or profile.get('markerSizeMm') != 30
                    or calibration.get('heldOutErrorPx') is not None or sorted(m.get('id', -1) for m in corners) != [10, 11]
                    or any(len(m.get('corners', [])) != 4 or any(not np.isfinite(p.get(axis, float('nan'))) for p in m['corners'] for axis in ('x', 'y')) for m in corners)
                    or not np.isfinite(calibration.get('perspectiveRatio', float('nan'))) or not 1 <= calibration['perspectiveRatio'] <= 1.4
                    or calibration.get('pixelsPerMm', 0) < 8
                    or any(not np.isfinite(region.get(key, float('nan'))) for key in ('left', 'top', 'right', 'bottom', 'sourceWidth', 'sourceHeight'))
                    or not 0 <= region['left'] < region['right'] <= region['sourceWidth'] or not 0 <= region['top'] < region['bottom'] <= region['sourceHeight']):
                raise ValueError('Quick report lacks verified protocol evidence')

        if not report['calibration']['profile']['printScaleVerified'] or report['calibration']['nativePixelsPerMm'] < 8:
            raise ValueError('Capture has no verified scale/resolution')
        if report['exclusions']:
            raise ValueError('Training pairs must explain/exclude no particles; reprepare the complete coarse specimen')
        vector = features(report)
        if len(vector) != len(feature_names(apertures)) or not np.isfinite(vector).all() or min(vector) < 0:
            raise ValueError('Incompatible or non-finite features')
        for group in ('countFractions', 'areaFractions', 'volumeFractions'):
            fractions = report['diagnostics'][group]
            if len(fractions) != len(keys) or not np.isclose(sum(fractions), 1):
                raise ValueError('Invalid diagnostic distribution')
        target = np.array([masses[sample][key] for key in keys])
        x.append(vector); y.append(target / target.sum())
        audit_rows.append({**capture, 'image_sha256': digest, 'held_out_error_px': report['calibration']['heldOutErrorPx']})
        referenced.extend([image, report_path])
    if set(masses) != {r['sample_id'] for r in captures}:
        raise ValueError('Laboratory samples without paired captures')
    digest = hashlib.sha256()
    for path in sorted(set(referenced)):
        digest.update(str(path.relative_to(directory)).replace('\\', '/').encode())
        digest.update(hashlib.sha256(path.read_bytes()).digest())
    return metadata, audit_rows, np.array(x), np.array(y), digest.hexdigest()


def split_samples(sample_ids, seed=2026):
    samples = sorted(set(sample_ids))
    if len(samples) < 7:
        raise ValueError('At least seven physical samples are needed for nonempty 70/15/15 partitions; this is not a statistical adequacy claim')
    samples = list(np.random.default_rng(seed).permutation(samples))
    n = len(samples); train_count = int(n*.70); validation_count = max(1, int(n*.15))
    return {'train': samples[:train_count], 'validation': samples[train_count:train_count+validation_count], 'test': samples[train_count+validation_count:]}


def weights(samples):
    counts = Counter(samples)
    return np.array([1 / counts[s] for s in samples])


def fit(x, y, alpha, sample_ids):
    # Nonnegative RMS scaling preserves feature semantics; fitted on train only.
    w = weights(sample_ids)
    scales = np.sqrt(np.average(x*x, axis=0, weights=w)); scales[scales == 0] = 1
    design = np.column_stack([x / scales, np.ones(len(x))])
    penalty = np.eye(design.shape[1]) * np.sqrt(alpha); penalty[-1, -1] = 0
    augmented = np.vstack([design*np.sqrt(w[:, None]), penalty])
    coefficients = []
    for target in y.T:
        coefficients.append(nnls(augmented, np.concatenate([target*np.sqrt(w), np.zeros(design.shape[1])]), maxiter=10000)[0])
    coefficients = np.array(coefficients)
    return scales, coefficients[:, :-1], coefficients[:, -1]


def predict(x, scales, coefficients, intercepts):
    raw = np.asarray(x) / scales @ np.asarray(coefficients).T + intercepts
    if not np.isfinite(raw).all() or (raw < 0).any() or (raw.sum(axis=1) <= 0).any():
        raise ValueError('Invalid model output')
    return raw / raw.sum(axis=1, keepdims=True)


def metrics(prediction, target, sample_ids):
    w = weights(sample_ids)
    absolute = np.abs(prediction-target) * 100
    cumulative = np.abs(np.cumsum(prediction, axis=1)-np.cumsum(target, axis=1)) * 100
    return {'binMaePercentagePoints': float(np.average(absolute.mean(axis=1), weights=w)),
            'cumulativeMaePercentagePoints': float(np.average(cumulative.mean(axis=1), weights=w)),
            'maxBinErrorPercentagePoints': float(absolute.max())}


def train(directory, output, seed=2026):
    metadata, records, x, y, digest = audit(directory)
    output = Path(output); output.mkdir(parents=True, exist_ok=True)
    samples = [r['sample_id'] for r in records]
    partition_file = output / 'partitions.json'
    partition = split_samples(samples, seed)
    frozen = {'datasetHash': digest, 'seed': seed, **partition}
    if partition_file.exists() and load_json(partition_file) != frozen:
        raise ValueError('Frozen partitions differ; use a new versioned output directory')
    partition_file.write_text(json.dumps(frozen, indent=2), encoding='utf-8')
    masks = {key: np.array([sample in values for sample in samples]) for key, values in partition.items()}
    subset_ids = lambda mask: [s for s, keep in zip(samples, mask) if keep]
    selected = None
    for alpha in (0, .001, .01, .1, 1, 10):
        model = fit(x[masks['train']], y[masks['train']], alpha, subset_ids(masks['train']))
        score = metrics(predict(x[masks['validation']], *model), y[masks['validation']], subset_ids(masks['validation']))['binMaePercentagePoints']
        if selected is None or score < selected[0]: selected = (score, alpha, model)
    _, alpha, model = selected
    prediction = predict(x, *model)
    evaluations = {key: metrics(prediction[mask], y[mask], subset_ids(mask)) for key, mask in masks.items()}
    baseline = x[:, 2*len(y[0]):3*len(y[0])]
    evaluations['testGeometricBaseline'] = metrics(baseline[masks['test']], y[masks['test']], subset_ids(masks['test']))
    # Descriptive test-group results are not source/device holdout experiments.
    groups = {}
    for field in ('source', 'device', 'lighting', 'operator'):
        groups[field] = {}
        for value in sorted({r.get(field, '') for r in records} - {''}):
            mask = masks['test'] & np.array([r.get(field) == value for r in records])
            if mask.any(): groups[field][value] = {'samples': len(set(subset_ids(mask))), **metrics(prediction[mask], y[mask], subset_ids(mask))}
    repeatability = {sample: float(prediction[np.array(samples) == sample].std(axis=0).mean()*100) for sample in set(samples) if samples.count(sample) > 1}
    scales, coefficients, intercepts = model
    artifact = {'schemaVersion': 1, 'captureProtocol': metadata.get('capture_protocol', 'CONTROLLED_TRAY'), 'modelName': 'nonnegative-ridge-sieve-fractions', 'modelVersion': metadata['version']+'-ridge1',
        'datasetVersion': metadata['version'], 'datasetHash': digest, 'validationStatus': 'evaluated', 'reviewedForDeployment': False,
        'featureSchema': feature_names(metadata['sieveAperturesUm']), 'scales': scales.tolist(), 'coefficients': coefficients.tolist(),
        'intercepts': intercepts.tolist(), 'sieveAperturesUm': metadata['sieveAperturesUm'], 'coverage': metadata['coverage'],
        'metrics': {f'{split}_{key}': value for split, result in evaluations.items() for key, value in result.items()},
        'trainingSampleIds': partition['train'], 'validationSampleIds': partition['validation'], 'testSampleIds': partition['test']}
    (output/'candidate.json').write_text(json.dumps(artifact, indent=2, allow_nan=False), encoding='utf-8')
    evaluation = {'selectedAlpha': alpha, 'metrics': evaluations, 'testGroups': groups, 'repeatabilityMeanBinSdPercentagePoints': repeatability,
        'maximumCalibrationErrorPx': max(float(r['held_out_error_px']) for r in records), 'fm': 'Unavailable: this coarse configuration has no FM series and incomplete coverage',
        'segmentationMetrics': 'Unavailable unless independently annotated masks are supplied', 'holdoutNote': 'Group breakdowns are descriptive. Dedicated source/device holdouts require additional partitions and sufficient data.',
        'researchStatus': 'Candidate only. No deployment approval or laboratory-equivalence claim.'}
    (output/'validation.json').write_text(json.dumps(evaluation, indent=2, allow_nan=False), encoding='utf-8')
    (output/'audit.json').write_text(json.dumps(records, indent=2), encoding='utf-8')
    (output/'parity.json').write_text(json.dumps({'features': x[masks['test']].tolist(), 'expected': prediction[masks['test']].tolist()}, indent=2), encoding='utf-8')
    import matplotlib
    matplotlib.use('Agg')
    from matplotlib import pyplot as plt
    fig, ax = plt.subplots(figsize=(8, 5))
    apertures = np.array(metadata['sieveAperturesUm'])/1000
    test_mask = masks['test']
    for values, label in ((prediction[test_mask], 'Image regression'), (y[test_mask], 'Physical sieve'), (baseline[test_mask], 'Geometric baseline')):
        passing = (1-np.cumsum(values, axis=1))[:, :-1]*100
        ax.plot(apertures, np.average(passing, axis=0, weights=weights(subset_ids(test_mask))), marker='o', label=label)
    ax.set(xscale='log', xlabel='Sieve aperture (mm)', ylabel='Mean cumulative passing (%)', ylim=(0,100), title='Held-out physical specimens: research comparison')
    ax.grid(True, alpha=.3); ax.legend(); fig.tight_layout(); fig.savefig(output/'gradation.png', dpi=180); plt.close(fig)
    return artifact


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--dataset-dir', required=True); parser.add_argument('--out', required=True); parser.add_argument('--seed', type=int, default=2026)
    args = parser.parse_args()
    train(args.dataset_dir, args.out, args.seed)
