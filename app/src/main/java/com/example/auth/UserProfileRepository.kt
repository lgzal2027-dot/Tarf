package com.example.auth

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.flow.Flow

class UserProfileRepository(
  private val authService: AuthService,
  private val userDataService: UserDataService,
) {
  val isAuthAvailable: Boolean
    get() = authService.isAvailable

  val currentUser: AuthUserSession?
    get() = authService.currentUser

  fun observeAuthState(): Flow<AuthUserSession?> = authService.observeAuthState()

  fun observeUserProfile(uid: String): Flow<UserProfile?> = userDataService.observeUserProfile(uid)

  suspend fun signInWithGoogle(activity: Activity): Result<AuthUserSession> {
    val authResult = authService.signInWithGoogle(activity)
    val session = authResult.getOrNull() ?: return authResult
    val syncResult = userDataService.ensureUserProfile(session)
    return if (syncResult.isSuccess) {
      Result.success(session)
    } else {
      Result.failure(
        syncResult.exceptionOrNull()
          ?: IllegalStateException("تم تسجيل الدخول ولكن تعذر مزامنة الملف الشخصي في Firestore."),
      )
    }
  }

  suspend fun registerWithEmail(
    displayName: String,
    email: String,
    password: String,
  ): Result<AuthUserSession> {
    val registrationResult = authService.registerWithEmail(displayName, email, password)
    val session = registrationResult.getOrNull() ?: return registrationResult
    val syncResult = userDataService.ensureUserProfile(session)
    return if (syncResult.isSuccess) {
      Result.success(session)
    } else {
      Result.failure(
        syncResult.exceptionOrNull()
          ?: IllegalStateException("تم إنشاء الحساب ولكن تعذر حفظ الملف الشخصي في Firestore."),
      )
    }
  }

  suspend fun signInWithEmail(email: String, password: String): Result<AuthUserSession> {
    val authResult = authService.signInWithEmail(email, password)
    val session = authResult.getOrNull() ?: return authResult
    val syncResult = userDataService.ensureUserProfile(session)
    return if (syncResult.isSuccess) {
      Result.success(session)
    } else {
      Result.failure(
        syncResult.exceptionOrNull()
          ?: IllegalStateException("تم تسجيل الدخول ولكن تعذر مزامنة الملف الشخصي في Firestore."),
      )
    }
  }

  suspend fun syncCurrentProfile(session: AuthUserSession): Result<UserProfile> {
    return userDataService.ensureUserProfile(session)
  }

  suspend fun sendPasswordResetEmail(email: String): Result<Unit> =
    authService.sendPasswordResetEmail(email)

  suspend fun signOut(context: Context): Result<Unit> = authService.signOut(context)
}
