package dev.akkraizen.mnema.core.model

object ItemTerm {
    fun requireValid(noExpiry: Boolean, dateMillis: Long?, yearly: YearlyDate?, renewalDays: Int?, monthly: MonthlyDate? = null) {
        RenewalPeriod.requireValid(renewalDays)
        require(!noExpiry || (dateMillis == null && yearly == null && monthly == null && renewalDays == null)) { "A term without expiry has no date and no renewal period" }
        require(listOfNotNull(dateMillis, yearly, monthly).size <= 1) { "A term has one date: full, yearly or monthly" }
    }
}
