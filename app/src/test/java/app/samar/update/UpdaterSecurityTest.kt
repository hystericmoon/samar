package app.samar.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.Signature
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class UpdaterSecurityTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun isNewerTable() {
        val cases = listOf(
            Triple("1.10", "1.9", true),
            Triple("1.9", "1.10", false),
            Triple("2.5", "2.5.0", false),
            Triple("2.5.0", "2.5", false),
            Triple("2.5.1", "2.5", true),
            Triple("3.0", "2.9.9", true),
            Triple("2.5", "2.5", false),
            Triple("2.5-beta", "2.5", false),
            Triple("2.6-rc1", "2.5", false), // non-numeric segment safely parses to 0 (not treated as newer)
            Triple("abc", "1.0", false),
        )
        for ((cand, curr, expected) in cases) {
            assertEquals("isNewer($cand, $curr)", expected, Updater.isNewer(cand, curr))
        }
    }

    @Test
    fun verifyRefusesTruncatedOrUnreadableApk() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val badApk = tmp.newFile("truncated.apk").apply { writeBytes(byteArrayOf(0x50, 0x4B, 0x03)) }
        assertNotNull(Updater.verify(ctx, badApk))
    }

    @Test
    fun verifyRefusesEmptySignersEvenWhenInstalledSignersAreAlsoEmpty() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val pm = shadowOf(ctx.packageManager)
        val installed = PackageInfo().apply {
            packageName = ctx.packageName
            longVersionCode = 10L
        }
        pm.installPackage(installed)

        val apk = tmp.newFile("unsigned.apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val candidate = PackageInfo().apply {
            packageName = ctx.packageName
            longVersionCode = 11L
        }
        pm.setPackageArchiveInfo(apk.path, candidate)

        val problem = Updater.verify(ctx, apk)
        assertNotNull("Unsigned/empty-signer APK must NEVER be accepted when installed signers are empty", problem)
    }

    @Test
    @Config(sdk = [27])
    @Suppress("DEPRECATION")
    fun verifyRefusesWrongKeyWrongPackageAndOlderVersion() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val pm = shadowOf(ctx.packageManager)
        val realKey = Signature(byteArrayOf(10, 20, 30, 40))
        val attackerKey = Signature(byteArrayOf(99, 98, 97, 96))

        pm.installPackage(
            PackageInfo().apply {
                packageName = ctx.packageName
                versionCode = 10
                signatures = arrayOf(realKey)
            },
        )

        val apk = tmp.newFile("cand.apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        // Wrong package name
        pm.setPackageArchiveInfo(
            apk.path,
            PackageInfo().apply {
                packageName = "com.evil.fake"
                versionCode = 11
                signatures = arrayOf(realKey)
            },
        )
        assertEquals("The download isn't samar.", Updater.verify(ctx, apk))

        // Older / equal version code
        pm.setPackageArchiveInfo(
            apk.path,
            PackageInfo().apply {
                packageName = ctx.packageName
                versionCode = 10
                signatures = arrayOf(realKey)
            },
        )
        assertEquals("You already have this version.", Updater.verify(ctx, apk))

        // Wrong signer key
        pm.setPackageArchiveInfo(
            apk.path,
            PackageInfo().apply {
                packageName = ctx.packageName
                versionCode = 11
                signatures = arrayOf(attackerKey)
            },
        )
        assertTrue(Updater.verify(ctx, apk)!!.contains("not signed", ignoreCase = true) || Updater.verify(ctx, apk)!!.contains("isn't signed", ignoreCase = true))

        // Valid newer APK signed with the matching key
        pm.setPackageArchiveInfo(
            apk.path,
            PackageInfo().apply {
                packageName = ctx.packageName
                versionCode = 11
                signatures = arrayOf(realKey)
            },
        )
        assertNull(Updater.verify(ctx, apk))
    }

    @Test
    fun verifySha256AcceptsMatchAndRefusesMismatch() {
        val apk = tmp.newFile("hash.apk").apply { writeBytes("samar-test-apk".toByteArray()) }
        val good = MessageDigest.getInstance("SHA-256").digest(apk.readBytes()).joinToString("") { "%02x".format(it) }
        assertTrue(Updater.verifySha256(apk, good))
        assertTrue(Updater.verifySha256(apk, good.uppercase()))
        assertFalse(Updater.verifySha256(apk, "0".repeat(64)))
        assertFalse(Updater.verifySha256(apk, "not-a-hash"))
    }
}
