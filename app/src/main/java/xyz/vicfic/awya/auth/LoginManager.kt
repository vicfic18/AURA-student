package xyz.vicfic.awya.auth

import android.content.Context
import android.content.SharedPreferences
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LoginManager(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
    private val authService: AuthService = NetworkClient.getClient().create(AuthService::class.java)

    companion object {
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_USERNAME = "username"
    }

    fun login(username: String, password: String, onResult: (Boolean, String?) -> Unit) {
        authService.login(username, password).enqueue(object : Callback<TokenResponse> {
            override fun onResponse(call: Call<TokenResponse>, response: Response<TokenResponse>) {
                if (response.isSuccessful && response.body() != null) {
                    val token = response.body()!!.accessToken
                    saveToken(token)
                    saveUsername(username)
                    onResult(true, null)
                } else {
                    onResult(false, "Login failed: ${response.code()}")
                }
            }

            override fun onFailure(call: Call<TokenResponse>, t: Throwable) {
                onResult(false, t.message ?: "Unknown error")
            }
        })
    }

    private fun saveToken(token: String) {
        prefs.edit().putString(KEY_ACCESS_TOKEN, token).apply()
    }

    private fun saveUsername(username: String) {
        prefs.edit().putString(KEY_USERNAME, username).apply()
    }

    fun getToken(): String? {
        return prefs.getString(KEY_ACCESS_TOKEN, null)
    }

    fun getUsername(): String? {
        return prefs.getString(KEY_USERNAME, null)
    }

    fun logout() {
        prefs.edit().clear().apply()
    }

    // Deprecated: kept for compatibility if needed, but not used in new flow
    fun saveCredentials(username: String, password: String): Boolean {
        // No-op or throw, we don't save raw credentials anymore
        return false
    }
}
