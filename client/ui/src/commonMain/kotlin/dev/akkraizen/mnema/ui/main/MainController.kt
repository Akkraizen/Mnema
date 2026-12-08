package dev.akkraizen.mnema.ui.main

import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.presentation.editor.EditorIntent
import dev.akkraizen.mnema.presentation.graph.GraphIntent
import dev.akkraizen.mnema.presentation.items.ItemsIntent
import dev.akkraizen.mnema.presentation.rotation.TelegramIntent
import dev.akkraizen.mnema.presentation.rotation.WorkflowsIntent
import dev.akkraizen.mnema.presentation.settings.SettingsDialog
import dev.akkraizen.mnema.presentation.settings.SettingsIntent
import dev.akkraizen.mnema.presentation.settings.SetupStep
import dev.akkraizen.mnema.presentation.transfer.TransferIntent

internal class MainController(private val models: MainViewModels) {
    val navigator = MainNavigator(onLeave = ::leave)

    fun open(target: Destination) = navigator.open(target)

    fun backToList() = navigator.backToList()

    fun goBack() {
        when {
            navigator.current == Destination.TELEGRAM && models.telegram.state.value.selected != null -> models.telegram.onIntent(TelegramIntent.Select(null))
            navigator.current == Destination.GRAPH && models.graph.state.value.selected != null -> models.graph.onIntent(GraphIntent.Select(null))
            else -> navigator.back()
        }
    }

    fun openItem(id: ItemId) {
        models.items.onIntent(ItemsIntent.Open(id))
        open(Destination.DETAIL)
    }

    fun startNew(type: ItemType) {
        models.editor.onIntent(EditorIntent.StartNew(type))
        open(Destination.EDITOR)
    }

    fun edit(id: ItemId) {
        models.editor.onIntent(EditorIntent.StartEditing(id))
        open(Destination.EDITOR)
    }

    fun finishEditing(saved: ItemId?) {
        if (saved == null) {
            navigator.back()
            return
        }
        models.items.onIntent(ItemsIntent.Open(saved))
        navigator.replaceCurrent(Destination.DETAIL)
    }

    fun showGraph(selected: ItemId?) {
        models.graph.onIntent(GraphIntent.Select(selected))
        open(Destination.GRAPH)
    }

    fun startPasswordChange(id: ItemId) {
        models.workflows.onIntent(WorkflowsIntent.StartPasswordChange(id))
        open(Destination.WORKFLOWS)
    }

    fun startCompromise(id: ItemId) {
        models.workflows.onIntent(WorkflowsIntent.StartCompromise(id))
        open(Destination.WORKFLOWS)
    }

    fun startDeletion(id: ItemId) {
        models.workflows.onIntent(WorkflowsIntent.StartDeletion(id))
        open(Destination.WORKFLOWS)
    }

    fun openSettings() {
        models.settings.onIntent(SettingsIntent.Refresh)
        open(Destination.SETTINGS)
    }

    fun openSetupStep(step: SetupStep) {
        when (step) {
            SetupStep.EMERGENCY_KIT -> {
                models.settings.onIntent(SettingsIntent.Refresh)
                models.settings.onIntent(SettingsIntent.Open(SettingsDialog.REPLACE_RECOVERY_KEY))
                open(Destination.SETTINGS)
            }
            SetupStep.BACKUPS -> open(Destination.TRANSFER)
            SetupStep.BROWSER -> open(Destination.BROWSERS)
            SetupStep.SYNC -> open(Destination.SYNC)
        }
    }

    fun selectTab(key: String) {
        models.items.onIntent(ItemsIntent.SelectTab(key))
        if (navigator.current != Destination.LIST) backToList()
    }

    fun lock() = models.items.onIntent(ItemsIntent.Lock)

    private fun leave(left: Destination) {
        when (left) {
            Destination.DETAIL -> models.items.onIntent(ItemsIntent.Close)
            Destination.EDITOR -> models.editor.onIntent(EditorIntent.Finish)
            Destination.TRANSFER -> models.transfer.onIntent(TransferIntent.Dismiss)
            Destination.TELEGRAM -> models.telegram.onIntent(TelegramIntent.Disconnect)
            else -> {}
        }
    }
}
