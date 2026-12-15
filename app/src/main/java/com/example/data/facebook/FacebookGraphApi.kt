package com.example.data.facebook

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface FacebookGraphApi {

    @GET("me")
    suspend fun getCurrentUserProfile(
        @Query("fields") fields: String = "id,name,picture.type(large)",
        @Query("access_token") accessToken: String,
    ): Response<FbUserProfileDto>

    @GET("me/accounts")
    suspend fun getManagedPages(
        @Query("fields") fields: String = "id,name,category,fan_count,followers_count,picture.type(large),access_token",
        @Query("limit") limit: Int = 50,
        @Query("access_token") accessToken: String,
    ): Response<FbAccountsResponse>

    @GET("{pageId}")
    suspend fun getPageDetails(
        @Path("pageId") pageId: String,
        @Query("fields") fields: String = "id,name,category,fan_count,followers_count,picture.type(large)",
        @Query("access_token") accessToken: String,
    ): Response<FbPageDto>

    @GET("{pageId}/posts")
    suspend fun getRecentPosts(
        @Path("pageId") pageId: String,
        @Query("fields") fields: String = "id,message,created_time,shares,likes.summary(true),comments.summary(true)",
        @Query("limit") limit: Int = 10,
        @Query("access_token") accessToken: String,
    ): Response<FbPostsResponse>

    @FormUrlEncoded
    @POST("{pageId}/feed")
    suspend fun publishFeedPost(
        @Path("pageId") pageId: String,
        @Field("message") message: String,
        @Field("published") published: Boolean? = null,
        @Field("scheduled_publish_time") scheduledPublishTime: Long? = null,
        @Field("access_token") accessToken: String,
    ): Response<FbPublishResponse>

    @Multipart
    @POST("{pageId}/photos")
    suspend fun publishPhotoPost(
        @Path("pageId") pageId: String,
        @Part("caption") caption: RequestBody,
        @Part("access_token") accessToken: RequestBody,
        @Part("published") published: RequestBody? = null,
        @Part("scheduled_publish_time") scheduledPublishTime: RequestBody? = null,
        @Part source: MultipartBody.Part,
    ): Response<FbPublishResponse>

    @FormUrlEncoded
    @POST("me/feed")
    suspend fun publishPersonalFeedPost(
        @Field("message") message: String,
        @Field("privacy") privacy: String? = null,
        @Field("access_token") accessToken: String,
    ): Response<FbPublishResponse>

    @Multipart
    @POST("me/photos")
    suspend fun publishPersonalPhotoPost(
        @Part("caption") caption: RequestBody,
        @Part("privacy") privacy: RequestBody? = null,
        @Part("access_token") accessToken: RequestBody,
        @Part source: MultipartBody.Part,
    ): Response<FbPublishResponse>

    @FormUrlEncoded
    @POST("{pageId}/photo_stories")
    suspend fun publishPagePhotoStory(
        @Path("pageId") pageId: String,
        @Field("photo_id") photoId: String,
        @Field("access_token") accessToken: String,
    ): Response<FbStoryResponse>
}

@JsonClass(generateAdapter = true)
data class FbUserProfileDto(
    val id: String = "",
    val name: String = "",
    val picture: FbPictureWrapper? = null,
)

@JsonClass(generateAdapter = true)
data class FbAccountsResponse(
    val data: List<FbPageDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class FbPageDto(
    val id: String = "",
    val name: String = "",
    val category: String? = null,
    @Json(name = "fan_count") val fanCount: Long? = null,
    @Json(name = "followers_count") val followersCount: Long? = null,
    val picture: FbPictureWrapper? = null,
    @Json(name = "access_token") val accessToken: String? = null,
)

@JsonClass(generateAdapter = true)
data class FbPictureWrapper(
    val data: FbPictureData? = null,
)

@JsonClass(generateAdapter = true)
data class FbPictureData(
    val url: String? = null,
)

@JsonClass(generateAdapter = true)
data class FbPostsResponse(
    val data: List<FbPostDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class FbPostDto(
    val id: String = "",
    val message: String? = null,
    @Json(name = "created_time") val createdTime: String? = null,
    val shares: FbSharesDto? = null,
    val likes: FbSummaryWrapper? = null,
    val comments: FbSummaryWrapper? = null,
)

@JsonClass(generateAdapter = true)
data class FbSharesDto(
    val count: Long? = null,
)

@JsonClass(generateAdapter = true)
data class FbSummaryWrapper(
    val summary: FbTotalCountDto? = null,
)

@JsonClass(generateAdapter = true)
data class FbTotalCountDto(
    @Json(name = "total_count") val totalCount: Long? = null,
)

@JsonClass(generateAdapter = true)
data class FbPublishResponse(
    val id: String? = null,
    @Json(name = "post_id") val postId: String? = null,
)

@JsonClass(generateAdapter = true)
data class FbStoryResponse(
    @Json(name = "post_id") val postId: String? = null,
    val success: Boolean? = null,
)
