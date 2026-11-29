package com.example.auth

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
  val uid: String = "",
  val displayName: String = "",
  val email: String = "",
  val emailVerified: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class AuthUserSession(
  val uid: String,
  val displayName: String,
  val email: String,
  val emailVerified: Boolean,
  val isAdmin: Boolean = false,
)
