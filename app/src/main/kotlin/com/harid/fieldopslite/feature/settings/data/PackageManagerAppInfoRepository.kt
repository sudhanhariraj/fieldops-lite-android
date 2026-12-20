package com.harid.fieldopslite.feature.settings.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.dispatchers.DispatcherProvider
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import com.harid.fieldopslite.feature.settings.domain.model.SettingsError
import com.harid.fieldopslite.feature.settings.domain.repository.AppInfoRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Android [PackageManager]-backed implementation of [AppInfoRepository]. */
class PackageManagerAppInfoRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : AppInfoRepository {
    override suspend fun getAppInfo(): AppOutcome<AppInfo, SettingsError> = withContext(dispatchers.io) {
        try {
            val packageManager = context.packageManager
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(context.packageName, 0)
            }
            AppOutcome.Success(
                AppInfo(
                    appName = context.getString(R.string.app_name),
                    versionName = packageInfo.versionName ?: DEFAULT_VERSION_NAME,
                    versionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            AppOutcome.Failure(SettingsError.Unavailable)
        }
    }

    private companion object {
        const val DEFAULT_VERSION_NAME = "1.0"
    }
}
