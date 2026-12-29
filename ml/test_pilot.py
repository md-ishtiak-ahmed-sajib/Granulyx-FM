import copy
import json
import unittest
from pathlib import Path
from pilot import summarize, particle_diagnostics, composite


class PilotTests(unittest.TestCase):
    def setUp(self):
        self.book = json.loads((Path(__file__).parent/'fixtures'/'pilot-synthetic.json').read_text())

    def test_kotlin_parity(self):
        summary = summarize(self.book)
        row = summary['rows'][0]
        self.assertAlmostEqual(row['mae_pp'], 2.5)
        self.assertAlmostEqual(row['cumulative_mae_pp'], 1.25)
        self.assertAlmostEqual(row['sd_pp'][0], 7.071067812)
        self.assertEqual(row['first_accepted'], 1)
        self.assertEqual(summary['paired_n'], 0)

    def test_duplicates_and_missing(self):
        a = self.book['attempts'][-1]
        original = a['hash']
        a['hash'] = self.book['attempts'][1]['hash']
        with self.assertRaises(ValueError):
            summarize(self.book)
        a['hash'] = original
        self.book['sheets'][0]['retained'].pop()
        with self.assertRaises(ValueError):
            summarize(self.book)

    def test_sample_weight(self):
        extra = copy.deepcopy(self.book['attempts'][1])
        extra.update(id='extra', sample='new', hash='c'*64, reportId='r3',captureId='c3')
        self.book['attempts'].append(extra)
        self.book['sheets'].append(dict(self.book['sheets'][0],sample='new',id='new'))
        self.assertAlmostEqual(summarize(self.book)['methods']['CONTROLLED_TRAY']['mae_pp'], 3.75)

    def test_audit_rows_do_not_reenter_statistics(self):
        self.book['version'] = 2
        before = self.book['attempts'].pop()
        self.book['corrections'] = [dict(id='correction',timestamp=10,reason='wrong repeat',
                                          before=before,after=None,position=2,priorCount=3)]
        result = summarize(self.book)
        self.assertEqual(result['correction_count'],1)
        self.assertEqual(result['rows'][0]['eligible'],1)
        self.assertAlmostEqual(result['rows'][0]['mae_pp'],5.0)
        self.assertIsNone(result['rows'][0]['sd_pp'])
        self.book['version'] = 1
        with self.assertRaises(ValueError):
            summarize(self.book)

    def test_replacement_history_must_match_active_link(self):
        self.book['version'] = 2
        new = self.book['attempts'][-1]
        old = dict(new,reportId='former',captureId='former',hash='e'*64)
        self.book['corrections'] = [dict(id='update',timestamp=10,reason='wrong link',
                                          before=old,after=copy.deepcopy(new),position=2,priorCount=3)]
        self.assertEqual(summarize(self.book)['rows'][0]['eligible'],2)
        self.book['corrections'][0]['after']['reportId'] = 'different'
        with self.assertRaises(ValueError):
            summarize(self.book)

    def test_private_report_excludes_identifiers(self):
        from pilot_report import render
        self.book['sheets'][0]['reference'] = 'sensitive lab name'
        self.book['attempts'][0]['reason'] = 'sensitive free text'
        report = render(self.book)
        self.assertIn('2.500', report)
        self.assertIn('Paired specimens: 0', report)
        self.assertNotIn('sensitive', report)
        self.assertNotIn('capture1', report)
        self.assertNotIn('a'*64, report)

    def test_batches(self):
        batches = [('a',[.9,0,0,0]),('b',[0,.1,0,0])]
        self.assertEqual(composite(['a','b'], batches), [.9,.1,0,0])
        for broken in [batches[:1], [batches[0]]*2]:
            with self.assertRaises(ValueError):
                composite(['a','b'], broken)

    def test_shape_proxy(self):
        p = dict(sample='s', particle='a', area_mm2=100, minor_mm=10, major_mm=10,
                 calibration_verified='yes', mass_g=2)
        q = dict(p, particle='b', major_mm=20, mass_g=1)
        result = particle_diagnostics([p,q])
        self.assertGreater(result['geometric'], 0)
        self.assertEqual(result['shape_proxy'], 0)
        with self.assertRaises(ValueError):
            particle_diagnostics([p, dict(q,calibration_verified='no')])
