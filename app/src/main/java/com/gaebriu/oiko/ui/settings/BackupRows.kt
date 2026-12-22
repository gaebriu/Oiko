package com.gaebriu.oiko.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.AppContainer
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.Backup
import com.gaebriu.oiko.data.BackupResult
import com.gaebriu.oiko.data.MovementCsv
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.components.FitText
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.components.format
import com.gaebriu.oiko.ui.components.groupShape
import com.gaebriu.oiko.ui.sheets.rememberFullSheetState
import com.gaebriu.oiko.ui.theme.SmoothCornerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The largest file worth reading, so that a video picked by mistake does not fill the memory.
 * shortcut: about 130 000 movements, read the file as a stream if someone ever gets there.
 */
private const val MaxBytes = 32 * 1024 * 1024

/** "Exportar cópia", "Importar cópia" and "Exportar movimentos (CSV)". */
@Composable
fun BackupRows() {
    val context = LocalContext.current
    val container = context.container
    val repository = container.repository
    // Saved, so the sheet is back after a rotation or after unlocking the app.
    var picked by rememberSaveable { mutableStateOf<Uri?>(null) }
    var result by remember(picked) { mutableStateOf<BackupResult?>(null) }
    LaunchedEffect(picked) { result = picked?.let { withContext(Dispatchers.IO) { read(context, it) } } }

    val saveBackup = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        if (uri != null) container.save(context, uri) { repository.backup().toJson() }
    }
    val saveCsv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
        if (uri != null) container.save(context, uri) { repository.backup().let { MovementCsv.of(it.balances, it.movements) } }
    }
    val pick = rememberLauncherForActivityResult(OpenDocument()) { picked = it }
    // Every file, because many places keep a .json without saying what it is.
    fun choose() = pick.open(arrayOf("*/*"), container)

    val csvName = stringResource(R.string.csv_file_name, LocalDate.now().toString())
    SettingRow(
        stringResource(R.string.export_backup),
        stringResource(R.string.export_backup_body),
        Modifier.clip(groupShape(0, 3)).clickable(role = Role.Button) { saveBackup.open("oiko-${LocalDate.now()}.json", container) },
    )
    SettingRow(
        stringResource(R.string.import_backup),
        stringResource(R.string.import_backup_body),
        Modifier.padding(top = 2.dp).clip(groupShape(1, 3)).clickable(role = Role.Button, onClick = ::choose),
    ) { if (picked != null && result == null) LoadingIndicator() }
    SettingRow(
        stringResource(R.string.export_csv),
        stringResource(R.string.export_csv_body),
        Modifier.padding(top = 2.dp).clip(groupShape(2, 3)).clickable(role = Role.Button) { saveCsv.open(csvName, container) },
    )

    result?.let { ImportSheet(it, onDismiss = { picked = null }, onChooseOther = ::choose) }
}

/** Shows Android's file picker. A phone can have it disabled. */
private fun <T> ActivityResultLauncher<T>.open(input: T, container: AppContainer) {
    try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
        container.notices.trySend(R.string.no_file_picker)
    }
}

/** Writes [text] to the file. Outside the screen, because the app can lock while the picker is open. */
private fun AppContainer.save(context: Context, uri: Uri, text: suspend () -> String) {
    val resolver = context.applicationContext.contentResolver
    appScope.launch {
        val saved = withContext(Dispatchers.IO) {
            try {
                val bytes = text().toByteArray()
                // "t" cuts the file first: over a longer one, "w" alone can leave its old end there.
                (resolver.openOutputStream(uri, "wt") ?: throw IOException("No stream")).use { it.write(bytes) }
                true
            } catch (e: Exception) { // whatever app is behind the file, its errors are not known
                Log.w("Oiko", "Export", e)
                false
            }
        }
        notices.send(if (saved) R.string.file_saved else R.string.file_not_saved)
    }
}

private fun read(context: Context, uri: Uri): BackupResult = try {
    val bytes = (context.contentResolver.openInputStream(uri) ?: throw IOException("No stream")).use { it.readNBytes(MaxBytes + 1) }
    if (bytes.size > MaxBytes) BackupResult.NotOiko else Backup.read(bytes.decodeToString())
} catch (e: Exception) { // whatever app is behind the file, its errors are not known
    Log.w("Oiko", "Import", e)
    BackupResult.Unreadable
}

/** What is in the backup, before it replaces everything, or why it cannot be used. */
@Composable
private fun ImportSheet(result: BackupResult, onDismiss: () -> Unit, onChooseOther: () -> Unit) {
    val container = LocalContext.current.container
    val snackbar = LocalActions.current.snackbar
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    fun close(then: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss(); then() }
    }
    val pill = CornerSize(50).let { SmoothCornerShape(it, it, it, it) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(if (result is BackupResult.Valid) R.string.import_title else R.string.import_refused),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(description(result), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (result is BackupResult.Valid) Text(stringResource(R.string.import_warning), style = MaterialTheme.typography.bodyLarge)
            }
            if (result is BackupResult.Valid) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ close() }, Modifier.weight(1f).heightIn(min = 56.dp), shape = pill) {
                        FitText(stringResource(R.string.action_cancel), style = MaterialTheme.typography.titleMedium)
                    }
                    Button(
                        onClick = {
                            snackbar.currentSnackbarData?.dismiss() // its Undo would put old data among the new
                            container.appScope.launch {
                                val done = try {
                                    container.repository.replaceAll(result.backup)
                                    true
                                } catch (e: SQLiteException) { // such as no space left
                                    Log.w("Oiko", "Import", e)
                                    false
                                }
                                container.notices.send(if (done) R.string.import_done else R.string.import_failed)
                            }
                            close()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        shape = pill,
                    ) { FitText(stringResource(R.string.action_replace), style = MaterialTheme.typography.titleMedium) }
                }
            } else {
                Button({ close(onChooseOther) }, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = pill) {
                    FitText(stringResource(R.string.action_choose_other_file), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun description(result: BackupResult): String = when (result) {
    is BackupResult.Valid -> with(result.backup) {
        stringResource(
            R.string.import_body,
            Instant.ofEpochMilli(exportedAt).atZone(ZoneId.systemDefault()).toLocalDate().format("dMMMMy", appLocale()),
            pluralStringResource(R.plurals.count_balances, balances.size, balances.size),
            pluralStringResource(R.plurals.count_movements, movements.size, movements.size),
            pluralStringResource(R.plurals.count_goals, goals.size, goals.size),
        )
    }
    BackupResult.Unreadable -> stringResource(R.string.import_unreadable)
    BackupResult.NotOiko -> stringResource(R.string.import_not_oiko)
    BackupResult.Newer -> stringResource(R.string.import_newer)
    BackupResult.Damaged -> stringResource(R.string.import_damaged)
    is BackupResult.MissingBalance -> pluralStringResource(R.plurals.import_missing_balance, result.movements, result.movements)
    is BackupResult.UnknownCurrency -> stringResource(R.string.import_unknown_currency, result.code)
}
