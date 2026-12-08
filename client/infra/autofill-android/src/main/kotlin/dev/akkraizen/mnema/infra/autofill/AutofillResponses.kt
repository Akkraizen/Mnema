package dev.akkraizen.mnema.infra.autofill

import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.autofill.Dataset
import android.service.autofill.FillResponse
import android.view.autofill.AutofillManager
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.vault.AssetLinks
import dev.akkraizen.mnema.core.vault.AutofillFields
import dev.akkraizen.mnema.core.vault.LoginMatcher
import dev.akkraizen.mnema.core.vault.VaultState

object AutofillResponses {
    private const val MAX_DATASETS = 10

    suspend fun authenticationResult(context: Context, request: Intent, state: VaultState.Unlocked, verifier: AppLinkVerifier): Intent? {
        val structure = assistStructure(request) ?: return null
        val fields = FormFields.parse(structure)
        if (fields.isEmpty) return null
        val response = matches(context, fields, state, verifier) ?: return null
        return Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, response)
    }

    internal suspend fun matches(context: Context, fields: FormFields, state: VaultState.Unlocked, verifier: AppLinkVerifier): FillResponse? {
        val items = matchingItems(fields, state, verifier).take(MAX_DATASETS)
        if (items.isEmpty()) return null
        val builder = FillResponse.Builder()
        for (item in items) {
            val username = AutofillFields.username(item.payload)
            val presentation = presentation(context, item.payload.title, username)
            val dataset = Dataset.Builder().setId(item.id.value)
            fields.usernames.forEach { dataset.setValue(it, AutofillValue.forText(username), presentation) }
            AutofillFields.password(item.payload)?.let { password ->
                val text = password.read { it.concatToString() }
                fields.passwords.forEach { dataset.setValue(it, AutofillValue.forText(text), presentation) }
            }
            builder.addDataset(dataset.build())
        }
        return builder.build()
    }

    private suspend fun matchingItems(fields: FormFields, state: VaultState.Unlocked, verifier: AppLinkVerifier): List<Item> {
        if (fields.webDomain != null) return LoginMatcher.matching(state.items, fields.webDomain, null)
        val explicit = LoginMatcher.matching(state.items, null, fields.packageName)
        val candidates = AssetLinks.candidateHosts(state.items, fields.packageName)
        val verified = verifier.verifiedHosts(fields.packageName, candidates.keys)
        val linked = candidates.filterKeys { it in verified }.values.flatten()
        return (explicit + linked).distinctBy { it.id }
    }

    internal fun presentation(context: Context, title: String, subtitle: String): RemoteViews =
        RemoteViews(context.packageName, android.R.layout.simple_list_item_2).apply {
            setTextViewText(android.R.id.text1, title)
            setTextViewText(android.R.id.text2, subtitle)
        }

    @Suppress("DEPRECATION")
    private fun assistStructure(intent: Intent): AssistStructure? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(AutofillManager.EXTRA_ASSIST_STRUCTURE, AssistStructure::class.java)
        } else {
            intent.getParcelableExtra(AutofillManager.EXTRA_ASSIST_STRUCTURE)
        }
}
