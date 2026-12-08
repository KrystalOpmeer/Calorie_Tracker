package com.ecity.calorietracker.di

import javax.inject.Qualifier

/** Qualifies the dispatcher used for disk and database work. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher
