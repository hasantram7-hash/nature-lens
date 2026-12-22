package com.example.core.network

import com.example.core.model.PublicSpeciesLookupResult
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GbifSearchResponse(
    val results: List<GbifSpeciesItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GbifSpeciesItem(
    val key: Long? = null,
    val scientificName: String? = null,
    val canonicalName: String? = null,
    val vernacularName: String? = null,
    val kingdom: String? = null,
    val order: String? = null,
    val family: String? = null,
    val rank: String? = null
)

@JsonClass(generateAdapter = true)
data class WikipediaSummaryResponse(
    val title: String? = null,
    val extract: String? = null,
    val thumbnail: WikiThumbnail? = null,
    @Json(name = "content_urls") val contentUrls: WikiContentUrls? = null
)

@JsonClass(generateAdapter = true)
data class WikiThumbnail(val source: String? = null)

@JsonClass(generateAdapter = true)
data class WikiContentUrls(val mobile: WikiMobileUrl? = null)

@JsonClass(generateAdapter = true)
data class WikiMobileUrl(val page: String? = null)

interface GbifApi {
    @GET("v1/species/search")
    suspend fun searchSpecies(
        @Query("q") query: String,
        @Query("limit") limit: Int = 12
    ): GbifSearchResponse
}

interface WikipediaRestApi {
    @GET("api/rest_v1/page/summary/{title}")
    suspend fun getSummary(@Path("title") title: String): WikipediaSummaryResponse
}

/**
 * Strictly optional, read-only public text lookup clients requiring ZERO API keys and ZERO
 * photo uploads. Only called when the user explicitly enables Optional Public Lookups or taps
 * a live lookup action. Respects Wikimedia User-Agent policy and GBIF data terms.
 */
class PublicNatureClient {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header(
                    "User-Agent",
                    "NatureLensAndroid/1.0 (https://github.com/naturelens-app; offline-first botanical guide)"
                )
                .build()
            chain.proceed(request)
        }
        .build()

    private val gbifApi: GbifApi = Retrofit.Builder()
        .baseUrl("https://api.gbif.org/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GbifApi::class.java)

    private val wikiApi: WikipediaRestApi = Retrofit.Builder()
        .baseUrl("https://en.wikipedia.org/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(WikipediaRestApi::class.java)

    suspend fun searchGbif(query: String): Result<List<PublicSpeciesLookupResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = query.trim()
                if (trimmed.length < 2) return@runCatching emptyList()
                val response = gbifApi.searchSpecies(query = trimmed, limit = 15)
                response.results
                    .filter { !it.canonicalName.isNullOrBlank() }
                    .distinctBy { it.canonicalName!!.lowercase() }
                    .map { item ->
                        PublicSpeciesLookupResult(
                            scientificName = item.canonicalName ?: item.scientificName.orEmpty(),
                            commonName = item.vernacularName,
                            family = item.family,
                            order = item.order,
                            kingdom = item.kingdom,
                            summary = null,
                            imageUrl = null,
                            imageAttribution = null,
                            imageLicense = null,
                            sourceName = "GBIF Backbone Taxonomy (CC BY 4.0)"
                        )
                    }
            }
        }

    suspend fun fetchPublicSummary(scientificName: String): Result<PublicSpeciesLookupResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val slug = scientificName.trim().replace(' ', '_')
                val summary = wikiApi.getSummary(slug)
                val gbifHit = runCatching { gbifApi.searchSpecies(scientificName, limit = 1).results.firstOrNull() }.getOrNull()
                PublicSpeciesLookupResult(
                    scientificName = scientificName,
                    commonName = summary.title?.takeUnless { it.equals(scientificName, true) }
                        ?: gbifHit?.vernacularName,
                    family = gbifHit?.family,
                    order = gbifHit?.order,
                    kingdom = gbifHit?.kingdom,
                    summary = summary.extract,
                    imageUrl = summary.thumbnail?.source,
                    imageAttribution = summary.contentUrls?.mobile?.page?.let { "Wikipedia contributors ($it)" },
                    imageLicense = "CC BY-SA 4.0",
                    sourceName = "Wikipedia REST & GBIF (public text lookup)"
                )
            }
        }
}
