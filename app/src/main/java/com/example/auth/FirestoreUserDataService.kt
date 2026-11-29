package com.example.auth

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

interface UserDataService {
  fun observeUserProfile(uid: String): Flow<UserProfile?>
  suspend fun ensureUserProfile(session: AuthUserSession): Result<UserProfile>
}

class FirestoreUserDataService(
  private val db: FirebaseFirestore?,
  private val authProvider: () -> FirebaseAuth? = { runCatching { Firebase.auth }.getOrNull() },
) : UserDataService {

  constructor(context: Context) : this(
    db =
      runCatching {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(databaseId)
      }.onFailure { error ->
        Log.w(TAG, "Firestore unavailable", error)
      }.getOrNull(),
  )

  private val profileWriteMutex = Mutex()

  private fun requireAuthenticatedUser(expectedUid: String): Pair<String, Boolean> {
    val user =
      authProvider()?.currentUser
        ?: throw IllegalStateException("يرجى تسجيل الدخول قبل الوصول إلى بيانات الحساب.")
    check(user.uid == expectedUid) { "لا يمكنك الوصول إلى حساب مستخدم آخر." }
    return user.uid to user.isEmailVerified
  }

  override fun observeUserProfile(uid: String): Flow<UserProfile?> {
    val firestore = db ?: return flowOf(null)
    if (uid.isBlank()) return flowOf(null)
    val path = "$USERS_COLLECTION/$uid"
    return flow {
      requireAuthenticatedUser(uid)
      emitAll(
        firestore.collection(USERS_COLLECTION).document(uid)
          .snapshots()
          .map { snapshot ->
            if (!snapshot.exists()) {
              null
            } else {
              snapshot.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
              )
            }
          }
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && authProvider()?.currentUser?.uid == uid) {
              handleFirestoreError(exceptionToLog, OperationType.GET, path)
            }
            throw error
          },
      )
    }
  }

  override suspend fun ensureUserProfile(session: AuthUserSession): Result<UserProfile> =
    profileWriteMutex.withLock {
      val firestore =
        db ?: return@withLock Result.failure(IllegalStateException("قاعدة بيانات المستخدمين غير متوفرة حالياً."))
      val path = "$USERS_COLLECTION/${session.uid}"
      try {
        val (uid, fallbackVerified) = requireAuthenticatedUser(session.uid)
        val firebaseUser = authProvider()?.currentUser
        val tokenClaims =
          runCatching { firebaseUser?.getIdToken(false)?.await()?.claims }.getOrNull().orEmpty()
        val claimEmail = (tokenClaims["email"] as? String)?.trim()
        val claimVerified = tokenClaims["email_verified"] as? Boolean
        val trustedEmail =
          (claimEmail ?: firebaseUser?.email?.trim().orEmpty()).take(MAX_EMAIL_LENGTH)
        val verifiedFromAuth = claimVerified ?: fallbackVerified
        val safeName = session.displayName.trim().ifEmpty { "مستخدم" }.take(MAX_DISPLAY_NAME_LENGTH)
        val docRef = firestore.collection(USERS_COLLECTION).document(uid)
        val snapshot = docRef.get().await()

        if (!snapshot.exists()) {
          val createPayload =
            mapOf(
              "uid" to uid,
              "displayName" to safeName,
              "email" to trustedEmail,
              "emailVerified" to verifiedFromAuth,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
        docRef.set(createPayload).await()
        val createdSnapshot = docRef.get().await()
        val createdProfile =
          createdSnapshot.toObject(
            UserProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
            ?: UserProfile(
              uid = uid,
              displayName = safeName,
              email = trustedEmail,
              emailVerified = verifiedFromAuth,
            )
        Result.success(createdProfile)
      } else {
        val existingProfile =
          snapshot.toObject(
            UserProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        docRef
          .update(
            mapOf(
              "email" to trustedEmail,
              "emailVerified" to verifiedFromAuth,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          .await()
        Result.success(
          existingProfile?.copy(
            email = trustedEmail,
            emailVerified = verifiedFromAuth,
          )
            ?: UserProfile(
              uid = uid,
              displayName = safeName,
              email = trustedEmail,
              emailVerified = verifiedFromAuth,
            ),
        )
      }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, path)
        Result.failure(e)
      }
    }

  companion object {
    private const val TAG = "FirestoreUserData"
    const val USERS_COLLECTION = "users"
    const val MAX_DISPLAY_NAME_LENGTH = 80
    const val MAX_EMAIL_LENGTH = 254
  }
}
