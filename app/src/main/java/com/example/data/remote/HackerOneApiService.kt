package com.example.data.remote

import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

interface GitHubBountyApi {
    @GET
    suspend fun fetchProgramsJson(@Url rawUrl: String): List<BountyTargetProgramDto>

    @Headers("Accept: application/vnd.github+json")
    @GET("repos/arkadiyt/bounty-targets-data/commits")
    suspend fun fetchRecentCommits(
        @Query("path") path: String = "data/hackerone_data.json",
        @Query("per_page") perPage: Int = 12
    ): List<GitHubCommitDto>
}

interface HackerOneGraphQlApi {
    @Headers(
        "Content-Type: application/json",
        "Accept: application/json"
    )
    @POST("graphql")
    suspend fun fetchHacktivity(@Body body: GraphQlRequest): HacktivityResponseDto
}

object NetworkModule {
    const val HACKERONE_RAW_LATEST =
        "https://raw.githubusercontent.com/arkadiyt/bounty-targets-data/main/data/hackerone_data.json"

    fun rawCommitUrl(sha: String): String =
        "https://raw.githubusercontent.com/arkadiyt/bounty-targets-data/$sha/data/hackerone_data.json"

    val moshi: Moshi by lazy {
        Moshi.Builder().build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "BountyPulse-Android/1.0")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    val gitHubApi: GitHubBountyApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GitHubBountyApi::class.java)
    }

    val hackerOneApi: HackerOneGraphQlApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://hackerone.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(HackerOneGraphQlApi::class.java)
    }

    fun buildHacktivityRequest(count: Int = 25): GraphQlRequest = GraphQlRequest(
        operationName = "HacktivityPageQuery",
        variables = HacktivityVariables(
            querystring = "",
            count = count,
            orderBy = HacktivityOrderBy(
                field = "latest_disclosed_at",
                direction = "DESC"
            )
        ),
        query = """
            query HacktivityPageQuery(
              ${'$'}querystring: String,
              ${'$'}orderBy: HacktivityItemOrderInput,
              ${'$'}where: FiltersHacktivityItemFilterInput,
              ${'$'}count: Int
            ) {
              hacktivity_items(
                first: ${'$'}count
                query: ${'$'}querystring
                order_by: ${'$'}orderBy
                where: ${'$'}where
              ) {
                nodes {
                  __typename
                  ... on HacktivityDocument {
                    id
                    report {
                      id
                      title
                      substate
                      severity_rating
                      url
                      disclosed_at
                      team {
                        handle
                        name
                      }
                    }
                  }
                }
              }
            }
        """.trimIndent()
    )
}
