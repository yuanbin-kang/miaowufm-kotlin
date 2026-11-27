package com.miaowufm.player.data.api

import androidx.annotation.Keep

import com.miaowufm.player.data.model.ApiResponse
import com.miaowufm.player.data.model.LoginData
import com.miaowufm.player.data.model.BackendHealthData
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.GET
import retrofit2.http.POST

@Keep
interface PublicApiService {
    @GET("health")
    suspend fun getHealth(): BackendHealthData

    @POST("api/client/session")
    suspend fun clientSession(
        @Header("X-App-Key") appKey: String,
        @Body body: Map<String, String>
    ): ApiResponse<LoginData>
}
