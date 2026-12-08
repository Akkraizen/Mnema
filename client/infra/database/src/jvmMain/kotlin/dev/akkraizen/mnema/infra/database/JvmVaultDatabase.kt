package dev.akkraizen.mnema.infra.database

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties

fun createJvmVaultDatabase(file: File?): MnemaDatabase {
    file?.parentFile?.mkdirs()
    val url = if (file == null) JdbcSqliteDriver.IN_MEMORY else "jdbc:sqlite:${file.absolutePath}"
    val properties = Properties().apply { setProperty("foreign_keys", "true") }
    return MnemaDatabase(JdbcSqliteDriver(url, properties, MnemaDatabase.Schema))
}
