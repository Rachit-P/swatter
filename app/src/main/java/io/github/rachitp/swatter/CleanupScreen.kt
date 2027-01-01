package io.github.rachitp.swatter

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rachitp.swatter.core.Badge
import io.github.rachitp.swatter.core.CleanupState
import io.github.rachitp.swatter.core.RankedApp
import io.github.rachitp.swatter.core.Risk
import java.text.DateFormat
import java.util.Date

private val Red = Color(0xFFD32F2F)
private val Amber = Color(0xFFF57C00)
private val RedBackground = Color(0xFFFFEBEE)

@Composable
fun CleanupScreen(
    state: CleanupState,
    /** Icons are decoded off the main thread by the caller; this must be a cheap lookup. */
    iconFor: (String) -> ImageBitmap?,
    /** Called once when a row first appears, so the caller decodes icons only for rows on screen. */
    onIconNeeded: (String) -> Unit = {},
    onRemove: (String) -> Unit,
    /** The app is a device admin, so Android won't remove it until the owner switches that off in Settings. */
    onUnblockRemoval: () -> Unit = {},
    onClose: () -> Unit,
    onRetry: () -> Unit = {},
    /** The owner isn't sure what to remove and wants to send the suspicious apps to someone they trust. */
    onAskForHelp: (List<RankedApp>) -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(16.dp),
    ) {
        Text(
            stringResource(R.string.cleanup_title),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 32.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.cleanup_subtitle), fontSize = 16.sp)
        if (state is CleanupState.Ready && !state.usageAccessGranted) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.cleanup_no_usage_access),
                color = Amber,
                fontSize = 16.sp,
                modifier = Modifier.testTag("usage-warning"),
            )
        }
        Spacer(Modifier.height(12.dp))
        when {
            state is CleanupState.Scanning ->
                Text(
                    stringResource(R.string.cleanup_scanning),
                    fontSize = 20.sp,
                    modifier = Modifier.weight(1f).testTag("scanning"),
                )
            state is CleanupState.Failed ->
                Column(Modifier.weight(1f).testTag("failed")) {
                    Text(stringResource(R.string.cleanup_failed), fontSize = 20.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().height(56.dp).testTag("retry")) {
                        Text(stringResource(R.string.try_again), fontSize = 20.sp)
                    }
                }
            state is CleanupState.Ready && state.apps.isEmpty() ->
                Text(stringResource(R.string.cleanup_empty), fontSize = 20.sp, modifier = Modifier.weight(1f))
            state is CleanupState.Ready -> {
                val removeEnabled = state.pendingRemoval == null
                LazyColumn(
                    modifier = Modifier.weight(1f).testTag("app-list"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.apps, key = { it.app.packageName }) { ranked ->
                        LaunchedEffect(ranked.app.packageName) { onIconNeeded(ranked.app.packageName) }
                        AppRow(ranked, iconFor(ranked.app.packageName), removeEnabled, onRemove, onUnblockRemoval)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Side by side, so the list keeps its height on small phones. Narrow padding fits the longer label.
            val padding = PaddingValues(horizontal = 8.dp)
            if (state is CleanupState.Ready && state.apps.isNotEmpty()) {
                OutlinedButton(
                    onClick = { onAskForHelp(state.apps) },
                    contentPadding = padding,
                    modifier = Modifier.weight(1f).height(56.dp).testTag("ask-for-help"),
                ) {
                    Text(stringResource(R.string.ask_for_help), fontSize = 20.sp, maxLines = 1)
                }
            }
            OutlinedButton(onClick = onClose, contentPadding = padding, modifier = Modifier.weight(1f).height(56.dp)) {
                Text(stringResource(R.string.close), fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun AppRow(
    ranked: RankedApp,
    icon: ImageBitmap?,
    removeEnabled: Boolean,
    onRemove: (String) -> Unit,
    onUnblockRemoval: () -> Unit,
) {
    val high = ranked.risk == Risk.HIGH
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (high) RedBackground else Color(0xFFF5F5F5), shape)
            .then(if (high) Modifier.border(3.dp, Red, shape) else Modifier)
            .padding(12.dp)
            .testTag("app-${ranked.app.packageName}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Image(icon, contentDescription = null, modifier = Modifier.size(56.dp))
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(ranked.app.label, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(
                        R.string.installed_on,
                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ranked.app.installedAtMillis)),
                    ),
                    fontSize = 14.sp,
                )
            }
        }
        for (badge in ranked.badges) {
            Text(
                "⚠ " + badgeText(ranked, badge),
                color = if (high) Red else Amber,
                fontSize = 17.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        val blocked = ranked.app.isDeviceAdmin
        if (blocked) {
            Text(stringResource(R.string.unblock_hint), fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { if (blocked) onUnblockRemoval() else onRemove(ranked.app.packageName) },
            enabled = removeEnabled,
            colors = ButtonDefaults.buttonColors(containerColor = Red),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("${if (blocked) "unblock" else "remove"}-${ranked.app.packageName}"),
        ) {
            Text(stringResource(if (blocked) R.string.unblock else R.string.remove), fontSize = 22.sp, color = Color.White)
        }
    }
}

/** The badge's sentence. "Open recently" says how long ago, so the owner can match it to the pop-up they just saw. */
@Composable
private fun badgeText(ranked: RankedApp, badge: Badge): String {
    val ago = ranked.onScreenAgoMillis
    if (badge != Badge.OPEN_RECENTLY || ago == null) return stringResource(badge.label())
    val seconds = (ago / 1000).toInt()
    return when {
        seconds < 10 -> stringResource(R.string.on_screen_just_now)
        // In steps of ten: the exact second means nothing to the owner.
        seconds < 60 -> (seconds / 10 * 10).let { pluralStringResource(R.plurals.on_screen_seconds_ago, it, it) }
        else -> (seconds / 60).let { pluralStringResource(R.plurals.on_screen_minutes_ago, it, it) }
    }
}

fun Badge.label(): Int = when (this) {
    Badge.SHOWS_OVER_OTHER_APPS -> R.string.badge_overlay
    Badge.OPEN_RECENTLY -> R.string.badge_recent
    Badge.USES_LOTS_OF_SPACE -> R.string.badge_space
    Badge.HIDDEN_FROM_HOME_SCREEN -> R.string.badge_hidden
    Badge.NOT_FROM_APP_STORE -> R.string.badge_not_from_store
    Badge.BLOCKS_REMOVAL -> R.string.badge_blocks_removal
    Badge.CAN_CONTROL_PHONE -> R.string.badge_can_control
    Badge.CAN_READ_NOTIFICATIONS -> R.string.badge_reads_notifications
    Badge.REPLACED_HOME_SCREEN -> R.string.badge_replaced_home
}

@Composable
fun SwatterTheme(content: @Composable () -> Unit) = MaterialTheme(content = content)
