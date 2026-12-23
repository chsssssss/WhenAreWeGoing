package com.github.chsssssss.eonje.domain.usecase

import android.os.SystemClock
import com.github.chsssssss.eonje.data.analytics.Events
import com.github.chsssssss.eonje.data.analytics.MatchFailure
import com.github.chsssssss.eonje.data.analytics.errorName
import com.github.chsssssss.eonje.data.local.SavedPostEntity
import com.github.chsssssss.eonje.data.local.ThumbnailStore
import com.github.chsssssss.eonje.data.local.isCapture
import com.github.chsssssss.eonje.domain.model.ExtractedPlace
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.domain.model.ResolveStatus
import com.github.chsssssss.eonje.domain.model.UnresolvedReason
import com.github.chsssssss.eonje.domain.notification.PlaceSavedNotifier
import com.github.chsssssss.eonje.domain.repository.CaptionParsingRepository
import com.github.chsssssss.eonje.domain.repository.CaptureConsentRepository
import com.github.chsssssss.eonje.domain.repository.InstagramMetaLookupRepository
import com.github.chsssssss.eonje.domain.repository.SavedPostRepository
import com.github.chsssssss.eonje.domain.util.isSamePlaceName
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.logEvent
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

sealed interface MatchPostResult {
    /** 확정/보류/미확정 중 하나로 종결됨 — 더 이상 재시도할 필요 없음. */
    data object Done : MatchPostResult
    /** 네트워크 문제로 판단을 내리지 못함 — WorkManager가 지수 백오프로 재시도해야 함. */
    data class Retry(val failure: MatchFailure) : MatchPostResult
}

/**
 * F2: 게시물 URL → (Firebase Function `fetchInstagramMeta` → Apify) 캡션 조회 → LLM 파싱 →
 * 카카오 검색 → 상태 결정. 캡처 이미지로 공유받은 게시물은 캡션 조회 없이 이미지를 바로 읽는다.
 * 네트워크 실패는 [MatchPostResult.Retry]로 재시도를 요청하고, 그 외 실패는 UNRESOLVED로 조용히 종료한다.
 */
class MatchPostUseCase @Inject constructor(
    private val savedPostRepository: SavedPostRepository,
    private val metaLookupRepository: InstagramMetaLookupRepository,
    private val captionParsingRepository: CaptionParsingRepository,
    private val searchExtractedPlace: SearchExtractedPlaceUseCase,
    private val outcomeStore: PostOutcomeStore,
    private val thumbnailStore: ThumbnailStore,
    private val notifier: PlaceSavedNotifier,
    private val captureConsent: CaptureConsentRepository,
    private val analytics: FirebaseAnalytics,
) {
    suspend operator fun invoke(postId: String): MatchPostResult {
        val result = match(postId)
        if (result is MatchPostResult.Retry) {
            analytics.logEvent(Events.MATCH_RETRY) {
                param(Events.Param.STAGE, result.failure.stage)
                param(Events.Param.ERROR, result.failure.error)
            }
        }
        return result
    }

    private suspend fun match(postId: String): MatchPostResult {
        val post = savedPostRepository.findById(postId) ?: return MatchPostResult.Done
        // 기다리는 사이 사용자가 직접 확정했으면 더 할 일이 없다. 매칭 도중에 확정한 경우는 PostOutcomeStore가 막는다.
        if (post.status != ResolveStatus.PENDING) return MatchPostResult.Done
        // 예약해둔 사이 동의를 거둘 수 있으므로 이미지를 보내기 직전에 확인한다. PENDING으로 두면 정리함에서 다시 시작할 수 있다.
        if (post.isCapture && !captureConsent.isAgreed.value) return MatchPostResult.Done

        val parsed = when (val outcome = if (post.isCapture) parseCapture(post) else parseLinkedPost(post)) {
            is ParseOutcome.Stopped -> return outcome.result
            is ParseOutcome.Parsed -> outcome
        }
        val extracted = parsed.places
        if (extracted.isEmpty()) {
            return notFound(postId, parsed.stage, parsed.error?.let(::errorName) ?: Events.MatchError.NO_PLACE)
        }

        savedPostRepository.updateExtraction(
            id = postId,
            caption = parsed.caption,
            thumbnailUrl = parsed.thumbnailUrl,
            extractedCount = extracted.size,
        )

        val searched = mutableListOf<Pair<ExtractedPlace, List<PlaceCandidate>>>()
        var usedLooseSearch = false
        var searchError: Throwable? = null
        for (place in extracted) {
            val result = searchExtractedPlace(place)
            result.retryableFailure()?.let { return retry(Events.Stage.SEARCH, it) }
            searchError = result.exceptionOrNull() ?: searchError
            val outcome = result.getOrNull()
            if (outcome?.isLoose == true) usedLooseSearch = true
            searched += place to outcome?.candidates.orEmpty()
        }
        if (searched.all { (_, candidates) -> candidates.isEmpty() }) {
            return notFound(postId, Events.Stage.SEARCH, searchError?.let(::errorName) ?: Events.MatchError.NO_RESULT)
        }

        // 추출 1건 + 검색 1건 + 이름 일치 → 자동 확정. 그 외(추출 2건 이상, 후보 다수)는 무조건 다중 모드.
        // 카카오는 이름이 다른 가게도 1건으로 돌려주고, 느슨한 검색(상호명만)으로 건진 결과는 같은 브랜드의
        // 다른 지점일 수 있다. 이런 경우엔 딱 1건이어도 사용자에게 확인받는다.
        val place = extracted.first()
        val candidate = searched.first().second.singleOrNull()
        if (extracted.size == 1 && candidate != null && !usedLooseSearch && isSamePlaceName(place.name, candidate.name)) {
            autoResolve(postId, place, candidate)
            return MatchPostResult.Done
        }

        outcomeStore.needsReview(postId, extracted)
        return MatchPostResult.Done
    }

    private sealed interface ParseOutcome {
        /** 가게 이름을 읽기 전에 끝났다(재시도 예약 또는 UNRESOLVED). */
        data class Stopped(val result: MatchPostResult) : ParseOutcome

        /** [places]가 비었으면 [stage] 단계까지 갔지만 이름을 못 찾은 것이고, 오류 때문이면 [error]에 남는다. */
        data class Parsed(
            val places: List<ExtractedPlace>,
            val caption: String?,
            val thumbnailUrl: String?,
            val stage: String,
            val error: Throwable?,
        ) : ParseOutcome
    }

    /** 공유할 때 저장해둔 캡처 이미지에서 바로 가게 이름을 읽는다. 링크가 없으니 Apify는 부르지 않는다. */
    private suspend fun parseCapture(post: SavedPostEntity): ParseOutcome {
        val imageUrl = post.thumbnailUrl
            ?: return ParseOutcome.Stopped(notFound(post.id, Events.Stage.IMAGE, Events.MatchError.NO_IMAGE))
        val result = captionParsingRepository.extractPlacesFromCapture(imageUrl)
        result.retryableFailure()?.let { return ParseOutcome.Stopped(retry(Events.Stage.IMAGE, it)) }
        return ParseOutcome.Parsed(
            places = result.getOrNull().orEmpty(),
            caption = null,
            thumbnailUrl = imageUrl,
            stage = Events.Stage.IMAGE,
            error = result.exceptionOrNull(),
        )
    }

    /** 게시물 링크로 캡션과 대표 이미지를 받아 가게 이름을 읽는다. */
    private suspend fun parseLinkedPost(post: SavedPostEntity): ParseOutcome {
        // 이전 시도에서 캡션을 이미 받아뒀으면(파싱·카카오 검색 단계에서 재시도 중) Apify를 다시 부르지 않는다 —
        // 호출할 때마다 크레딧이 들고, 받아온 내용도 그대로다. 빈 캡션은 저장 전에 UNRESOLVED로 끝나므로
        // 여기 남아 있는 캡션은 항상 Apify에서 받은 값이다.
        val cachedCaption = post.caption
        val fetched = if (!cachedCaption.isNullOrBlank()) {
            FetchedPost(cachedCaption, post.thumbnailUrl)
        } else {
            when (val result = fetchFromApify(post.id, post.instagramUrl)) {
                is FetchOutcome.Failed -> return ParseOutcome.Stopped(retry(Events.Stage.FETCH, result.cause))
                is FetchOutcome.Empty -> return ParseOutcome.Stopped(notFound(post.id, Events.Stage.FETCH, result.error))
                is FetchOutcome.Fetched -> result.post
            }
        }
        val caption = fetched.caption
        val thumbnailUrl = fetched.thumbnailUrl
        // 2차(이미지) 파싱엔 원격 URL 대신 기기에 받아둔 썸네일을 쓴다 — 재시도 시점엔 CDN URL이 만료됐을 수 있다.
        val mediaUrls = listOfNotNull(thumbnailUrl)

        // 1차 파싱: 캡션만
        val firstPass = captionParsingRepository.extractPlaces(caption)
        firstPass.retryableFailure()?.let { return ParseOutcome.Stopped(retry(Events.Stage.CAPTION, it)) }
        var extracted = firstPass.getOrNull().orEmpty()
        var parseStage = Events.Stage.CAPTION
        var parseError = firstPass.exceptionOrNull()

        // 2차 파싱: 결과 없고 이미지가 있으면 이미지 포함 재시도
        if (extracted.isEmpty() && mediaUrls.isNotEmpty()) {
            val secondPass = captionParsingRepository.extractPlaces(caption, mediaUrls)
            secondPass.retryableFailure()?.let { return ParseOutcome.Stopped(retry(Events.Stage.IMAGE, it)) }
            extracted = secondPass.getOrNull().orEmpty()
            parseStage = Events.Stage.IMAGE
            parseError = secondPass.exceptionOrNull() ?: parseError
        }

        return ParseOutcome.Parsed(extracted, caption, thumbnailUrl, parseStage, parseError)
    }

    private data class FetchedPost(val caption: String, val thumbnailUrl: String?)

    private sealed interface FetchOutcome {
        data class Failed(val cause: Throwable) : FetchOutcome

        /** 조회는 됐지만 쓸 캡션이 없다. [error]는 [Events.MatchError]. */
        data class Empty(val error: String) : FetchOutcome
        data class Fetched(val post: FetchedPost) : FetchOutcome
    }

    /** fetchInstagramMeta(Apify)로 캡션·대표 이미지를 받아 썸네일을 기기에 저장하고 게시물에 기록한다. */
    private suspend fun fetchFromApify(postId: String, instagramUrl: String): FetchOutcome {
        val fetchStartedAt = SystemClock.elapsedRealtime()
        val metaResult = metaLookupRepository.fetchMeta(instagramUrl)
        analytics.logEvent(Events.APIFY_FETCH) {
            param(
                Events.Param.STATUS,
                when {
                    metaResult.isFailure -> Events.Status.ERROR
                    metaResult.getOrNull() == null -> Events.Status.EMPTY
                    else -> Events.Status.SUCCESS
                },
            )
            param(Events.Param.LATENCY_MS, SystemClock.elapsedRealtime() - fetchStartedAt)
        }
        metaResult.exceptionOrNull()?.let { return FetchOutcome.Failed(it) }
        val meta = metaResult.getOrNull() ?: return FetchOutcome.Empty(Events.MatchError.NO_POST)
        val caption = meta.caption
        if (caption.isNullOrBlank()) return FetchOutcome.Empty(Events.MatchError.NO_CAPTION)
        // 인스타 CDN의 media_url은 시간이 지나면 만료되므로, 나중에도 계속 보이도록 기기에 받아둔다.
        val thumbnailUrl = meta.imageUrl?.let { thumbnailStore.cache(postId, it) }

        savedPostRepository.updateExtraction(
            id = postId,
            caption = caption,
            thumbnailUrl = thumbnailUrl,
            extractedCount = 0,
        )
        return FetchOutcome.Fetched(FetchedPost(caption, thumbnailUrl))
    }

    /** 앱 재실행 시 재매칭을 포기하고 조용히 UNRESOLVED로 넘길 때 쓴다 (재시도 횟수 초과). [failure]는 마지막 시도의 실패. */
    suspend fun markUnresolved(postId: String, failure: MatchFailure) {
        unresolved(postId, UnresolvedReason.NETWORK_ERROR, failure)
    }

    private fun retry(stage: String, cause: Throwable) = MatchPostResult.Retry(MatchFailure(stage, errorName(cause)))

    private suspend fun notFound(postId: String, stage: String, error: String): MatchPostResult {
        unresolved(postId, UnresolvedReason.PLACE_NOT_FOUND, MatchFailure(stage, error))
        return MatchPostResult.Done
    }

    // IOException(네트워크 자체 실패)뿐 아니라, 서버 쪽 일시 오류(5xx)·호출 제한(429)도 재시도 대상으로 본다 —
    // 그 외 HTTP 에러(4xx 등)는 다시 불러도 똑같이 실패할 가능성이 높아 바로 UNRESOLVED로 종결한다.
    private fun Result<*>.retryableFailure(): Throwable? = exceptionOrNull()?.takeIf { exception ->
        exception is IOException || (exception is HttpException && (exception.code() == 429 || exception.code() >= 500))
    }

    private suspend fun autoResolve(postId: String, place: ExtractedPlace, candidate: PlaceCandidate) {
        if (!outcomeStore.autoResolve(postId, place, candidate)) return
        analytics.logEvent(Events.POST_RESOLVED) { param(Events.Param.SOURCE, Events.Source.AUTO) }
        // 알림은 앱을 닫은 뒤에도 남으므로 카카오 상호 대신 게시물에서 뽑은 이름을 쓴다.
        notifier.notifyResolved(place.name)
    }

    private suspend fun unresolved(postId: String, reason: UnresolvedReason, failure: MatchFailure) {
        val post = savedPostRepository.findById(postId) ?: return
        if (!outcomeStore.unresolved(postId, reason)) return
        analytics.logEvent(Events.POST_UNRESOLVED) {
            param(Events.Param.STAGE, failure.stage)
            param(Events.Param.ERROR, failure.error)
            param(Events.Param.POST_TYPE, postTypeOf(post))
        }
    }

    // 링크 자체는 남기지 않고, 릴스처럼 특정 종류만 잘 실패하는지 알 수 있을 만큼만 남긴다.
    private fun postTypeOf(post: SavedPostEntity): String = when {
        post.isCapture -> Events.PostType.CAPTURE
        "/reel/" in post.instagramUrl -> Events.PostType.REEL
        "/tv/" in post.instagramUrl -> Events.PostType.TV
        else -> Events.PostType.POST
    }
}
