package com.guaracode.evofit.presentation.ui.feature.authentication.google

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.guaracode.evofit.core.common.ActivityTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "EvoFit_Google"
private const val STAGING_WEB_CLIENT_ID = "1061635064350-hgo89rhls33epj3mj8j0snmde9ddc9bd.apps.googleusercontent.com"

actual class GoogleSignInHandler(private val context: Context) {

    private val credentialManager = CredentialManager.create(context)

    actual suspend fun signIn(): Result<String> = withContext(Dispatchers.Main) {
        try {
            val activity: Activity = ActivityTracker.currentActivity
                ?: context.findActivity()
                ?: return@withContext Result.failure(IllegalStateException("Contexto de Activity é necessário para o Google Sign-In"))

            val serverClientId = getServerClientId(activity)
            Log.d(TAG, "Using serverClientId: $serverClientId with Activity: ${activity.localClassName}")

            val googleIdOption: GetGoogleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                context = activity,
                request = request
            )

            handleSignIn(result)
        } catch (e: GetCredentialException) {
            Log.e(TAG, "GetCredentialException during signIn: type=${e.type}, message=${e.message}", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Exception during signIn: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun getServerClientId(ctx: Context): String {
        val packagesToTry = listOf(
            ctx.packageName,
            "com.guaracode.evofit",
            "com.guaracode.evofit.staging",
            "com.evofit.shared",
            ctx.packageName.removeSuffix(".staging")
        ).distinct()

        for (pkg in packagesToTry) {
            val resId = ctx.resources.getIdentifier("default_web_client_id", "string", pkg)
            if (resId != 0) {
                val client = ctx.getString(resId)
                if (client.isNotEmpty() && 
                    client != "default_web_client_id" && 
                    !client.contains("m7f5b4h9q8p9") &&
                    !client.contains("YOUR_PRODUCTION_WEB_CLIENT_ID")
                ) {
                    Log.d(TAG, "Found valid serverClientId in package '$pkg': $client")
                    return client
                }
            }
        }
        
        if (ctx.packageName.endsWith(".staging")) {
            Log.d(TAG, "Using STAGING_WEB_CLIENT_ID fallback: $STAGING_WEB_CLIENT_ID")
            return STAGING_WEB_CLIENT_ID
        }

        Log.e(TAG, "Production Web Client ID missing. Configure default_web_client_id in production/res/values/auth_config.xml")
        return STAGING_WEB_CLIENT_ID
    }

    private fun handleSignIn(result: GetCredentialResponse): Result<String> {
        val credential = result.credential
        Log.d(TAG, "handleSignIn credential type: ${credential.type}")

        return when {
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL -> {
                try {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    Log.d(TAG, "GoogleIdTokenCredential created successfully from data")
                    Result.success(googleIdTokenCredential.idToken)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to parse GoogleIdTokenCredential", e)
                    Result.failure(e)
                }
            }
            else -> {
                Result.failure(Exception("Tipo de credencial inválido: ${credential.type}"))
            }
        }
    }

    actual suspend fun signOut() {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {}
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
