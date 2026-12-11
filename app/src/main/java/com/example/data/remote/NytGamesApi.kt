package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

interface NytGamesApi {
    @GET("Eyefyre/NYT-Connections-Answers/main/connections.json")
    suspend fun getConnectionsGames(): List<RemoteConnectionsGame>

    @GET("MoritzHayden/wordle-prophecy/main/words.json")
    suspend fun getWordleProphecyWords(): List<String>

    @GET("MoritzHayden/wordle-prophecy/main/words.txt")
    suspend fun getWordleProphecyWordsTxt(): ResponseBody

    @GET("https://www.nytimes.com/svc/wordle/v2/{date}.json")
    suspend fun getWordleSolutionByDate(@Path("date") date: String): NytWordleResponse

    companion object {
        private const val BASE_URL = "https://raw.githubusercontent.com/"

        fun create(): NytGamesApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()

            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(NytGamesApi::class.java)
        }
    }
}
