"""Generate a synthetic Python/Kotlin numerical contract fixture, never a model."""
import json
import sys
from pathlib import Path
import numpy as np

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'ml'))
from train import predict, feature_names

names = feature_names([19000,12500,9500,4750])
scales = np.array([1 + i*.2 for i in range(len(names))])
coefficients = np.array([[(r+c)%7/10 for c in range(len(names))] for r in range(5)])
intercepts = np.array([.01*i for i in range(5)])
inputs = np.array([
    [.1,.2,.3,.4,0, .2,.3,.1,.4,0, .3,.2,.1,.4,0, 1.4,.9],
    [0,0,0,1,0, 0,0,0,1,0, 0,0,0,1,0, 2.1,.85],
    [.2]*15 + [1,.99],
])
artifact = dict(modelName='synthetic-parity-test-only', modelVersion='fixture-v1', datasetVersion='synthetic-fixture',
    datasetHash='0'*64, validationStatus='evaluated', reviewedForDeployment=True,
    featureSchema=names, scales=scales.tolist(), coefficients=coefficients.tolist(), intercepts=intercepts.tolist(),
    sieveAperturesUm=[19000,12500,9500,4750], metrics={'syntheticOnly':0},
    trainingSampleIds=['fixture-train'],validationSampleIds=['fixture-val'],testSampleIds=['fixture-test'])
destination = ROOT / 'ml/fixtures/regression-parity.json'
destination.parent.mkdir(parents=True,exist_ok=True)
destination.write_text(json.dumps(dict(artifact=artifact, inputs=inputs.tolist(), expected=predict(inputs,scales,coefficients,intercepts).tolist()),indent=2)+'\n',encoding='utf-8')
print('Wrote test-only parity fixture; excluded from application assets.')
