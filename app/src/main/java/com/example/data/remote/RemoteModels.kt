package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RemoteConnectionsCategory(
    @Json(name = "category") val category: String? = null,
    @Json(name = "title") val title: String? = null,
    @Json(name = "group") val group: String? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "members") val members: List<String>? = null,
    @Json(name = "words") val words: List<String>? = null,
    @Json(name = "items") val items: List<String>? = null,
    @Json(name = "level") val level: Int? = null
) {
    fun getResolvedTitle(): String = title ?: category ?: group ?: name ?: description ?: "CATEGORY"
    fun getResolvedWords(): List<String> = words ?: members ?: items ?: emptyList()
}

@JsonClass(generateAdapter = true)
data class RemoteConnectionsGame(
    @Json(name = "id") val id: Int? = 0,
    @Json(name = "date") val date: String? = null,
    @Json(name = "answers") val answers: List<RemoteConnectionsCategory>? = null,
    @Json(name = "categories") val categories: List<RemoteConnectionsCategory>? = null,
    @Json(name = "groups") val groups: List<RemoteConnectionsCategory>? = null
) {
    fun getResolvedCategories(): List<RemoteConnectionsCategory> =
        answers ?: categories ?: groups ?: emptyList()
}

@JsonClass(generateAdapter = true)
data class NytWordleResponse(
    @Json(name = "id") val id: Int? = null,
    @Json(name = "solution") val solution: String,
    @Json(name = "print_date") val printDate: String? = null,
    @Json(name = "days_since_launch") val daysSinceLaunch: Int? = null
)
