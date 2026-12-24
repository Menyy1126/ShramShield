import axios from 'axios';

export const PROGRAM_ID = 'P001';
export const PERIOD_ID = 'DEC2026';

function createApiClient(baseURL) {
  const client = axios.create({
    baseURL,
    timeout: 12000,
    headers: { Accept: 'application/json' },
  });

  client.interceptors.request.use((config) => {
    if (config.data !== undefined) config.headers['Content-Type'] = 'application/json';
    if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`;
    return config;
  });

  return client;
}

let accessToken = null;

export const apiClient = createApiClient('/api/v1');
export const reviewerApiClient = createApiClient('/reviewer-api/v1');

export function setAccessToken(token) {
  accessToken = token || null;
}

function queryPair(programId = PROGRAM_ID, periodId = PERIOD_ID) {
  return { programId, periodId };
}

export const api = {
  profile: () => apiClient.get('/me'),
  impact: (programId, periodId) => apiClient.get('/me/impact', { params: queryPair(programId, periodId) }),
  shifts: (programId, periodId, status = 'ALL', cursor) =>
    apiClient.get('/me/shifts', { params: { ...queryPair(programId, periodId), status, limit: 50, cursor } }),
  programmes: (periodId) => apiClient.get('/assistance-programmes', { params: periodId ? { periodId } : {} }),
  myCases: (programId, periodId) =>
    apiClient.get('/me/assistance-requests', {
      params: programId && periodId ? { programId, periodId, limit: 50 } : { limit: 50 },
    }),
  submitRequest: (body, key) =>
    apiClient.post('/assistance-requests', body, { headers: { 'Idempotency-Key': key } }),
  caseDetail: (id) => apiClient.get(`/assistance-requests/${encodeURIComponent(id)}`),
  caseHistory: (id, cursor) => apiClient.get(`/assistance-requests/${encodeURIComponent(id)}/history`, { params: { limit: 50, cursor } }),
  reportCorrection: (body, key, etag) =>
    apiClient.post('/me/corrections', body, {
      headers: { 'Idempotency-Key': key, 'If-Match': etag },
    }),
  corrections: (id) => apiClient.get(`/corrections/${encodeURIComponent(id)}`),
  reviewCorrection: (id, body, key, etag) =>
    apiClient.patch(`/corrections/${encodeURIComponent(id)}/review`, body, {
      headers: { 'Idempotency-Key': key, 'If-Match': etag },
    }),
  restrictions: (siteId, periodId = PERIOD_ID) =>
    apiClient.get('/restrictions', { params: { siteId, periodId } }),
};

export const reviewerApi = {
  caseDetail: (id) => reviewerApiClient.get(`/assistance-requests/${encodeURIComponent(id)}`),
  caseHistory: (id, cursor) => reviewerApiClient.get(`/assistance-requests/${encodeURIComponent(id)}/history`, { params: { limit: 50, cursor } }),
  corrections: (id) => reviewerApiClient.get(`/corrections/${encodeURIComponent(id)}`),
  reviewCorrection: (id, body, key, etag) =>
    reviewerApiClient.patch(`/corrections/${encodeURIComponent(id)}/review`, body, {
      headers: { 'Idempotency-Key': key, 'If-Match': etag },
    }),
  reviewerQueue: (periodId = PERIOD_ID, status, cursor) =>
    reviewerApiClient.get('/reviewer/requests', { params: { periodId, limit: 50, ...(status ? { status } : {}), ...(cursor ? { cursor } : {}) } }),
  reviewCase: (id, body, key, etag) =>
    reviewerApiClient.patch(`/assistance-requests/${encodeURIComponent(id)}/review`, body, {
      headers: { 'Idempotency-Key': key, 'If-Match': etag },
    }),
  recordReceipt: (id, body, key, etag) =>
    reviewerApiClient.post(`/assistance-requests/${encodeURIComponent(id)}/receipts`, body, {
      headers: { 'Idempotency-Key': key, 'If-Match': etag },
    }),
};

export function newIdempotencyKey() {
  if (globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID();
  if (!globalThis.crypto?.getRandomValues) throw new Error('Secure request IDs are unavailable in this browser.');
  const bytes = globalThis.crypto.getRandomValues(new Uint8Array(16));
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('');
}

export function safeApiError(error) {
  const body = error?.response?.data?.error;
  const status = error?.response?.status;
  const code = body?.code || (status ? `HTTP_${status}` : 'NETWORK_ERROR');
  const message = body?.message || (status
    ? 'The service could not complete this request. Try again after checking the latest information.'
    : 'The service could not be reached. Check your connection and try again.');
  return {
    code,
    message,
    requestId: body?.requestId || error?.response?.headers?.['x-request-id'] || null,
    retryable: Boolean(body?.retryable),
    status,
    uncertain: !error?.response || (status === 503 && code === 'OUTCOME_UNKNOWN'),
    fieldErrors: Array.isArray(body?.fieldErrors) ? body.fieldErrors : [],
  };
}

export function formatRupees(paise, language = 'en') {
  if (paise === null || paise === undefined) return language === 'hi' ? 'जाँच बाकी' : 'Pending';
  const amount = new Intl.NumberFormat(language === 'hi' ? 'hi-IN-u-nu-latn' : 'en-IN', {
    minimumFractionDigits: paise % 100 ? 2 : 0,
    maximumFractionDigits: 2,
  }).format(paise / 100);
  return `₹${amount}`;
}

export function rupeesToPaise(value) {
  const match = String(value).trim().match(/^(\d+)(?:\.(\d{1,2}))?$/);
  if (!match) return null;
  const wholeRupees = match[1].replace(/^0+(?=\d)/, '');
  if (wholeRupees.length > 14) return null;
  const paise = BigInt(wholeRupees) * 100n + BigInt((match[2] || '').padEnd(2, '0') || '0');
  return paise <= BigInt(Number.MAX_SAFE_INTEGER) ? Number(paise) : null;
}

export function etagFrom(response) {
  return response?.headers?.etag || null;
}
