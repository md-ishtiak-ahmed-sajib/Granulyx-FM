import unittest
import numpy as np
from train import split_samples, fit, predict, feature_names, metrics

class RegressionTests(unittest.TestCase):
    def test_sample_groups_and_reproducibility(self):
        ids = [f's{i}' for i in range(20)] * 3
        parts = split_samples(ids)
        self.assertEqual(parts, split_samples(ids))
        self.assertEqual([len(parts[x]) for x in ('train','validation','test')], [14,3,3])
        self.assertEqual(len(set(sum(parts.values(), []))),20)

    def test_nonnegative_normalized_fit(self):
        x = np.array([[1,0], [0,1], [.3,.7], [.7,.3]])
        y = x.copy()
        model = fit(x,y,.001,['a','b','c','d'])
        prediction = predict(x,*model)
        self.assertTrue((model[1]>=0).all())
        np.testing.assert_allclose(prediction.sum(axis=1),1)
        self.assertLess(metrics(prediction,y,['a','b','c','d'])['binMaePercentagePoints'],.1)

    def test_android_feature_order(self):
        self.assertEqual(feature_names([19000,12500,9500,4750])[:5],['count:19000','count:12500','count:9500','count:4750','count:pan'])
        self.assertEqual(len(feature_names([19000,12500,9500,4750])),17)

    def test_insufficient_and_empty_predictions_rejected(self):
        with self.assertRaises(ValueError): split_samples(['a','b'])
        with self.assertRaises(ValueError): predict([[0,0]],np.ones(2),np.zeros((2,2)),np.zeros(2))

    def test_repeated_captures_do_not_reweight_samples(self):
        p = np.array([[1,0],[1,0],[0,1]])
        y = np.array([[0,1],[0,1],[0,1]])
        self.assertEqual(metrics(p,y,['a','a','b'])['binMaePercentagePoints'],50)

if __name__ == '__main__': unittest.main()
