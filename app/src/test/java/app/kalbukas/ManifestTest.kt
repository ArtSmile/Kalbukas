package app.kalbukas

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Verifies the exact permission allowlist and FileProvider configuration (SPEC.md §9). */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class ManifestTest {
    @Test
    fun `app requests only documented permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions.orEmpty().toSet()

        assertThat(permissions).containsExactly(
            "android.permission.RECORD_AUDIO",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.INTERNET",
            "android.permission.REQUEST_INSTALL_PACKAGES",
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "app.kalbukas.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        )
        assertThat(permissions).doesNotContain("android.permission.ACCESS_NETWORK_STATE")
        assertThat(permissions).doesNotContain("android.permission.WAKE_LOCK")
        assertThat(permissions).doesNotContain("android.permission.SCHEDULE_EXACT_ALARM")
        assertThat(permissions).doesNotContain("android.permission.FOREGROUND_SERVICE")
    }

    @Test
    fun `file provider is registered and not exported`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS)
        val provider = info.providers?.firstOrNull { it.authority == "${context.packageName}.fileprovider" }

        assertThat(provider).isNotNull()
        assertThat(provider?.exported).isFalse()
        assertThat(provider?.grantUriPermissions).isTrue()
    }
}
