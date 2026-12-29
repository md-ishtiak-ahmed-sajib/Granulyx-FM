package com.granulyx.fm

import android.graphics.BitmapFactory
import android.net.Uri
import android.media.ExifInterface
import com.granulyx.fm.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.update
import java.io.File
import java.security.MessageDigest
import java.util.UUID

internal suspend fun GranulyxViewModel.ensureCaptureSample() {
    val s=state.value
    require(s.ready && s.captureSupported && s.trayReady && s.sampleId.isNotBlank()) { "Choose a sample and record reference measurements first." }
    require(s.captureProtocol != CaptureProtocol.QUICK_REFERENCE || s.flatSurfaceConfirmed) { "Confirm flat-surface preparation first." }
    var sample=s.samples.find { it.id == s.sampleUuid }
    if(sample == null) { sample=SampleRecord(UUID.randomUUID().toString(),s.projectId,s.sampleId.trim(),System.currentTimeMillis()); app.research.saveSample(sample) }
    else if(!sample.locked && sample.label != s.sampleId.trim()) { sample=sample.copy(label=s.sampleId.trim()); app.research.saveSample(sample) }
    val chosen=sample
    mutable.update { it.copy(sampleUuid=chosen.id,sampleId=chosen.label,samples=it.samples.filterNot { row -> row.id == chosen.id }+chosen) }
}

internal fun GranulyxViewModel.importQuickPhoto(uri: Uri?) {
    if(uri == null) return
    if(state.value.result != null && !state.value.saved) { requestNewAnalysis(); return }
    if(state.value.busy || state.value.quickDraft != null) return
    researchAction {
        ensureCaptureSample()
        require(state.value.captureProtocol == CaptureProtocol.QUICK_REFERENCE)
        val file=withContext(Dispatchers.IO) { beginCapture("import") } ?: return@researchAction
        try {
            withContext(Dispatchers.IO) {
                app.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { output ->
                    val buffer=ByteArray(65536); var total=0L
                    while(true) { currentCoroutineContext().ensureActive(); val count=input.read(buffer); if(count < 0) break; total+=count; require(total <= 256L*1024*1024) { "Photograph exceeds the 256 MB import limit." }; output.write(buffer,0,count) }
                } } ?: error("Selected photo is unavailable.")
                file.inputStream().use { require(it.read() == 255 && it.read() == 216) { "Choose an original JPEG photograph. This version imports JPEG only." } }
            }
            captured(file.parentFile!!.name)
        } catch(e: Exception) { captureFailed(file.parentFile!!.name,"Photo import failed: ${e.message}"); if(e is CancellationException) throw e }
    }
}

/** Publish source before offering region review; this phase is durable and performs no inference. */
internal fun GranulyxViewModel.reviewQuickPhoto(request: AnalysisRequest, publishPhoto: Boolean = false) {
    val lease=app.storageGuard.operation()
    job=launchStorage(lease) {
        try {
            val updated=withContext(Dispatchers.IO) {
                val file=File(request.stagedDirectory,"original.jpg")
                if(publishPhoto) {
                    val partial=File(request.stagedDirectory,"original.partial.jpg")
                    require(partial.isFile && partial.length() > 0) { "Photograph is incomplete. Recapture." }
                    java.io.RandomAccessFile(partial,"rw").use { it.fd.sync() }
                    check(partial.renameTo(file)) { "Cannot publish original photograph." }
                }
                val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }; BitmapFactory.decodeFile(file.path,bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Photograph cannot be decoded." }
                val orientation=ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)
                val digest=MessageDigest.getInstance("SHA-256")
                file.inputStream().use { input -> val buffer=ByteArray(65536); while(true) { currentCoroutineContext().ensureActive(); val n=input.read(buffer); if(n < 0) break; digest.update(buffer,0,n) } }
                val hash=digest.digest().joinToString("") { "%02x".format(it) }
                val imported=request.cameraId == "import"
                val metadata=request.originalCapture?.also { require(it.sourceSha256 == hash && it.nativeWidth == bounds.outWidth && it.nativeHeight == bounds.outHeight && it.exifOrientation == orientation) { "Original photograph changed." } } ?: CaptureMetadata(bounds.outWidth,bounds.outHeight,orientation,request.cameraId,if(imported) "Unknown (imported photo)" else request.device,if(imported) 0 else request.createdAtEpochMs,hash,if(imported) AcquisitionSource.IMPORT else AcquisitionSource.CAMERA,!imported)
                request.copy(originalCapture=metadata,device=metadata.device,createdAtEpochMs=metadata.createdAtEpochMs)
            }
            val draft=DraftSession(updated.id,updated,DraftPhase.REGION_PENDING)
            app.drafts.put(draft)
            mutable.update { it.copy(busy=false,analysis=AnalysisState.Idle,quickDraft=draft,recoveredDraft=null,stagingDirectory=updated.stagedDirectory,captureProtocol=CaptureProtocol.QUICK_REFERENCE,flatSurfaceConfirmed=updated.flatSurfaceConfirmed) }
            go(Screen.REGION)
        } catch(e: Exception) {
            val draft=DraftSession(request.id,request,DraftPhase.INTERRUPTED,explanation=e.message)
            withContext(NonCancellable) { runCatching { app.drafts.put(draft) } }
            mutable.update { it.copy(busy=false,recoveredDraft=draft,message="Photo review failed: ${e.message}") }
            if(e is CancellationException) throw e
        }
    }
}

internal fun GranulyxViewModel.updateQuickRegion(region: SampleRegion) {
    val draft=state.value.quickDraft ?: return
    if(state.value.busy) return
    val next=draft.copy(request=draft.request.copy(sampleRegion=region))
    mutable.update { it.copy(quickDraft=next) }
    val previous=regionUpdateJob
    regionUpdateJob=researchAction { previous?.join(); if(state.value.quickDraft?.id == next.id) app.drafts.put(next) }
}
internal fun GranulyxViewModel.analyzeQuickRegion(region: SampleRegion) {
    val draft=state.value.quickDraft ?: return
    if(state.value.busy) return
    val lease=try { app.storageGuard.operation() } catch(e: Exception) { mutable.update { it.copy(message=e.message) };return }
    mutable.update { it.copy(busy=true) }
    launchStorage(lease) {
        try {
            regionUpdateJob?.join()
            val request=draft.request.copy(sampleRegion=region,provenance=draft.request.provenance?.copy(processedAtEpochMs=System.currentTimeMillis()))
            runAnalysis(request)
            mutable.update { it.copy(quickDraft=null) }
        } catch(e: Exception) {
            mutable.update { it.copy(busy=false,quickDraft=draft,message="Cannot start analysis: ${e.message}") }
            if(e is CancellationException) throw e
        }
    }
}
internal fun GranulyxViewModel.discardQuickPhoto() = researchAction {
    require(!state.value.busy)
    val id=state.value.quickDraft?.id ?: return@researchAction
    regionUpdateJob?.join()
    app.drafts.discard(id)
    mutable.update { it.copy(quickDraft=null,stagingDirectory=null,analysis=AnalysisState.Idle,message="Unfinished photograph discarded. Saved reports stay.") }
    go(Screen.SETUP)
}
