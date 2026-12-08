package dev.akkraizen.mnema.infra.autofill

import android.app.assist.AssistStructure
import android.view.autofill.AutofillId

internal class FormFields(val usernames: List<AutofillId>, val passwords: List<AutofillId>, val webDomain: String?, val packageName: String) {
    val isEmpty: Boolean
        get() = usernames.isEmpty() && passwords.isEmpty()

    companion object {
        fun parse(structure: AssistStructure): FormFields {
            val usernames = mutableListOf<AutofillId>()
            val passwords = mutableListOf<AutofillId>()
            var domain: String? = null
            fun visit(node: AssistStructure.ViewNode) {
                node.webDomain?.takeIf { it.isNotBlank() }?.let { domain = domain ?: it }
                val id = node.autofillId
                if (id != null && node.autofillType == android.view.View.AUTOFILL_TYPE_TEXT) {
                    when (FieldKind.classify(node.autofillHints?.toList().orEmpty(), node.inputType, node.idEntry, node.hint)) {
                        FieldKind.USERNAME -> usernames += id
                        FieldKind.PASSWORD -> passwords += id
                        FieldKind.OTHER -> Unit
                    }
                }
                for (index in 0 until node.childCount) visit(node.getChildAt(index))
            }
            for (index in 0 until structure.windowNodeCount) visit(structure.getWindowNodeAt(index).rootViewNode)
            return FormFields(usernames, passwords, domain, structure.activityComponent.packageName)
        }
    }
}
