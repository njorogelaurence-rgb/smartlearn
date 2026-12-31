package com.smartlearn.app

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class Course(
    val id: Int, val title: String, val description: String, val instructor: String,
    val duration: String, val enrolled: Int, val modules: List<String>?, val registered: List<Int>?
)

data class Lesson(val id: Int, val course: String, val module: Int, val title: String, val notes: String)

data class Option(val i: Int, val text: String)
data class Question(val id: Int, val text: String, val options: List<Option>)
data class Result(val score: Int, val total: Int)
data class UnitContent(
    val notes: String, val link: String, val result: Result?, val minutes: Int, val count: Int,
    val seconds: Int, val saved: Map<Int, Int>, val questions: List<Question>
)
data class Answers(val answers: Map<Int, Int>)

data class Chapter(val id: Int, val title: String, val locked: Int)

data class Alert(val id: Int, val message: String, val time: String, val unitId: Int?, val fresh: Int)

interface CourseApi {
    @GET("api/alerts") suspend fun alerts(@Header("Authorization") auth: String): List<Alert>
    @POST("api/alerts/read") suspend fun readAlerts(@Header("Authorization") auth: String)
    @POST("api/units/{id}/retry") suspend fun retry(@Header("Authorization") auth: String, @Path("id") id: Int)
    @GET("api/units/{id}/chapters") suspend fun chapters(@Header("Authorization") auth: String, @Path("id") id: Int): List<Chapter>
    @Streaming @GET("api/chapters/{id}/file") suspend fun pdf(@Header("Authorization") auth: String, @Path("id") id: Int): okhttp3.ResponseBody
    @GET("api/units/{id}") suspend fun unit(@Header("Authorization") auth: String, @Path("id") id: Int): UnitContent
    @POST("api/units/{id}") suspend fun submit(@Header("Authorization") auth: String, @Path("id") id: Int, @Body body: Answers)
    @POST("api/units/{id}/save") suspend fun save(@Header("Authorization") auth: String, @Path("id") id: Int, @Body body: Answers)
    @POST("api/units/{id}/start") suspend fun start(@Header("Authorization") auth: String, @Path("id") id: Int)
    @GET("api/learning/lessons") suspend fun lessons(@Header("Authorization") auth: String): List<Lesson>
    @POST("api/courses/{id}/register/{m}") suspend fun register(@Header("Authorization") auth: String, @Path("id") id: Int, @Path("m") module: Int)
    @GET("api/courses") suspend fun all(@Header("Authorization") auth: String): List<Course>
    @GET("api/courses/{id}") suspend fun one(@Header("Authorization") auth: String, @Path("id") id: Int): Course
    @POST("api/courses/{id}/enrol") suspend fun enrol(@Header("Authorization") auth: String, @Path("id") id: Int)
}

val courseApi: CourseApi by lazy {
    Retrofit.Builder().baseUrl(BuildConfig.API_URL)
        .addConverterFactory(GsonConverterFactory.create()).build().create(CourseApi::class.java)
}
