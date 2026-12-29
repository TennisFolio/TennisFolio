const ANALYTICS_DEBUG = import.meta.env.DEV;
const GA_MEASUREMENT_ID = 'G-BVKP7NB8Z6';
const ANALYTICS_HOSTS = new Set(['tennisfolio.net', 'www.tennisfolio.net']);
let isAnalyticsInitialized = false;

export function readAnalyticsStorage(storageName, key) {
  try {
    return window[storageName].getItem(key);
  } catch {
    return null;
  }
}

export function writeAnalyticsStorage(storageName, key, value) {
  try {
    window[storageName].setItem(key, value);
  } catch {
    // Analytics storage must not interrupt the user's operation.
  }
}

function sanitizeAnalyticsUrl(value) {
  try {
    const url = new URL(value, window.location.origin);
    url.pathname = url.pathname.replace(
      /\/club-account-invitations\/[^/]+/g,
      '/club-account-invitations/:token'
    );
    const allowedParams = new URLSearchParams();
    for (const key of ['view', 'utm_source', 'utm_medium', 'utm_campaign', 'utm_content', 'utm_term']) {
      if (url.searchParams.has(key)) {
        allowedParams.set(key, url.searchParams.get(key));
      }
    }
    url.search = allowedParams.toString();
    url.hash = '';
    return url;
  } catch {
    return new URL(window.location.origin);
  }
}

function isAnalyticsEnabled() {
  return (
    import.meta.env.PROD &&
    typeof window !== 'undefined' &&
    ANALYTICS_HOSTS.has(window.location.hostname)
  );
}

export function initializeAnalytics() {
  try {
    initializeGoogleTag();
  } catch {
    // Loading the tag is optional for the application to work.
  }
}

function initializeGoogleTag() {
  if (!isAnalyticsEnabled() || isAnalyticsInitialized) {
    return;
  }

  window.dataLayer = window.dataLayer || [];
  window.gtag = function gtag() {
    window.dataLayer.push(arguments);
  };

  window.gtag('js', new Date());
  window.gtag('config', GA_MEASUREMENT_ID, {
    send_page_view: false,
    page_location: sanitizeAnalyticsUrl(window.location.href).href,
    page_referrer: document.referrer ? sanitizeAnalyticsUrl(document.referrer).href : '',
  });

  const script = document.createElement('script');
  script.async = true;
  script.src = `https://www.googletagmanager.com/gtag/js?id=${GA_MEASUREMENT_ID}`;
  document.head.appendChild(script);
  isAnalyticsInitialized = true;
}

function getSearchParam(name) {
  return new URLSearchParams(window.location.search).get(name) || undefined;
}

function getLandingPath() {
  const key = 'tf_landing_path';
  const url = sanitizeAnalyticsUrl(window.location.href);
  const current = `${url.pathname}${url.search}`;
  const saved = readAnalyticsStorage('sessionStorage', key);

  if (saved) {
    const savedUrl = sanitizeAnalyticsUrl(saved);
    return `${savedUrl.pathname}${savedUrl.search}`;
  }

  writeAnalyticsStorage('sessionStorage', key, current);
  return current;
}

function getTrafficParams() {
  return {
    utm_source: getSearchParam('utm_source'),
    utm_medium: getSearchParam('utm_medium'),
    utm_campaign: getSearchParam('utm_campaign'),
    utm_content: getSearchParam('utm_content'),
    utm_term: getSearchParam('utm_term'),
    referrer: document.referrer ? sanitizeAnalyticsUrl(document.referrer).href : undefined,
    landing_path: getLandingPath(),
  };
}

function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => value !== undefined && value !== null)
  );
}

export function trackEvent(eventName, params = {}) {
  try {
    sendEvent(eventName, params);
  } catch {
    // A failed analytics call must never turn a successful API operation into an error.
  }
}

function sendEvent(eventName, params = {}) {
  if (!isAnalyticsEnabled()) {
    if (ANALYTICS_DEBUG) {
      console.debug('[analytics:disabled]', eventName, params);
    }
    return;
  }
  initializeAnalytics();

  const url = sanitizeAnalyticsUrl(window.location.href);
  const eventParams = cleanParams({
    ...getTrafficParams(),
    ...params,
    page_path: `${url.pathname}${url.search}`,
    page_location: url.href,
    page_referrer: document.referrer ? sanitizeAnalyticsUrl(document.referrer).href : '',
  });

  if (typeof window.gtag === 'function') {
    window.gtag('event', eventName, eventParams);
  }

  if (ANALYTICS_DEBUG) {
    console.debug('[analytics]', eventName, eventParams);
  }
}

export function trackPageView() {
  trackEvent('page_view');
}

export function incrementSessionCompetitionCreateCount() {
  const key = 'tf_session_competition_create_count';
  const savedCount = Number(readAnalyticsStorage('sessionStorage', key) || 0);
  const nextCount = (Number.isFinite(savedCount) ? savedCount : 0) + 1;
  writeAnalyticsStorage('sessionStorage', key, String(nextCount));
  return nextCount;
}

export function markCompetitionRevisit(publicId) {
  if (!publicId) {
    return false;
  }

  const visitKey = `tf_competition_visited:${publicId}`;
  const sessionKey = `tf_competition_revisit_tracked:${publicId}`;
  const hasVisitedBefore = readAnalyticsStorage('localStorage', visitKey) === '1';
  const alreadyTrackedInSession = readAnalyticsStorage('sessionStorage', sessionKey) === '1';

  writeAnalyticsStorage('localStorage', visitKey, '1');

  if (!hasVisitedBefore || alreadyTrackedInSession) {
    return false;
  }

  writeAnalyticsStorage('sessionStorage', sessionKey, '1');
  return true;
}
