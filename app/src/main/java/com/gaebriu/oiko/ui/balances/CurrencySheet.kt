package com.gaebriu.oiko.ui.balances

import android.icu.text.Collator
import android.icu.util.Currency
import android.icu.util.ULocale
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gaebriu.oiko.R
import com.gaebriu.oiko.money.Money
import com.gaebriu.oiko.ui.components.appLocale
import com.gaebriu.oiko.ui.sheets.OikoSheet
import com.gaebriu.oiko.ui.sheets.rememberFullSheetState
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Date

private data class CurrencyOption(val code: String, val label: String, val search: String)

/** "Euro · EUR". */
fun currencyLabel(code: String, locale: ULocale): String =
    "${Currency.getInstance(code).getDisplayName(locale.toLocale()).replaceFirstChar { it.titlecase(locale.toLocale()) }} · $code"

private fun fold(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

/**
 * The ISO 4217 currencies some country uses today, by name. Funds, metals and test codes belong to
 * no country, so they never show up.
 */
private fun currencyOptions(locale: ULocale): List<CurrencyOption> {
    val now = Date()
    val collator = Collator.getInstance(locale)
    return ULocale.getISOCountries()
        .flatMap { Currency.getAvailableCurrencyCodes(ULocale("", it), now)?.asList().orEmpty() }
        .distinct()
        .filter { Money.isValidCurrency(it) }
        .map { code -> currencyLabel(code, locale).let { CurrencyOption(code, it, fold(it)) } }
        .sortedWith { a, b -> collator.compare(a.label, b.label) }
}

/** The currency list with search: the ones already in use first, then all of them. */
@Composable
fun CurrencySheet(selected: String, inUse: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val locale = appLocale()
    val all = remember(locale) { currencyOptions(locale) }
    var query by remember { mutableStateOf("") }
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val shown = remember(query, all) { fold(query.trim()).let { q -> if (q.isEmpty()) all else all.filter { q in it.search } } }
    val used = shown.filter { it.code in inUse }

    fun pick(code: String) {
        onPick(code)
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    OikoSheet(onDismiss, sheetState) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text(stringResource(R.string.currency_search)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
        )
        // Full height, so the sheet keeps its size while the search narrows the list.
        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight().padding(top = 8.dp)) {
            if (used.isNotEmpty()) {
                item(key = "used") { Header(stringResource(R.string.currency_in_use)) }
                items(used, key = { "used-${it.code}" }) { CurrencyRow(it, it.code == selected) { pick(it.code) } }
                item(key = "all") { Header(stringResource(R.string.currency_all)) }
            }
            items(shown, key = { it.code }) { CurrencyRow(it, it.code == selected) { pick(it.code) } }
            if (shown.isEmpty()) {
                item(key = "none") {
                    Text(
                        stringResource(R.string.currency_none),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun CurrencyRow(option: CurrencyOption, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(option.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}
