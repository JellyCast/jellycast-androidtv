package nl.jellycast.tv.feature.server

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import nl.jellycast.tv.R
import nl.jellycast.tv.core.designsystem.component.AuthButton
import nl.jellycast.tv.core.designsystem.component.AuthHeading
import nl.jellycast.tv.core.designsystem.component.AuthLayout
import nl.jellycast.tv.core.designsystem.component.AuthText
import nl.jellycast.tv.core.designsystem.theme.JellyCastTheme

@Composable
fun ServerUnreachableScreen(
    serverName: String,
    isChecking: Boolean,
    onRetry: () -> Unit,
    onChangeServer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val retryRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { retryRequester.requestFocus() }
    AuthLayout(modifier = modifier) {
        AuthHeading(stringResource(R.string.server_unreachable_title, serverName))
        AuthText(stringResource(R.string.server_unreachable_subtitle), minLines = 2)
        val buttonModifier = Modifier.align(Alignment.CenterHorizontally)
        // Stays clickable while checking, so the focus has no reason to move to the other button.
        AuthButton(
            text =
                stringResource(
                    if (isChecking) R.string.server_checking else R.string.action_retry,
                ),
            onClick = { if (!isChecking) onRetry() },
            icon = painterResource(R.drawable.ic_restart),
            modifier = buttonModifier.focusRequester(retryRequester),
        )
        AuthButton(
            text = stringResource(R.string.settings_change_server),
            onClick = onChangeServer,
            modifier = buttonModifier,
        )
    }
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun ServerUnreachableScreenPreview() {
    JellyCastTheme {
        ServerUnreachableScreen(
            serverName = "home server",
            isChecking = false,
            onRetry = {},
            onChangeServer = {},
        )
    }
}
