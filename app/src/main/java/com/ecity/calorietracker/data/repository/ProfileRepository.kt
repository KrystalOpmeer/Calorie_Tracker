package com.ecity.calorietracker.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.ecity.calorietracker.domain.model.ActivityLevel
import com.ecity.calorietracker.domain.model.BodyDetails
import com.ecity.calorietracker.domain.model.Goal
import com.ecity.calorietracker.domain.model.Pace
import com.ecity.calorietracker.domain.model.Meal
import com.ecity.calorietracker.domain.model.Sex
import com.ecity.calorietracker.domain.model.ThemeMode
import com.ecity.calorietracker.domain.model.UserProfile
import com.ecity.calorietracker.domain.reminder.MealReminder
import com.ecity.calorietracker.domain.reminder.ReminderSchedule
import com.ecity.calorietracker.domain.reminder.ReminderSettings
import com.ecity.calorietracker.domain.target.TargetBreakdown
import com.ecity.calorietracker.domain.target.TargetCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalTime
import java.time.Year
import javax.inject.Inject
import javax.inject.Singleton

/** User profile, daily target and app settings, stored in Preferences DataStore. */
@Singleton
class ProfileRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
) {
    /** Version of the food catalogue currently in the database; 0 = never seeded. */
    val catalogVersion: Flow<Int> = dataStore.data.map { it[Keys.CATALOG_VERSION] ?: 0 }

    /** True after loading the bundled catalogue failed for good; cleared on retry or success. */
    val catalogLoadFailed: Flow<Boolean> =
        dataStore.data.map { it[Keys.CATALOG_FAILED] == true }.distinctUntilChanged()

    suspend fun setCatalogLoadFailed(failed: Boolean) {
        dataStore.edit { it[Keys.CATALOG_FAILED] = failed }
    }

    /** True once onboarding has been completed. */
    val isOnboarded: Flow<Boolean> =
        dataStore.data.map { it[Keys.ONBOARDED] == true }.distinctUntilChanged()

    /** The saved profile, or null before onboarding. */
    val profile: Flow<UserProfile?> = dataStore.data.map { it.toProfile() }.distinctUntilChanged()

    /** Daily calorie target; [DEFAULT_TARGET_KCAL] until onboarding sets one. */
    val targetKcal: Flow<Int> = dataStore.data.map { it[Keys.TARGET_KCAL] ?: DEFAULT_TARGET_KCAL }

    /** Meal reminder settings (off by default). */
    val reminderSettings: Flow<ReminderSettings> = dataStore.data.map { prefs ->
        ReminderSettings(
            enabled = prefs[Keys.REMINDERS_ENABLED] == true,
            meals = Meal.entries.map { meal ->
                MealReminder(
                    meal = meal,
                    enabled = prefs[Keys.reminderOn(meal)] ?: true,
                    time = prefs[Keys.reminderMinute(meal)]
                        ?.let { LocalTime.of(it / 60, it % 60) }
                        ?: ReminderSchedule.defaultTime(meal),
                )
            },
        )
    }.distinctUntilChanged()

    /** Light/dark appearance setting. */
    val themeMode: Flow<ThemeMode> = dataStore.data
        .map { prefs -> ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME] } ?: ThemeMode.SYSTEM }
        .distinctUntilChanged()

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    suspend fun setMealReminderEnabled(meal: Meal, enabled: Boolean) {
        dataStore.edit { it[Keys.reminderOn(meal)] = enabled }
    }

    suspend fun setMealReminderTime(meal: Meal, time: LocalTime) {
        dataStore.edit { it[Keys.reminderMinute(meal)] = time.hour * 60 + time.minute }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME] = mode.name }
    }

    fun currentYear(): Int = Year.now(clock).value

    /** Target breakdown for [details] at today's age. */
    fun breakdownFor(details: BodyDetails): TargetBreakdown = TargetCalculator.calculate(details, currentYear())

    suspend fun setCatalogVersion(version: Int) {
        dataStore.edit { it[Keys.CATALOG_VERSION] = version }
    }

    /** Saves onboarding answers and the accepted (or user-typed) target. */
    suspend fun completeOnboarding(details: BodyDetails, targetKcal: Int, targetIsManual: Boolean) {
        dataStore.edit {
            it.writeDetails(details)
            it[Keys.TARGET_KCAL] = targetKcal
            it[Keys.TARGET_MANUAL] = targetIsManual
            it[Keys.ONBOARDED] = true
        }
    }

    /**
     * Saves edited body details and goal. A calculated target is recalculated automatically;
     * a manual target is kept. Returns the target now in effect.
     */
    suspend fun updateDetails(details: BodyDetails): Int {
        var target = 0
        dataStore.edit {
            it.writeDetails(details)
            if (it[Keys.TARGET_MANUAL] != true) it[Keys.TARGET_KCAL] = breakdownFor(details).target
            target = it[Keys.TARGET_KCAL] ?: DEFAULT_TARGET_KCAL
        }
        return target
    }

    /** Replaces the target with the calculated one and clears the manual flag. */
    suspend fun recalculateTarget(): Int? {
        val details = profile.first()?.details ?: return null
        val target = breakdownFor(details).target
        dataStore.edit {
            it[Keys.TARGET_KCAL] = target
            it[Keys.TARGET_MANUAL] = false
        }
        return target
    }

    suspend fun setManualTarget(kcal: Int) {
        dataStore.edit {
            it[Keys.TARGET_KCAL] = kcal
            it[Keys.TARGET_MANUAL] = true
        }
    }

    /** Weight check-in accepted: stores the new profile weight and recalculates the target. */
    suspend fun updateWeightAndRecalculate(weightKg: Double): Int? {
        val details = profile.first()?.details ?: return null
        val updated = details.copy(weightKg = weightKg)
        val target = breakdownFor(updated).target
        dataStore.edit {
            it.writeDetails(updated)
            it[Keys.TARGET_KCAL] = target
            it[Keys.TARGET_MANUAL] = false
        }
        return target
    }

    private fun MutablePreferences.writeDetails(d: BodyDetails) {
        this[Keys.NAME] = d.name
        this[Keys.SEX] = d.sex.name
        this[Keys.BIRTH_YEAR] = d.birthYear
        this[Keys.HEIGHT_CM] = d.heightCm
        this[Keys.WEIGHT_KG] = d.weightKg
        this[Keys.ACTIVITY] = d.activityLevel.name
        this[Keys.GOAL] = d.goal.name
        this[Keys.PACE] = d.pace.kgPerWeek
    }

    private fun Preferences.toProfile(): UserProfile? {
        if (this[Keys.ONBOARDED] != true) return null
        val details = BodyDetails(
            name = this[Keys.NAME].orEmpty(),
            sex = enumOrNull<Sex>(this[Keys.SEX]) ?: return null,
            birthYear = this[Keys.BIRTH_YEAR] ?: return null,
            heightCm = this[Keys.HEIGHT_CM] ?: return null,
            weightKg = this[Keys.WEIGHT_KG] ?: return null,
            activityLevel = enumOrNull<ActivityLevel>(this[Keys.ACTIVITY]) ?: return null,
            goal = enumOrNull<Goal>(this[Keys.GOAL]) ?: return null,
            pace = Pace.fromKgPerWeek(this[Keys.PACE] ?: Pace.HALF.kgPerWeek),
        )
        return UserProfile(
            details = details,
            targetKcal = this[Keys.TARGET_KCAL] ?: DEFAULT_TARGET_KCAL,
            targetIsManual = this[Keys.TARGET_MANUAL] == true,
        )
    }

    private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
        name?.let { n -> enumValues<E>().firstOrNull { it.name == n } }

    private object Keys {
        val CATALOG_VERSION = intPreferencesKey("catalogVersion")
        val CATALOG_FAILED = booleanPreferencesKey("catalogLoadFailed")
        val ONBOARDED = booleanPreferencesKey("onboardingComplete")
        val NAME = stringPreferencesKey("name")
        val SEX = stringPreferencesKey("sex")
        val BIRTH_YEAR = intPreferencesKey("birthYear")
        val HEIGHT_CM = doublePreferencesKey("heightCm")
        val WEIGHT_KG = doublePreferencesKey("weightKg")
        val ACTIVITY = stringPreferencesKey("activityLevel")
        val GOAL = stringPreferencesKey("goal")
        val PACE = doublePreferencesKey("paceKgPerWeek")
        val TARGET_KCAL = intPreferencesKey("targetKcal")
        val TARGET_MANUAL = booleanPreferencesKey("targetIsManual")
        val REMINDERS_ENABLED = booleanPreferencesKey("remindersEnabled")
        val THEME = stringPreferencesKey("themeMode")
        fun reminderOn(meal: Meal) = booleanPreferencesKey("reminder_${meal.name}_on")
        fun reminderMinute(meal: Meal) = intPreferencesKey("reminder_${meal.name}_minute")
    }

    companion object {
        const val DEFAULT_TARGET_KCAL = 2000
    }
}
