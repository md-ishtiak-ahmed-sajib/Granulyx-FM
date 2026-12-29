"""Synthetic contract fixtures only; these do not establish scientific accuracy."""
import csv
import hashlib
import json
import tempfile
import unittest
from pathlib import Path
import numpy as np
from train import audit, train, predict, load_json

class DatasetTests(unittest.TestCase):
    def make_dataset(self, directory):
        root=Path(directory); apertures=[19000,12500,9500,4750]
        (root/'dataset.json').write_text(json.dumps({'version':'synthetic-test-only','coverage':'VISIBLE_COARSE_ONLY','sieveAperturesUm':apertures}))
        captures=[]; sieve_rows=[]
        for i in range(14):
            sample=f's{i}'; capture=f'c{i}'
            image=f'image-{i}.jpg'; raw=f'FAKE FIXTURE IMAGE {i}'.encode()
            (root/image).write_bytes(raw)
            fractions=np.array([1+i%4,2+i%3,3,4,0],dtype=float); fractions/=fractions.sum()
            report={'schemaVersion':2,'id':capture,'sampleId':sample,'capture':{'sourceSha256':hashlib.sha256(raw).hexdigest()},
                'distribution':{'configuration':{'sieves':[{'apertureUm':x} for x in apertures]},'coverage':'VISIBLE_COARSE_ONLY'},
                'calibration':{'profile':{'printScaleVerified':True},'nativePixelsPerMm':10,'heldOutErrorPx':.1},'exclusions':[],
                'diagnostics':{key:fractions.tolist() for key in ('countFractions','areaFractions','volumeFractions')},
                'particles':[{'aspectRatio':1.2,'solidity':.9}]}
            report_name=f'report-{i}.json'; (root/report_name).write_text(json.dumps(report))
            captures.append({'sample_id':sample,'capture_id':capture,'image_path':image,'report_path':report_name,'source':'fixture','device':'fixture'})
            sieve_rows.extend({'sample_id':sample,'aperture_um':str(key),'mass':str(float(mass)*100),'unit':'g'} for key,mass in zip(apertures+['pan'],fractions))
        for name,rows in [('captures.csv',captures),('sieves.csv',sieve_rows)]:
            with (root/name).open('w',newline='') as stream:
                writer=csv.DictWriter(stream,fieldnames=list(rows[0])); writer.writeheader(); writer.writerows(rows)
        return root

    def test_audit_rejects_missing_fraction_and_mismatched_photo(self):
        with tempfile.TemporaryDirectory() as directory:
            root=self.make_dataset(directory)
            self.assertEqual(len(audit(root)[1]),14)
            (root/'image-0.jpg').write_bytes(b'changed')
            with self.assertRaisesRegex(ValueError,'hash'): audit(root)
            self.make_dataset(directory)
            lines=(root/'sieves.csv').read_text().splitlines()
            (root/'sieves.csv').write_text('\n'.join(lines[:-1]))
            with self.assertRaisesRegex(ValueError,'Incomplete'): audit(root)

    def test_schema3_preserves_sample_capture_run_identity(self):
        with tempfile.TemporaryDirectory() as directory:
            root=self.make_dataset(directory)
            capture_rows=[]
            with (root/'captures.csv').open(newline='') as stream:
                capture_rows=list(csv.DictReader(stream))
            for capture in capture_rows:
                report=load_json(root/capture['report_path'])
                report['schemaVersion']=3
                report['provenance']={'sampleUuid':capture['sample_id'],'captureId':capture['capture_id']}
                report['id']='run-'+capture['capture_id']
                capture['analysis_id']=report['id']
                (root/capture['report_path']).write_text(json.dumps(report))
            with (root/'captures.csv').open('w',newline='') as stream:
                writer=csv.DictWriter(stream,fieldnames=list(capture_rows[0])); writer.writeheader(); writer.writerows(capture_rows)
            self.assertEqual(len(audit(root)[1]),14)
            first=load_json(root/capture_rows[0]['report_path']); first['provenance']['sampleUuid']='wrong'
            (root/capture_rows[0]['report_path']).write_text(json.dumps(first))
            with self.assertRaisesRegex(ValueError,'identities'): audit(root)

    def test_training_outputs_reviewable_candidate_and_frozen_partitions(self):
        with tempfile.TemporaryDirectory() as directory, tempfile.TemporaryDirectory() as output:
            root=self.make_dataset(directory)
            artifact=train(root,output)
            self.assertFalse(artifact['reviewedForDeployment'])
            self.assertTrue((Path(output)/'gradation.png').is_file())
            parity=load_json(Path(output)/'parity.json')
            actual=predict(parity['features'],np.array(artifact['scales']),np.array(artifact['coefficients']),np.array(artifact['intercepts']))
            np.testing.assert_allclose(actual,parity['expected'],atol=1e-12)
            metadata=load_json(root/'dataset.json'); metadata['version']='changed'; (root/'dataset.json').write_text(json.dumps(metadata))
            with self.assertRaisesRegex(ValueError,'Frozen'): train(root,output)

    def test_schema_four_protocol_identity_and_evidence(self):
        with tempfile.TemporaryDirectory() as directory:
            root=self.make_dataset(directory)
            with (root/'captures.csv').open() as capture_file:
                captures=list(csv.DictReader(capture_file))
            for capture in captures:
                report=load_json(root/capture['report_path'])
                report['schemaVersion']=4; report['id']='run-'+capture['capture_id']
                capture['analysis_id']=report['id']
                report['provenance']={'sampleUuid':capture['sample_id'],'captureId':capture['capture_id']}
                report['flatSurfaceConfirmed']=True
                report['calibration']['profile'].update(protocol='QUICK_REFERENCE',id='quick-two-marker-v1',version=1,markerSizeMm=30)
                report['calibration']['sampleRegion']={'left':480,'top':200,'right':1720,'bottom':1200,'sourceWidth':2200,'sourceHeight':1400}
                report['calibration']['referenceDimensionError']=.001
                report['calibration']['heldOutErrorPx']=None;report['calibration']['perspectiveRatio']=1;report['calibration']['pixelsPerMm']=10
                report['calibration']['observations']=[{'id':marker,'corners':[{'x':x,'y':y} for x,y in [(origin,550),(origin+300,550),(origin+300,850),(origin,850)]]} for marker,origin in [(10,100),(11,1800)]]
                (root/capture['report_path']).write_text(json.dumps(report))
            with (root/'captures.csv').open('w',newline='') as stream:
                writer=csv.DictWriter(stream,fieldnames=list(captures[0]));writer.writeheader();writer.writerows(captures)
            with self.assertRaisesRegex(ValueError,'protocol mismatch'): audit(root)
            metadata=load_json(root/'dataset.json');metadata['capture_protocol']='QUICK_REFERENCE';(root/'dataset.json').write_text(json.dumps(metadata))
            self.assertEqual(len(audit(root)[1]),14)
            first=load_json(root/captures[0]['report_path']); first['flatSurfaceConfirmed']=False
            (root/captures[0]['report_path']).write_text(json.dumps(first))
            with self.assertRaisesRegex(ValueError,'protocol evidence'): audit(root)

if __name__ == '__main__': unittest.main()
