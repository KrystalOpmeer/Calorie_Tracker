package com.ecity.calorietracker.data.seed

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.Reader
import javax.inject.Inject

/** Where the bundled food catalogue comes from. Abstracted so tests can feed sample rows. */
interface CatalogSource {
    /** Version of the bundled catalogue. Bump when `foods.csv` changes to trigger a re-seed. */
    val version: Int

    fun open(): Reader
}

class AssetCatalogSource @Inject constructor(
    @ApplicationContext private val context: Context,
) : CatalogSource {
    override val version: Int = CATALOG_VERSION

    override fun open(): Reader = context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8)

    companion object {
        const val ASSET_NAME = "foods.csv"

        /** Bump this whenever app/src/main/assets/foods.csv is replaced. */
        const val CATALOG_VERSION = 1
    }
}
