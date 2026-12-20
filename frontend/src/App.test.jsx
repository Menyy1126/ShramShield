import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter } from 'react-router-dom';
import App from './App';
import { api, formatRupees, safeApiError } from './api';
import i18n from './i18n';

afterEach(() => vi.restoreAllMocks());
beforeEach(() => i18n.changeLanguage('en'));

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
});
