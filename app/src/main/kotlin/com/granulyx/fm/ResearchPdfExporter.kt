package com.granulyx.fm

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.granulyx.fm.model.AnalysisResult
import java.io.OutputStream
import java.util.Locale
import kotlin.math.ln

/** A presentation of saved values, with no new scientific calculation. */
object ResearchPdfExporter {
    fun write(report: AnalysisResult, destination: OutputStream) {
        val pdf = PdfDocument()
        try {
            val layout = Layout(pdf)
            layout.heading("Granulyx FM",22f)
            layout.line("COARSE AGGREGATE / RESEARCH ESTIMATE")
            layout.paragraph("Sample: ${report.sampleId}")
            layout.paragraph("Scope: ${report.distribution.scopeLabel}")
            layout.paragraph(report.researchStatus)
            layout.heading("Estimated gradation")
            layout.paragraph("FM estimate: ${report.fm.fm?.let { number(it) } ?: "Unavailable"}")
            report.fm.unavailableReason?.let(layout::paragraph)
            layout.table(report)
            layout.chart(report)
            layout.paragraph("Confidence: quality evidence is available. Statistical uncertainty and laboratory agreement have not been established.")
            layout.heading("Calibration and assumptions")
            layout.paragraph("${report.particles.size} accepted particles; ${report.exclusions.size} excluded contours. ${report.calibration.profile.protocol} profile ${report.calibration.profile.id}, version ${report.calibration.profile.version}.")
            layout.paragraph("Scale: ${number(report.calibration.pixelsPerMm)} pixels/mm; native: ${number(report.calibration.nativePixelsPerMm)} pixels/mm. Held-out marker error: ${report.calibration.heldOutErrorPx?.let { "${number(it)} px" } ?: "Not applicable"}.")
            report.calibration.referenceDimensionError?.let { layout.paragraph("Independent reference dimensional discrepancy: ${number(it*100)} percent. Provisional rejection checks do not establish accuracy.") }
            report.calibration.sampleRegion?.let { layout.paragraph("Confirmed sample area (oriented native pixels): ${number(it.left)}, ${number(it.top)}, ${number(it.right)}, ${number(it.bottom)}; flat surface confirmed: ${report.flatSurfaceConfirmed}.") }
            layout.paragraph("Method: ${report.distribution.method}. Density: ${number(report.assumptions.densityKgPerM3)} kg/m3; thickness coefficient: ${number(report.assumptions.thicknessFactor)}.")
            layout.heading("Provenance and limitations")
            listOf("Report ID: ${report.id}","Report schema: ${report.schemaVersion}; algorithm: ${report.algorithmVersion}",
                "Model: ${report.model?.version ?: "untrained geometric baseline"}; dataset: ${report.model?.datasetVersion ?: "none"}",
                "Device: ${report.capture.device}; camera: ${report.capture.cameraId}",
                "Native capture: ${report.capture.nativeWidth} x ${report.capture.nativeHeight}; EXIF orientation: ${report.capture.exifOrientation}",
                "Acquisition: ${report.capture.acquisitionSource}; captured at epoch milliseconds: ${if(report.capture.acquisitionTimeKnown) report.capture.createdAtEpochMs.toString() else "Unknown"}",
                "Source SHA-256: ${report.capture.sourceSha256 ?: "unavailable in legacy report"}",
                "Focus variance: ${number(report.quality.focusVariance)}; coverage: ${report.distribution.coverage}")
                .forEach(layout::paragraph)
            layout.paragraph("Reference printing recorded as verified: ${report.calibration.profile.printScaleVerified}.")
            report.provenance?.let { p ->
                layout.paragraph("Physical sample UUID: ${p.sampleUuid}; project: ${p.projectId}.")
                layout.paragraph("Source capture ID: ${p.captureId}; parent run: ${p.parentRunId ?: "original run"}.")
                layout.paragraph("Processing device: ${p.processingDevice}; processed at epoch milliseconds: ${p.processedAtEpochMs}.")
                layout.paragraph("Physical reference verification ID: ${p.verificationId ?: "not recorded"}.")
            }
            (report.calibration.limitations + report.quality.warnings + report.distribution.warnings).forEach(layout::paragraph)
            report.exclusions.groupingBy { it.reason }.eachCount().forEach { (reason,count) -> layout.paragraph("Excluded $count contours: $reason") }
            layout.paragraph("Use physical sieve testing as ground truth. This report does not establish standards certification or laboratory equivalence. Export the JSON or photograph/report bundle for full particle and image provenance.")
            layout.finish()
            pdf.writeTo(destination)
        } finally { pdf.close() }
    }
    private fun number(value: Double) = String.format(Locale.US,"%.3f",value)
    private class Layout(val pdf: PdfDocument) {
        private val blue = Color.rgb(22,75,112)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize=10f; color=Color.DKGRAY }
        private var pageNumber=0
        private lateinit var page: PdfDocument.Page
        private var y=50f
        init { nextPage() }
        private fun nextPage() {
            page=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,++pageNumber).create()); y=50f
        }
        private fun room(height: Float) { if(y+height>778f) { finish(); nextPage() } }
        fun finish() {
            paint.textSize=8f; paint.typeface=Typeface.DEFAULT; paint.color=Color.GRAY
            page.canvas.drawText("Granulyx FM / Research use only",48f,811f,paint)
            page.canvas.drawText("Page $pageNumber",500f,811f,paint)
            pdf.finishPage(page)
        }
        fun heading(text: String, size: Float = 14f) {
            room(size+26f); y+=8f; paint.textSize=size; paint.color=blue; paint.typeface=Typeface.DEFAULT_BOLD
            page.canvas.drawText(text,48f,y,paint); y+=size+12f
        }
        fun line(text: String) { paragraph(text) }
        fun paragraph(text: String) {
            paint.textSize=10f; paint.typeface=Typeface.DEFAULT; paint.color=Color.DKGRAY
            // Break even long identifiers and hashes, so provenance never clips.
            val lines = mutableListOf<String>()
            text.replace('\n',' ').replace('\r',' ').chunked(2000).forEach { chunk ->
                var remaining=chunk.trim()
                while(remaining.isNotEmpty()) {
                    val fit=paint.breakText(remaining,true,499f,null).coerceAtLeast(1)
                    val lastSpace=remaining.take(fit).lastIndexOf(' ')
                    val end=if(fit<remaining.length && lastSpace>0) lastSpace else fit
                    lines += remaining.take(end); remaining=remaining.drop(end).trimStart()
                }
            }
            // Keep ordinary paragraphs together; genuinely page-long text can still span pages.
            val height = lines.size*15f+5f
            if(height <= 728f) room(height)
            lines.forEach { line ->
                room(15f); paint.textSize=10f; paint.typeface=Typeface.DEFAULT; paint.color=Color.DKGRAY
                page.canvas.drawText(line,48f,y,paint); y+=15f
            }
            y+=5f
        }
        fun table(report: AnalysisResult) {
            room(26f*(report.sieves.size+1)+14f)
            val columns=listOf(48f,144f,240f,341f,451f)
            paint.textSize=9f; paint.typeface=Typeface.DEFAULT_BOLD; paint.color=blue
            listOf("Sieve mm","Mass kg","Retained %","Cumulative %","Passing %").forEachIndexed { i,text -> page.canvas.drawText(text,columns[i],y,paint) }; y+=25f
            paint.typeface=Typeface.DEFAULT; paint.color=Color.DKGRAY
            report.sieves.forEach { row ->
                listOf(row.apertureUm?.let { number(it/1000.0) } ?: "Pan",row.estimatedMassKg?.let { String.format(Locale.US,"%.6f",it) } ?: "Unknown",
                    row.percentRetained?.let(::number) ?: "Unknown",row.cumulativePercentRetained?.let(::number) ?: "Unknown",row.percentPassing?.let(::number) ?: "Unknown")
                    .forEachIndexed { i,text -> page.canvas.drawText(text,columns[i],y,paint) }
                y+=24f
            }; y+=10f
        }
        fun chart(report: AnalysisResult) {
            room(220f)
            val rows=report.sieves.filter { it.apertureUm!=null && it.percentPassing!=null }.sortedBy { it.apertureUm }
            if(rows.size<2) { paragraph("Insufficient known fractions to draw a gradation curve."); return }
            val left=80f; val right=529f; val top=y+8f; val bottom=top+145f
            val low=ln(rows.first().apertureUm!!.toDouble()); val high=ln(rows.last().apertureUm!!.toDouble())
            paint.textSize=9f; paint.typeface=Typeface.DEFAULT
            for(percent in 0..100 step 25) {
                val py=bottom-percent/100f*(bottom-top)
                paint.color=Color.LTGRAY; page.canvas.drawLine(left,py,right,py,paint)
                paint.color=Color.DKGRAY; page.canvas.drawText("$percent",48f,py+3,paint)
            }
            val points=rows.map { row -> Pair(left+((ln(row.apertureUm!!.toDouble())-low)/(high-low)*(right-left)).toFloat(),bottom-(row.percentPassing!!/100*(bottom-top)).toFloat()) }
            paint.color=blue; paint.strokeWidth=2f
            points.zipWithNext().forEach { (a,b) -> page.canvas.drawLine(a.first,a.second,b.first,b.second,paint) }
            points.forEach { page.canvas.drawCircle(it.first,it.second,3f,paint) }
            paint.color=Color.DKGRAY
            rows.zip(points).forEach { (row,point) -> val label=String.format(Locale.US,"%.2f",row.apertureUm!!/1000.0); page.canvas.drawText(label,point.first-paint.measureText(label)/2,bottom+18,paint) }
            y=bottom+39f; paragraph("Percent passing (0-100%). Sieve aperture in mm; logarithmic horizontal axis.")
        }
    }
}
