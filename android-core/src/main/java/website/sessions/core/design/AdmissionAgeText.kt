package website.sessions.core.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import website.sessions.core.R
import website.sessions.core.model.AdmissionAge

/** The buyer's chip: "19+"; null when the session has no rule. */
@Composable
fun admissionAgeChipLabel(age: AdmissionAge): String? = when (age) {
    AdmissionAge.None -> null
    is AdmissionAge.Minimum -> stringResource(R.string.admission_age_minimum, age.age)
}

/** The line under the chip: photo ID at the door, for a minimum age only. */
@Composable
fun admissionAgePhotoIdLine(age: AdmissionAge): String? =
    if (age is AdmissionAge.Minimum) stringResource(R.string.admission_age_photo_id) else null

/**
 * The line above the checkout checkbox, the web's prompt: "19+ · Photo ID required at the door",
 * from the chip and the photo-ID line (the separator is the same in every locale).
 */
@Composable
fun admissionAgePrompt(age: AdmissionAge.Minimum): String =
    "${admissionAgeChipLabel(age)} · ${stringResource(R.string.admission_age_photo_id)}"

/**
 * The checkout checkbox's label for a minimum age: the buyer alone for one ticket, the whole
 * party for two or more.
 */
@Composable
fun admissionAgeConfirmLabel(age: AdmissionAge.Minimum, tickets: Int): String =
    stringResource(if (tickets > 1) R.string.admission_age_confirm_party else R.string.admission_age_confirm_one, age.age)

/** The staff check-in badge: "19+ · Check ID"; null when the session has no rule. */
@Composable
fun admissionAgeCheckInLabel(age: AdmissionAge): String? = when (age) {
    AdmissionAge.None -> null
    is AdmissionAge.Minimum -> stringResource(R.string.admission_age_check_id, age.age)
}
