package net.neomenia.glideprototype

import android.content.ActivityNotFoundException
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import clipclean.android.ClipboardActions
import clipclean.android.LocalSettings
import clipclean.bridge.mobile.Mobile
import clipclean.bridge.mobile.Settings
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object ClipCleanPage {
    const val Home = "clipclean"
    const val Services = "$Home/services"
    const val Common = "$Home/common"
}

internal data class ClipCleanService(val index: Int, val isDefault: Boolean, val name: String) {
    val page: String get() = if (index < 0) ClipCleanPage.Common
        else "${ClipCleanPage.Services}/${if (isDefault) "default" else "custom"}/$index"

    fun hosts(settings: Settings): String =
        if (isDefault) settings.defaultServiceHosts(index) else settings.customServiceHosts(index)

    fun parameters(settings: Settings): String =
        if (isDefault) settings.defaultServiceParameterEntries(index) else settings.customServiceParameterEntries(index)
}

internal class ClipCleanSettingsState(val store: LocalSettings) {
    // Gomobile's generated Settings.equals considers all Settings wrappers equal.
    var settings by mutableStateOf(store.load(), referentialEqualityPolicy())
        private set
    var automatic by mutableStateOf(store.automaticallyCleanClipboard())
        private set

    val services: List<ClipCleanService> by derivedStateOf {
        buildList<ClipCleanService> {
            for (id in 0 until Mobile.siteCount()) {
                if (settings.hasDefaultService(id)) add(ClipCleanService(id, true, settings.defaultServiceName(id)))
            }
            for (index in 0 until settings.customServiceCount()) {
                add(ClipCleanService(index, false, settings.customServiceName(index)))
            }
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    fun service(page: String): ClipCleanService? = when {
        page == ClipCleanPage.Common -> ClipCleanService(-1, false, "共通設定")
        page.startsWith("${ClipCleanPage.Services}/") -> services.firstOrNull { it.page == page }
        else -> null
    }

    fun setAutomaticCleaning(enabled: Boolean) {
        store.setAutomaticallyCleanClipboard(enabled)
        automatic = enabled
    }

    fun update(change: (Settings) -> Settings) {
        val next = change(settings)
        if (!store.save(next)) throw IOException("設定を保存できませんでした")
        settings = next
    }
}

@Composable
internal fun rememberClipCleanSettings(): ClipCleanSettingsState {
    val context = LocalContext.current
    return remember(context) { ClipCleanSettingsState(LocalSettings(context)) }
}

@Composable
internal fun ClipCleanSettings(
    page: String,
    state: ClipCleanSettingsState,
    service: ClipCleanService?,
    showEditor: Boolean,
    closeEditor: () -> Unit,
    navigate: (String) -> Unit,
) {
    val context = LocalContext.current
    val update: ((Settings) -> Settings) -> Boolean = { change ->
        try {
            state.update(change)
            true
        } catch (_: Exception) {
            context.clipCleanMessage(context.getString(R.string.clipclean_settings_save_failed))
            false
        }
    }
    when (page) {
        ClipCleanPage.Home -> ClipCleanHome(
            automatic = state.automatic,
            embedded = state.settings.embeddedUrls(),
            onAutomaticChange = state::setAutomaticCleaning,
            onEmbeddedChange = { checked -> update { it.withEmbeddedUrls(checked) } },
            navigate = navigate,
        ) {
            ClipCleanReset(update)
            ClipCleanFiles(state, update)
        }
        ClipCleanPage.Services -> ClipCleanServices(state, update, navigate)
        else -> if (service != null) ClipCleanRules(state, service, update)
    }
    val adding = page == ClipCleanPage.Services
    if (showEditor && (adding || service != null)) {
        ClipCleanEditor(state, service, onDismiss = closeEditor) {
            if (adding) navigate("${ClipCleanPage.Services}/custom/${state.settings.customServiceCount() - 1}")
        }
    }
}

@Composable
internal fun ClipCleanHome(
    automatic: Boolean,
    embedded: Boolean,
    onAutomaticChange: (Boolean) -> Unit,
    onEmbeddedChange: (Boolean) -> Unit,
    navigate: (String) -> Unit,
    files: @Composable () -> Unit,
) {
    val context = LocalContext.current
    Heading(stringResource(R.string.clipclean_clipboard_section))
    Button(onClick = { ClipboardActions.cleanFromClipboard(context) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.clipclean_clean_clipboard))
    }
    SettingsSwitch(stringResource(R.string.clipclean_auto_clean_clipboard), automatic, onChange = onAutomaticChange)
    SettingsSwitch(stringResource(R.string.clipclean_embedded_urls), embedded, onChange = onEmbeddedChange)
    Heading(stringResource(R.string.clipclean_rules_section))
    SettingsLink(stringResource(R.string.clipclean_service_list)) { navigate(ClipCleanPage.Services) }
    files()
}

@Composable
private fun ClipCleanReset(update: ((Settings) -> Settings) -> Boolean) {
    var reset by rememberSaveable { mutableStateOf(false) }
    SettingsLink(stringResource(R.string.clipclean_reset_default_services)) { reset = true }
    if (reset) {
        ClipCleanConfirm(
            stringResource(R.string.clipclean_reset_default_services),
            stringResource(R.string.clipclean_reset_default_services_confirmation),
            stringResource(R.string.clipclean_reset),
            onDismiss = { reset = false },
        ) { if (update(Settings::resetDefaultServices)) reset = false }
    }
}

@Composable
private fun ClipCleanFiles(state: ClipCleanSettingsState, update: ((Settings) -> Settings) -> Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imported by remember { mutableStateOf<Settings?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val snapshot = state.settings
        scope.launch {
            ioMessage(context, "設定をファイルに保存しました", "設定をファイルに保存できませんでした") {
                state.store.writeSettings(uri, snapshot)
            }
        }
    }
    val importDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                imported = withContext(Dispatchers.IO) { state.store.readSettings(uri) }
            } catch (_: IOException) {
                context.clipCleanMessage("設定ファイルを読み込めませんでした")
            } catch (_: SecurityException) {
                context.clipCleanMessage("設定ファイルを読み込めませんでした")
            }
        }
    }
    Heading(stringResource(R.string.clipclean_settings_files))
    SettingsLink(stringResource(R.string.clipclean_export_settings)) {
        try {
            export.launch("clipclean-settings.json")
        } catch (_: ActivityNotFoundException) {
            context.clipCleanMessage("ファイルの保存先を選べません")
        }
    }
    SettingsLink(stringResource(R.string.clipclean_import_settings)) {
        try {
            importDocument.launch(arrayOf("*/*"))
        } catch (_: ActivityNotFoundException) {
            context.clipCleanMessage("設定ファイルを選べません")
        }
    }
    imported?.let { replacement ->
        ClipCleanConfirm("設定ファイルを読み込む", "現在のURL整理設定を置き換えますか？", "置き換える",
            onDismiss = { imported = null }) {
            if (update { replacement }) imported = null
        }
    }
}

private suspend fun ioMessage(context: Context, success: String, failure: String, write: () -> Unit) {
    try {
        withContext(Dispatchers.IO) { write() }
        context.clipCleanMessage(success)
    } catch (_: IOException) {
        context.clipCleanMessage(failure)
    } catch (_: SecurityException) {
        context.clipCleanMessage(failure)
    }
}

@Composable
private fun ClipCleanServices(
    state: ClipCleanSettingsState,
    update: ((Settings) -> Settings) -> Boolean,
    navigate: (String) -> Unit,
) {
    var deletePage by rememberSaveable { mutableStateOf<String?>(null) }
    ClipCleanServiceRow(stringResource(R.string.clipclean_common_service)) { navigate(ClipCleanPage.Common) }
    if (state.services.isEmpty()) Description(stringResource(R.string.clipclean_no_services))
    state.services.forEach { service ->
        ClipCleanServiceRow(service.name, onLongClick = { deletePage = service.page }) {
            navigate(service.page)
        }
    }
    deletePage?.let(state::service)?.let { service ->
        ClipCleanConfirm(
            stringResource(R.string.clipclean_delete_service),
            stringResource(R.string.clipclean_delete_service_confirmation, service.name),
            stringResource(R.string.clipclean_delete),
            onDismiss = { deletePage = null },
        ) {
            if (update {
                if (service.isDefault) it.withoutDefaultService(service.index)
                else it.withoutCustomService(service.index)
            }) deletePage = null
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ClipCleanServiceRow(name: String, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).combinedClickable(
            role = Role.Button,
            onLongClickLabel = if (onLongClick != null) stringResource(R.string.clipclean_delete_service) else null,
            onLongClick = onLongClick,
            onClick = onClick,
        ).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class ClipCleanParameter(val name: String, val detail: String?, val removed: Boolean)

@Composable
private fun ClipCleanRules(
    state: ClipCleanSettingsState,
    service: ClipCleanService,
    update: ((Settings) -> Settings) -> Boolean,
) {
    val settings = state.settings
    val id = service.index
    val common = id < 0
    val entries = if (common) settings.commonServiceParameterEntries() else service.parameters(settings)
    val parameters = entries.lineSequence().filter { it.isNotEmpty() }.mapIndexed { index, name ->
        when {
            common -> ClipCleanParameter(name, settings.commonServiceParameterDetail(index), settings.commonServiceParameterRemoved(index))
            service.isDefault -> ClipCleanParameter(name, settings.defaultServiceParameterDetail(id, index), settings.defaultServiceParameterRemoved(id, index))
            else -> ClipCleanParameter(name, null, settings.customServiceParameterRemoved(id, index))
        }
    }.toList()
    val removesUnknown = when {
        common -> settings.commonServiceRemovesUnknown()
        service.isDefault -> settings.defaultServiceRemovesUnknown(id)
        else -> settings.customServiceRemovesUnknown(id)
    }
    if (common) {
        Description(stringResource(R.string.clipclean_common_scope))
    } else {
        val hosts = service.hosts(settings).lineSequence().filter { it.isNotBlank() }.toList()
        val representative = hosts.firstOrNull { !it.startsWith('/') } ?: hosts.firstOrNull()
        if (representative != null) {
            Description(if (hosts.size == 1) representative
                else stringResource(R.string.clipclean_host_summary, representative, hosts.size - 1))
        }
        Description(stringResource(R.string.clipclean_rules_precedence))
        SettingsSwitch(
            "削除前に最終遷移先を確認する",
            if (service.isDefault) settings.defaultServiceChecksRedirect(id) else settings.customServiceChecksRedirect(id),
        ) { checked ->
            update {
                if (service.isDefault) it.withDefaultServiceChecksRedirect(id, checked)
                else it.withCustomServiceChecksRedirect(id, checked)
            }
        }
    }

    Description(stringResource(R.string.clipclean_parameter_toggle_help))
    val other = ClipCleanParameter(
        stringResource(R.string.clipclean_other_parameters),
        stringResource(R.string.clipclean_other_parameters_detail),
        removesUnknown,
    )
    val allParameters = parameters + other
    ClipCleanParameterGroup(stringResource(R.string.clipclean_remove_parameters), allParameters, true) { index ->
        update { it.moveParameter(service, index.takeIf { index < parameters.size }, false) }
    }
    ClipCleanParameterGroup(stringResource(R.string.clipclean_keep_parameters), allParameters, false) { index ->
        update { it.moveParameter(service, index.takeIf { index < parameters.size }, true) }
    }
    if (service.isDefault && id == Mobile.YouTubeSite) Description(stringResource(R.string.clipclean_always_keep_youtube_ids))
}

private fun Settings.moveParameter(service: ClipCleanService, index: Int?, remove: Boolean): Settings {
    val id = service.index
    return when {
        id < 0 -> if (index == null) withCommonServiceRemovedUnknown(remove)
            else withCommonServiceParameterRemoved(index, remove)
        service.isDefault -> if (index == null) withDefaultServiceRemovedUnknown(id, remove)
            else withDefaultServiceParameterRemoved(id, index, remove)
        else -> if (index == null) withCustomServiceRemovedUnknown(id, remove)
            else withCustomServiceParameterRemoved(id, index, remove)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ClipCleanParameterGroup(
    title: String,
    parameters: List<ClipCleanParameter>,
    removed: Boolean,
    onToggle: (Int) -> Unit,
) {
    Heading(title)
    val group = parameters.withIndex().filter { it.value.removed == removed }
    if (group.isEmpty()) Description(stringResource(R.string.clipclean_no_parameters))
    var details by rememberSaveable { mutableStateOf<Int?>(null) }
    val colors = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        group.forEach { (index, parameter) ->
            val hasDetails = !parameter.detail.isNullOrEmpty()
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (removed) colors.secondaryContainer else colors.surface,
                contentColor = if (removed) colors.onSecondaryContainer else colors.onSurface,
                border = if (removed) null else BorderStroke(1.dp, colors.outline),
            ) {
                Text(
                    parameter.name,
                    modifier = Modifier.heightIn(min = 48.dp).combinedClickable(
                        role = Role.Button,
                        onClickLabel = stringResource(if (removed) R.string.clipclean_move_to_keep else R.string.clipclean_move_to_remove),
                        onLongClickLabel = if (hasDetails) stringResource(R.string.clipclean_long_press_for_details) else null,
                        onLongClick = if (hasDetails) ({ details = index }) else null,
                        onClick = { onToggle(index) },
                    ).padding(horizontal = 12.dp, vertical = 14.dp),
                )
            }
        }
    }
    details?.let { index ->
        parameters.getOrNull(index)?.let { parameter ->
            ClipCleanDetails(parameter.name, parameter.detail.orEmpty()) { details = null }
        }
    }
}

@Composable
private fun ClipCleanEditor(
    state: ClipCleanSettingsState,
    service: ClipCleanService?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val common = service?.index == -1
    val settings = state.settings
    var name by rememberSaveable { mutableStateOf(service?.name.orEmpty()) }
    var hosts by rememberSaveable { mutableStateOf(if (common) "" else service?.hosts(settings).orEmpty()) }
    var parameters by rememberSaveable {
        mutableStateOf(if (common) settings.commonServiceEditorEntries() else service?.parameters(settings).orEmpty())
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var help by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val ruleKeyboard = KeyboardOptions(autoCorrectEnabled = false)
    val title = when {
        common -> R.string.clipclean_edit_common_service
        service == null -> R.string.clipclean_add_custom_service
        else -> R.string.clipclean_edit_service
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!common) {
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.clipclean_service_name_label)) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(hosts, { hosts = it }, label = { Text(stringResource(R.string.clipclean_service_hosts_label)) },
                        modifier = Modifier.fillMaxWidth(), keyboardOptions = ruleKeyboard, minLines = 2, maxLines = 5)
                    Description(stringResource(R.string.clipclean_service_hosts_help))
                }
                OutlinedTextField(parameters, { parameters = it },
                    label = { Text(stringResource(R.string.clipclean_service_parameters_label)) },
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = ruleKeyboard, minLines = 2, maxLines = 5)
                Description(stringResource(when {
                    common -> R.string.clipclean_common_parameters_help
                    service?.isDefault == true -> R.string.clipclean_default_parameters_help
                    else -> R.string.clipclean_service_parameters_help
                }))
                TextButton(onClick = { help = true }) { Text(stringResource(R.string.clipclean_service_regex_help_title)) }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    state.update {
                        when {
                            common -> it.withCommonServiceEditor(parameters)
                            service?.isDefault == true -> it.withDefaultService(service.index, name.trim(), hosts.trim(), parameters)
                            else -> it.withCustomService(service?.index ?: -1, name.trim(), hosts.trim(), parameters)
                        }
                    }
                    onDismiss()
                    onSaved()
                } catch (e: Exception) {
                    error = context.getString(R.string.clipclean_service_save_failed, e.message.orEmpty())
                }
            }) { Text(stringResource(if (service == null) R.string.clipclean_add else R.string.clipclean_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.clipclean_cancel)) } },
    )
    if (help) ClipCleanDetails(stringResource(R.string.clipclean_service_regex_help_title),
        stringResource(R.string.clipclean_service_regex_help_body), stringResource(R.string.clipclean_service_regex_help_back)) {
        help = false
    }
}

@Composable
private fun ClipCleanDetails(title: String, message: String, close: String = stringResource(R.string.clipclean_close), onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(close) } },
    )
}

@Composable
private fun ClipCleanConfirm(title: String, message: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.clipclean_cancel)) } },
    )
}

private fun Context.clipCleanMessage(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
