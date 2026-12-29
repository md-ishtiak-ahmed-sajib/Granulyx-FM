package com.granulyx.fm

import com.granulyx.fm.model.*
import com.granulyx.fm.data.ResearchStore
import kotlinx.coroutines.runBlocking
import java.util.UUID

/** Software fixtures only; never attest to a user's physical print. */
internal fun installTestTray(app: GranulyxApplication, profile: CalibrationProfile): String = runBlocking {
    app.initialization.await()
    val id = UUID.randomUUID().toString()
    app.research.saveVerification(TrayVerification(id,"synthetic-test-only",profile.copy(printScaleVerified = false),1,100.0,List(8) { profile.markerSizeMm },true))
    id
}
internal fun installTestSample(app: GranulyxApplication, label: String): SampleRecord = runBlocking {
    app.initialization.await()
    val sample = SampleRecord(UUID.randomUUID().toString(),ResearchStore.DEFAULT_PROJECT,label,1)
    app.research.saveSample(sample)
    sample
}
