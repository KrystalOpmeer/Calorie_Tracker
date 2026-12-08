package com.ecity.calorietracker.ui.common

import android.os.Bundle
import androidx.lifecycle.SavedStateHandle
import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Sex
import com.ecity.calorietracker.domain.validation.BodyDetailsValidator
import com.ecity.calorietracker.domain.validation.BodyValidation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Raw text/selection state of the body-details form, before validation. */
data class ProfileForm(
    val name: String = "",
    val sex: Sex? = null,
    val birthYear: String = "",
    val heightCm: String = "",
    val weightKg: String = "",
    val activityLevel: ActivityLevel? = null,
    val goal: Goal? = null,
    val pace: Pace = Pace.HALF,
) {
    fun validate(currentYear: Int): BodyValidation = BodyDetailsValidator.validate(
        name, sex, birthYear, heightCm, weightKg, activityLevel, goal, pace, currentYear,
    )

    fun toBundle(): Bundle = Bundle().apply {
        putString("name", name)
        putString("sex", sex?.name)
        putString("birthYear", birthYear)
        putString("heightCm", heightCm)
        putString("weightKg", weightKg)
        putString("activity", activityLevel?.name)
        putString("goal", goal?.name)
        putString("pace", pace.name)
    }

    companion object {
        fun from(details: BodyDetails) = ProfileForm(
            name = details.name,
            sex = details.sex,
            birthYear = details.birthYear.toString(),
            heightCm = formatNumber(details.heightCm),
            weightKg = formatNumber(details.weightKg),
            activityLevel = details.activityLevel,
            goal = details.goal,
            pace = details.pace,
        )

        fun fromBundle(b: Bundle) = ProfileForm(
            name = b.getString("name").orEmpty(),
            sex = b.getString("sex")?.let(Sex::valueOf),
            birthYear = b.getString("birthYear").orEmpty(),
            heightCm = b.getString("heightCm").orEmpty(),
            weightKg = b.getString("weightKg").orEmpty(),
            activityLevel = b.getString("activity")?.let(ActivityLevel::valueOf),
            goal = b.getString("goal")?.let(Goal::valueOf),
            pace = b.getString("pace")?.let(Pace::valueOf) ?: Pace.HALF,
        )
    }
}

/** "72" for 72.0, "72.5" for 72.5. */
fun formatNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else "%.1f".format(java.util.Locale.ROOT, value)

/** Keeps a [ProfileForm] in a [SavedStateHandle] so typed input survives process death. */
class ProfileFormStore(private val handle: SavedStateHandle, private val key: String = "profileForm") {
    private val state = MutableStateFlow(handle.get<Bundle>(key)?.let(ProfileForm::fromBundle) ?: ProfileForm())
    val form: StateFlow<ProfileForm> = state.asStateFlow()

    /** True once the form has been filled at least once (survives process death). */
    val isInitialized: Boolean get() = handle.contains(key)

    fun set(value: ProfileForm) {
        state.value = value
        handle[key] = value.toBundle()
    }

    fun update(transform: (ProfileForm) -> ProfileForm) {
        state.update(transform)
        handle[key] = state.value.toBundle()
    }
}
