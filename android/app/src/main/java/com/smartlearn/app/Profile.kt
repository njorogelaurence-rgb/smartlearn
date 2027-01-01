package com.smartlearn.app

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class Me(val fullName: String, val email: String, val phone: String, val regNumber: String, val courseId: Int,
    val course: String, val module: Int, val intake: String, val gender: String, val emergency: String, val role: Int)
data class MeUpdate(val regNumber: String, val courseId: Int, val module: Int, val intake: String, val gender: String, val emergency: String)
data class Progress(val id: Int, val done: Int, val percent: Int)

data class Password(val password: String)

interface ProfileApi {
    @POST("api/me/delete") suspend fun delete(@Header("Authorization") auth: String, @Body body: Password)
    @GET("api/me") suspend fun me(@Header("Authorization") auth: String): Me
    @POST("api/me") suspend fun update(@Header("Authorization") auth: String, @Body body: MeUpdate)
    @GET("api/progress") suspend fun progress(@Header("Authorization") auth: String): List<Progress>
    @POST("api/units/{id}/done") suspend fun done(@Header("Authorization") auth: String, @Path("id") id: Int)
}

val profileApi: ProfileApi by lazy {
    Retrofit.Builder().baseUrl(BuildConfig.API_URL)
        .addConverterFactory(GsonConverterFactory.create()).build().create(ProfileApi::class.java)
}
