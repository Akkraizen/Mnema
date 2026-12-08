package dev.akkraizen.mnema.infra.browserinstall

fun interface ProcessStarter {
    fun start(command: List<String>)

    companion object {
        val SYSTEM = ProcessStarter { command ->
            ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
        }
    }
}
