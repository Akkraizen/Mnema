package dev.akkraizen.mnema.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.browser.ExtensionInstallFailure
import dev.akkraizen.mnema.core.browser.FirefoxEdition
import dev.akkraizen.mnema.core.browser.HostRegistration
import dev.akkraizen.mnema.presentation.browser.BrowserIntent
import dev.akkraizen.mnema.presentation.browser.ExtensionInstallState
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ExtensionInstallSection(state: ExtensionInstallState, onIntent: (BrowserIntent) -> Unit) {
    val setup = state.setup
    if (!setup.supported) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.browser_install_title), style = MaterialTheme.typography.titleMedium)
        InstallMessage(state, onIntent)
        HostRow(state, onIntent)
        val bundled = setup.bundledVersion
        Text(
            when {
                bundled == null -> stringResource(Res.string.browser_install_not_bundled)
                setup.signed -> stringResource(Res.string.browser_install_version_signed, bundled)
                else -> stringResource(Res.string.browser_install_version, bundled)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        val installable = setup.installableFirefoxes
        installable.forEachIndexed { index, firefox ->
            ListItem(
                modifier = Modifier.clip(segmentShapes(index, installable.size).shape),
                headlineContent = { Text(stringResource(editionName(firefox.edition))) },
                supportingContent = { Text(firefox.executable) },
                trailingContent = {
                    Button(onClick = { onIntent(BrowserIntent.InstallIn(firefox)) }, enabled = !state.busy && bundled != null) {
                        Text(stringResource(Res.string.browser_install_button))
                    }
                },
            )
        }
        when {
            installable.isNotEmpty() && setup.signed -> Unit
            installable.isNotEmpty() -> Text(stringResource(Res.string.browser_install_signatures_hint), style = MaterialTheme.typography.bodySmall)
            setup.firefoxes.isNotEmpty() -> Text(stringResource(Res.string.browser_install_release_only), style = MaterialTheme.typography.bodyMedium)
            else -> Text(stringResource(Res.string.browser_install_no_firefox), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun HostRow(state: ExtensionInstallState, onIntent: (BrowserIntent) -> Unit) {
    val host = state.setup.host
    ListItem(
        modifier = Modifier.clip(segmentShapes(0, 1).shape),
        headlineContent = {
            Text(
                stringResource(
                    when (host) {
                        HostRegistration.MISSING -> Res.string.browser_install_host_missing
                        HostRegistration.OUTDATED -> Res.string.browser_install_host_outdated
                        HostRegistration.CURRENT -> Res.string.browser_install_host_current
                    },
                ),
            )
        },
        supportingContent = { Text(stringResource(Res.string.browser_install_host_hint)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (host != HostRegistration.MISSING) {
                    TextButton(onClick = { onIntent(BrowserIntent.RemoveHost) }, enabled = !state.busy) {
                        Text(stringResource(Res.string.browser_install_host_remove))
                    }
                }
                if (host != HostRegistration.CURRENT) {
                    TextButton(onClick = { onIntent(BrowserIntent.RegisterHost) }, enabled = !state.busy) {
                        Text(stringResource(if (host == HostRegistration.MISSING) Res.string.browser_install_host_register else Res.string.browser_install_host_update))
                    }
                }
            }
        },
    )
}

@Composable
private fun InstallMessage(state: ExtensionInstallState, onIntent: (BrowserIntent) -> Unit) {
    val failure = state.failure
    val opened = state.openedIn
    if (failure == null && opened == null) return
    val colors = if (failure != null) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
    } else {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = colors) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    failure != null -> stringResource(failureText(failure))
                    opened != null -> stringResource(Res.string.browser_install_opened, stringResource(editionName(opened.edition)))
                    else -> ""
                },
            )
            TextButton(onClick = { onIntent(BrowserIntent.DismissInstallMessage) }, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(Res.string.browser_install_dismiss))
            }
        }
    }
}

private fun editionName(edition: FirefoxEdition): StringResource = when (edition) {
    FirefoxEdition.DEVELOPER -> Res.string.browser_edition_developer
    FirefoxEdition.NIGHTLY -> Res.string.browser_edition_nightly
    FirefoxEdition.ESR -> Res.string.browser_edition_esr
    FirefoxEdition.RELEASE -> Res.string.browser_edition_release
    FirefoxEdition.ZEN -> Res.string.browser_edition_zen
}

private fun failureText(failure: ExtensionInstallFailure): StringResource = when (failure) {
    ExtensionInstallFailure.UNSUPPORTED -> Res.string.browser_install_failed_unsupported
    ExtensionInstallFailure.NOT_BUNDLED -> Res.string.browser_install_failed_not_bundled
    ExtensionInstallFailure.HOST_NOT_REGISTERED -> Res.string.browser_install_failed_host
    ExtensionInstallFailure.FIREFOX_NOT_SUPPORTED -> Res.string.browser_install_failed_firefox_unsupported
    ExtensionInstallFailure.FIREFOX_NOT_STARTED -> Res.string.browser_install_failed_firefox_not_started
    ExtensionInstallFailure.WRITE_FAILED -> Res.string.browser_install_failed_write
}
