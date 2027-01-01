package com.smartlearn.app

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class RegisterBody(val fullName: String, val email: String, val phone: String, val regNumber: String, val password: String, val role: String = "student")
data class LoginBody(val identifier: String, val password: String, val role: String = "student")
data class Session(val token: String, val fullName: String)
data class Profile(val fullName: String)

interface Api {
    @POST("api/auth/register") suspend fun register(@Body body: RegisterBody): Session
    @POST("api/auth/login") suspend fun login(@Body body: LoginBody): Session
    @POST("api/auth/logout") suspend fun logout(@Header("Authorization") auth: String)
    @GET("api/students/profile") suspend fun profile(@Header("Authorization") auth: String): Profile
}

val api: Api by lazy {
    Retrofit.Builder().baseUrl(BuildConfig.API_URL)
        .addConverterFactory(GsonConverterFactory.create()).build().create(Api::class.java)
}
