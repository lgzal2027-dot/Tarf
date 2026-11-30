package com.example.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UserProfileUiState {
  data object SignedOut : UserProfileUiState
  data object Loading : UserProfileUiState
  data class Ready(val profile: UserProfile) : UserProfileUiState
  data class Error(val message: String) : UserProfileUiState
}

enum class AuthBannerType {
  SUCCESS,
  ERROR,
}

data class AuthBannerNotification(
  val id: Long,
  val message: String,
  val type: AuthBannerType,
)

data class AuthUiState(
  val currentUser: AuthUserSession? = null,
  val profileState: UserProfileUiState = UserProfileUiState.SignedOut,
  val isAuthBusy: Boolean = false,
  val isAccountModalOpen: Boolean = false,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val topBanner: AuthBannerNotification? = null,
)

class AuthViewModel(
  private val repository: UserProfileRepository,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      AuthUiState(
        currentUser = repository.currentUser,
        profileState =
          if (repository.currentUser != null) UserProfileUiState.Loading else UserProfileUiState.SignedOut,
      ),
    )
  val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

  private var activeProfileJob: Job? = null
  private var activeObservedUid: String? = null
  private var isAuthMutationInProgress: Boolean = false
  private var nextBannerId: Long = 0L

  init {
    observeSessionChanges()
  }

  private fun observeSessionChanges() {
    viewModelScope.launch {
      repository.observeAuthState()
        .catch { error ->
          if (error is CancellationException) throw error
          Log.w(TAG, "Auth state observation failed", error)
        }
        .collect { session ->
          if (isAuthMutationInProgress) return@collect
          if (session == null) {
            stopProfileObservation()
            _uiState.update {
              it.copy(
                currentUser = null,
                profileState = UserProfileUiState.SignedOut,
              )
            }
          } else {
            _uiState.update { it.copy(currentUser = session) }
            startProfileObservation(session)
          }
        }
    }
  }

  private fun startProfileObservation(
    session: AuthUserSession,
    skipInitialSync: Boolean = false,
  ) {
    val uid = session.uid
    if (uid.isBlank()) return
    if (activeObservedUid == uid && activeProfileJob?.isActive == true) return

    stopProfileObservation()
    activeObservedUid = uid
    _uiState.update { it.copy(profileState = UserProfileUiState.Loading) }

    activeProfileJob =
      viewModelScope.launch {
        if (!skipInitialSync) {
          repository.syncCurrentProfile(session).onFailure { error ->
            Log.w(TAG, "Initial profile sync warning: ${error.message}")
          }
        }
        repository.observeUserProfile(uid)
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user profile", rootError)
            _uiState.update {
              it.copy(
                profileState =
                  UserProfileUiState.Error(
                    rootError.localizedMessage ?: "تعذر تحميل بيانات الملف الشخصي.",
                  ),
              )
            }
          }
          .collect { profile ->
            if (profile != null) {
              _uiState.update {
                it.copy(profileState = UserProfileUiState.Ready(profile))
              }
            }
          }
      }
  }

  private fun stopProfileObservation() {
    activeProfileJob?.cancel()
    activeProfileJob = null
    activeObservedUid = null
  }

  fun openAccountModal() {
    _uiState.update {
      it.copy(
        isAccountModalOpen = true,
        statusMessage = null,
        errorMessage = null,
        topBanner = null,
      )
    }
  }

  fun closeAccountModal() {
    _uiState.update {
      it.copy(
        isAccountModalOpen = false,
        statusMessage = null,
        errorMessage = null,
        topBanner = if (it.topBanner?.type == AuthBannerType.ERROR) null else it.topBanner,
      )
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  fun dismissTopBanner(bannerId: Long? = null) {
    _uiState.update { state ->
      if (bannerId == null || state.topBanner?.id == bannerId) {
        state.copy(topBanner = null)
      } else {
        state
      }
    }
  }

  private fun createTopBanner(
    message: String,
    type: AuthBannerType,
  ): AuthBannerNotification =
    AuthBannerNotification(
      id = ++nextBannerId,
      message = message,
      type = type,
    )

  private fun resolveSignInErrorMessage(rawMessage: String?): String {
    val cleaned = rawMessage?.trim().orEmpty()
    val isNonCredentialError =
      cleaned.isNotEmpty() &&
        NON_CREDENTIAL_ERROR_KEYWORDS.any { keyword -> cleaned.contains(keyword) }
    return if (isNonCredentialError) cleaned else LOGIN_CREDENTIAL_ERROR_MESSAGE
  }

  fun signInWithGoogle(activity: Activity) {
    if (_uiState.value.isAuthBusy) return
    viewModelScope.launch {
      isAuthMutationInProgress = true
      _uiState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
      try {
        val result = repository.signInWithGoogle(activity)
        result.fold(
          onSuccess = { session ->
            _uiState.update {
              it.copy(
                currentUser = session,
                isAuthBusy = false,
                isAccountModalOpen = false,
                statusMessage = "تم تسجيل الدخول بحساب Google بنجاح.",
                errorMessage = null,
                topBanner = createTopBanner(LOGIN_SUCCESS_BANNER_MESSAGE, AuthBannerType.SUCCESS),
              )
            }
            startProfileObservation(session, skipInitialSync = true)
          },
          onFailure = { error ->
            if (error is AuthCancelledException) {
              _uiState.update { it.copy(isAuthBusy = false) }
            } else {
              val activeSession = repository.currentUser
              val msg = error.message ?: "تعذر تسجيل الدخول، يرجى المحاولة مرة أخرى."
              _uiState.update {
                it.copy(
                  currentUser = activeSession,
                  profileState =
                    if (activeSession != null) UserProfileUiState.Error(msg) else it.profileState,
                  isAuthBusy = false,
                  errorMessage = msg,
                  topBanner = createTopBanner(msg, AuthBannerType.ERROR),
                )
              }
            }
          },
        )
      } finally {
        isAuthMutationInProgress = false
      }
    }
  }

  fun registerWithEmail(displayName: String, email: String, password: String) {
    if (_uiState.value.isAuthBusy) return
    viewModelScope.launch {
      isAuthMutationInProgress = true
      _uiState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
      try {
        val result = repository.registerWithEmail(displayName, email, password)
        result.fold(
          onSuccess = { session ->
            _uiState.update {
              it.copy(
                currentUser = session,
                isAuthBusy = false,
                isAccountModalOpen = false,
                statusMessage = "تم إنشاء حسابك بنجاح.",
                errorMessage = null,
                topBanner = createTopBanner(LOGIN_SUCCESS_BANNER_MESSAGE, AuthBannerType.SUCCESS),
              )
            }
            startProfileObservation(session, skipInitialSync = true)
          },
          onFailure = { error ->
            val activeSession = repository.currentUser
            val msg = error.message ?: "تعذر إنشاء الحساب، يرجى المحاولة مرة أخرى."
            _uiState.update {
              it.copy(
                currentUser = activeSession,
                profileState =
                  if (activeSession != null) UserProfileUiState.Error(msg) else it.profileState,
                isAuthBusy = false,
                errorMessage = msg,
                topBanner = createTopBanner(msg, AuthBannerType.ERROR),
              )
            }
          },
        )
      } finally {
        isAuthMutationInProgress = false
      }
    }
  }

  fun signInWithEmail(email: String, password: String) {
    if (_uiState.value.isAuthBusy) return
    viewModelScope.launch {
      isAuthMutationInProgress = true
      _uiState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
      try {
        val result = repository.signInWithEmail(email, password)
        result.fold(
          onSuccess = { session ->
            _uiState.update {
              it.copy(
                currentUser = session,
                isAuthBusy = false,
                isAccountModalOpen = false,
                statusMessage = LOGIN_SUCCESS_BANNER_MESSAGE,
                errorMessage = null,
                topBanner = createTopBanner(LOGIN_SUCCESS_BANNER_MESSAGE, AuthBannerType.SUCCESS),
              )
            }
            startProfileObservation(session, skipInitialSync = true)
          },
          onFailure = { error ->
            val activeSession = repository.currentUser
            val msg = resolveSignInErrorMessage(error.message)
            _uiState.update {
              it.copy(
                currentUser = activeSession,
                profileState =
                  if (activeSession != null) UserProfileUiState.Error(msg) else it.profileState,
                isAuthBusy = false,
                errorMessage = msg,
                topBanner = createTopBanner(msg, AuthBannerType.ERROR),
              )
            }
          },
        )
      } finally {
        isAuthMutationInProgress = false
      }
    }
  }

  fun sendPasswordResetEmail(email: String) {
    if (_uiState.value.isAuthBusy) return
    viewModelScope.launch {
      _uiState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
      val result = repository.sendPasswordResetEmail(email)
      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              isAuthBusy = false,
              statusMessage = "تم إرسال رابط استعادة كلمة المرور إلى بريدك الإلكتروني.",
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isAuthBusy = false,
              errorMessage = error.message ?: "تعذر إرسال رابط استعادة كلمة المرور.",
            )
          }
        },
      )
    }
  }

  fun signOut(context: Context) {
    if (_uiState.value.isAuthBusy) return
    viewModelScope.launch {
      isAuthMutationInProgress = true
      _uiState.update { it.copy(isAuthBusy = true, statusMessage = null, errorMessage = null) }
      try {
        stopProfileObservation()
        val result = repository.signOut(context)
        result.fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                currentUser = null,
                profileState = UserProfileUiState.SignedOut,
                isAuthBusy = false,
                statusMessage = "تم تسجيل الخروج بنجاح.",
                errorMessage = null,
              )
            }
          },
          onFailure = { error ->
            _uiState.update {
              it.copy(
                isAuthBusy = false,
                errorMessage = error.message ?: "تعذر تسجيل الخروج.",
              )
            }
          },
        )
      } finally {
        isAuthMutationInProgress = false
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    stopProfileObservation()
  }

  companion object {
    private const val TAG = "AuthViewModel"
    const val LOGIN_SUCCESS_BANNER_MESSAGE = "تم تسجيل الدخول بنجاح"
    const val LOGIN_CREDENTIAL_ERROR_MESSAGE =
      "خطأ في الدخول، تأكد من البريد الإلكتروني أو كلمة المرور"
    private val NON_CREDENTIAL_ERROR_KEYWORDS =
      listOf("الإنترنت", "تعطيل", "محاولات كثيرة", "غير مفعّل", "تهيئة خدمة المصادقة")

    fun factory(appContext: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val authService = FirebaseAuthService()
          val userDataService = FirestoreUserDataService(appContext)
          val repository = UserProfileRepository(authService, userDataService)
          return AuthViewModel(repository) as T
        }
      }
  }
}
