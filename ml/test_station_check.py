import unittest
from station_check import AXES, POSITIONS, evaluate


class StationCheckTests(unittest.TestCase):
    def setUp(self):
        self.rows = [dict(position=p, axis=a, known_mm=50, measured_mm=50, calibration_verified='yes')
                     for p in POSITIONS for a in AXES]

    def test_signed_and_absolute(self):
        self.rows[0]['measured_mm'] = 49
        self.rows[-1]['measured_mm'] = 51
        result = evaluate(self.rows)
        self.assertEqual(result['mean_absolute_mm'], .2)
        self.assertEqual(result['worst_absolute_percent'], 2)
        self.assertEqual(result['checks'][0]['error_percent'], -2)

    def test_missing_or_invalid(self):
        for rows in (self.rows[:-1], self.rows + self.rows[:1]):
            with self.assertRaises(ValueError):
                evaluate(rows)
        for field, value in [('measured_mm',float('nan')),('known_mm',0),('calibration_verified','no')]:
            with self.assertRaises(ValueError):
                evaluate([dict(self.rows[0], **{field:value})] + self.rows[1:])
