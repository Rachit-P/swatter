package io.github.rachitp.swatter

import android.content.Intent
import android.content.res.Resources
import io.github.rachitp.swatter.core.HelpMessage
import io.github.rachitp.swatter.core.RankedApp

/**
 * Opens Android's share menu with a message naming the suspicious apps. Swatter has no internet permission and sends
 * nothing itself: the owner picks the app and the person, and can still cancel there.
 */
fun askForHelpIntent(res: Resources, apps: List<RankedApp>): Intent {
    val message = HelpMessage.build(
        apps,
        intro = res.getString(R.string.help_message_intro),
        badgeText = { res.getString(it.label()) },
        moreText = { res.getString(R.string.help_message_more, it) },
    )
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
    return Intent.createChooser(send, res.getString(R.string.ask_for_help))
}
