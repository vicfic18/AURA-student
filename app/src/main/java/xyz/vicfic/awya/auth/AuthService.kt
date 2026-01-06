package xyz.vicfic.awya.auth

import retrofit2.Call
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

interface AuthService {
    @FormUrlEncoded
    @POST("api/v1/login/access-token")
    fun login(
        @Field("username") username: String,
        @Field("password") password: String
    ): Call<TokenResponse>
}
