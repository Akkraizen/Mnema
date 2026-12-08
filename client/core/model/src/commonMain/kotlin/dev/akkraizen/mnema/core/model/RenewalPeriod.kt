package dev.akkraizen.mnema.core.model

object RenewalPeriod {
    val DAYS = 1..3650

    fun requireValid(days: Int?) {
        require(days == null || days in DAYS) { "A renewal period is between 1 and 3650 days" }
    }
}
