package com.github.chsssssss.eonje.data.analytics

/**
 * Firebase Analytics 이벤트·파라미터 이름 모음. 호출부에서 FirebaseAnalytics를 직접 부른다.
 * 파라미터에 URL·캡션·가게 이름 같은 게시물 내용은 절대 넣지 않는다 — 개수·상태·소요 시간만 남긴다.
 */
object Events {
    /** F1: 공유받은 게시물을 새로 저장한 직후 (중복 공유·URL 없음은 제외). 캡처 이미지면 [Param.POST_TYPE] = [PostType.CAPTURE]. */
    const val SHARE_RECEIVED = "share_received"

    /** F2: fetchInstagramMeta(Apify) 호출 직후. [Param.STATUS] = [Status], [Param.LATENCY_MS]. */
    const val APIFY_FETCH = "apify_fetch"

    /** F2: 캡션 파싱 한 번이 결과를 낸 직후. [Param.ENGINE], [Param.STAGE], [Param.EXTRACTED_COUNT]. */
    const val CAPTION_PARSE = "caption_parse"

    /** F2: 매칭 한 번이 일시 오류로 끝나 나중에 다시 시도함. [Param.STAGE], [Param.ERROR]. */
    const val MATCH_RETRY = "match_retry"

    /**
     * F2: 자동 매칭이 가게를 못 찾고 끝남(UNRESOLVED). [Param.STAGE], [Param.ERROR], [Param.POST_TYPE] = [PostType].
     * 재시도 한도를 넘긴 경우엔 마지막 시도의 단계와 오류가 남는다.
     */
    const val POST_UNRESOLVED = "post_unresolved"

    /** 게시물이 RESOLVED로 확정됨. [Param.SOURCE] = [Source]. */
    const val POST_RESOLVED = "post_resolved"

    /** 정리 화면 다중 모드에서 저장. [Param.EXTRACTED_COUNT], [Param.SAVED_COUNT]. */
    const val MULTI_PLACE_SAVED = "multi_place_saved"

    /** 온보딩 화면이 뜸. [Param.SOURCE] = [OnboardingEntry]. */
    const val ONBOARDING_VIEWED = "onboarding_viewed"

    /** 온보딩에서 "시작하기". [Param.SOURCE] = [OnboardingEntry], [Param.STEP] = 본 장 수(한 장으로 줄인 뒤로는 항상 1). */
    const val ONBOARDING_COMPLETED = "onboarding_completed"

    /** 온보딩을 끝낸 뒤 처음으로 공유 저장에 성공함 — 기기당 한 번만. */
    const val FIRST_SHARE_AFTER_ONBOARDING = "first_share_after_onboarding"

    /** '오늘의 맛집' 위젯을 처음 하나 놓음 (AppWidgetProvider.onEnabled — 두 번째 위젯부터는 안 찍힘). */
    const val WIDGET_ADDED = "widget_added"

    /** 홈 화면의 '오늘의 맛집' 위젯이 전부 제거됨 (AppWidgetProvider.onDisabled). */
    const val WIDGET_REMOVED = "widget_removed"

    /** 위젯을 탭해서 앱이 열림. [Param.TARGET] = [WidgetTarget]. 가게 이름·id는 넣지 않는다. */
    const val WIDGET_CLICKED = "widget_clicked"

    /**
     * 업데이트 후 기존 썸네일 1회 정리가 끝남. [Param.FILE_COUNT] = 줄이거나 지운 파일 수,
     * [Param.SAVED_BYTES] = 줄어든 총 바이트. 숫자만 남긴다.
     */
    const val THUMBNAIL_COMPACTION_DONE = "thumbnail_compaction_done"

    object Param {
        const val FILE_COUNT = "file_count"
        const val SAVED_BYTES = "saved_bytes"
        const val STATUS = "status"
        const val LATENCY_MS = "latency_ms"
        const val ENGINE = "engine"
        const val STAGE = "stage"
        /** [MatchError] 또는 [errorName]이 만든 이름. */
        const val ERROR = "error_type"
        const val POST_TYPE = "post_type"
        const val EXTRACTED_COUNT = "extracted_count"
        const val SOURCE = "source"
        const val SAVED_COUNT = "saved_count"
        const val STEP = "step"
        const val TARGET = "target"
    }

    /** 위젯에서 무엇을 탭했는지. */
    object WidgetTarget {
        const val PLACE = "place"
        const val EMPTY = "empty"
    }

    object Status {
        const val SUCCESS = "success"
        /** 호출은 성공했지만 게시물을 못 받음 (비공개·삭제된 게시물 등). */
        const val EMPTY = "empty"
        const val ERROR = "error"
    }

    object Engine {
        const val NANO = "nano"
        const val CLOUD = "cloud"
    }

    object Stage {
        const val CAPTION = "caption"
        const val IMAGE = "image"
        /** 게시물 정보 조회(fetchInstagramMeta). */
        const val FETCH = "fetch"
        /** 카카오 로컬 검색. */
        const val SEARCH = "search"
        /** 어느 단계인지 알 수 없는 예외(DB 오류 등). */
        const val UNKNOWN = "unknown"
    }

    /** 호출은 성공했지만 쓸 만한 결과가 없었던 경우. */
    object MatchError {
        /** 비공개·삭제된 게시물 등. */
        const val NO_POST = "no_post"
        const val NO_CAPTION = "no_caption"
        /** 저장해둔 캡처 이미지가 없음. */
        const val NO_IMAGE = "no_image"
        /** 캡션·이미지에서 가게 이름을 못 찾음. */
        const val NO_PLACE = "no_place"
        /** 이름은 찾았는데 카카오 검색 결과가 없음. */
        const val NO_RESULT = "no_result"
    }

    object PostType {
        const val POST = "post"
        const val REEL = "reel"
        const val TV = "tv"
        /** 링크 대신 캡처 이미지로 공유받음. */
        const val CAPTURE = "capture"
    }

    object Source {
        const val AUTO = "auto"
        const val MANUAL = "manual"
    }

    /** 온보딩 진입 경로. */
    object OnboardingEntry {
        const val FIRST_RUN = "first_run"
        const val HOME_EMPTY = "home_empty"
        const val SETTINGS = "settings"
    }
}
