package dev.akkraizen.mnema.infra.autofill

import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.FillCallback
import android.service.autofill.FillEventHistory
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import dev.akkraizen.mnema.core.common.MnemaException
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.autofill_android.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MnemaAutofillService : AutofillService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onFillRequest(request: FillRequest, cancellationSignal: CancellationSignal, callback: FillCallback) {
        val provider = application as? AutofillSessionProvider ?: return callback.onSuccess(null)
        val structure = request.fillContexts.lastOrNull()?.structure ?: return callback.onSuccess(null)
        val fields = FormFields.parse(structure)
        if (fields.isEmpty || fields.packageName == packageName) return callback.onSuccess(null)
        val state = provider.autofillSession.state.value
        if (state !is VaultState.Unlocked) return callback.onSuccess(locked(fields, provider))
        recordSelections(provider)
        val job = scope.launch {
            val response = AutofillResponses.matches(this@MnemaAutofillService, fields, state, provider.appLinkVerifier)
            callback.onSuccess(response)
        }
        cancellationSignal.setOnCancelListener { job.cancel() }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) = callback.onSuccess()

    private fun recordSelections(provider: AutofillSessionProvider) {
        val selected = fillEventHistory?.events.orEmpty()
            .filter { it.type == FillEventHistory.Event.TYPE_DATASET_SELECTED }
            .mapNotNull { it.datasetId }
            .distinct()
        if (selected.isEmpty()) return
        scope.launch {
            selected.forEach { id -> markUsed(provider, id) }
        }
    }

    private suspend fun markUsed(provider: AutofillSessionProvider, datasetId: String) {
        try {
            provider.autofillSession.markUsed(ItemId.parse(datasetId))
        } catch (error: IllegalArgumentException) {
            return
        } catch (error: MnemaException) {
            return
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun locked(fields: FormFields, provider: AutofillSessionProvider): FillResponse {
        val ids = (fields.usernames + fields.passwords).toTypedArray()
        val presentation = AutofillResponses.presentation(this, getString(R.string.autofill_locked_title), getString(R.string.autofill_locked_subtitle))
        return FillResponse.Builder()
            .setAuthentication(ids, provider.unlockIntentSender(), presentation)
            .build()
    }
}
