package com.granulyx.fm

import android.app.Application
import android.net.Uri
import android.util.AtomicFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.granulyx.fm.domain.*
import com.granulyx.fm.model.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.encodeToString

internal class PilotStore(private val file: File) {
    private val atomic = AtomicFile(file)
    @Synchronized fun read(): PilotBook {
        if (!file.exists() && !File(file.path + ".bak").exists()) return PilotBook()
        return ReportJson.decodeFromString<PilotBook>(atomic.readFully().decodeToString()).also(PilotRecovery::validate)
    }

    @Synchronized fun update(change: (PilotBook) -> PilotBook): PilotBook {
        val book = change(read()).also(PilotRecovery::validate)
        val bytes = ReportJson.encodeToString(book).encodeToByteArray()
        require(bytes.size <= 4_194_304) { "Pilot limit reached. Export the current book." }
        val stream = atomic.startWrite()
        try {
            stream.write(bytes)
            atomic.finishWrite(stream)
        } catch (error: Throwable) {
            atomic.failWrite(stream)
            throw error
        }
        return read().also { check(it == book) }
    }
}

internal data class PilotUi(val book: PilotBook? = null, val busy: Boolean = false,
    val preview: PilotMerge? = null, val notice: String = "", val imported: Pair<String,List<Double>>? = null)

internal class PilotViewModel(application: Application, private val store: PilotStore) : AndroidViewModel(application) {
    constructor(application: Application) : this(application,(application as GranulyxApplication).pilotStore)
    private val app = application as GranulyxApplication
    private val mutable = MutableStateFlow(PilotUi())
    val state = mutable.asStateFlow()

    private fun work(action: suspend (PilotUi) -> PilotUi) {
        val previous = mutable.value
        if (previous.busy) return
        mutable.value = previous.copy(busy = true, notice = "")
        viewModelScope.launch {
            try {
                mutable.value = withContext(Dispatchers.IO) { app.storageGuard.operation().use { action(previous) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.value = previous.copy(notice = e.message?.take(160) ?: "Check the file or entries and retry.")
            }
        }
    }

    init { refresh() }
    fun refresh() = work { PilotUi(store.read()) }

    fun save(sheet: PilotSheet) = work {
        PilotStudy.balance(sheet)
        val book = store.update { current ->
            val last = current.sheets.lastOrNull { it.sample == sheet.sample }
            require(last?.copy(id = sheet.id, timestamp = sheet.timestamp) != sheet) { "Worksheet already saved." }
            current.copy(sheets = current.sheets + sheet)
        }
        PilotUi(book, notice = "Practice revision saved. No FM calculated.")
    }

    fun record(a: PilotAttempt, reportId: String?) = work {
        val entry = if (reportId == null) a else {
            val report = requireNotNull(app.repository.get(reportId)?.report) { "Report unavailable." }
            PilotStudy.link(a, report)
        }
        val book = store.update { PilotStudy.append(it, entry) }
        PilotUi(book, notice = entry.blocked ?: "Attempt recorded.")
    }

    fun importCsv(uri: Uri, sample: SampleRecord, samples: List<SampleRecord>) = work { current ->
        require(samples.count { it.label == sample.label } == 1) { "Ambiguous sample label. Enter masses manually." }
        val text = requireNotNull(app.contentResolver.openInputStream(uri)).bufferedReader().use { reader ->
            val buffer = CharArray(65537)
            var n = 0
            while (n < buffer.size) {
                val size = reader.read(buffer, n, buffer.size - n)
                if (size < 0) break
                n += size
            }
            require(n <= 65536) { "Use a single worksheet up to 64K characters." }
            String(buffer, 0, n)
        }
        val parsed = LaboratoryCsv.parse(text, DefaultCoarseConfiguration)
        require(parsed.keys == setOf(sample.label)) { "Select one matching sample ID." }
        current.copy(imported = sample.id to parsed.getValue(sample.label), notice = "Imported as kg. Review every entry before saving.")
    }
    fun consumed() { mutable.update { it.copy(imported = null) } }

    private suspend fun verifyReferences(book: PilotBook) {
        val samples = app.research.observeSamples().first().map { it.id }.toSet()
        val entries = book.attempts + book.corrections.flatMap { listOfNotNull(it.before,it.after) }
        require(book.sheets.all { it.sample in samples } && entries.all { it.sample in samples }) {
            "Restore the matching library samples first. Labels alone cannot identify specimens."
        }
        for (entry in entries) {
            val id = entry.reportId ?: continue
            val report = requireNotNull(app.repository.get(id)?.report) { "Restore the original library reports first." }
            require(PilotStudy.link(entry,report) == entry) { "Pilot link differs from the saved report." }
        }
    }

    fun preview(uri: Uri) = work { current ->
        val text = requireNotNull(app.contentResolver.openInputStream(uri)).buffered().use { input ->
            val bytes = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                require(bytes.size() + count <= 4_194_304) { "Pilot JSON exceeds 4 MiB." }
                bytes.write(buffer,0,count)
            }
            bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
        }
        val incoming = try { ReportJson.decodeFromString<PilotBook>(text) }
            catch (_: IllegalArgumentException) { error("Invalid pilot JSON. Select an original export.") }
        val merge = PilotRecovery.merge(store.read(),incoming)
        if (merge.conflicts.isEmpty()) verifyReferences(merge.result)
        current.copy(preview = merge, notice = "")
    }

    fun cancelPreview() { mutable.update { if (it.busy) it else it.copy(preview = null) } }

    fun restore() = work { current ->
        val plan = requireNotNull(current.preview)
        require(plan.additions > 0 && plan.conflicts.isEmpty())
        verifyReferences(plan.result)
        val book = store.update {
            require(it == plan.base) { "Local records changed. Preview again." }
            plan.result
        }
        PilotUi(book, notice = "Pilot restored. Existing records preserved.")
    }

    fun correct(before: PilotAttempt, reportId: String?, reason: String) = work { current ->
        val replacement = reportId?.let {
            val report = requireNotNull(app.repository.get(it)?.report) { "Report unavailable." }
            PilotStudy.link(before,report)
        }
        val book = store.update {
            require(it == current.book) { "Pilot changed. Reload before correcting." }
            PilotRecovery.correct(it,before,replacement,java.util.UUID.randomUUID().toString(),
                System.currentTimeMillis(),reason)
        }
        PilotUi(book,notice = "Correction recorded. Original report preserved.")
    }


    fun export(uri: Uri) = work { current ->
        val json = ReportJson.encodeToString(store.read())
        requireNotNull(app.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(json) }
        current.copy(notice = "Private pilot JSON exported. Review before sharing.")
    }
}
