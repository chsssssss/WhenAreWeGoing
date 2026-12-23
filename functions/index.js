const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const logger = require("firebase-functions/logger");

// Apify API 토큰 — 앱에는 절대 내장하지 않고 여기(서버)에만 보관한다.
// 배포 전 1회: firebase functions:secrets:set APIFY_TOKEN
const APIFY_TOKEN = defineSecret("APIFY_TOKEN");

// apify/instagram-scraper — 게시물 하나당 1건 과금(무료 티어 월 ~1,850건).
const ACTOR_ID = "apify~instagram-scraper";
// 게시물 링크만 받는다. 프로필 URL을 넘기면 게시물 여러 개를 긁어 와 그만큼 과금될 수 있다.
const INSTAGRAM_POST_URL_PATTERN = /^https:\/\/(www\.)?instagram\.com\/([\w.]+\/)?(p|reel|reels|tv)\/[\w-]+\/?([?#].*)?$/;
// 함수 timeoutSeconds(60)보다 짧게 — 응답 처리·로그 남길 여유를 둔다.
const APIFY_RUN_TIMEOUT_SECONDS = 50;

/**
 * F2 캡션 파싱용: 공유받은 인스타그램 게시물 URL만으로 작성자 계정명과 캡션 원문을 얻는다.
 * 실패하면(Apify 오류, 비공개 게시물 등) 앱은 WorkManager 재시도 후 UNRESOLVED로 종료한다.
 */
exports.fetchInstagramMeta = onCall(
  {
    enforceAppCheck: true,
    secrets: [APIFY_TOKEN],
    region: "asia-northeast3",
    timeoutSeconds: 60,
    // 비용 상한 — 요청이 몰려도 인스턴스를 이 수까지만 늘린다. 넘치는 요청은 거절되고 앱이 나중에 재시도한다.
    maxInstances: 5,
  },
  async (request) => {
    const url = request.data?.url;
    if (typeof url !== "string" || !INSTAGRAM_POST_URL_PATTERN.test(url)) {
      throw new HttpsError("invalid-argument", "유효한 인스타그램 URL이 아니에요");
    }

    // timeout(초): 함수가 60초에 끊겨도 Apify 실행은 계속 돌며 과금되므로, 그보다 먼저 Apify 쪽 실행을 끝낸다.
    const apifyUrl = `https://api.apify.com/v2/acts/${ACTOR_ID}/run-sync-get-dataset-items?token=${APIFY_TOKEN.value()}&timeout=${APIFY_RUN_TIMEOUT_SECONDS}`;

    // 로그 기반 알림용 구조화 로그 — jsonPayload.event로 필터한다. URL·캡션 등 게시물 내용은 남기지 않는다.
    const startedAt = Date.now();
    let items;
    try {
      const response = await fetch(apifyUrl, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          resultsType: "posts",
          directUrls: [url],
          resultsLimit: 1,
        }),
      });
      if (!response.ok) {
        const error = new Error(`Apify responded ${response.status}`);
        error.httpStatus = response.status;
        throw error;
      }
      items = await response.json();
    } catch (error) {
      logger.error("Apify 호출 실패", {
        event: "apify_fetch_failed",
        httpStatus: error?.httpStatus ?? null,
        errorMessage: error?.message ?? String(error),
        errorCode: error?.cause?.code ?? null,
        latencyMs: Date.now() - startedAt,
      });
      throw new HttpsError("unavailable", "게시물 정보를 가져오지 못했어요", error?.message);
    }

    const post = Array.isArray(items) ? items[0] : null;
    if (!post || typeof post.ownerUsername !== "string" || post.ownerUsername.length === 0) {
      logger.warn("Apify 빈 결과", {
        event: "apify_fetch_empty",
        itemCount: Array.isArray(items) ? items.length : null,
        // Apify는 비공개·삭제된 게시물에 { error, errorDescription } 형태의 항목을 돌려준다.
        apifyError: typeof post?.error === "string" ? post.error : null,
        latencyMs: Date.now() - startedAt,
      });
      return { username: null, caption: null, imageUrl: null };
    }

    return {
      username: post.ownerUsername,
      caption: typeof post.caption === "string" ? post.caption : null,
      imageUrl: typeof post.displayUrl === "string" ? post.displayUrl : null,
    };
  }
);
