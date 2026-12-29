package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlin.test.*
import kotlinx.serialization.decodeFromString

class PilotStudyTest {
    private val sheet = PilotSheet("r","s",1,"g",110.0,listOf(10.0,20.0,30.0,40.0,5.0),"practice",PilotStudy.apertures,true)
    private val tray = CaptureProtocol.CONTROLLED_TRAY
    private val rejection = PilotAttempt("1","s",2,tray,1,"Blur")
    private val a = PilotAttempt("2","s",3,tray,1,"","run","capture","a".repeat(64),
        fractions=listOf(.2,.1,.3,.4),cohort="v1")
    private val b = a.copy(id="3",repeat=2,reportId="run2",captureId="other",hash="b".repeat(64),fractions=listOf(.1,.2,.3,.4))
    private val book = listOf(rejection,a,b).fold(PilotBook(sheets=listOf(sheet)),PilotStudy::append)

    @Test fun measuredBalance() {
        val v = PilotStudy.balance(sheet)
        assertEquals(-5.0,v.difference)
        assertEquals(100.0*5/105,v.rows.last().percentRetained!!,1e-9)
        val kg = sheet.copy(unit="kg",start=.11,retained=sheet.retained.map { it/1000 })
        assertEquals(v.rows,PilotStudy.balance(kg).rows)
        listOf(sheet.copy(sampleConfirmed=false),sheet.copy(start=0.0),sheet.copy(unit="lb"),
            sheet.copy(retained=sheet.retained.dropLast(1)),sheet.copy(start=Double.NaN)).forEach {
            assertFailsWith<IllegalArgumentException> { PilotStudy.balance(it) }
        }
    }
    @Test fun syntheticParity() {
        val shared = javaClass.getResourceAsStream("/pilot-synthetic.json")!!.bufferedReader().use { it.readText() }
        val r = PilotStudy.stats(ReportJson.decodeFromString<PilotBook>(shared),"s",tray)
        assertEquals(1,r.firstAccepted)
        assertEquals(2,r.started)
        assertEquals(2.5,r.mae!!,1e-9)
        assertEquals(1.25,r.cumulativeMae!!,1e-9)
        assertEquals(7.071067812,r.sd.first(),1e-8)
        assertEquals(3.75,PilotStudy.meanMae(listOf(r,r.copy(sample="second",mae=5.0)))!!,1e-9)
        assertNull(PilotStudy.meanMae(listOf(r,r)))
        assertNull(PilotStudy.meanMae(listOf(r,r.copy(sample="second",cohort="v2"))))
    }
    @Test fun retriesAndUnknowns() {
        assertNull(PilotStudy.stats(book.copy(sheets=emptyList()),"s",tray).mae)
        assertNull(PilotStudy.stats(book,"s",CaptureProtocol.QUICK_REFERENCE).mae)
        assertFails { PilotStudy.append(book,b.copy(id="4",repeat=3,reportId="again",captureId="new")) }
        assertFails { PilotStudy.append(book,rejection.copy(id="5")) }
        assertFails { PilotStudy.append(book,rejection.copy(id="6",repeat=3,reason="")) }
        assertNull(PilotStudy.stats(book.copy(attempts=listOf(a,b.copy(cohort="other"))),"s",tray).mae)
    }
    @Test fun globalCoefficientsScaleKgButCancelInShares() {
        val p = ParticleMeasurement(1,emptyList(),100.0,42.0,13.0,8.0,13.0,8.0,11.0,.71,.86,1.625)
        val stones = listOf(p,p.copy(id=2,areaMm2=55.0,minorAxisMm=6.0))
        fun weights(d:Double,k:Double) = stones.map { GeometricMassEstimator(MassAssumptions(d,k)).estimateMassKg(it) }
        val original=weights(2400.0,.5)
        for (scaled in listOf(weights(2700.0,.5),weights(2400.0,.8))) {
            assertNotEquals(original.sum(),scaled.sum())
            assertEquals(original.first()/original.sum(),scaled.first()/scaled.sum(),1e-12)
        }
    }
}
