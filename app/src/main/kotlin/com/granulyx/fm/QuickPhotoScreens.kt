package com.granulyx.fm

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import com.granulyx.fm.guide.*
import com.granulyx.fm.model.*
import com.granulyx.fm.ui.*
import java.io.File
import kotlin.math.min

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CaptureMethodChooser(state: AppState, vm: GranulyxViewModel) {
    val tour=LocalScreenTour.current
    Column(Modifier.fillMaxWidth().tourBackground(tour),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.quick_method_title),style=MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            CaptureProtocol.entries.forEach { method -> FilterChip(state.captureProtocol == method,{ vm.captureProtocol(method) },enabled=!state.busy && !tour.open,
                label={ Text(stringResource(if(method == CaptureProtocol.CONTROLLED_TRAY) R.string.quick_controlled else R.string.quick_experimental)) },modifier=Modifier.heightIn(min=48.dp).testTag("method${method.name}")) }
        }
    }
}

@Composable internal fun QuickImportAction(state: AppState, vm: GranulyxViewModel, ready: Boolean) {
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(),vm::importQuickPhoto)
    val tour=LocalScreenTour.current
    OutlinedButton({ if(state.result != null && !state.saved) vm.requestNewAnalysis() else picker.launch(arrayOf("image/jpeg")) },enabled=ready && !tour.open,
        modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).tourBackground(tour).testTag("importQuickPhoto")) { Text(stringResource(R.string.quick_import)) }
}

@Composable internal fun QuickRegionScreen(state: AppState, vm: GranulyxViewModel) {
    val draft=state.quickDraft
    if(draft == null) { Page { Text(stringResource(R.string.quick_unavailable)) }; return }
    val metadata=draft.request.originalCapture ?: return
    val rotated=metadata.exifOrientation in 5..8
    val width=if(rotated) metadata.nativeHeight else metadata.nativeWidth
    val height=if(rotated) metadata.nativeWidth else metadata.nativeHeight
    val initial=draft.request.sampleRegion
    var left by rememberSaveable(draft.id) { mutableFloatStateOf((initial?.left?.div(width) ?: .22).toFloat()) }
    var top by rememberSaveable(draft.id) { mutableFloatStateOf((initial?.top?.div(height) ?: .18).toFloat()) }
    var right by rememberSaveable(draft.id) { mutableFloatStateOf((initial?.right?.div(width) ?: .78).toFloat()) }
    var bottom by rememberSaveable(draft.id) { mutableFloatStateOf((initial?.bottom?.div(height) ?: .82).toFloat()) }
    fun region()=SampleRegion(left.toDouble()*width,top.toDouble()*height,right.toDouble()*width,bottom.toDouble()*height,width,height)
    val imageState by rememberDisplayImage(File(draft.request.stagedDirectory,"original.jpg").path,true)
    var discard by rememberSaveable { mutableStateOf(false) }
    val description=stringResource(R.string.quick_diagram_description)
    val color=MaterialTheme.colorScheme.primary
    Page {
        SectionTitle(stringResource(R.string.quick_review_title),stringResource(R.string.quick_review_help))
        when(val loaded=imageState) {
            DisplayImageState.Loading -> Text(stringResource(R.string.quick_loading))
            DisplayImageState.Unavailable -> Text(stringResource(R.string.quick_unavailable))
            is DisplayImageState.Ready -> {
                val bitmap=loaded.bitmap.asImageBitmap()
                val latest=rememberUpdatedState(listOf(left,top,right,bottom))
                Canvas(Modifier.fillMaxWidth().height(330.dp).testTag("quickAreaImage").semantics { contentDescription=description }
                    .pointerInput(draft.id,bitmap) {
                        var corner=0
                        fun bounds(): Pair<Offset,Offset> { val scale=min(size.width.toFloat()/bitmap.width,size.height.toFloat()/bitmap.height); val dimensions=Offset(bitmap.width*scale,bitmap.height*scale); return Offset((size.width-dimensions.x)/2,(size.height-dimensions.y)/2) to dimensions }
                        detectDragGestures(onDragStart={ position -> val (origin,dimensions)=bounds(); val v=latest.value; val points=listOf(Offset(v[0],v[1]),Offset(v[2],v[1]),Offset(v[2],v[3]),Offset(v[0],v[3])); corner=points.indices.minBy { (origin+Offset(points[it].x*dimensions.x,points[it].y*dimensions.y)-position).getDistance() } },onDragEnd={ vm.updateQuickRegion(region()) }) { change, _ ->
                            change.consume(); val (origin,dimensions)=bounds(); val p=change.position-origin
                            val x=(p.x/dimensions.x).coerceIn(0f,1f); val y=(p.y/dimensions.y).coerceIn(0f,1f)
                            if(corner == 0 || corner == 3) left=x.coerceAtMost(right-.03f) else right=x.coerceAtLeast(left+.03f)
                            if(corner < 2) top=y.coerceAtMost(bottom-.03f) else bottom=y.coerceAtLeast(top+.03f)
                        }
                    }) {
                    val scale=min(size.width/bitmap.width,size.height/bitmap.height); val w=bitmap.width*scale; val h=bitmap.height*scale; val origin=Offset((size.width-w)/2,(size.height-h)/2)
                    drawImage(bitmap,dstOffset=IntOffset(origin.x.toInt(),origin.y.toInt()),dstSize=IntSize(w.toInt(),h.toInt()))
                    val start=origin+Offset(left*w,top*h); val end=origin+Offset(right*w,bottom*h)
                    drawRect(color,start,androidx.compose.ui.geometry.Size(end.x-start.x,end.y-start.y),style=Stroke(3.dp.toPx()))
                    listOf(start,Offset(end.x,start.y),end,Offset(start.x,end.y)).forEach { drawCircle(Color.White,9.dp.toPx(),it); drawCircle(color,9.dp.toPx(),it,style=Stroke(2.dp.toPx())) }
                }
                listOf(Triple(R.string.quick_edge_left,left,0f..(right-.03f)),Triple(R.string.quick_edge_top,top,0f..(bottom-.03f)),Triple(R.string.quick_edge_right,right,(left+.03f)..1f),Triple(R.string.quick_edge_bottom,bottom,(top+.03f)..1f)).forEachIndexed { index,(label,value,range) ->
                    val name=stringResource(label)
                    Text(name)
                    Slider(value,{ when(index) { 0->left=it;1->top=it;2->right=it;3->bottom=it } },onValueChangeFinished={ vm.updateQuickRegion(region()) },valueRange=range,enabled=!state.busy,modifier=Modifier.heightIn(min=48.dp).testTag("quickEdge$index").semantics { contentDescription=name })
                }
            }
        }
        Text(stringResource(R.string.quick_limits))
        if(!metadata.acquisitionTimeKnown) Text(stringResource(R.string.quick_unknown_acquisition))
        PrimaryAction({ vm.analyzeQuickRegion(region()) },enabled=imageState is DisplayImageState.Ready && !state.busy,modifier=Modifier.fillMaxWidth().heightIn(min=52.dp).testTag("analyzeQuickArea")) { Text(stringResource(R.string.quick_analyze)) }
        OutlinedButton({ discard=true },enabled=!state.busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(stringResource(R.string.quick_discard)) }
    }
    if(discard) AlertDialog(onDismissRequest={ discard=false },title={ Text(stringResource(R.string.quick_discard)) },text={ Text(stringResource(R.string.quick_discard_body)) },confirmButton={ TextButton({ discard=false;vm.discardQuickPhoto() }) { Text(stringResource(R.string.quick_discard)) } },dismissButton={ TextButton({ discard=false }) { Text(stringResource(R.string.quick_cancel)) } })
}
