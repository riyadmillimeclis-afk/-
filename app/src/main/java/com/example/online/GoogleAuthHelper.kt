package com.example.online

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.ui.theme.BrassGold
import com.example.ui.theme.EspressoBg
import com.example.ui.theme.IvoryText
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return null
    return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

suspend fun attemptAutoSignIn(context: Context): Boolean {
    if (FirebaseApp.getApps(context).isEmpty()) return false
    if (Firebase.auth.currentUser != null) return true
    val activity = context.findActivity() ?: return false
    return try {
        val webClientId = resolveDefaultWebClientId(context) ?: return false
        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        val result = credentialManager.getCredential(context = activity, request = request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            true
        } else {
            false
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: NoCredentialException) {
        false
    } catch (_: GetCredentialCancellationException) {
        false
    } catch (e: Exception) {
        Log.w("GoogleAuth", "Auto sign-in skipped", e)
        false
    }
}

suspend fun signInWithGoogle(context: Context): Result<String> {
    if (FirebaseApp.getApps(context).isEmpty()) {
        return Result.failure(IllegalStateException("Онлайн-режим не настроен в этой сборке APK (отсутствует google-services.json)"))
    }
    val activity = context.findActivity()
        ?: return Result.failure(IllegalStateException("Не удалось открыть окно входа Google"))
    return try {
        val webClientId = resolveDefaultWebClientId(context)
            ?: return Result.failure(IllegalStateException("Онлайн-режим не настроен в этой сборке APK (не найден default_web_client_id)"))
        val credentialManager = CredentialManager.create(activity)
        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        val result = credentialManager.getCredential(context = activity, request = request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val authResult = Firebase.auth
                .signInWithCredential(GoogleAuthProvider.getCredential(googleCred.idToken, null))
                .await()
            val name = authResult.user?.displayName?.takeIf { it.isNotBlank() } ?: "Игрок"
            Result.success(name)
        } else {
            Result.failure(IllegalStateException("Получен неподдерживаемый тип учётных данных"))
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w("GoogleAuth", "User cancelled Google Sign-In", e)
        Result.failure(e)
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialException) {
        Log.e("GoogleAuth", "Credential Manager error", e)
        Result.failure(IllegalStateException("Не удалось войти через Google. Проверьте подключение."))
    } catch (e: Exception) {
        Log.e("GoogleAuth", "Firebase Google Sign-In error", e)
        Result.failure(IllegalStateException(e.message ?: "Ошибка авторизации Google"))
    }
}

suspend fun signOutGoogle(context: Context) {
    withContext(NonCancellable) {
        runCatching {
            val credentialManager = CredentialManager.create(context.applicationContext)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
        runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                Firebase.auth.signOut()
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BrassGold),
        colors = ButtonDefaults.buttonColors(
            containerColor = BrassGold,
            contentColor = EspressoBg,
            disabledContainerColor = BrassGold.copy(alpha = 0.55f),
            disabledContentColor = EspressoBg,
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("google_sign_in_button"),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = EspressoBg,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    tint = EspressoBg,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isLoading) "Вход…" else "Войти через Google",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = if (isLoading) EspressoBg else EspressoBg,
            )
        }
    }
}
