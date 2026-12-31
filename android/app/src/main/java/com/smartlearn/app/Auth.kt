package com.smartlearn.app

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import retrofit2.HttpException

fun validateRegistration(b: RegisterBody, confirm: String): String? = when {
    b.fullName.trim().length < 3 -> "Enter your full name."
    !Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+").matches(b.email.trim()) -> "Enter a valid email address."
    !Regex("\\+?\\d{9,15}").matches(b.phone.trim()) -> "Enter a valid phone number."
    b.password.length < 8 -> "Password needs at least 8 characters."
    b.password != confirm -> "Passwords do not match."
    else -> null
}

class AuthViewModel(private val tokens: TokenStore) : ViewModel() {
    private var token by mutableStateOf(tokens.load())
    val signedIn get() = token != null
    val bearer get() = "Bearer $token"
    var role by mutableStateOf("student")
    var name by mutableStateOf("")
        private set
    var error by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
        private set

    private fun run(block: suspend () -> Unit) {
        if (busy) return
        busy = true; error = null
        viewModelScope.launch {
            try { block() }
            catch (e: HttpException) {
                error = runCatching { JSONObject(e.response()!!.errorBody()!!.string()).getString("error") }
                    .getOrDefault("Server error (${e.code()}).")
            } catch (e: Exception) { error = "Cannot reach the server. Check your internet." }
            busy = false
        }
    }

    private fun start(s: Session, remember: Boolean) {
        if (remember) tokens.save(s.token) else tokens.clear()
        name = s.fullName; token = s.token
    }

    fun login(id: String, password: String, remember: Boolean) =
        run { start(api.login(LoginBody(id.trim(), password, role)), remember) }

    fun register(body: RegisterBody, confirm: String) {
        error = validateRegistration(body, confirm)
        if (error == null) run { start(api.register(body), true) }
    }

    fun loadProfile() = run {
        try { name = api.profile("Bearer $token").fullName }
        catch (e: HttpException) { if (e.code() == 401) logout() else throw e }
    }

    fun logout() {
        val old = token
        tokens.clear(); token = null; name = ""
        viewModelScope.launch { runCatching { api.logout("Bearer $old") } }
    }
}
