package com.example

import android.app.Activity
import android.content.Context
import com.example.auth.AuthInputValidator
import com.example.auth.AuthService
import com.example.auth.AuthUserSession
import com.example.auth.AuthViewModel
import com.example.auth.FirebaseAuthService
import com.example.auth.UserDataService
import com.example.auth.UserProfile
import com.example.auth.UserProfileRepository
import com.example.auth.UserProfileUiState
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private data class FakeStoredAccount(
  val uid: String,
  val displayName: String,
  val email: String,
  val password: String?,
  val emailVerified: Boolean,
  val isAdmin: Boolean = false,
) {
  fun toSession(): AuthUserSession =
    AuthUserSession(
      uid = uid,
      displayName = displayName,
      email = email,
      emailVerified = emailVerified,
      isAdmin = isAdmin,
    )
}

private class FakeAuthService : AuthService {
  private val sessionFlow = MutableStateFlow<AuthUserSession?>(null)
  private val accountsByEmail = mutableMapOf<String, FakeStoredAccount>()
  private var nextUidNumber = 1

  var lastResetEmail: String? = null
  var shouldFailReset = false
  var nextGoogleEmail: String = "khaled@example.com"
  var nextGoogleName: String = "خالد"
  var nextGoogleAdminClaim: Boolean = false

  override val isAvailable: Boolean = true
  override val currentUser: AuthUserSession?
    get() = sessionFlow.value

  override fun observeAuthState(): Flow<AuthUserSession?> = sessionFlow

  override suspend fun signInWithGoogle(activity: Activity): Result<AuthUserSession> {
    val key = nextGoogleEmail.lowercase()
    val isAdmin =
      FirebaseAuthService.isVerifiedAdminIdentity(
        email = nextGoogleEmail,
        emailVerified = true,
        hasAdminCustomClaim = nextGoogleAdminClaim,
      )
    val account =
      accountsByEmail[key]?.copy(isAdmin = isAdmin)
        ?: FakeStoredAccount(
          uid = "uid_google_${nextUidNumber++}",
          displayName = nextGoogleName,
          email = nextGoogleEmail,
          password = null,
          emailVerified = true,
          isAdmin = isAdmin,
        ).also { accountsByEmail[key] = it }

    val session = account.toSession()
    sessionFlow.value = session
    return Result.success(session)
  }

  override suspend fun registerWithEmail(
    displayName: String,
    email: String,
    password: String,
  ): Result<AuthUserSession> {
    AuthInputValidator.validateDisplayName(displayName)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateEmail(email)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateNewPassword(password)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    val trimmedEmail = email.trim()
    val key = trimmedEmail.lowercase()
    if (accountsByEmail.containsKey(key)) {
      return Result.failure(IllegalStateException("هذا البريد الإلكتروني مسجّل مسبقاً."))
    }
    val account =
      FakeStoredAccount(
        uid = "uid_email_${nextUidNumber++}",
        displayName = displayName.trim(),
        email = trimmedEmail,
        password = password,
        emailVerified = false,
        isAdmin = false,
      )
    accountsByEmail[key] = account
    val session = account.toSession()
    sessionFlow.value = session
    return Result.success(session)
  }

  override suspend fun signInWithEmail(email: String, password: String): Result<AuthUserSession> {
    AuthInputValidator.validateEmail(email)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateLoginPassword(password)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    val account =
      accountsByEmail[email.trim().lowercase()]
        ?: return Result.failure(IllegalStateException("لم يتم العثور على حساب مرتبط بهذا البريد الإلكتروني."))
    if (account.password == null || account.password != password) {
      return Result.failure(IllegalStateException("البريد الإلكتروني أو كلمة المرور غير صحيحة."))
    }
    val session = account.toSession()
    sessionFlow.value = session
    return Result.success(session)
  }

  override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
    AuthInputValidator.validateEmail(email)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    if (shouldFailReset) {
      return Result.failure(IllegalStateException("تعذر الإرسال"))
    }
    lastResetEmail = email.trim()
    return Result.success(Unit)
  }

  override suspend fun signOut(context: Context): Result<Unit> {
    sessionFlow.value = null
    return Result.success(Unit)
  }
}

private class FakeUserDataService : UserDataService {
  private val profilesFlow = MutableStateFlow<Map<String, UserProfile>>(emptyMap())

  override fun observeUserProfile(uid: String): Flow<UserProfile?> =
    profilesFlow.map { it[uid] }

  override suspend fun ensureUserProfile(session: AuthUserSession): Result<UserProfile> {
    val existing = profilesFlow.value[session.uid]
    val profile =
      existing?.copy(
        email = session.email,
        emailVerified = session.emailVerified,
        updatedAt = Timestamp.now(),
      )
        ?: UserProfile(
          uid = session.uid,
          displayName = session.displayName,
          email = session.email,
          emailVerified = session.emailVerified,
          createdAt = Timestamp.now(),
          updatedAt = Timestamp.now(),
        )
    profilesFlow.value = profilesFlow.value + (session.uid to profile)
    return Result.success(profile)
  }

  fun storedProfile(uid: String): UserProfile? = profilesFlow.value[uid]

  fun totalStoredProfiles(): Int = profilesFlow.value.size
}

@Suppress("UNCHECKED_CAST")
private fun <T> allocateStub(clazz: Class<T>): T {
  val unsafeClass = Class.forName("sun.misc.Unsafe")
  val theUnsafeField = unsafeClass.getDeclaredField("theUnsafe")
  theUnsafeField.isAccessible = true
  val unsafe = theUnsafeField.get(null)
  val allocateInstance = unsafeClass.getMethod("allocateInstance", Class::class.java)
  return allocateInstance.invoke(unsafe, clazz) as T
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val stubActivity: Activity by lazy { allocateStub(Activity::class.java) }
  private val stubContext: Context by lazy { stubActivity }

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun google_sign_in_establishes_session_syncs_profile_and_grants_admin_only_to_authorized_identity() =
    runTest {
      val authService = FakeAuthService()
      val userDataService = FakeUserDataService()
      val vm = AuthViewModel(UserProfileRepository(authService, userDataService))

      // Regular Google user is NOT admin
      authService.nextGoogleEmail = "user@example.com"
      authService.nextGoogleName = "خالد"
      vm.signInWithGoogle(stubActivity)
      advanceUntilIdle()

      val regularSession = vm.uiState.value.currentUser
      assertNotNull(regularSession)
      assertEquals("خالد", regularSession!!.displayName)
      assertFalse(regularSession.isAdmin)
      assertNull(vm.uiState.value.errorMessage)
      assertNotNull(userDataService.storedProfile(regularSession.uid))

      // Sign out clears session
      vm.signOut(stubContext)
      advanceUntilIdle()
      assertNull(vm.uiState.value.currentUser)
      assertEquals(UserProfileUiState.SignedOut, vm.uiState.value.profileState)

      // Bootstrap admin email with verified Google sign-in receives isAdmin = true
      authService.nextGoogleEmail = FirebaseAuthService.BOOTSTRAP_ADMIN_EMAIL
      authService.nextGoogleName = "الأدمن"
      vm.signInWithGoogle(stubActivity)
      advanceUntilIdle()

      val adminSession = vm.uiState.value.currentUser
      assertNotNull(adminSession)
      assertTrue(adminSession!!.isAdmin)
    }

  @Test
  fun register_with_email_creates_session_and_saves_firestore_profile() = runTest {
    val authService = FakeAuthService()
    val userDataService = FakeUserDataService()
    val vm = AuthViewModel(UserProfileRepository(authService, userDataService))

    vm.registerWithEmail("سارة العلي", "sara@example.com", "StrongPass123")
    advanceUntilIdle()

    val session = vm.uiState.value.currentUser
    assertNotNull(session)
    assertFalse(session!!.emailVerified)
    assertFalse(session.isAdmin)
    assertFalse(vm.uiState.value.isAuthBusy)
    assertNull(vm.uiState.value.errorMessage)

    val stored = userDataService.storedProfile(session.uid)
    assertNotNull(stored)
    assertEquals("سارة العلي", stored!!.displayName)
    assertEquals("sara@example.com", stored.email)
    assertNotNull(stored.createdAt)
  }

  @Test
  fun register_rejects_blank_name_invalid_email_and_weak_password() = runTest {
    val authService = FakeAuthService()
    val userDataService = FakeUserDataService()
    val vm = AuthViewModel(UserProfileRepository(authService, userDataService))

    vm.registerWithEmail("   ", "ahmed@example.com", "StrongPass123")
    advanceUntilIdle()
    assertNull(vm.uiState.value.currentUser)
    assertNotNull(vm.uiState.value.errorMessage)

    vm.registerWithEmail("أحمد", "bad-email", "StrongPass123")
    advanceUntilIdle()
    assertNull(vm.uiState.value.currentUser)
    assertNotNull(vm.uiState.value.errorMessage)

    vm.registerWithEmail("أحمد", "ahmed@example.com", "12345")
    advanceUntilIdle()
    assertNull(vm.uiState.value.currentUser)
    assertNotNull(vm.uiState.value.errorMessage)

    vm.registerWithEmail("أحمد", "ahmed@example.com", "onlyletters")
    advanceUntilIdle()
    assertNull(vm.uiState.value.currentUser)
    assertNotNull(vm.uiState.value.errorMessage)
    assertEquals(0, userDataService.totalStoredProfiles())
  }

  @Test
  fun email_login_rejects_wrong_password_and_succeeds_after_sign_out() = runTest {
    val authService = FakeAuthService()
    val userDataService = FakeUserDataService()
    val vm = AuthViewModel(UserProfileRepository(authService, userDataService))

    vm.registerWithEmail("عمر", "omar@example.com", "Secret2026")
    advanceUntilIdle()
    val createdUid = vm.uiState.value.currentUser!!.uid
    val originalCreatedAt = userDataService.storedProfile(createdUid)!!.createdAt

    vm.signOut(stubContext)
    advanceUntilIdle()
    assertNull(vm.uiState.value.currentUser)
    assertEquals(UserProfileUiState.SignedOut, vm.uiState.value.profileState)

    vm.signInWithEmail("omar@example.com", "WrongPass999")
    advanceUntilIdle()
    assertNull(vm.uiState.value.currentUser)
    assertNotNull(vm.uiState.value.errorMessage)

    vm.signInWithEmail("omar@example.com", "Secret2026")
    advanceUntilIdle()
    assertEquals(createdUid, vm.uiState.value.currentUser?.uid)
    assertNull(vm.uiState.value.errorMessage)
    assertEquals(originalCreatedAt, userDataService.storedProfile(createdUid)?.createdAt)
    assertEquals(1, userDataService.totalStoredProfiles())
  }

  @Test
  fun password_reset_validates_email_and_sends_when_valid() = runTest {
    val authService = FakeAuthService()
    val userDataService = FakeUserDataService()
    val vm = AuthViewModel(UserProfileRepository(authService, userDataService))

    vm.sendPasswordResetEmail("")
    advanceUntilIdle()
    assertNotNull(vm.uiState.value.errorMessage)
    assertNull(authService.lastResetEmail)

    vm.sendPasswordResetEmail("not-an-email")
    advanceUntilIdle()
    assertNotNull(vm.uiState.value.errorMessage)
    assertNull(authService.lastResetEmail)

    vm.sendPasswordResetEmail("user@example.com")
    advanceUntilIdle()
    assertNull(vm.uiState.value.errorMessage)
    assertNotNull(vm.uiState.value.statusMessage)
    assertEquals("user@example.com", authService.lastResetEmail)
  }

  @Test
  fun email_login_closes_modal_and_emits_success_and_error_top_banners() = runTest {
    val authService = FakeAuthService()
    val userDataService = FakeUserDataService()
    val vm = AuthViewModel(UserProfileRepository(authService, userDataService))

    vm.registerWithEmail("عمر", "omar@example.com", "Secret2026")
    advanceUntilIdle()
    vm.signOut(stubContext)
    advanceUntilIdle()

    vm.openAccountModal()
    assertTrue(vm.uiState.value.isAccountModalOpen)

    // Invalid credentials keep modal open and emit red error top banner
    vm.signInWithEmail("omar@example.com", "WrongPass999")
    advanceUntilIdle()
    assertTrue(vm.uiState.value.isAccountModalOpen)
    val errorBanner = vm.uiState.value.topBanner
    assertNotNull(errorBanner)
    assertEquals(com.example.auth.AuthBannerType.ERROR, errorBanner!!.type)
    assertEquals(AuthViewModel.LOGIN_CREDENTIAL_ERROR_MESSAGE, errorBanner.message)

    // Valid credentials close modal to reveal main screen and emit green success top banner
    vm.signInWithEmail("omar@example.com", "Secret2026")
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isAccountModalOpen)
    val successBanner = vm.uiState.value.topBanner
    assertNotNull(successBanner)
    assertEquals(com.example.auth.AuthBannerType.SUCCESS, successBanner!!.type)
    assertEquals(AuthViewModel.LOGIN_SUCCESS_BANNER_MESSAGE, successBanner.message)

    // Dismissing with stale ID keeps current banner; dismissing with active ID clears it
    vm.dismissTopBanner(errorBanner.id)
    assertEquals(successBanner, vm.uiState.value.topBanner)
    vm.dismissTopBanner(successBanner.id)
    assertNull(vm.uiState.value.topBanner)
  }
}
