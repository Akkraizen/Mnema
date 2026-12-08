package dev.akkraizen.mnema.infra.desktopupdate

import java.io.IOException
import java.nio.file.Path
import java.util.Base64
import java.util.concurrent.TimeUnit

class PowerShellAuthenticodeReader(private val timeoutSeconds: Long = 60) : AuthenticodeReader {
    override fun validThumbprint(file: Path): String? {
        val process = try {
            ProcessBuilder(powerShell(), "-NoProfile", "-NonInteractive", "-EncodedCommand", ENCODED_SCRIPT)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .apply { environment()[FILE_VARIABLE] = file.toAbsolutePath().toString() }
                .start()
        } catch (error: IOException) {
            return null
        }
        process.outputStream.close()
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return null
        }
        if (process.exitValue() != 0) return null
        return parse(process.inputStream.bufferedReader().use { it.readText() })
    }

    private fun powerShell(): String =
        System.getenv("SystemRoot")?.let { "$it\\System32\\WindowsPowerShell\\v1.0\\powershell.exe" } ?: "powershell.exe"

    companion object {
        private const val FILE_VARIABLE = "MNEMA_AUTHENTICODE_FILE"
        private const val VALID_STATUS = "Valid"
        private val THUMBPRINT = Regex("[0-9A-F]{40,128}")
        private const val SCRIPT = "\$s = Get-AuthenticodeSignature -LiteralPath \$env:$FILE_VARIABLE; " +
            "[Console]::Out.Write([string]\$s.Status + '|' + [string]\$s.SignerCertificate.Thumbprint)"
        private val ENCODED_SCRIPT: String = Base64.getEncoder().encodeToString(SCRIPT.toByteArray(Charsets.UTF_16LE))

        fun parse(output: String): String? {
            val parts = output.trim().split('|')
            if (parts.size != 2 || parts[0] != VALID_STATUS) return null
            return parts[1].trim().uppercase().takeIf(THUMBPRINT::matches)
        }
    }
}
