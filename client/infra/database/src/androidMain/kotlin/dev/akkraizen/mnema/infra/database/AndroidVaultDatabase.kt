package dev.akkraizen.mnema.infra.database

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver

fun createAndroidVaultDatabase(context: Context, name: String = "mnema-vault.db"): MnemaDatabase =
    MnemaDatabase(AndroidSqliteDriver(MnemaDatabase.Schema, context, name))
