package com.smartlearn.app

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class Course(
    val id: Int, val title: String, val description: String, val instructor: String,
    val duration: String, val enrolled: Int, val modules: List<String>?
)

interface CourseApi {
    @GET("api/courses") suspend fun all(@Header("Authorization") auth: String): List<Course>
    @GET("api/courses/{id}") suspend fun one(@Header("Authorization") auth: String, @Path("id") id: Int): Course
    @POST("api/courses/{id}/enrol") suspend fun enrol(@Header("Authorization") auth: String, @Path("id") id: Int)
}

val courseApi: CourseApi by lazy {
    Retrofit.Builder().baseUrl(BuildConfig.API_URL)
        .addConverterFactory(GsonConverterFactory.create()).build().create(CourseApi::class.java)
}
