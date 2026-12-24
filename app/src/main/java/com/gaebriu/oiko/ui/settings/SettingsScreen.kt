package com.gaebriu.oiko.ui.settings

import android.app.LocaleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import com.gaebriu.oiko.R
import com.gaebriu.oiko.container
import com.gaebriu.oiko.data.ThemeMode
import com.gaebriu.oiko.lock.authenticate
import com.gaebriu.oiko.ui.LicenseRoute
import com.gaebriu.oiko.ui.LocalActions
import com.gaebriu.oiko.ui.SettingsRoute
import com.gaebriu.oiko.ui.components.ConnectedToggle
import com.gaebriu.oiko.ui.components.groupShape
import kotlinx.coroutines.launch

/** The licenses the app must carry: whose they are and the file with the text. */
enum class License(@StringRes val title: Int, @StringRes val label: Int, val file: String) {
    Font(R.string.font_name, R.string.license_ofl, "GoogleSansFlex-OFL.txt"),
    Libraries(R.string.license_libraries, R.string.license_apache, "Apache-2.0.txt"),
}

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val actions = LocalActions.current
    val container = context.container
    val lock = container.lock
    val settings = container.settings.settings.collectAsStateWithLifecycle(initialValue = null).value

    SubScreen(stringResource(R.string.settings), SettingsRoute) {
        if (settings == null) return@SubScreen

        Header(R.string.settings_look)
        Column(
            Modifier.fillMaxWidth().clip(groupShape(0, 1)).background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.theme), style = MaterialTheme.typography.bodyLarge)
            ConnectedToggle(
                options = listOf(
                    ThemeMode.SYSTEM to R.string.theme_system,
                    ThemeMode.LIGHT to R.string.theme_light,
                    ThemeMode.DARK to R.string.theme_dark,
                ),
                selected = settings.theme,
            ) { container.appScope.launch { container.settings.setTheme(it) } }
        }

        Header(R.string.settings_language)
        SettingRow(
            title = stringResource(R.string.app_language),
            body = appLanguage(),
            modifier = Modifier.clip(groupShape(0, 1)).clickable(role = Role.Button) {
                val app = Uri.fromParts("package", context.packageName, null)
                try {
                    context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, app))
                } catch (_: ActivityNotFoundException) { // some phones only have it inside the app's own page
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
                }
            },
        )

        Header(R.string.settings_privacy)
        val locks = settings.lockEnabled && lock.phoneSecure
        val prompt = stringResource(R.string.lock_enable_prompt)
        SettingRow(
            title = stringResource(R.string.lock_app),
            body = stringResource(if (lock.phoneSecure) R.string.lock_app_body else R.string.lock_app_unavailable),
            modifier = Modifier.clip(groupShape(0, 1)).toggleable(locks, enabled = lock.phoneSecure, role = Role.Switch) { on ->
                fun save() = container.appScope.launch { container.settings.setLockEnabled(on) }
                if (on) authenticate(context, lock, prompt) { save() } else save()
            },
        ) { Switch(checked = locks, onCheckedChange = null, enabled = lock.phoneSecure) }

        Header(R.string.settings_backup)
        BackupRows()

        Header(R.string.settings_about)
        val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
        SettingRow(stringResource(R.string.version), version, Modifier.clip(groupShape(0, 1 + License.entries.size)))
        License.entries.forEachIndexed { index, license ->
            SettingRow(
                title = stringResource(license.title),
                body = stringResource(license.label),
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(groupShape(index + 1, 1 + License.entries.size))
                    .clickable(role = Role.Button) { actions.open(LicenseRoute(license)) },
            )
        }
    }
}

@Composable
fun LicenseScreen(license: License) {
    val context = LocalContext.current
    // The files break lines at 80 characters. Only blank lines and rulers are kept, so the text fits the screen.
    val paragraphs = remember(license) {
        context.assets.open("licenses/${license.file}").bufferedReader().use { it.readText() }
            .split(Regex("\\R\\s*\\R|-{20,}")).map { it.trim().replace(Regex("\\s*\\R\\s*"), " ") }.filter { it.isNotEmpty() }
    }
    SubScreen(stringResource(license.label), LicenseRoute(license)) {
        for (paragraph in paragraphs) Text(paragraph, Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

/** The language chosen for the app in Android's settings, by its own name, or that it is the phone's. */
@Composable
private fun appLanguage(): String {
    val context = LocalContext.current
    val chosen = remember(LocalConfiguration.current) { context.getSystemService(LocaleManager::class.java).applicationLocales }
    if (chosen.isEmpty) return stringResource(R.string.language_system)
    val locale = chosen[0]
    return locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
}

/** A screen under Definições: title, back arrow and a column that scrolls. */
@Composable
private fun SubScreen(title: String, route: NavKey, content: @Composable () -> Unit) {
    val actions = LocalActions.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(title, Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = { actions.close(route) }) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.action_back))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(actions.snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) { content() }
    }
}

@Composable
private fun Header(@StringRes text: Int) {
    Text(
        stringResource(text),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
fun SettingRow(title: String, body: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}
