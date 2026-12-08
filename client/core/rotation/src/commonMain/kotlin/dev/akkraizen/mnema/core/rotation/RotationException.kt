package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.MnemaException

sealed class RotationException(message: String) : MnemaException(message) {
    class NotFound : RotationException("the workflow does not exist")

    class InvalidAccount : RotationException("the item does not fit this workflow")

    class AlreadyRunning : RotationException("this item already has a workflow in progress")

    class WrongStep : RotationException("the workflow is not at the step this action belongs to")
}
