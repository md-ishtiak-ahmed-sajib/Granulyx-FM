package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlin.test.*

class FinenessModulusCalculatorTest {
    private val configuration = SieveConfiguration("test", "test", listOf(4000, 2000, 1000).map { SieveDefinition(it, true) })

    @Test fun calculatesCumulativeMassAndFm() {
        val distribution = GradationCalculator.fromMasses(configuration, listOf(1.0, 2.0, 7.0, 0.0), Coverage.COMPLETE)
        val rows = GradationCalculator.rows(distribution)
        assertEquals(listOf(10.0, 30.0, 100.0, 100.0), rows.map { it.cumulativePercentRetained })
        assertEquals(1.4, FinenessModulusCalculator().calculate(distribution).fm!!, 1e-12)
    }
    @Test fun includesPanInDenominatorButNotFmSum() {
        val distribution = GradationCalculator.fromMasses(configuration, listOf(1.0, 2.0, 2.0, 5.0), Coverage.COMPLETE)
        assertEquals(.9, FinenessModulusCalculator().calculate(distribution).fm!!, 1e-12)
        assertEquals(50.0, GradationCalculator.rows(distribution)[2].percentPassing)
    }
    @Test fun equalityBelongsToRetainingSieveAndOverflowToTop() {
        assertEquals(0, SieveBinning.index(4.0, configuration))
        assertEquals(0, SieveBinning.index(40.0, configuration))
        assertEquals(1, SieveBinning.index(3.999, configuration))
        assertEquals(1, SieveBinning.index(2.0, configuration))
        assertEquals(2, SieveBinning.index(1.0, configuration))
        assertEquals(3, SieveBinning.index(.999, configuration))
    }
    @Test fun unknownFractionIsNotZero() {
        val d = GradationCalculator.fromMasses(configuration, listOf(1.0, 2.0, 7.0, null), Coverage.VISIBLE_COARSE_ONLY)
        assertNull(d.bins.last().massKg)
        assertNull(GradationCalculator.rows(d).last().percentRetained)
        assertNull(FinenessModulusCalculator().calculate(d).fm)
        assertFailsWith<IllegalArgumentException> { GradationCalculator.fromMasses(configuration, listOf(1.0, 2.0, 7.0, null), Coverage.COMPLETE) }
    }
    @Test fun rejectsNegativeNonfiniteZeroAndMissingBins() {
        for (invalid in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> { GradationCalculator.fromMasses(configuration, listOf(invalid, 2.0, 7.0, 0.0), Coverage.COMPLETE) }
        }
        assertFailsWith<IllegalArgumentException> { GradationCalculator.fromMasses(configuration, listOf(0.0, 0.0, 0.0, 0.0), Coverage.COMPLETE) }
        assertFailsWith<IllegalArgumentException> { GradationCalculator.fromMasses(configuration, listOf(1.0), Coverage.COMPLETE) }
    }
    @Test fun validatesSieveOrderingAndIdentity() {
        assertFailsWith<IllegalArgumentException> { SieveConfiguration("bad", "bad", listOf(SieveDefinition(1000), SieveDefinition(2000))) }
        assertFailsWith<IllegalArgumentException> { SieveConfiguration("bad", "bad", listOf(SieveDefinition(1000), SieveDefinition(1000))) }
        assertFailsWith<IllegalArgumentException> { SieveDefinition(0) }
        val d = GradationCalculator.fromMasses(configuration, listOf(1.0, 2.0, 7.0, 0.0), Coverage.COMPLETE)
        assertFailsWith<IllegalArgumentException> { GradationCalculator.rows(d.copy(bins = d.bins.reversed())) }
    }
    @Test fun coarseProfileHasNoFmClaim() {
        val d = GradationCalculator.fromMasses(DefaultCoarseConfiguration, listOf(1.0, 2.0, 7.0, 3.0, 0.0), Coverage.COMPLETE)
        assertNull(FinenessModulusCalculator().calculate(d).fm)
    }
    @Test fun convertsPixelsBeforeMassWithSquaredAreaScale() {
        val pixel = PixelParticleMeasurement(1, emptyList(), 10000.0, 400.0, 100.0, 100.0, 141.42, 100.0, .78, 1.0)
        val p = PhysicalMeasurements.convert(pixel, 10.0)
        assertEquals(100.0, p.areaMm2)
        assertEquals(10.0, p.minorAxisMm)
        assertEquals(.00265, GeometricMassEstimator(MassAssumptions(2650.0, 1.0)).estimateMassKg(p), 1e-12)
        assertFailsWith<IllegalArgumentException> { PhysicalMeasurements.convert(pixel, 0.0) }
    }
    @Test fun customFlagsDoNotIncludeIntermediateOrPan() {
        val custom = configuration.copy(sieves = configuration.sieves.mapIndexed { i, s -> s.copy(includedInFm = i != 1) })
        val d = GradationCalculator.fromMasses(custom, listOf(1.0, 2.0, 7.0, 0.0), Coverage.COMPLETE)
        assertEquals(1.1, FinenessModulusCalculator().calculate(d).fm!!, 1e-12)
    }
    @Test fun rejectsInconsistentFractionsAndMasses() {
        val d = GradationCalculator.fromMasses(configuration, listOf(1.0, 2.0, 7.0, 0.0), Coverage.COMPLETE)
        assertFailsWith<IllegalArgumentException> { GradationCalculator.rows(d.copy(totalEstimatedMassKg = 100.0)) }
        assertFailsWith<IllegalArgumentException> { GradationCalculator.rows(d.copy(bins = d.bins.map { it.copy(fraction = .1) })) }
        val visible = GradationCalculator.fromMasses(configuration,listOf(1.0,2.0,7.0,null),Coverage.VISIBLE_COARSE_ONLY)
        assertFailsWith<IllegalArgumentException> { GradationCalculator.validate(visible.copy(totalEstimatedMassKg=100.0)) }
        assertFailsWith<IllegalArgumentException> { GradationCalculator.validate(visible.copy(bins=visible.bins.map { if(it.massKg != null) it.copy(massKg=it.massKg!!*2) else it })) }
        assertFailsWith<IllegalArgumentException> { GradationCalculator.validate(visible.copy(totalEstimatedMassKg=null)) }
    }
}
