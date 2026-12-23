package com.github.chsssssss.eonje.share

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.github.chsssssss.eonje.data.analytics.Events
import com.github.chsssssss.eonje.domain.repository.CaptureConsentRepository
import com.github.chsssssss.eonje.domain.repository.OnboardingRepository
import com.github.chsssssss.eonje.domain.repository.ThemePreferenceRepository
import com.github.chsssssss.eonje.domain.usecase.MatchQueue
import com.github.chsssssss.eonje.domain.usecase.SaveSharedCaptureResult
import com.github.chsssssss.eonje.domain.usecase.SaveSharedCaptureUseCase
import com.github.chsssssss.eonje.domain.usecase.SaveSharedPostResult
import com.github.chsssssss.eonje.domain.usecase.SaveSharedPostUseCase
import com.github.chsssssss.eonje.ui.components.CaptureConsentDialog
import com.github.chsssssss.eonje.ui.theme.EonjeTheme
import com.github.chsssssss.eonje.ui.theme.isDark
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.InputStream
import javax.inject.Inject

@AndroidEntryPoint
class ShareReceiverActivity : ComponentActivity() {

    @Inject
    lateinit var saveSharedPostUseCase: SaveSharedPostUseCase

    @Inject
    lateinit var saveSharedCaptureUseCase: SaveSharedCaptureUseCase

    @Inject
    lateinit var analytics: FirebaseAnalytics

    @Inject
    lateinit var onboardingRepository: OnboardingRepository

    @Inject
    lateinit var captureConsent: CaptureConsentRepository

    @Inject
    lateinit var matchQueue: MatchQueue

    @Inject
    lateinit var themePreferenceRepository: ThemePreferenceRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            // 저장하는 도중 화면이 회전해 다시 만들어졌으면, 먼저 시작한 저장이 그대로 끝나므로 또 저장하지 않는다.
            if (savedInstanceState == null) saveCapture() else finish()
            return
        }

        val sharedText = intent
            ?.takeIf { it.action == Intent.ACTION_SEND && it.type == "text/plain" }
            ?.getStringExtra(Intent.EXTRA_TEXT)

        if (sharedText == null) {
            finish()
            return
        }

        // F1은 항상 성공해야 한다 — Room 저장 하나뿐이라 밀리초 단위이므로 finish() 전에 동기적으로 끝낸다.
        val result = runBlocking { saveSharedPostUseCase(sharedText) }
        if (result == SaveSharedPostResult.Saved) {
            analytics.logEvent(Events.SHARE_RECEIVED, null)
            logFirstShareAfterOnboarding()
        }
        showToast(
            when (result) {
                SaveSharedPostResult.Saved -> "저장했어요. 가게를 찾아볼게요"
                SaveSharedPostResult.AlreadySaved -> "이미 저장된 게시물이에요"
                SaveSharedPostResult.Retrying -> "가게를 다시 찾아볼게요"
                SaveSharedPostResult.NoUrlFound -> "인스타그램 게시물 링크를 찾을 수 없어요"
            }
        )
        finish()
    }

    /**
     * 캡처 이미지는 다른 앱에서 읽어와 줄이느라 링크보다 오래 걸려서 메인 스레드 밖에서 저장한다.
     * 이미지를 읽을 권한은 이 화면이 닫히면 사라지므로 저장이 끝난 뒤에 닫고, 그 전에 사용자가 화면을 떠나도 저장은 마친다.
     */
    private fun saveCapture() {
        val imageUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        lifecycleScope.launch {
            val consentPostId = withContext(NonCancellable) {
                val result = saveSharedCaptureUseCase { readableImage(imageUri) }
                if (result == SaveSharedCaptureResult.Saved || (result as? SaveSharedCaptureResult.NeedsConsent)?.isNew == true) {
                    analytics.logEvent(Events.SHARE_RECEIVED) {
                        param(Events.Param.POST_TYPE, Events.PostType.CAPTURE)
                    }
                    logFirstShareAfterOnboarding()
                }
                if (result is SaveSharedCaptureResult.NeedsConsent) return@withContext result.postId
                showToast(
                    when (result) {
                        SaveSharedCaptureResult.Saved -> "저장했어요. 캡처에서 가게를 찾아볼게요"
                        SaveSharedCaptureResult.AlreadySaved -> "이미 저장된 캡처예요"
                        SaveSharedCaptureResult.Retrying -> "가게를 다시 찾아볼게요"
                        SaveSharedCaptureResult.Unreadable -> "이미지를 읽을 수 없어요"
                    }
                )
                finish()
                null
            }
            if (consentPostId != null) askConsent(consentPostId)
        }
    }

    /**
     * 캡처를 저장한 뒤 이미지를 Google로 보내도 되는지 묻는다. 대답하지 않고 떠나면 보내지 않고,
     * 캡처는 정리함에 남아서 거기서 다시 찾을 수 있다.
     */
    private fun askConsent(postId: String) {
        setContent {
            val themeMode by themePreferenceRepository.themeMode.collectAsState()
            var answered by remember { mutableStateOf(false) }
            if (answered) return@setContent
            EonjeTheme(darkTheme = themeMode.isDark()) {
                CaptureConsentDialog(
                    onAgree = {
                        answered = true
                        captureConsent.setAgreed(true)
                        lifecycleScope.launch {
                            withContext(NonCancellable) { matchQueue.retry(postId) }
                            showToast("캡처에서 가게를 찾아볼게요")
                            finish()
                        }
                    },
                    onDecline = {
                        answered = true
                        showToast("저장했어요. 정리함에서 가게를 직접 검색할 수 있어요")
                        finish()
                    },
                )
            }
        }
    }

    // 다른 앱이 준 주소라 content:// 만 받는다. file://이나 우리 앱의 주소를 받으면 앱 내부 파일을 대신 읽어주는 통로가 된다.
    private fun readableImage(uri: Uri?): InputStream? {
        if (uri?.scheme != ContentResolver.SCHEME_CONTENT) return null
        if (uri.authority.orEmpty().substringAfterLast('@').startsWith(packageName)) return null
        return contentResolver.openInputStream(uri)
    }

    // 측정용일 뿐이라 DataStore를 못 읽어도 저장 흐름에는 영향을 주지 않는다.
    private fun logFirstShareAfterOnboarding() {
        val isFirstShare = runCatching {
            runBlocking { onboardingRepository.consumeFirstShareAfterOnboarding() }
        }.getOrDefault(false)
        if (isFirstShare) {
            analytics.logEvent(Events.FIRST_SHARE_AFTER_ONBOARDING, null)
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
