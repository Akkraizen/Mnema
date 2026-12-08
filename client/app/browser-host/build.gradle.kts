plugins {
    id("mnema.jvm.library")
    application
}

application {
    mainClass.set("dev.akkraizen.mnema.app.browserhost.BrowserHostKt")
    applicationName = "mnema-browser-host"
}
