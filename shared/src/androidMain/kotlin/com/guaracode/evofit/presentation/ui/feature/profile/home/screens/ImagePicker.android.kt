package com.guaracode.evofit.presentation.ui.feature.profile.home.screens

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

private const val TAG = "EvoFit_Profile"

class AndroidImagePickerLauncher(
    private val context: Context,
    private val galleryLauncher: androidx.activity.result.ActivityResultLauncher<PickVisualMediaRequest>,
    private val cameraLauncher: androidx.activity.result.ActivityResultLauncher<Uri>,
    private val getTempUri: () -> Uri?
) : ImagePickerLauncher {
    override fun launchGallery() {
        Log.d(TAG, "launchGallery called")
        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    override fun launchCamera() {
        Log.d(TAG, "launchCamera called")
        val uri = getTempUri()
        if (uri != null) {
            Log.d(TAG, "launching camera with uri: $uri")
            cameraLauncher.launch(uri)
        } else {
            Log.e(TAG, "Failed to generate camera temp URI")
            Toast.makeText(
                context,
                "Não foi possível iniciar a câmera. Tente selecionar da galeria.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}

@Composable
actual fun rememberImagePickerLauncher(onImageSelected: (String) -> Unit): ImagePickerLauncher {
    val context = LocalContext.current
    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val saveUriToInternalStorage: (Uri) -> String? = { uri ->
        try {
            Log.d(TAG, "saveUriToInternalStorage started for uri: $uri")
            val inputStream = context.contentResolver.openInputStream(uri)
            context.filesDir.listFiles { file -> file.name.startsWith("profile_picture") }?.forEach {
                it.delete()
            }
            val profileFile = File(context.filesDir, "profile_picture_${System.currentTimeMillis()}.jpg").apply {
                parentFile?.mkdirs()
            }
            if (inputStream != null) {
                FileOutputStream(profileFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
                Log.d(TAG, "Image saved successfully to: ${profileFile.absolutePath}")
                profileFile.absolutePath
            } else {
                Log.e(TAG, "inputStream is null for uri: $uri")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error saving image to internal storage", e)
            null
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        Log.d(TAG, "galleryLauncher result uri: $uri")
        uri?.let {
            val localPath = saveUriToInternalStorage(it)
            Log.d(TAG, "galleryLauncher saved localPath: $localPath")
            if (localPath != null) {
                onImageSelected(localPath)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        logCameraResult(success, tempPhotoUri, saveUriToInternalStorage, onImageSelected)
    }

    return remember(galleryLauncher, cameraLauncher, context) {
        AndroidImagePickerLauncher(
            context = context,
            galleryLauncher = galleryLauncher,
            cameraLauncher = cameraLauncher,
            getTempUri = {
                val uri = createTempCameraUri(context)
                tempPhotoUri = uri
                Log.d(TAG, "Generated temp camera uri: $uri")
                uri
            }
        )
    }
}

private fun createTempCameraUri(context: Context): Uri? {
    // 1st attempt: MediaStore (bypasses FileProvider meta-data issues on Xiaomi/Dual Apps)
    try {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.TITLE, "profile_temp_${System.currentTimeMillis()}")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        }
        val mediaStoreUri = context.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        )
        if (mediaStoreUri != null) {
            return mediaStoreUri
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to create MediaStore Uri, attempting FileProvider fallback", e)
    }

    // 2nd attempt: FileProvider with try-catch
    return try {
        val file = File(context.cacheDir, "images/profile_temp.jpg").apply {
            parentFile?.mkdirs()
        }
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    } catch (e: Exception) {
        Log.e(TAG, "Failed to create FileProvider Uri", e)
        null
    }
}

private fun logCameraResult(
    success: Boolean,
    tempPhotoUri: Uri?,
    saveUriToInternalStorage: (Uri) -> String?,
    onImageSelected: (String) -> Unit
) {
    Log.d(TAG, "cameraLauncher success: $success")
    if (success && tempPhotoUri != null) {
        val localPath = saveUriToInternalStorage(tempPhotoUri)
        Log.d(TAG, "cameraLauncher saved localPath: $localPath")
        if (localPath != null) {
            onImageSelected(localPath)
        }
    }
}
