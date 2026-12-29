"""Summarize independent flat-gauge observations without establishing acceptance limits."""
import argparse
import csv
import math
import json
from pathlib import Path
from statistics import mean

POSITIONS = ('center', 'top_left', 'top_right', 'bottom_left', 'bottom_right')
AXES = ('horizontal', 'vertical')


def evaluate(rows):
    results = {}
    for row in rows:
        location = row['position'], row['axis']
        if location in results or location[0] not in POSITIONS or location[1] not in AXES:
            raise ValueError('Duplicate or unsupported position or axis')
        if row['calibration_verified'] != 'yes':
            raise ValueError('Independent check requires a calibrated image')
        known, measured = float(row['known_mm']), float(row['measured_mm'])
        if not all(math.isfinite(x) and x > 0 for x in (known, measured)):
            raise ValueError('Use positive finite lengths')
        error = measured - known
        percent = 100 * (error / known)
        if not math.isfinite(percent):
            raise ValueError('Invalid relative error')
        results[location] = dict(position=location[0], axis=location[1], error_mm=error,
                                 error_percent=percent)
    if len(results) != len(POSITIONS) * len(AXES):
        raise ValueError('Measure both axes at the center and four corners')
    values = list(results.values())
    return dict(checks=values,
                mean_absolute_mm=mean(abs(x['error_mm']) for x in values),
                worst_absolute_percent=max(abs(x['error_percent']) for x in values),
                scope='Flat reference only. No particle accuracy or acceptance decision.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('csv',type=Path)
    args = parser.parse_args()
    with args.csv.open(encoding='utf-8-sig', newline='') as f:
        print(json.dumps(evaluate(csv.DictReader(f)),indent=2,allow_nan=False))
