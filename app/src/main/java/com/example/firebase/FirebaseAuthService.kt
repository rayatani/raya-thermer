package com.example.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

data class UserAuthState(
    val user: FirebaseUser? = null,
    val isGuestMode: Boolean = true,
    val isLoading: Boolean = false,
    val error: String? = null
)

class FirebaseAuthService {
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private val _authState = MutableStateFlow(
        UserAuthState(
            user = try { auth.currentUser } catch (e: Exception) { null },
            isGuestMode = try { auth.currentUser == null } catch (e: Exception) { true }
        )
    )
    val authState: StateFlow<UserAuthState> = _authState

    suspend fun signIn(email: String, password: String): Result<FirebaseUser?> {
        _authState.value = _authState.value.copy(isLoading = true, error = null)
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val user = result.user
            _authState.value = UserAuthState(user = user, isGuestMode = false, isLoading = false)
            Result.success(user)
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Authentication failed"
            _authState.value = _authState.value.copy(isLoading = false, error = err)
            Result.failure(e)
        }
    }

    suspend fun signUp(email: String, password: String): Result<FirebaseUser?> {
        _authState.value = _authState.value.copy(isLoading = true, error = null)
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val user = result.user
            _authState.value = UserAuthState(user = user, isGuestMode = false, isLoading = false)
            Result.success(user)
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Registration failed"
            _authState.value = _authState.value.copy(isLoading = false, error = err)
            Result.failure(e)
        }
    }

    fun continueAsGuest() {
        _authState.value = UserAuthState(user = null, isGuestMode = true, isLoading = false)
    }

    fun signOut() {
        try {
            auth.signOut()
        } catch (_: Exception) {}
        _authState.value = UserAuthState(user = null, isGuestMode = true, isLoading = false)
    }
}
