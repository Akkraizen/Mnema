package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.CalendarDate

object EmergencyKit {
    const val FILE_NAME = "mnema-emergency-kit.html"

    fun render(text: EmergencyKitText, recoveryKey: String, serverAddress: String?, created: CalendarDate): String = buildString {
        append("<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\">")
        append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'\">")
        append("<title>").append(escape(text.title)).append("</title><style>")
        append(STYLE)
        append("</style></head><body>")
        append("<h1>").append(escape(text.title)).append("</h1>")
        append("<p>").append(escape(text.introduction)).append("</p>")
        append("<p class=\"muted\">").append(escape(text.createdLabel)).append(": ").append(created.formatDayMonthYear()).append("</p>")
        field(text.recoveryKeyLabel) {
            append("<div class=\"key\">")
            recoveryKey.split('-').chunked(GROUPS_PER_LINE).forEach { line -> append("<div>").append(escape(line.joinToString("-"))).append("</div>") }
            append("</div>")
        }
        field(text.serverLabel) {
            val server = serverAddress?.takeIf { it.isNotBlank() }
            if (server == null) append("<div class=\"blank\">").append(escape(text.serverMissing)).append("</div>")
            else append("<div class=\"value\">").append(escape(server)).append("</div>")
        }
        field(text.passwordLabel) { append("<div class=\"blank\"></div>") }
        append("<h2>").append(escape(text.stepsTitle)).append("</h2><ol>")
        text.steps.forEach { append("<li>").append(escape(it)).append("</li>") }
        append("</ol><p class=\"warning\">").append(escape(text.warning)).append("</p></body></html>\n")
    }

    fun escape(value: String): String = buildString(value.length) {
        value.forEach { char ->
            when (char) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(char)
            }
        }
    }

    private inline fun StringBuilder.field(label: String, content: StringBuilder.() -> Unit) {
        append("<section><h3>").append(escape(label)).append("</h3>")
        content()
        append("</section>")
    }

    private const val GROUPS_PER_LINE = 4

    private const val STYLE = "body{font-family:system-ui,sans-serif;max-width:720px;margin:32px auto;padding:0 24px;color:#111}" +
        "h1{font-size:28px;margin-bottom:4px}h2{font-size:18px;margin-top:28px}h3{font-size:14px;margin:0 0 6px;text-transform:uppercase;letter-spacing:.04em;color:#444}" +
        "section{border:1px solid #999;border-radius:8px;padding:12px 16px;margin:12px 0}.key{font-family:ui-monospace,monospace;font-size:20px;line-height:1.6}" +
        ".value{font-family:ui-monospace,monospace;font-size:16px}.blank{min-height:28px;border-bottom:1px dashed #999;color:#777}" +
        ".muted{color:#555}.warning{border-left:4px solid #b00;padding-left:12px}li{margin:6px 0}@media print{body{margin:0}}"
}
