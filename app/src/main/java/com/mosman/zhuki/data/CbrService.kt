package com.mosman.zhuki.data

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query

interface CbrService {
    @GET("xml_metall.asp")
    suspend fun metall(
        @Query("date_req1") from: String,
        @Query("date_req2") to: String
    ): ResponseBody
}