import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import App from './App';
import { api, formatRupees, reviewerApi, reviewerApiClient, rupeesToPaise, safeApiError } from './api';
import i18n from './i18n';

afterEach(() => vi.restoreAllMocks());
beforeEach(() => i18n.changeLanguage('en'));

const http = (data, etag = '"case-1"') => ({
  data,
  status: 200,
  headers: { etag },
  config: {},
  statusText: 'OK',
});

const profileResponse = http({
  workerId: 'W001',
  displayName: 'Ramesh',
  site: { siteId: 'A', label: 'Site A' },
  dailyWagePaise: 80000,
});

const impactResponse = http({
  programId: 'P001',
  periodId: 'DEC2026',
  caseId: null,
  calculationRevision: 1,
  restrictionAffectedShifts: 15,
  affectedShifts: 15,
  verifiedUnpaidShifts: 15,
  pendingShifts: 0,
  estimatedLossPaise: 1200000,
  confirmedSupportPaise: 0,
  remainingGapPaise: 1200000,
  canRequestAssistance: true,
  snapshotAt: '2026-12-20T10:00:00+05:30',
});

describe('ShramShield frontend', () => {
  it('renders the public landing page and labels the synthetic demo', () => {
    render(<MemoryRouter><App /></MemoryRouter>);
    expect(screen.getByRole('heading', { name: 'When work stops, support shouldn’t.' })).toBeTruthy();
    expect(screen.getByRole('note').textContent).toContain('Synthetic demo data');
    expect(screen.getByRole('link', { name: /Open worker dashboard/ })).toBeTruthy();
  });

  it('switches the landing content to Hindi without changing routes', async () => {
    render(<MemoryRouter><App /></MemoryRouter>);
    fireEvent.click(screen.getByRole('button', { name: /Language: हिन्दी/ }));
    expect(await screen.findByRole('heading', { name: 'काम रुके, तो सहारा नहीं रुकना चाहिए।' })).toBeTruthy();
  });

  it('formats integer paise as Indian rupees and preserves pending values', () => {
    expect(formatRupees(1200000, 'en')).toBe('₹12,000');
    expect(formatRupees(80050, 'en')).toBe('₹800.50');
    expect(formatRupees(null, 'en')).toBe('Pending');
    expect(formatRupees(null, 'hi')).toBe('जाँच बाकी');
  });

  it('normalizes safe API errors without exposing internal response text', () => {
    const error = safeApiError({
      response: {
        status: 409,
        data: { error: { code: 'STALE_VERSION', message: 'Reload this case.', requestId: 'req-123' } },
      },
    });
    expect(error.code).toBe('STALE_VERSION');
    expect(error.message).toBe('Reload this case.');
    expect(error.requestId).toBe('req-123');
    expect(error.uncertain).toBe(false);
    expect(safeApiError({ message: 'database password raw details' }).message).not.toContain('password');
  });

  it('shows backend read failures instead of substituting fixture data', async () => {
    vi.spyOn(api, 'profile').mockRejectedValue({
      response: { status: 503, data: { error: { code: 'DEPENDENCY_UNAVAILABLE', message: 'Service unavailable.', requestId: 'req-503' } } },
    });
    vi.spyOn(api, 'impact').mockResolvedValue({ data: {} });
    vi.spyOn(api, 'myCases').mockResolvedValue({ data: { items: [] } });
    render(<MemoryRouter initialEntries={['/worker']}><App /></MemoryRouter>);
    expect(await screen.findByText('Service unavailable.')).toBeTruthy();
    expect(screen.queryByText('Ramesh')).toBeNull();
    expect(screen.getByText('req-503')).toBeTruthy();
  });

  it('keeps the primary action keyboard focusable', () => {
    render(<MemoryRouter><App /></MemoryRouter>);
    const action = screen.getByRole('link', { name: /Open worker dashboard/ });
    action.focus();
    expect(document.activeElement).toBe(action);
  });

  it('renders the worker dashboard from a composite successful loader result', async () => {
    vi.spyOn(api, 'profile').mockResolvedValue(profileResponse);
    vi.spyOn(api, 'impact').mockResolvedValue(impactResponse);
    vi.spyOn(api, 'myCases').mockResolvedValue(http({ items: [], nextCursor: null }));
    vi.spyOn(api, 'programmes').mockResolvedValue(http({
      items: [{ programId: 'P001', periodId: 'DEC2026', programLabel: 'Winter support', periodLabel: 'December', active: true }],
    }));

    render(<MemoryRouter initialEntries={['/worker']}><App /></MemoryRouter>);

    expect(await screen.findByRole('heading', { name: 'Worker dashboard' })).toBeTruthy();
    expect(screen.getAllByText('₹12,000')).toHaveLength(2);
    expect(screen.getAllByText('15', { exact: true })).toHaveLength(2);
  });

  it('shows the empty tracking state when a successful loader returns null', async () => {
    vi.spyOn(api, 'myCases').mockResolvedValue(http({ items: [], nextCursor: null }));

    render(<MemoryRouter initialEntries={['/worker/request']}><App /></MemoryRouter>);

    expect(await screen.findAllByText('No request was found for this period.')).toHaveLength(2);
  });

  it('renders the request review and submits the selected programme using the normalized loader contract', async () => {
    vi.spyOn(api, 'programmes').mockResolvedValue(http({
      items: [{ programId: 'P001', periodId: 'DEC2026', programLabel: 'Winter support', periodLabel: 'December', active: true }],
    }));
    vi.spyOn(api, 'profile').mockResolvedValue(profileResponse);
    vi.spyOn(api, 'impact').mockResolvedValue(impactResponse);
    vi.spyOn(api, 'myCases').mockResolvedValue(http({ items: [], nextCursor: null }));
    vi.spyOn(api, 'submitRequest').mockResolvedValue(http({
      resolution: 'CREATED',
      caseId: 'REQ-009',
      status: 'SUBMITTED',
      caseVersion: 1,
      calculationRevision: 1,
      estimatedLossPaise: 1200000,
      confirmedSupportPaise: 0,
      remainingGapPaise: 1200000,
    }));
    vi.spyOn(api, 'caseDetail').mockResolvedValue(http({
      caseId: 'REQ-009',
      programId: 'P001',
      periodId: 'DEC2026',
      status: 'SUBMITTED',
      calculationRevision: 1,
      estimatedLossPaise: 1200000,
      confirmedSupportPaise: 0,
      remainingGapPaise: 1200000,
      receipts: [],
      allowedActions: ['REPORT_CORRECTION'],
      revisions: [],
    }));
    vi.spyOn(api, 'caseHistory').mockResolvedValue(http({ items: [], nextCursor: null }));

    render(<MemoryRouter initialEntries={['/worker/request/new']}><App /></MemoryRouter>);
    fireEvent.change(await screen.findByLabelText('Programme'), { target: { value: JSON.stringify(['P001', 'DEC2026']) } });

    expect(await screen.findByText('₹12,000')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: /Continue/ }));
    fireEvent.click(screen.getByRole('button', { name: /Confirm and send/ }));

    await screen.findByText('REQ-009');
    expect(api.submitRequest).toHaveBeenCalledWith(
      { programId: 'P001', periodId: 'DEC2026', calculationRevision: 1 },
      expect.any(String),
    );
  });

  it('loads coordinator case details and evidence through the reviewer API, not worker shifts', async () => {
    vi.spyOn(reviewerApi, 'caseDetail').mockResolvedValue(http({
      caseId: 'REQ-009',
      workerId: 'W001',
      workerDisplayName: 'Ramesh',
      programId: 'P001',
      periodId: 'DEC2026',
      status: 'SUBMITTED',
      caseVersion: 1,
      calculationRevision: 1,
      estimatedLossPaise: 1200000,
      confirmedSupportPaise: 0,
      remainingGapPaise: 1200000,
      receipts: [],
      allowedActions: ['START_REVIEW'],
      updatedAt: '2026-12-20T10:00:00+05:30',
      lines: [{ shiftId: 'S14', restrictionAffectedMinutes: 480, lossPaise: 80000, reasonCode: 'RESTRICTION_CANCELLED_UNPAID', explanation: 'Verified restriction cancellation.', applicableOrders: [] }],
      revisions: [{ revision: 1, restrictionAffectedShifts: 15, verifiedUnpaidShifts: 15, estimatedLossPaise: 1200000 }],
    }));
    vi.spyOn(reviewerApi, 'caseHistory').mockResolvedValue(http({ items: [], nextCursor: null }));
    const workerShifts = vi.spyOn(api, 'shifts');

    render(<MemoryRouter initialEntries={['/review/REQ-009']}><App /></MemoryRouter>);

    expect(await screen.findByRole('heading', { name: 'Review · REQ-009' })).toBeTruthy();
    expect(screen.getByText('S14')).toBeTruthy();
    expect(workerShifts).not.toHaveBeenCalled();
    expect(reviewerApiClient.defaults.baseURL).toBe('/reviewer-api/v1');
  });

  it('renders worker calculation history with immutable revision rows', async () => {
    vi.spyOn(api, 'myCases').mockResolvedValue(http({ items: [{ caseId: 'REQ-009' }], nextCursor: null }));
    vi.spyOn(api, 'caseDetail').mockResolvedValue(http({
      caseId: 'REQ-009',
      status: 'SUPPORT_RECORDED',
      caseVersion: 6,
      calculationRevision: 2,
      estimatedLossPaise: 1040000,
      confirmedSupportPaise: 500000,
      remainingGapPaise: 540000,
      revisions: [
        { revision: 1, verifiedUnpaidShifts: 15, estimatedLossPaise: 1200000, calculatedAt: '2026-12-16T04:00:00Z' },
        { revision: 2, verifiedUnpaidShifts: 13, estimatedLossPaise: 1040000, calculatedAt: '2026-12-20T04:00:00Z' },
      ],
    }));

    render(<MemoryRouter initialEntries={['/worker/request/history']}><App /></MemoryRouter>);

    expect(await screen.findByText(/15 unpaid shifts/)).toBeTruthy();
    expect(screen.getByText(/13 unpaid shifts/)).toBeTruthy();
    expect(screen.getByText('₹5,400')).toBeTruthy();
  });

  it('updates correction review status and hides decision actions after verification', async () => {
    vi.spyOn(reviewerApi, 'corrections').mockResolvedValue(http({
      correctionId: 'COR-001',
      caseId: 'REQ-009',
      status: 'PENDING',
      beforeRevision: 1,
      reason: 'Synthetic correction reason.',
      changes: [{ shiftId: 'S14', proposedPayStatus: 'PAID', proposedRetainedPayPaise: 80000 }],
    }, '"correction-1"'));
    vi.spyOn(reviewerApi, 'caseDetail').mockResolvedValue(http({
      caseId: 'REQ-009',
      caseVersion: 5,
      calculationRevision: 1,
      estimatedLossPaise: 1200000,
      confirmedSupportPaise: 500000,
      remainingGapPaise: 700000,
      revisions: [{ revision: 1, estimatedLossPaise: 1200000 }],
    }));
    vi.spyOn(reviewerApi, 'caseHistory').mockResolvedValue(http({ items: [], nextCursor: null }));
    vi.spyOn(reviewerApi, 'reviewCorrection').mockResolvedValue(http({
      correctionId: 'COR-001',
      status: 'VERIFIED',
      previousEstimatedLossPaise: 1200000,
      updatedEstimatedLossPaise: 1040000,
      previousRemainingGapPaise: 700000,
      updatedRemainingGapPaise: 540000,
      changedShifts: ['S14', 'S15'],
      explanation: 'Income was recalculated from verified payment evidence.',
    }));

    render(<MemoryRouter initialEntries={['/review/REQ-009/correction/COR-001']}><App /></MemoryRouter>);
    fireEvent.change(await screen.findByRole('textbox', { name: 'Decision reason' }), {
      target: { value: 'Synthetic payment evidence verified.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Verify correction' }));

    expect(await screen.findByText('Verified')).toBeTruthy();
    expect(screen.queryByText('Pending review')).toBeNull();
    expect(screen.queryByRole('button', { name: 'Verify correction' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Reject correction' })).toBeNull();
    expect(screen.getByText('₹10,400')).toBeTruthy();
    expect(screen.getByText('₹5,400')).toBeTruthy();
    expect(reviewerApi.reviewCorrection).toHaveBeenCalledWith(
      'COR-001',
      expect.objectContaining({ decision: 'VERIFY', expectedCaseVersion: 5 }),
      expect.any(String),
      '"correction-1"',
    );
  });

  it('converts displayed rupees to safe integer paise', () => {
    expect(rupeesToPaise('5000')).toBe(500000);
    expect(rupeesToPaise('800.05')).toBe(80005);
    expect(rupeesToPaise('90071992547409.91')).toBe(Number.MAX_SAFE_INTEGER);
    expect(rupeesToPaise('1.001')).toBeNull();
    expect(rupeesToPaise('90071992547409.92')).toBeNull();
    expect(rupeesToPaise('')).toBeNull();
  });
});
