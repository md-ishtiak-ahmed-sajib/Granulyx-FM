package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlin.test.*
import kotlinx.serialization.json.*

class RegressionPredictorTest {
    @Test fun matchesPythonPredictionsWithScalingInterceptsAndNormalization() {
        val fixture = Json.parseToJsonElement(javaClass.getResource("/regression-parity.json")!!.readText()).jsonObject
        val artifact = Json.decodeFromJsonElement(RegressionArtifact.serializer(),fixture.getValue("artifact"))
        val predictor = RegressionPredictor(artifact)
        fixture.getValue("inputs").jsonArray.zip(fixture.getValue("expected").jsonArray).forEach { (input, expected) ->
            val distribution = predictor.predict(input.jsonArray.map { it.jsonPrimitive.double },DefaultCoarseConfiguration,Coverage.VISIBLE_COARSE_ONLY)
            distribution.bins.zip(expected.jsonArray).forEach { (bin, fraction) -> assertEquals(fraction.jsonPrimitive.double,bin.fraction!!,1e-12) }
        }
    }
    private fun artifact(): RegressionArtifact {
        val names = ParticleDistributions.featureNames(DefaultCoarseConfiguration)
        return RegressionArtifact(modelName="synthetic-test-only", modelVersion="fixture", datasetVersion="fixture", datasetHash="0".repeat(64), validationStatus="evaluated", reviewedForDeployment=true,
            featureSchema=names, scales=List(names.size) { 1.0 }, coefficients=List(5) { row -> List(names.size) { col -> if(row == col) 1.0 else 0.0 } }, intercepts=List(5) { 0.0 },
            sieveAperturesUm=DefaultCoarseConfiguration.sieves.map { it.apertureUm }, metrics=mapOf("test_mass_mae_pp" to 0.0), trainingSampleIds=listOf("train"), validationSampleIds=listOf("validation"), testSampleIds=listOf("test"))
    }
    @Test fun predictsNonNegativeNormalizedFractionsWithoutInventedKilograms() {
        val a=artifact(); val f=listOf(.1,.2,.3,.4,0.0)+List(a.featureSchema.size-5){0.0}
        val d=RegressionPredictor(a).predict(f,DefaultCoarseConfiguration,Coverage.VISIBLE_COARSE_ONLY)
        assertEquals(f.take(5),d.bins.map{it.fraction}); assertNull(d.totalEstimatedMassKg)
    }
    @Test fun refusesUnreviewedLeakingAndNegativeModels() {
        assertFailsWith<IllegalArgumentException>{RegressionPredictor(artifact().copy(reviewedForDeployment=false))}
        assertFailsWith<IllegalArgumentException>{RegressionPredictor(artifact().copy(testSampleIds=listOf("train")))}
        assertFailsWith<IllegalArgumentException>{RegressionPredictor(artifact().copy(scales=List(17){0.0}))}
    }
    @Test fun refusesScopeAndInputMismatch() {
        val p=RegressionPredictor(artifact())
        assertFailsWith<IllegalArgumentException>{p.predict(List(17){1.0},DefaultCoarseConfiguration,Coverage.VISIBLE_COARSE_ONLY,CaptureProtocol.QUICK_REFERENCE)}
        val quick=RegressionPredictor(artifact().copy(captureProtocol=CaptureProtocol.QUICK_REFERENCE))
        assertEquals(5,quick.predict(List(17){1.0},DefaultCoarseConfiguration,Coverage.VISIBLE_COARSE_ONLY,CaptureProtocol.QUICK_REFERENCE).bins.size)
        assertFailsWith<IllegalArgumentException>{p.predict(List(17){1.0},DefaultCoarseConfiguration,Coverage.COMPLETE)}
        assertFailsWith<IllegalArgumentException>{p.predict(List(17){Double.NaN},DefaultCoarseConfiguration,Coverage.VISIBLE_COARSE_ONLY)}
    }
}
