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

/** The offline guarantee of SPEC.md §9: the app must never be able to reach the network. */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class ManifestTest {
    @Test
    fun `app does not request network permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions.orEmpty().toList()

        assertThat(permissions).doesNotContain("android.permission.INTERNET")
        assertThat(permissions).doesNotContain("android.permission.ACCESS_NETWORK_STATE")
        assertThat(permissions).doesNotContain("android.permission.WAKE_LOCK")
        assertThat(permissions).doesNotContain("android.permission.SCHEDULE_EXACT_ALARM")
    }
}
