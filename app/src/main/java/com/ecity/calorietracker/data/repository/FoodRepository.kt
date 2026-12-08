package com.ecity.calorietracker.data.repository

import com.ecity.calorietracker.data.local.dao.FavouriteDao
import com.ecity.calorietracker.data.local.dao.FoodDao
import com.ecity.calorietracker.data.local.entity.FavouriteEntity
import com.ecity.calorietracker.data.local.entity.FoodEntity
import com.ecity.calorietracker.data.seed.CatalogSource
import com.ecity.calorietracker.di.IoDispatcher
import com.ecity.calorietracker.domain.search.SearchNormalizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Food catalogue search, favourites and custom foods. */
@Singleton
class FoodRepository @Inject constructor(
    private val foodDao: FoodDao,
    private val favouriteDao: FavouriteDao,
    private val profileRepository: ProfileRepository,
    private val catalogSource: CatalogSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    /** True once the bundled catalogue has been seeded at the current version. */
    val isCatalogReady: Flow<Boolean> =
        profileRepository.catalogVersion.map { it >= catalogSource.version }

    /** True when loading the catalogue failed and the user should be offered a retry. */
    val catalogLoadFailed: Flow<Boolean> = profileRepository.catalogLoadFailed

    /**
     * Ranked full-text search (see [FoodDao.search] for the ranking). Returns an empty list
     * for a blank query. Runs on the IO dispatcher.
     */
    suspend fun search(query: String, category: String? = null, limit: Int = SEARCH_LIMIT): List<FoodEntity> {
        val match = SearchNormalizer.buildFtsQuery(query) ?: return emptyList()
        val normalized = SearchNormalizer.normalize(query)
        return withContext(ioDispatcher) {
            foodDao.search(
                match = match,
                exact = normalized,
                prefix = escapeLike(normalized) + "%",
                category = category,
                curatedMaxId = CURATED_MAX_ID,
                limit = limit,
            )
        }
    }

    fun observeFood(id: String): Flow<FoodEntity?> = foodDao.observeById(id)

    suspend fun getFood(id: String): FoodEntity? = withContext(ioDispatcher) { foodDao.getById(id) }

    fun observeCategories(): Flow<List<String>> = foodDao.observeCategories()

    /** Largest categories, for the search filter chips. */
    fun observeTopCategories(): Flow<List<String>> = foodDao.observeTopCategories(TOP_CATEGORY_LIMIT)

    fun observeRecent(): Flow<List<FoodEntity>> = foodDao.observeRecent(RECENT_LIMIT)

    fun observeFavourites(): Flow<List<FoodEntity>> = foodDao.observeFavourites()

    fun observeIsFavourite(foodId: String): Flow<Boolean> = favouriteDao.observeIsFavourite(foodId)

    suspend fun setFavourite(foodId: String, favourite: Boolean) = withContext(ioDispatcher) {
        if (favourite) {
            favouriteDao.insert(FavouriteEntity(foodId, System.currentTimeMillis()))
        } else {
            favouriteDao.delete(foodId)
        }
    }

    fun observeCustomFoods(): Flow<List<FoodEntity>> = foodDao.observeCustomFoods()

    /** Creates a user food with the next CUSTOM-#### id and returns it. */
    suspend fun addCustomFood(
        name: String,
        servingLabel: String,
        kcalPerServing: Int,
        category: String,
    ): FoodEntity = withContext(ioDispatcher) {
        val next = (foodDao.maxCustomNumber() ?: 0) + 1
        val food = FoodEntity(
            id = "CUSTOM-%04d".format(next),
            name = name.trim(),
            cuisine = CUSTOM_CUISINE,
            category = category.trim(),
            servingLabel = servingLabel.trim(),
            kcalPerServing = kcalPerServing,
            isCustom = true,
            searchTerms = SearchNormalizer.normalize(name),
        )
        foodDao.insert(food)
        food
    }

    private fun escapeLike(value: String): String =
        // Normalised text has no punctuation, but keep LIKE wildcards literal regardless.
        value.replace("%", "").replace("_", "")

    companion object {
        const val SEARCH_LIMIT = 50
        const val RECENT_LIMIT = 20
        const val TOP_CATEGORY_LIMIT = 12

        /** Catalogue ids up to FOOD-435 are the curated local dishes and get a ranking boost. */
        const val CURATED_MAX_ID = 435
        const val CUSTOM_CUISINE = "Custom"
    }
}
