package com.guaracode.evofit.utils

import android.content.Context
import android.content.pm.ProviderInfo
import android.os.Bundle
import androidx.core.content.FileProvider

class EvoFitFileProvider : FileProvider() {
    override fun attachInfo(context: Context, info: ProviderInfo) {
        if (info.metaData == null) {
            info.metaData = Bundle()
        }
        super.attachInfo(context, info)
    }
}
