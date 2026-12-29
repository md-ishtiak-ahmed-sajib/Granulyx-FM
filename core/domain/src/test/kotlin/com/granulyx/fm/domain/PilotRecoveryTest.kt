package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlin.test.*

class PilotRecoveryTest {
    private val original = PilotAttempt("entry","s",1,CaptureProtocol.CONTROLLED_TRAY,1,"",
        "r","c","a".repeat(64),fractions=listOf(.25,.25,.25,.25),cohort="profile")
    private val replacement = original.copy(reportId="r2",captureId="c2",hash="b".repeat(64))
    private val base = PilotBook(attempts=listOf(original))
    private val changed = PilotRecovery.correct(base,original,replacement,"change",2,"Wrong photo")

    @Test fun historySurvivesReopenAndReuse() {
        val reopened = PilotRecovery.correct(changed,replacement,null,"unlink",3,"Wrong repeat")
        val newBook = PilotStudy.append(reopened,original.copy(id="next",repeat=2))
        PilotRecovery.validate(newBook)
        assertEquals(original,newBook.corrections.first().before)
        assertEquals(1,PilotStudy.stats(newBook,"s",original.protocol).started)
        assertEquals(newBook,PilotRecovery.merge(PilotBook(),newBook).result)
        assertEquals(0,PilotRecovery.merge(newBook,newBook).additions)
        assertEquals(3,PilotRecovery.merge(newBook,newBook).duplicates)
    }

    @Test fun invalidEditsAreRejected() {
        assertFails { PilotRecovery.correct(base,original,replacement,"c",2," ") }
        assertFails { PilotRecovery.correct(base,original,replacement.copy(sample="foreign"),"c",2,"why") }
        assertFails { PilotRecovery.correct(changed,original,null,"c",3,"stale") }
        assertFails { PilotRecovery.validate(changed.copy(attempts=listOf(original))) }
        assertFails { PilotRecovery.validate(changed.copy(version=1)) }
    }

    @Test fun mergeNeverOverwrites() {
        val conflict = PilotRecovery.merge(base,changed)
        assertEquals(base,conflict.result)
        assertTrue(conflict.conflicts.isNotEmpty())
        val extra = replacement.copy(sample="other",id="other")
        assertEquals(2,PilotRecovery.merge(base,PilotBook(attempts=listOf(extra))).result.attempts.size)
        assertTrue(PilotRecovery.merge(base,PilotBook(attempts=listOf(extra.copy(hash=original.hash)))).conflicts.isNotEmpty())
        val sheet = PilotSheet("sheet","s",2,"g",10.0,List(5){2.0},"A",PilotStudy.apertures,true)
        val left = base.copy(sheets=listOf(sheet))
        assertEquals(1,PilotRecovery.merge(left,left.copy(sheets=listOf(sheet,sheet.copy(id="next")))).additions)
        assertEquals(left,PilotRecovery.merge(left,left.copy(sheets=listOf(sheet.copy(start=20.0)))).result)
    }
}
