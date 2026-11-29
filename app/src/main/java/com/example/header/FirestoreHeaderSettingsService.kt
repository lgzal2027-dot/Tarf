package com.example.header

import android.content.Context
import android.util.Log
import com.example.R
import com.example.auth.OperationType
import com.example.auth.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

interface HeaderSettingsDataService {
  fun observePublishedHeader(): Flow<HeaderConfig?>
  suspend fun fetchDraftHeader(): Result<HeaderConfig?>
  suspend fun saveDraftHeader(config: HeaderConfig): Result<HeaderConfig>
  suspend fun publishHeader(config: HeaderConfig, currentPublishedVersion: Int): Result<HeaderConfig>
  suspend fun discardDraftHeader(): Result<Unit>
}

class FirestoreHeaderSettingsService(
  private val db: FirebaseFirestore?,
  private val authProvider: () -> FirebaseAuth? = { runCatching { Firebase.auth }.getOrNull() },
) : HeaderSettingsDataService {

  constructor(context: Context) : this(
    db =
      runCatching {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(databaseId)
      }.onFailure { error ->
        Log.w(TAG, "Firestore unavailable for header settings; default header will be used", error)
      }.getOrNull(),
  )

  private suspend fun requireVerifiedAdminUid(): String {
    val user =
      authProvider()?.currentUser
        ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب أدمن موثّق أولاً.")
    val tokenResult = user.getIdToken(false).await()
    val claims = tokenResult.claims
    val isAdmin =
      com.example.auth.FirebaseAuthService.isVerifiedAdminIdentity(
        email = (claims["email"] as? String) ?: user.email,
        emailVerified = (claims["email_verified"] as? Boolean) ?: user.isEmailVerified,
        hasAdminCustomClaim = claims["admin"] == true,
      )
    if (!isAdmin) {
      throw SecurityException("هذه العملية مخصصة لحساب الأدمن الموثّق فقط.")
    }
    return user.uid
  }

  override fun observePublishedHeader(): Flow<HeaderConfig?> {
    val firestore = db ?: return flowOf(null)
    return flow {
      val currentUser = authProvider()?.currentUser
      if (currentUser == null || currentUser.uid.isBlank()) {
        emit(null)
        return@flow
      }
      emitAll(
        firestore
          .collection(COLLECTION_APP_SETTINGS)
          .document(DOC_PUBLISHED_HEADER)
          .snapshots()
          .map { snapshot -> HeaderConfig.fromDocument(snapshot) }
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && authProvider()?.currentUser != null) {
              handleFirestoreError(exceptionToLog, OperationType.GET, PATH_PUBLISHED_HEADER)
            }
            throw error
          },
      )
    }
  }

  override suspend fun fetchDraftHeader(): Result<HeaderConfig?> {
    val firestore =
      db ?: return Result.failure(IllegalStateException("قاعدة البيانات غير متوفرة حالياً."))
    return try {
      requireVerifiedAdminUid()
      val snapshot =
        firestore
          .collection(COLLECTION_APP_SETTINGS)
          .document(DOC_DRAFT_HEADER)
          .get()
          .await()
      Result.success(HeaderConfig.fromDocument(snapshot))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, PATH_DRAFT_HEADER)
      Result.failure(e)
    }
  }

  override suspend fun saveDraftHeader(config: HeaderConfig): Result<HeaderConfig> {
    val firestore =
      db ?: return Result.failure(IllegalStateException("قاعدة البيانات غير متوفرة حالياً."))
    return try {
      val adminUid = requireVerifiedAdminUid()
      val safeConfig = config.sanitized()
      val targetVersion = safeConfig.version.coerceAtLeast(1)
      val payload = safeConfig.toFirestoreMap(adminUid = adminUid, targetVersion = targetVersion)
      val docRef = firestore.collection(COLLECTION_APP_SETTINGS).document(DOC_DRAFT_HEADER)
      docRef.set(payload).await()
      val refreshed = runCatching { HeaderConfig.fromDocument(docRef.get().await()) }.getOrNull()
      Result.success(
        refreshed
          ?: safeConfig.copy(version = targetVersion, updatedByUid = adminUid),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, PATH_DRAFT_HEADER)
      Result.failure(e)
    }
  }

  override suspend fun publishHeader(
    config: HeaderConfig,
    currentPublishedVersion: Int,
  ): Result<HeaderConfig> {
    val firestore =
      db ?: return Result.failure(IllegalStateException("قاعدة البيانات غير متوفرة حالياً."))
    return try {
      val adminUid = requireVerifiedAdminUid()
      val safeConfig = config.sanitized()
      val publishedRef = firestore.collection(COLLECTION_APP_SETTINGS).document(DOC_PUBLISHED_HEADER)
      val draftRef = firestore.collection(COLLECTION_APP_SETTINGS).document(DOC_DRAFT_HEADER)

      val existingRemoteVersion =
        runCatching {
          HeaderConfig.fromDocument(publishedRef.get().await())?.version ?: 0
        }.getOrDefault(0)
      val nextVersion = max(max(currentPublishedVersion, existingRemoteVersion), 0) + 1
      val payload = safeConfig.toFirestoreMap(adminUid = adminUid, targetVersion = nextVersion)

      publishedRef.set(payload).await()
      // Keep draft aligned with the newly published version
      runCatching { draftRef.set(payload).await() }

      val refreshed = runCatching { HeaderConfig.fromDocument(publishedRef.get().await()) }.getOrNull()
      Result.success(
        refreshed
          ?: safeConfig.copy(version = nextVersion, updatedByUid = adminUid),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, PATH_PUBLISHED_HEADER)
      Result.failure(e)
    }
  }

  override suspend fun discardDraftHeader(): Result<Unit> {
    val firestore =
      db ?: return Result.failure(IllegalStateException("قاعدة البيانات غير متوفرة حالياً."))
    return try {
      requireVerifiedAdminUid()
      firestore
        .collection(COLLECTION_APP_SETTINGS)
        .document(DOC_DRAFT_HEADER)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, PATH_DRAFT_HEADER)
      Result.failure(e)
    }
  }

  companion object {
    private const val TAG = "HeaderSettingsData"
    const val COLLECTION_APP_SETTINGS = "app_settings"
    const val DOC_PUBLISHED_HEADER = "header"
    const val DOC_DRAFT_HEADER = "header_draft"
    const val PATH_PUBLISHED_HEADER = "$COLLECTION_APP_SETTINGS/$DOC_PUBLISHED_HEADER"
    const val PATH_DRAFT_HEADER = "$COLLECTION_APP_SETTINGS/$DOC_DRAFT_HEADER"
  }
}
