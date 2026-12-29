package com.granulyx.fm

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.granulyx.fm.model.*
import com.granulyx.fm.ui.*
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal fun cleanerSize(bytes: Long?) = if(bytes == null) null else when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.ROOT,"%.1f KB",bytes / 1024.0)
    else -> String.format(Locale.ROOT,"%.1f MB",bytes / (1024.0 * 1024))
}
@Composable private fun categoryName(category: CleanupCategory) = stringResource(when(category) { CleanupCategory.TEMPORARY -> R.string.clean_temporary; CleanupCategory.STAGING -> R.string.clean_staging; CleanupCategory.DRAFT -> R.string.clean_drafts; CleanupCategory.BACKUP -> R.string.clean_backups })
@Composable internal fun StorageCleanerScreen(vm: StorageCleanerViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result -> if(result.resultCode == android.app.Activity.RESULT_OK) result.data?.let { vm.chooseFolder(it.data,it.flags) } }
    LaunchedEffect(Unit) { if(state.phase == CleanerPhase.IDLE || state.phase == CleanerPhase.READY) vm.scan() }
    val visible = remember(state.scan, state.showAllBackups) { state.visibleItems }
    val grouped = remember(visible) { visible.groupBy { it.category }.mapValues { (_, rows) -> rows.sortedWith(compareBy<CleanupItem> { it.modifiedAtEpochMs ?: Long.MAX_VALUE }.thenBy { it.name }) } }
    val unknownSize = stringResource(R.string.clean_unknown_size)
    LazyColumn(Modifier.fillMaxSize().testTag("cleanerScreen"),contentPadding = PaddingValues(16.dp),verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { SectionTitle(stringResource(R.string.clean_title),stringResource(R.string.clean_summary)) }
        item { PremiumPanel {
            StatusRow(stringResource(R.string.clean_protected), status = ResearchStatus.UNKNOWN)
            Text(stringResource(R.string.clean_ready),style = MaterialTheme.typography.bodySmall)
            state.message?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            state.scan?.warnings?.forEach { Text(it) }
            PrimaryAction({ vm.scan() },enabled = !state.working,modifier = Modifier.heightIn(min = 48.dp).testTag("cleanerScan")) { Text(stringResource(R.string.clean_scan)) }
            if(state.working) { LinearProgressIndicator(Modifier.fillMaxWidth()); val operation = stringResource(if(state.phase == CleanerPhase.SCANNING) R.string.clean_checking else R.string.clean_deleting); Text(if(state.total > 0) pluralStringResource(R.plurals.clean_progress,state.total,operation,state.checked,state.total) else operation); OutlinedButton(vm::stop,Modifier.heightIn(min = 48.dp).testTag("cleanerStop")) { Text(stringResource(if(state.phase == CleanerPhase.SCANNING) R.string.clean_stop_scan else R.string.clean_stop)) } }
        } }
        item { PremiumPanel {
            Text(stringResource(R.string.clean_backups),style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.clean_folder_hint))
            state.folder?.let { Text(stringResource(R.string.clean_folder_selected)) }
            OutlinedButton({ folder.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION).apply {
                state.folder?.let { value -> val tree = android.net.Uri.parse(value); putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,android.provider.DocumentsContract.getTreeDocumentId(tree))) }
            }) },enabled = !state.working,modifier = Modifier.heightIn(min = 48.dp).testTag("cleanerFolder")) { Text(stringResource(if(state.folder == null) R.string.clean_folder else R.string.clean_change_folder)) }
            if(state.folder != null) TextButton(vm::forgetFolder,enabled = !state.working,modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.clean_forget_folder)) }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(state.showAllBackups, enabled = !state.working, role = Role.Switch, onValueChange = vm::showAll).testTag("cleanerShowAll"),verticalAlignment = Alignment.CenterVertically) {
                Switch(state.showAllBackups,null,enabled = !state.working)
                Text(stringResource(R.string.clean_old_filter),Modifier.weight(1f))
            }
        } }
        if(state.scan != null) {
            item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(pluralStringResource(R.plurals.clean_selected,state.selectedItems.size,state.selectedItems.size,cleanerSize(state.selectedItems.sumOf { it.bytes ?: 0 }) ?: unknownSize))
                OutlinedButton({ vm.select(visible.filter { it.eligible }.map { it.id }.toSet(),true) },enabled = !state.working,modifier = Modifier.heightIn(min = 48.dp).testTag("cleanerSelectAll")) { Text(stringResource(R.string.clean_select_all)) }
                TextButton(vm::clearSelection,enabled = !state.working,modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.clean_clear)) }
                PrimaryAction(vm::review,enabled = !state.working && state.selectedItems.isNotEmpty(),modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("cleanerReview")) { Text(stringResource(R.string.clean_review)) }
            } }
            if(visible.isEmpty()) item { Text(stringResource(R.string.clean_empty)) }
            for(category in CleanupCategory.entries) {
                val rows = grouped[category].orEmpty()
                val eligible = rows.filter { it.eligible }.map { it.id }.toSet()
                item(key = "category-"+category.name) {
                    val label = categoryName(category)
                    PremiumPanel {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(eligible.isNotEmpty() && eligible.all { it in state.selected },{ vm.select(eligible,it) },enabled = !state.working && eligible.isNotEmpty(),modifier = Modifier.semantics { contentDescription = label }.testTag("cleanerCategory${category.name}"))
                            Text(label,Modifier.weight(1f),style = MaterialTheme.typography.titleLarge)
                        }
                        Text(pluralStringResource(R.plurals.clean_count,rows.size,rows.size,cleanerSize(rows.sumOf { it.bytes ?: 0 }) ?: unknownSize))
                        Text(stringResource(when(category) { CleanupCategory.TEMPORARY -> R.string.clean_temp_hint; CleanupCategory.STAGING -> R.string.clean_stage_hint; CleanupCategory.DRAFT -> R.string.clean_draft_hint; CleanupCategory.BACKUP -> R.string.clean_backup_hint }))
                        TextButton({ expanded = if(category.name in expanded) expanded - category.name else expanded + category.name },Modifier.heightIn(min = 48.dp).testTag("cleanerExpand${category.name}")) { Text(stringResource(if(category.name in expanded) R.string.clean_hide_items else R.string.clean_show_items)) }
                    }
                }
                if(category.name in expanded) items(rows,key = { it.id }) { item ->
                    PremiumPanel {
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(item.id in state.selected,{ vm.select(setOf(item.id),it) },enabled = item.eligible && !state.working,modifier = Modifier.semantics { contentDescription = item.name }.testTag("cleanerItem${item.id}")); Text(item.name,Modifier.weight(1f)) }
                        Text(cleanerSize(item.bytes) ?: unknownSize)
                        Text(item.modifiedAtEpochMs?.takeIf { it > 0 }?.let { stringResource(R.string.clean_modified,DateFormat.getDateTimeInstance().format(Date(it))) } ?: stringResource(R.string.clean_unknown_date))
                        item.unavailableReason?.let { Text(it,style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
        if(state.outcomes.isNotEmpty()) {
            item { PremiumPanel {
                Text(stringResource(R.string.clean_outcomes),style = MaterialTheme.typography.titleLarge)
                val deleted = state.outcomes.filter { it.disposition == CleanupDisposition.DELETED }
                Text(stringResource(R.string.clean_removed_private,cleanerSize(deleted.filter { it.category != CleanupCategory.BACKUP }.sumOf { it.bytes ?: 0 }) ?: unknownSize))
                Text(stringResource(R.string.clean_removed_backups,cleanerSize(deleted.filter { it.category == CleanupCategory.BACKUP }.sumOf { it.bytes ?: 0 }) ?: unknownSize))
                Text(stringResource(R.string.clean_size_note))
                OutlinedButton(vm::retry,enabled = !state.working,modifier = Modifier.heightIn(min = 48.dp).testTag("cleanerRetry")) { Text(stringResource(R.string.clean_retry)) }
            } }
            items(state.outcomes,key = { "outcome-"+it.itemId }) { result -> PremiumPanel { Text(result.name); Text("${result.disposition.name.lowercase()}: ${result.explanation}") } }
        }
    }
    if(state.confirmation) AlertDialog(onDismissRequest = vm::cancelReview,title = { Text(stringResource(R.string.clean_confirmation)) },text = { Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.clean_no_undo)); Text(stringResource(R.string.clean_protected))
        if(state.selectedItems.any { it.category == CleanupCategory.DRAFT }) Text(stringResource(R.string.clean_draft_warning))
        state.selectedItems.forEach { Text("${categoryName(it.category)}: ${it.name} · ${cleanerSize(it.bytes) ?: unknownSize}") }
    } },confirmButton = { TextButton(vm::deletePermanently,Modifier.heightIn(min = 48.dp).testTag("cleanerDelete"), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.clean_delete)) } },dismissButton = { TextButton(vm::cancelReview,Modifier.heightIn(min = 48.dp).testTag("cleanerCancel")) { Text(stringResource(R.string.clean_cancel)) } })
}
