package website.sessions.core.model

/**
 * A session's door age rule, read from its activity's age requirement
 * (`registration.restrictions.age`): a [Minimum] when `checkedAtDoor` is set and `minimumAge` is,
 * [None] otherwise — no chip, no checkbox. The same rule as the web's and Swift's reader.
 */
sealed interface AdmissionAge {
    /** No rule: nothing is shown and checkout asks nothing. */
    data object None : AdmissionAge

    /** [age] or older, with photo ID at the door; checkout asks the buyer to confirm it. */
    data class Minimum(val age: Int) : AdmissionAge

    companion object {
        /** The rule an activity's age requirement names. */
        fun of(minimumAge: Int?, checkedAtDoor: Boolean): AdmissionAge =
            if (checkedAtDoor && minimumAge != null) Minimum(minimumAge) else None
    }
}

/** Whether checkout must ask the buyer to confirm the rule (`ageRuleAccepted`). */
val AdmissionAge.requiresConfirmation: Boolean get() = this is AdmissionAge.Minimum
