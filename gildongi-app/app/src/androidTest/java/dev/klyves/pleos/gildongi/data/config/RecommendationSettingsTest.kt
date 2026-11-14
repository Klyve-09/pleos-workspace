package dev.klyves.pleos.gildongi.data.config

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.Properties
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// 검증: 설치된 데모 APK의 설정을 별도 앱 전용 파일 없이 읽는다. 실제 API 연결·키 만료 여부는 검사하지 않는다.
@RunWith(AndroidJUnit4::class)
class RecommendationSettingsTest {
    @Test
    fun packagedSettingsLoadWithoutAppPrivateFiles() = runBlocking {
        val context = object : ContextWrapper(
            InstrumentationRegistry.getInstrumentation().targetContext,
        ) {
            override fun getNoBackupFilesDir(): File =
                throw AssertionError("Demo settings must load without runtime injection")
        }
        val packaged = Properties().apply {
            context.assets.open("recommendation.properties").use(::load)
        }
        val loaded = loadRecommendationSettings(context)
        assertNotNull(loaded)
        assertTrue("Packaged settings must be used", packaged == loaded)
        assertTrue(
            packaged.stringPropertyNames().all {
                it in setOf(
                    "TYPESAFE_API_KEY",
                    "TYPESAFE_MODEL",
                    "ANTHROPIC_API_KEY",
                    "ANTHROPIC_MODEL",
                    "TOUR_API_KEY",
                )
            },
        )
    }
}
