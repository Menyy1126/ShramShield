import axios from 'axios';

export const PROGRAM_ID = 'P001';
export const PERIOD_ID = 'DEC2026';

export const apiClient = axios.create({
  baseURL: '/api/v1',
  timeout: 12000,
  headers: { Accept: 'application/json' },
});

let accessToken = null;

export function setAccessToken(token) {
  accessToken = token || null;
}

apiClient.interceptors.request.use((config) => {
  if (config.data !== undefined) config.headers['Content-Type'] = 'application/json';
  if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`;
  return config;
});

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
  reviewerQueue: (periodId = PERIOD_ID, status, cursor) =>
    apiClient.get('/reviewer/requests', { params: { periodId, limit: 50, ...(status ? { status } : {}), ...(cursor ? { cursor } : {}) } }),
  reviewCase: (id, body, key, etag) =>
    apiClient.patch(`/assistance-requests/${encodeURIComponent(id)}/review`, body, {
      headers: { 'Idempotency-Key': key, 'If-Match': etag },
    }),
  recordReceipt: (id, body, key, etag) =>
    apiClient.post(`/assistance-requests/${encodeURIComponent(id)}/receipts`, body, {
      headers: { 'Idempotency-Key': key, 'If-Match': etag },
    }),
  restrictions: (siteId, periodId = PERIOD_ID) =>
    apiClient.get('/restrictions', { params: { siteId, periodId } }),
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

export function etagFrom(response) {
  return response?.headers?.etag || null;
}
