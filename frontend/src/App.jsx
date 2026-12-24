import { Component, useCallback, useEffect, useMemo, useState } from 'react';
import { Link, Navigate, Route, Routes, useLocation, useNavigate, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import {
  AlertCircle, ArrowLeft, ArrowRight, BadgeCheck, CalendarDays, Check, ChevronDown, CircleHelp,
  ClipboardList, Clock3, FileCheck2, FileText, Languages, Leaf, LoaderCircle, RefreshCw,
  ShieldCheck, WalletCards,
} from 'lucide-react';
import {
  api, etagFrom, formatRupees, newIdempotencyKey, PERIOD_ID, PROGRAM_ID, reviewerApi,
  rupeesToPaise, safeApiError,
} from './api';

const STATUSES = ['SUBMITTED', 'UNDER_REVIEW', 'ACCEPTED', 'SUPPORT_RECORDED'];
const SHIFT_FILTERS = ['ALL', 'AFFECTED', 'PAID', 'EXEMPT', 'UNAFFECTED', 'PENDING_REVIEW'];
const dateFormat = (value, language = 'en', withTime = false) => {
  if (!value) return '—';
  return new Intl.DateTimeFormat(language === 'hi' ? 'hi-IN-u-nu-latn' : 'en-IN', {
    day: 'numeric', month: 'short', year: 'numeric',
    ...(withTime ? { hour: '2-digit', minute: '2-digit', timeZone: 'Asia/Kolkata', timeZoneName: 'short' } : {}),
    timeZone: 'Asia/Kolkata',
  }).format(new Date(value));
};
const programKey = (program) => JSON.stringify([program.programId, program.periodId]);

function useRemote(loader, dependencies = []) {
  const [state, setState] = useState({ loading: true, data: null, error: null });
  const [attempt, setAttempt] = useState(0);
  const reload = useCallback(() => setAttempt((value) => value + 1), []);

  useEffect(() => {
    let active = true;
    setState((current) => ({ ...current, loading: true, error: null }));
    Promise.resolve().then(loader).then((result) => {
      const isHttpResponse = result && typeof result === 'object'
        && Object.hasOwn(result, 'data') && Object.hasOwn(result, 'headers')
        && Object.hasOwn(result, 'status');
      if (active) setState({
        loading: false,
        data: isHttpResponse ? result.data : result,
        response: isHttpResponse ? result : null,
        error: null,
      });
    }).catch((failure) => {
      if (active) setState({ loading: false, data: null, response: null, error: safeApiError(failure) });
    });
    return () => { active = false; };
  // The caller supplies stable scalar dependencies for its request.
  }, [...dependencies, attempt]);

  return { ...state, reload };
}

class AppErrorBoundary extends Component {
  state = { hasError: false };

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  render() {
    if (this.state.hasError) {
      return <main className="error-boundary" role="alert">
        <h1>{this.props.title}</h1>
        <p>{this.props.message}</p>
        <button className="button button-primary" type="button" onClick={() => window.location.reload()}>
          <RefreshCw size={17} aria-hidden="true" />{this.props.retry}
        </button>
      </main>;
    }
    return this.props.children;
  }
}

function Loading({ label }) {
  return <div className="state-box" role="status" aria-live="polite">
    <LoaderCircle className="spin" aria-hidden="true" size={20} /><span>{label}</span>
  </div>;
}

function ErrorState({ error, onRetry, t }) {
  const conflict = error?.status === 409 || error?.code === 'STALE_VERSION';
  const title = conflict ? t('conflict')
    : error?.status === 401 ? t('signInNote')
      : error?.status === 403 ? t('denied')
        : error?.status === 404 ? t('notFound') : t('serverError');
  return <section className={`feedback feedback-error ${conflict ? 'feedback-warning' : ''}`} role="alert">
    <AlertCircle size={21} aria-hidden="true" />
    <div className="feedback-copy">
      <h2>{title}</h2>
      <p>{error ? t(`error_${error.code}`, { defaultValue: error.message }) : t('serverError')}</p>
      {error?.requestId && <p className="request-id">{t('requestIdLabel')}: <code>{error.requestId}</code></p>}
      {error?.fieldErrors?.length > 0 && <ul className="field-errors">{error.fieldErrors.map((fieldError, index) =>
        <li key={`${fieldError.field}-${index}`}>{fieldError.field}: {fieldError.message}</li>)}</ul>}
      {onRetry && <button className="button button-outline button-small" type="button" onClick={onRetry}>
        <RefreshCw size={16} aria-hidden="true" />{t('retry')}
      </button>}
    </div>
  </section>;
}

function DemoBanner({ t }) {
  return <div className="demo-banner" role="note">
    <ShieldCheck size={17} aria-hidden="true" />
    <span><strong>{t('demo')}.</strong> {t('demoNote')}</span>
  </div>;
}

function LanguageButton() {
  const { t, i18n } = useTranslation();
  const switchLanguage = () => {
    const language = i18n.language === 'hi' ? 'en' : 'hi';
    i18n.changeLanguage(language);
    document.documentElement.lang = language;
    globalThis.localStorage?.setItem('shramshield-language', language);
  };
  return <button className="language-button" type="button" onClick={switchLanguage} aria-label={`${t('language')}: ${i18n.language === 'hi' ? 'English' : 'हिन्दी'}`}>
    <Languages size={17} aria-hidden="true" />{i18n.language === 'hi' ? 'English' : 'हिन्दी'}
  </button>;
}

function Header({ coordinator = false }) {
  const { t } = useTranslation();
  const location = useLocation();
  const workerLinks = [
    { to: '/worker', label: t('home'), icon: WalletCards, match: (path) => path === '/worker' },
    { to: '/worker/breakdown', label: t('shifts'), icon: ClipboardList, match: (path) => path.startsWith('/worker/breakdown') },
    { to: '/worker/request', label: t('request'), icon: FileText, match: (path) => path.startsWith('/worker/request') },
  ];
  return <header className="site-header">
    <div className="header-inner flex items-center">
      <Link to="/" className="wordmark" aria-label="ShramShield home"><span className="wordmark-icon"><ShieldCheck size={21} /></span><span>{t('brand')}</span></Link>
      <nav className="desktop-nav" aria-label={coordinator ? t('coordinatorNav') : t('workerNav')}>
        {(coordinator
          ? [{ to: '/review', label: t('queue'), icon: ClipboardList, match: (path) => path.startsWith('/review') }]
          : workerLinks).map(({ to, label, icon: Icon, match }) => (
          <Link className={`nav-link ${match(location.pathname) ? 'nav-active' : ''}`} aria-current={match(location.pathname) ? 'page' : undefined} to={to} key={to}>
            <Icon size={18} aria-hidden="true" />{label}
          </Link>
        ))}
      </nav>
      <Link className="demo-switch" to={coordinator ? '/worker' : '/review'}>
        {t(coordinator ? 'workerDemo' : 'coordinatorDemo')}
      </Link>
      <LanguageButton />
    </div>
  </header>;
}

function Shell({ children, coordinator = false }) {
  const { t } = useTranslation();
  const location = useLocation();
  const workerLinks = [
    { to: '/worker', label: t('home'), icon: WalletCards },
    { to: '/worker/breakdown', label: t('shifts'), icon: ClipboardList },
    { to: '/worker/request', label: t('request'), icon: FileText },
  ];
  return <div className="app-shell">
    <a className="skip-link" href="#main-content">{t('skipContent')}</a>
    <Header coordinator={coordinator} />
    <DemoBanner t={t} />
    <main id="main-content" className="main-content mx-auto w-full">{children}</main>
    <footer className="site-footer">{t('footer')}</footer>
    {!coordinator && location.pathname !== '/' && <nav className="mobile-nav" aria-label={t('workerNav')}>
      {workerLinks.map(({ to, label, icon: Icon }) => {
        const active = to === '/worker' ? location.pathname === to
          : to === '/worker/breakdown' ? location.pathname.startsWith(to)
            : location.pathname.startsWith(to);
        return <Link key={to} to={to} aria-current={active ? 'page' : undefined} className={active ? 'mobile-active' : ''}>
          <Icon size={20} aria-hidden="true" /><span>{label}</span>
        </Link>;
      })}
    </nav>}
  </div>;
}

function PageHeading({ eyebrow, title, backTo, backLabel }) {
  return <div className="page-heading">
    {backTo && <Link className="back-link" to={backTo}><ArrowLeft size={17} aria-hidden="true" />{backLabel}</Link>}
    {eyebrow && <p className="eyebrow">{eyebrow}</p>}
    <h1 tabIndex="-1">{title}</h1>
  </div>;
}

function EmptyState({ title, body, action }) {
  return <section className="empty-state">
    <CircleHelp size={25} aria-hidden="true" />
    <h2>{title}</h2><p>{body}</p>{action}
  </section>;
}

function CurrencyLine({ label, paise, language, emphasized = false }) {
  return <div className={`currency-line ${emphasized ? 'currency-emphasis' : ''}`}>
    <dt>{label}</dt><dd>{formatRupees(paise, language)}</dd>
  </div>;
}

function IncomeStatement({ impact, language, t, revision }) {
  return <section className="statement" aria-label={t('breakdown')}>
    <dl>
      <CurrencyLine label={t('estimatedLoss')} paise={impact.estimatedLossPaise} language={language} />
      <CurrencyLine label={t('confirmedSupport')} paise={impact.confirmedSupportPaise} language={language} />
      <CurrencyLine label={t('remainingGap')} paise={impact.remainingGapPaise} language={language} emphasized />
    </dl>
    <p className="statement-note">{t('gapHelp')}</p>
    <p className="revision-note">{t('revision')} {revision ?? impact.calculationRevision}</p>
  </section>;
}

function StatusBadge({ status, t }) {
  const key = `status_${status}`;
  return <span className={`status-badge status-${String(status || '').toLowerCase()}`}>{t(key, { defaultValue: status || t('pending') })}</span>;
}

function LandingPage() {
  const { t } = useTranslation();
  return <Shell>
    <section className="landing-layout">
      <div className="landing-copy">
        <p className="eyebrow"><Leaf size={16} aria-hidden="true" /> {t('welcomeEyebrow')}</p>
        <h1>{t('tagline')}</h1>
        <p className="landing-intro">{t('intro')}</p>
        <div className="landing-actions">
          <Link className="button button-primary" to="/worker">{t('getStarted')}<ArrowRight size={18} aria-hidden="true" /></Link>
          <Link className="button button-outline" to="/review"><ClipboardList size={18} aria-hidden="true" />{t('coordinator')}</Link>
        </div>
        <p className="auth-note"><ShieldCheck size={17} aria-hidden="true" />{t('signInNote')}</p>
        <div className="steps-row" aria-label={t('howItWorks')}>
          <span><b>1</b> {t('stepShifts')}</span><ArrowRight size={15} aria-hidden="true" />
          <span><b>2</b> {t('stepEstimate')}</span><ArrowRight size={15} aria-hidden="true" />
          <span><b>3</b> {t('stepTracking')}</span>
        </div>
      </div>
      <aside className="landing-aside">
        <div className="landing-art" aria-hidden="true"><div className="art-shield"><ShieldCheck size={78} strokeWidth={1.4} /></div><div className="art-rule" /><div className="art-lines"><i /><i /><i /></div></div>
        <h2>{t('howItWorks')}</h2>
        <p>{t('howItWorksBody')}</p>
        <details className="plain-disclosure">
          <summary>{t('privacyLimits')} <ChevronDown size={17} aria-hidden="true" /></summary>
          <p>{t('privacyBody')}</p>
        </details>
      </aside>
    </section>
  </Shell>;
}

function HomePage() {
  const { t, i18n } = useTranslation();
  const remote = useRemote(async () => {
    const [profile, impact, cases, programmes] = await Promise.all([
      api.profile(), api.impact(PROGRAM_ID, PERIOD_ID), api.myCases(PROGRAM_ID, PERIOD_ID), api.programmes(PERIOD_ID),
    ]);
    return { profile, impact, cases, programmes };
  }, []);
  if (remote.loading) return <Shell><Loading label={t('loading')} /></Shell>;
  if (remote.error) return <Shell><ErrorState error={remote.error} onRetry={remote.reload} t={t} /></Shell>;

  const { profile, impact, cases, programmes } = remote.data;
  const currentCase = cases.data.items?.[0] || (impact.data.caseId ? { caseId: impact.data.caseId } : null);
  const selectedProgram = programmes.data.items?.find((item) => item.programId === impact.data.programId && item.periodId === impact.data.periodId);
  const amount = impact.data.estimatedLossPaise;
  return <Shell>
    <div className="dashboard-grid">
      <section className="dashboard-main">
        <PageHeading eyebrow={`${profile.data.displayName} · ${profile.data.site?.label || t('site')}`} title={t('dashboard')} />
        <div className="context-line"><CalendarDays size={17} aria-hidden="true" /><span>{selectedProgram?.programLabel || impact.data.programId}</span><span className="context-dot">·</span><span>{t('period')}: {selectedProgram?.periodLabel || impact.data.periodId}</span><span className="context-dot">·</span><span>{t('site')}: {profile.data.site?.label || profile.data.site?.siteId}</span></div>
        <div className="restriction-note"><FileCheck2 size={18} aria-hidden="true" /><span>{t('historicalContext')}</span></div>
        <IncomeStatement impact={impact.data} language={i18n.language} t={t} />
        <div className="primary-action-area">
          {currentCase ? <Link className="button button-primary" to="/worker/request">{t('trackRequest')}<ArrowRight size={18} /></Link>
            : impact.data.canRequestAssistance && amount > 0
              ? <Link className="button button-primary" to="/worker/request/new">{t('requestSupport')}<ArrowRight size={18} /></Link>
              : <p className="muted-copy">{impact.data.pendingShifts ? `${impact.data.pendingShifts} ${t('pendingShifts')}` : t('actionUnavailable')}</p>}
          <Link className="text-link" to="/worker/breakdown">{t('viewBreakdown')}<ArrowRight size={16} /></Link>
        </div>
      </section>
      <aside className="dashboard-aside">
        <section className="side-summary">
          <h2>{t('glance')}</h2>
          <div className="metric-row"><span>{t('restrictionAffectedShifts')}</span><strong>{impact.data.restrictionAffectedShifts}</strong></div>
          <div className="metric-row"><span>{t('verifiedUnpaidShifts')}</span><strong>{impact.data.verifiedUnpaidShifts}</strong></div>
          <div className="metric-row"><span>{t('pendingShifts')}</span><strong>{impact.data.pendingShifts}</strong></div>
          <div className="metric-row"><span>{t('latest')}</span><strong className="date-value">{dateFormat(impact.data.snapshotAt, i18n.language, true)}</strong></div>
          {currentCase && <div className="case-preview"><span>{t('currentCase')}</span><strong>{currentCase.caseId}</strong><StatusBadge status={currentCase.status} t={t} /></div>}
        </section>
        {currentCase && <Link className="side-link" to="/worker/request"><FileText size={18} />{t('timeline')}<ArrowRight size={16} /></Link>}
        <p className="small-print">{t('demoPastNote')}</p>
      </aside>
    </div>
  </Shell>;
}

function ShiftRow({ shift, language, t, restrictionMap = {} }) {
  const classification = t(`code_${shift.classification}`, { defaultValue: shift.classification });
  const payStatus = t(`code_${shift.payStatus}`, { defaultValue: shift.payStatus });
  const verificationStatus = t(`code_${shift.verificationStatus}`, { defaultValue: shift.verificationStatus });
  return <details className="shift-row">
    <summary>
      <span className="shift-date">{dateFormat(shift.workDate, language)}</span>
      <span className="shift-main"><strong>{shift.shiftId} · {classification}</strong><small>{payStatus} · {verificationStatus}</small></span>
      <span className="shift-amount">{formatRupees(shift.lossPaise, language)}</span>
      <span className="sr-only">{t('details')}</span>
    </summary>
    <div className="shift-details">
      <dl className="detail-grid">
        <div><dt>{t('site')}</dt><dd>{shift.siteId}</dd></div>
        <div><dt>{t('workDate')}</dt><dd>{dateFormat(shift.startAt, language, true)} – {dateFormat(shift.endAt, language, true)}</dd></div>
        <div><dt>{t('verification')}</dt><dd>{verificationStatus} · {t('evidenceVersionLabel')} {shift.evidenceVersion}</dd></div>
        <div><dt>{t('loss')}</dt><dd>{formatRupees(shift.lossPaise, language)}</dd></div>
        <div><dt>{t('classification')}</dt><dd>{t(`reasonCode_${shift.reasonCode}`, { defaultValue: shift.reasonCode || classification })}</dd></div>
      </dl>
      {shift.applicableOrders?.length > 0 && <div className="order-list"><strong>{t('orders')}</strong>
        {shift.applicableOrders.map((order) => {
          const full = restrictionMap[order.orderId];
          return <span key={`${order.orderId}-${order.revision}`}>
            {order.orderId} v{order.revision}{full?.sourceRef ? ` · ${full.sourceRef}` : order.sourceRef ? ` · ${order.sourceRef}` : ''}
            {full && ` · ${full.authority} · ${dateFormat(full.effectiveFrom, language)}–${dateFormat(full.effectiveTo, language)}`}
          </span>;
        })}
      </div>}
    </div>
  </details>;
}

function BreakdownPage() {
  const { t, i18n } = useTranslation();
  const [filter, setFilter] = useState('ALL');
  const [moreShifts, setMoreShifts] = useState([]);
  const [pageError, setPageError] = useState(null);
  const [paging, setPaging] = useState(false);
  const [nextCursor, setNextCursor] = useState(null);
  const remote = useRemote(async () => {
    const [shifts, profile] = await Promise.all([api.shifts(PROGRAM_ID, PERIOD_ID, filter), api.profile()]);
    const restrictions = await api.restrictions(profile.data.site.siteId, PERIOD_ID);
    return {
      shifts: shifts.data,
      restrictionMap: Object.fromEntries(restrictions.data.items.map((order) => [order.orderId, order])),
    };
  }, [filter]);
  useEffect(() => { setMoreShifts([]); setPageError(null); }, [filter]);
  useEffect(() => {
    if (!remote.loading && remote.data) setNextCursor(remote.data.shifts.nextCursor);
  }, [remote.loading, remote.data]);
  const loadMore = async () => {
    if (!nextCursor || paging) return;
    setPaging(true); setPageError(null);
    try {
      const response = await api.shifts(PROGRAM_ID, PERIOD_ID, filter, nextCursor);
      setMoreShifts((items) => [...items, ...(response.data.items || [])]);
      setNextCursor(response.data.nextCursor);
    } catch (error) { setPageError(safeApiError(error)); }
    finally { setPaging(false); }
  };
  return <Shell>
    <PageHeading backTo="/worker" backLabel={t('home')} eyebrow="W001 · P001" title={t('breakdown')} />
    {remote.loading ? <Loading label={t('loading')} /> : remote.error ? <ErrorState error={remote.error} onRetry={remote.reload} t={t} />
      : <section className="reading-column">
        <p className="intro-copy">{t('overlapExplanation')}</p>
        <div className="filter-row">
          <label htmlFor="shift-filter">{t('filter')}</label>
          <select id="shift-filter" className="field-control" value={filter} onChange={(event) => setFilter(event.target.value)}>
            {SHIFT_FILTERS.map((status) => <option value={status} key={status}>{status === 'ALL' ? t('all') : t(`code_${status}`, { defaultValue: status.replaceAll('_', ' ') })}</option>)}
          </select>
        </div>
        <div className="shift-list">
          {remote.data.shifts.items?.length ? [...remote.data.shifts.items, ...moreShifts].map((shift) => <ShiftRow key={shift.shiftId} shift={shift} language={i18n.language} t={t} restrictionMap={remote.data.restrictionMap} />) : <EmptyState title={t('noData')} body={t('noData')} />}
        </div>
        {pageError && <ErrorState error={pageError} onRetry={loadMore} t={t} />}
        {nextCursor && <button className="button button-outline button-wide" type="button" onClick={loadMore} disabled={paging}>{paging ? t('loadingMore') : t('loadMore')}</button>}
        <p className="revision-note">{t('revision')} {remote.data.shifts.calculationRevision}</p>
      </section>}
  </Shell>;
}

function RequestPage() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const [confirming, setConfirming] = useState(false);
  const [busy, setBusy] = useState(false);
  const [intent, setIntent] = useState(null);
  const [outcome, setOutcome] = useState(null);
  const [selectedKey, setSelectedKey] = useState('');
  const catalogue = useRemote(async () => {
    const [programmes, profile] = await Promise.all([api.programmes(), api.profile()]);
    return { programmes: programmes.data.items || [], profile: profile.data };
  }, []);
  const selectedProgram = catalogue.data?.programmes.find((program) => programKey(program) === selectedKey);
  const selectedPair = [selectedProgram?.programId || null, selectedProgram?.periodId || null];
  const current = useRemote(async () => {
    if (!selectedProgram) return null;
    const [impact, cases] = await Promise.all([
      api.impact(selectedProgram.programId, selectedProgram.periodId),
      api.myCases(selectedProgram.programId, selectedProgram.periodId),
    ]);
    return { impact: impact.data, cases: cases.data.items || [] };
  }, selectedPair);

  const resolveStatus = async () => {
    if (!selectedProgram) return;
    setBusy(true);
    try {
      const result = await api.myCases(selectedProgram.programId, selectedProgram.periodId);
      const found = result.data.items?.[0];
      if (found) navigate(`/worker/request?caseId=${encodeURIComponent(found.caseId)}`, { replace: true });
      else setOutcome({ ...outcome, statusChecked: true });
    } catch (error) {
      setOutcome(safeApiError(error));
    } finally { setBusy(false); }
  };

  const send = async () => {
    if (!selectedProgram || !current.data) return;
    const nextIntent = intent || {
      key: newIdempotencyKey(),
      body: {
        programId: selectedProgram.programId,
        periodId: selectedProgram.periodId,
        calculationRevision: current.data.impact.calculationRevision,
      },
    };
    setIntent(nextIntent);
    setBusy(true);
    setOutcome(null);
    try {
      const result = await api.submitRequest(nextIntent.body, nextIntent.key);
      navigate(`/worker/request?caseId=${encodeURIComponent(result.data.caseId)}`, { state: { created: result.data.resolution === 'CREATED', caseId: result.data.caseId } });
    } catch (error) {
      const safeError = safeApiError(error);
      setOutcome(safeError);
      if (!safeError.uncertain) setIntent(null);
      setConfirming(false);
    } finally { setBusy(false); }
  };

  if (catalogue.loading) return <Shell><Loading label={t('loading')} /></Shell>;
  if (catalogue.error) return <Shell><PageHeading title={t('requestSupport')} /><ErrorState error={catalogue.error} onRetry={catalogue.reload} t={t} /></Shell>;
  const programmes = catalogue.data.programmes.filter((program) => program.active);
  if (!programmes.length) return <Shell><PageHeading backTo="/worker" backLabel={t('home')} title={t('requestSupport')} /><EmptyState title={t('noPrograms')} body={t('noPrograms')} /></Shell>;
  if (selectedProgram && current.loading) return <Shell><PageHeading backTo="/worker" backLabel={t('home')} title={t('requestSupport')} /><Loading label={t('loading')} /></Shell>;
  if (selectedProgram && current.error) return <Shell><PageHeading backTo="/worker" backLabel={t('home')} title={t('requestSupport')} /><ErrorState error={current.error} onRetry={current.reload} t={t} /></Shell>;
  const impact = current.data?.impact;
  const cases = current.data?.cases || [];
  const existing = cases[0];

  if (outcome?.uncertain) return <Shell>
    <PageHeading backTo="/worker" backLabel={t('home')} title={t('requestSupport')} />
    <div className="reading-column">
      <div className="feedback feedback-warning" role="status"><Clock3 size={21} /><div className="feedback-copy"><h2>{t('unknown')}</h2><p>{t(`error_${outcome.code}`, { defaultValue: outcome.message })}</p>
        {outcome.requestId && <p className="request-id">{t('requestIdLabel')}: <code>{outcome.requestId}</code></p>}</div></div>
      {outcome.statusChecked && <p className="inline-note">{t('noSavedRequest')}</p>}
      <div className="action-row">
        <button className="button button-primary" type="button" onClick={send} disabled={busy || !intent}>{busy ? t('loading') : t('retrySame')}</button>
        <button className="button button-outline" type="button" onClick={resolveStatus} disabled={busy}>{t('checkStatus')}</button>
      </div>
    </div>
  </Shell>;

  if ([401, 403, 404, 409].includes(outcome?.status)) return <Shell>
    <PageHeading backTo="/worker" backLabel={t('home')} title={t('requestSupport')} />
    <div className="reading-column">
      <ErrorState error={outcome} t={t} />
      <p className="inline-note">{t('resolveFirst')}</p>
      <div className="action-row"><button className="button button-outline" type="button" onClick={resolveStatus} disabled={busy}>{t('checkStatus')}</button>
        <Link className="button button-primary" to="/worker">{t('homeLink')}</Link></div>
    </div>
  </Shell>;

  return <Shell>
    <PageHeading backTo="/worker" backLabel={t('home')} title={t('requestSupport')} />
    <div className="reading-column">
      {outcome && <ErrorState error={outcome} t={t} />}
      <label className="field-label">{t('selectProgram')}
        <select className="field-control" value={selectedKey} onChange={(event) => {
          setSelectedKey(event.target.value); setOutcome(null); setIntent(null); setConfirming(false);
        }}>
          <option value="">{t('chooseProgram')}</option>
          {programmes.map((program) => <option key={`${program.programId}-${program.periodId}`} value={programKey(program)}>
            {program.programLabel} · {program.periodLabel}
          </option>)}
        </select>
      </label>
      {!selectedProgram && <p className="inline-note">{t('chooseProgramHint')}</p>}
      {existing && <EmptyState title={t('currentCase')} body={`${t('caseId')}: ${existing.caseId} · ${t(`status_${existing.status}`, { defaultValue: existing.status })}`}
        action={<Link className="button button-primary" to={`/worker/request?caseId=${encodeURIComponent(existing.caseId)}`}>{t('trackRequest')}<ArrowRight size={18} /></Link>} />}
      {!existing && impact && <>
      <section className="form-summary">
        <div className="summary-context"><span>{t('profile')}: {catalogue.data.profile.displayName}</span><span>{t('site')}: {catalogue.data.profile.site?.label}</span></div>
        <h2>{t('reviewBeforeSend')}</h2>
        <p>{selectedProgram.programLabel} · {selectedProgram.periodLabel}</p>
        <dl><CurrencyLine label={t('estimatedLoss')} paise={impact.estimatedLossPaise} language={i18n.language} />
          <div className="currency-line"><dt>{t('restrictionAffectedShifts')}</dt><dd>{impact.restrictionAffectedShifts}</dd></div>
          <div className="currency-line"><dt>{t('verifiedUnpaidShifts')}</dt><dd>{impact.verifiedUnpaidShifts}</dd></div>
          {impact.pendingShifts > 0 && <div className="currency-line"><dt>{t('pendingShifts')}</dt><dd>{impact.pendingShifts}</dd></div>}
        </dl>
        <p className="warning-note">{t('estimateWarning')}</p>
      </section>
      {!confirming ? <button className="button button-primary button-wide" type="button"
        disabled={!impact.canRequestAssistance || !programmes.some((item) => item.active) || impact.estimatedLossPaise <= 0}
        onClick={() => setConfirming(true)}>{t('continue')}<ArrowRight size={18} /></button>
        : <section className="confirm-box" aria-labelledby="confirm-title">
          <h2 id="confirm-title">{t('submit')}?</h2>
          <p>{t('estimateWarning')}</p>
          <div className="action-row">
            <button className="button button-primary" type="button" onClick={send} disabled={busy}>{busy ? t('loading') : t('confirm')}</button>
            <button className="button button-outline" type="button" onClick={() => setConfirming(false)} disabled={busy}>{t('cancel')}</button>
          </div>
        </section>}
      {!impact.canRequestAssistance && <p className="inline-note">{t('actionUnavailable')}</p>}
      </>}
    </div>
  </Shell>;
}

function TrackingPage() {
  const { t, i18n } = useTranslation();
  const location = useLocation();
  const caseId = new URLSearchParams(location.search).get('caseId');
  const [moreHistory, setMoreHistory] = useState([]);
  const [historyCursor, setHistoryCursor] = useState(null);
  const [historyError, setHistoryError] = useState(null);
  const [loadingHistory, setLoadingHistory] = useState(false);
  const remote = useRemote(async () => {
    if (caseId) {
      const detail = await api.caseDetail(caseId);
      const history = await api.caseHistory(caseId);
      return { detail: detail.data, history: history.data.items || [], historyCursor: history.data.nextCursor, resolution: location.state };
    }
    const result = await api.myCases(PROGRAM_ID, PERIOD_ID);
    const found = result.data.items?.[0];
    if (!found) return null;
    const [detail, history] = await Promise.all([api.caseDetail(found.caseId), api.caseHistory(found.caseId)]);
    return { detail: detail.data, history: history.data.items || [], historyCursor: history.data.nextCursor, resolution: location.state };
  }, [caseId]);
  useEffect(() => {
    setMoreHistory([]);
    setHistoryError(null);
  }, [caseId]);
  useEffect(() => {
    if (!remote.loading && remote.data) setHistoryCursor(remote.data.historyCursor);
  }, [remote.loading, remote.data]);
  const loadMoreHistory = async () => {
    if (!historyCursor || loadingHistory || !remote.data?.detail.caseId) return;
    setLoadingHistory(true); setHistoryError(null);
    try {
      const response = await api.caseHistory(remote.data.detail.caseId, historyCursor);
      setMoreHistory((items) => [...items, ...(response.data.items || [])]);
      setHistoryCursor(response.data.nextCursor);
    } catch (error) { setHistoryError(safeApiError(error)); }
    finally { setLoadingHistory(false); }
  };
  if (remote.loading) return <Shell><PageHeading title={t('trackRequest')} /><Loading label={t('loading')} /></Shell>;
  if (remote.error) return <Shell><PageHeading title={t('trackRequest')} /><ErrorState error={remote.error} onRetry={remote.reload} t={t} /></Shell>;
  if (!remote.data) return <Shell><PageHeading backTo="/worker" backLabel={t('home')} title={t('trackRequest')} />
    <div className="reading-column"><EmptyState title={t('noCases')} body={t('noCases')} action={<Link className="button button-outline" to="/worker">{t('homeLink')}</Link>} /></div></Shell>;
  const { detail } = remote.data;
  const history = [...remote.data.history, ...moreHistory];
  return <Shell>
    <PageHeading backTo="/worker" backLabel={t('home')} eyebrow={`${detail.programId} · ${detail.periodId}`} title={t('trackRequest')} />
    <div className="reading-column">
      {remote.data.resolution?.caseId && <div className="feedback feedback-success" role="status"><Check size={20} />{remote.data.resolution.created ? t('saveSuccess') : t('currentCase')}</div>}
      <section className="case-card">
        <div className="case-topline"><span>{t('caseId')}</span><strong className="mono-id">{detail.caseId}</strong></div>
        <div className="case-topline"><span>{t('status')}</span><StatusBadge status={detail.status} t={t} /></div>
        <div className="case-topline"><span>{t('revision')}</span><strong>{detail.calculationRevision}</strong></div>
        <IncomeStatement impact={detail} language={i18n.language} t={t} />
        {detail.status === 'ACCEPTED' && <p className="inline-note">{t('acceptedNoReceipt')}</p>}
        {detail.receipts?.map((receipt) => <div className="receipt-line" key={receipt.receiptId}>
          <BadgeCheck size={18} aria-hidden="true" /><span>{dateFormat(receipt.receivedOn, i18n.language)} · {formatRupees(receipt.amountPaise, i18n.language)} · {receipt.verified ? t('status_VERIFIED') : t('pending')}</span>
        </div>)}
      </section>
      <div className="action-row">
        <Link className="button button-outline" to="/worker/breakdown">{t('viewBreakdown')}</Link>
        {detail.allowedActions?.includes('REPORT_CORRECTION') && <Link className="button button-outline" to="/worker/request/correction">{t('reportMistake')}</Link>}
        {detail.revisions?.length > 1 && <Link className="button button-outline" to="/worker/request/history">{t('correction')}</Link>}
      </div>
      <section className="timeline-section">
        <h2>{t('timeline')}</h2>
        {history.length ? <ol className="timeline-list">{history.map((event) => <li key={event.eventId}>
          <span className="timeline-dot" aria-hidden="true" />
          <div><div className="timeline-heading"><strong>{t(`event_${event.action}`, { defaultValue: event.action?.replaceAll('_', ' ') || t(`status_${event.status}`, { defaultValue: event.status }) })}</strong><time>{dateFormat(event.occurredAt, i18n.language, true)}</time></div>
            <p>{event.reason || t(`status_${event.status}`, { defaultValue: event.status })}</p>
            <small>{t('revision')} {event.calculationRevision} · {t('versionLabel')} {event.caseVersion}</small>
          </div>
        </li>)}</ol> : <EmptyState title={t('noData')} body={t('noData')} />}
        {historyError && <ErrorState error={historyError} onRetry={loadMoreHistory} t={t} />}
        {historyCursor && <button className="button button-outline button-wide" type="button" onClick={loadMoreHistory} disabled={loadingHistory}>{loadingHistory ? t('loadingMore') : t('loadMore')}</button>}
      </section>
    </div>
  </Shell>;
}

function CorrectionReportPage() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const [selected, setSelected] = useState([]);
  const [reason, setReason] = useState('');
  const [retained, setRetained] = useState({});
  const [intent, setIntent] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const remote = useRemote(async () => {
    const mine = await api.myCases(PROGRAM_ID, PERIOD_ID);
    const item = mine.data.items?.[0];
    if (!item) return null;
    const [detail, shifts] = await Promise.all([api.caseDetail(item.caseId), api.shifts(PROGRAM_ID, PERIOD_ID)]);
    return { detail, shifts: shifts.data.items };
  }, []);
  if (remote.loading) return <Shell><Loading label={t('loading')} /></Shell>;
  if (remote.error) return <Shell><ErrorState error={remote.error} onRetry={remote.reload} t={t} /></Shell>;
  if (!remote.data) return <Shell><PageHeading title={t('reportMistake')} /><EmptyState title={t('noCases')} body={t('noCases')} /></Shell>;
  const { detail, shifts } = remote.data;
  const toggle = (id) => setSelected((values) => values.includes(id) ? values.filter((value) => value !== id) : [...values, id]);
  const createPayload = () => ({
    caseId: detail.data.caseId,
    programId: detail.data.programId,
    periodId: detail.data.periodId,
    reason: reason.trim(),
    changes: selected.map((shiftId) => ({
      shiftId,
      expectedEvidenceVersion: shifts.find((row) => row.shiftId === shiftId).evidenceVersion,
      changeType: 'PAYMENT_STATUS',
      proposed: { payStatus: 'PAID', retainedPayPaise: rupeesToPaise(retained[shiftId]) },
    })),
  });
  const submit = async () => {
    if (!intent && (!selected.length || reason.trim().length < 1 || reason.trim().length > 500)) return;
    if (!intent && selected.some((shiftId) => rupeesToPaise(retained[shiftId]) === null)) return;
    const next = intent || { key: newIdempotencyKey(), body: createPayload(), etag: etagFrom(detail) };
    setIntent(next); setBusy(true); setError(null);
    try {
      await api.reportCorrection(next.body, next.key, next.etag);
      navigate('/worker/request', { replace: true });
    } catch (failure) {
      const safeError = safeApiError(failure);
      setError(safeError);
      if (!safeError.uncertain) setIntent(null);
    }
    finally { setBusy(false); }
  };
  return <Shell>
    <PageHeading backTo="/worker/request" backLabel={t('request')} title={t('reportMistake')} />
    <form className="reading-column form-stack" onSubmit={(event) => { event.preventDefault(); submit(); }}>
      {error && <ErrorState error={error} onRetry={error.status === 409 ? () => { setIntent(null); setError(null); remote.reload(); } : undefined} t={t} />}
      {error?.uncertain && <button className="button button-outline" type="button" onClick={remote.reload}>{t('checkStatus')}</button>}
      {detail.data.pendingCorrectionId && <div className="feedback feedback-warning"><Clock3 size={20} /><div><strong>{t('status_PENDING')}</strong><p>{t('pendingCorrectionExists')}</p></div></div>}
      <p className="intro-copy">{t('correctionReportIntro')}</p>
      <fieldset className="shift-picker"><legend>{t('shiftsAtSite')}</legend>
        {shifts.filter((shift) => shift.payStatus !== 'PAID').map((shift) => <label className="checkbox-row" key={shift.shiftId}>
          <input type="checkbox" checked={selected.includes(shift.shiftId)} onChange={() => toggle(shift.shiftId)} disabled={Boolean(intent) || Boolean(detail.data.pendingCorrectionId)} />
          <span><strong>{shift.shiftId} · {dateFormat(shift.workDate, i18n.language)}</strong><small>{t(`code_${shift.payStatus}`, { defaultValue: shift.payStatus })} · {formatRupees(shift.lossPaise, i18n.language)} {t('loss').toLowerCase()}</small></span>
        </label>)}
      </fieldset>
      {selected.map((id) => <label className="field-label" key={`amount-${id}`}>{id} · {t('amountRupees')} <span className="required">{t('required')}</span>
        <input className="field-control" type="number" min="0" step="0.01" required value={retained[id] ?? ''}
          onChange={(event) => setRetained((values) => ({ ...values, [id]: event.target.value }))} disabled={Boolean(intent) || Boolean(detail.data.pendingCorrectionId)} />
      </label>)}
      <label className="field-label">{t('correctionReason')} <span className="required">{t('required')}</span>
        <textarea className="field-control textarea" maxLength={500} value={reason}
          onChange={(event) => setReason(event.target.value)} aria-describedby="reason-count" required disabled={Boolean(intent) || Boolean(detail.data.pendingCorrectionId)} />
        <small id="reason-count">{reason.length}/500</small>
      </label>
      <button className="button button-primary button-wide" type="submit"
        disabled={busy || !selected.length || Boolean(detail.data.pendingCorrectionId) || error?.status === 409 || !etagFrom(detail)}>
        {busy ? t('loading') : error?.uncertain ? t('retrySame') : t('sendCorrection')}
      </button>
    </form>
  </Shell>;
}

function CoordinatorQueuePage() {
  const { t, i18n } = useTranslation();
  const [status, setStatus] = useState('');
  const [moreCases, setMoreCases] = useState([]);
  const [nextCursor, setNextCursor] = useState(null);
  const [pageError, setPageError] = useState(null);
  const [paging, setPaging] = useState(false);
  const remote = useRemote(() => reviewerApi.reviewerQueue(PERIOD_ID, status || undefined), [status]);
  useEffect(() => {
    setMoreCases([]);
    setPageError(null);
  }, [status]);
  useEffect(() => {
    if (!remote.loading && remote.data) setNextCursor(remote.data.nextCursor);
  }, [remote.loading, remote.data]);
  const loadMore = async () => {
    if (!nextCursor || paging) return;
    setPaging(true); setPageError(null);
    try {
      const response = await reviewerApi.reviewerQueue(PERIOD_ID, status || undefined, nextCursor);
      setMoreCases((items) => [...items, ...(response.data.items || [])]);
      setNextCursor(response.data.nextCursor);
    } catch (error) { setPageError(safeApiError(error)); }
    finally { setPaging(false); }
  };
  return <Shell coordinator>
    <PageHeading eyebrow={`P001 · ${PERIOD_ID}`} title={t('queue')} />
    {remote.loading ? <Loading label={t('loading')} /> : remote.error ? <ErrorState error={remote.error} onRetry={remote.reload} t={t} />
      : <section className="queue-wrap">
        <div className="filter-row"><label htmlFor="queue-filter">{t('filter')}</label><select className="field-control" id="queue-filter" value={status} onChange={(event) => setStatus(event.target.value)}>
          <option value="">{t('all')}</option>{STATUSES.map((value) => <option key={value} value={value}>{t(`status_${value}`, { defaultValue: value })}</option>)}
        </select></div>
        {remote.data.items?.length ? <div className="queue-list" role="list">
          {[...remote.data.items, ...moreCases].map((item) => <Link className="queue-item" role="listitem" to={`/review/${encodeURIComponent(item.caseId)}`} key={item.caseId}>
            <div className="queue-item-head"><strong className="mono-id">{item.caseId}</strong><StatusBadge status={item.status} t={t} /></div>
            <div className="queue-person">{item.workerDisplayName || item.workerId || t('submittedBy')}</div>
            <div className="queue-meta"><span>{item.programId} · {item.periodId}</span><span>{t('revision')} {item.calculationRevision}</span></div>
            <div className="queue-finance"><span>{t('estimatedLoss')}: {formatRupees(item.estimatedLossPaise, i18n.language)}</span><ArrowRight size={17} aria-hidden="true" /></div>
            <small>{t('latest')}: {dateFormat(item.updatedAt, i18n.language, true)}</small>
          </Link>)}
        </div> : <EmptyState title={t('emptyQueue')} body={t('emptyQueue')} />}
        {pageError && <ErrorState error={pageError} onRetry={loadMore} t={t} />}
        {nextCursor && <button className="button button-outline button-wide" type="button" onClick={loadMore} disabled={paging}>{paging ? t('loadingMore') : t('loadMore')}</button>}
      </section>}
  </Shell>;
}

function CaseDetailPage() {
  const { caseId } = useParams();
  const { t, i18n } = useTranslation();
  const [reason, setReason] = useState('');
  const [intent, setIntent] = useState(null);
  const [writeError, setWriteError] = useState(null);
  const [busy, setBusy] = useState(false);
  const remote = useRemote(async () => {
    const detail = await reviewerApi.caseDetail(caseId);
    const history = await reviewerApi.caseHistory(caseId);
    return { detail, history: history.data.items || [], lines: detail.data.lines || [] };
  }, [caseId]);
  const doReview = async (action) => {
    if (!reason.trim()) return;
    const next = intent || {
      key: newIdempotencyKey(),
      body: { action, reason: reason.trim(), evidenceRef: 'SIM-REVIEW-001' },
      etag: etagFrom(remote.data.detail),
    };
    setIntent(next); setBusy(true); setWriteError(null);
    try {
      await reviewerApi.reviewCase(caseId, next.body, next.key, next.etag);
      remote.reload();
      setReason(''); setIntent(null);
    } catch (failure) {
      const safeError = safeApiError(failure);
      setWriteError(safeError);
      if (safeError.status === 409) setIntent(null);
      else if (!safeError.uncertain) setIntent(null);
    }
    finally { setBusy(false); }
  };
  if (remote.loading) return <Shell coordinator><PageHeading backTo="/review" backLabel={t('queue')} title={t('review')} /><Loading label={t('loading')} /></Shell>;
  if (remote.error) return <Shell coordinator><PageHeading backTo="/review" backLabel={t('queue')} title={t('review')} /><ErrorState error={remote.error} onRetry={remote.reload} t={t} /></Shell>;
  const { detail: response, history, lines } = remote.data;
  const detail = response.data;
  const etag = etagFrom(response);
  return <Shell coordinator>
    <PageHeading backTo="/review" backLabel={t('queue')} eyebrow={`${detail.programId} · ${detail.periodId}`} title={`${t('review')} · ${detail.caseId}`} />
    <div className="dashboard-grid">
      <section className="dashboard-main">
        {writeError && <ErrorState error={writeError} onRetry={writeError.status === 409 ? () => { setIntent(null); setWriteError(null); remote.reload(); } : undefined} t={t} />}
        {writeError?.uncertain && <button className="button button-outline" type="button" onClick={remote.reload}>{t('checkStatus')}</button>}
        <div className="case-card">
          <div className="case-topline"><span>{t('status')}</span><StatusBadge status={detail.status} t={t} /></div>
          <div className="case-topline"><span>{t('revision')}</span><strong>{detail.calculationRevision} · {t('versionLabel')} {detail.caseVersion}</strong></div>
          <div className="case-topline"><span>{t('latest')}</span><strong>{dateFormat(detail.updatedAt, i18n.language, true)}</strong></div>
          <IncomeStatement impact={detail} language={i18n.language} t={t} />
          {detail.receipts?.map((receipt) => <div className="receipt-line" key={receipt.receiptId}><BadgeCheck size={18} />{formatRupees(receipt.amountPaise, i18n.language)} · {dateFormat(receipt.receivedOn, i18n.language)}</div>)}
        </div>
        <section className="detail-section"><h2>{t('shifts')}</h2>
          {lines.length ? lines.map((line) => <div className="revision-line" key={line.shiftId}>
            <strong>{line.shiftId}</strong> · {t('restrictionAffectedMinutes')}: {line.restrictionAffectedMinutes} · {t('loss')}: {formatRupees(line.lossPaise, i18n.language)}
            <p>{t(`reasonCode_${line.reasonCode}`, { defaultValue: line.explanation })}</p>
            {line.applicableOrders?.map((order) => <small key={`${order.orderId}-${order.revision}`}>{order.orderId} v{order.revision} · {order.sourceRef}</small>)}
          </div>) : <EmptyState title={t('noData')} body={t('noData')} />}
        </section>
        {history.length > 0 && <section className="timeline-section"><h2>{t('timeline')}</h2><ol className="timeline-list">{history.map((event) => <li key={event.eventId}>
          <span className="timeline-dot" /><div><div className="timeline-heading"><strong>{t(`event_${event.action}`, { defaultValue: event.action?.replaceAll('_', ' ') })}</strong><time>{dateFormat(event.occurredAt, i18n.language, true)}</time></div><p>{event.reason}</p></div>
        </li>)}</ol></section>}
      </section>
      <aside className="review-actions">
        <h2>{t('decision')}</h2>
        {detail.allowedActions?.includes('START_REVIEW') && <div className="form-stack">
          <label className="field-label">{t('decisionReason')}<textarea className="field-control textarea" maxLength={500} required value={reason} disabled={Boolean(intent)} onChange={(event) => setReason(event.target.value)} /></label>
          <button className="button button-primary button-wide" type="button" onClick={() => doReview('START_REVIEW')} disabled={busy || !reason.trim() || !etag}>{busy ? t('loading') : writeError?.uncertain ? t('retrySame') : t('startReview')}</button>
        </div>}
        {detail.allowedActions?.includes('ACCEPT') && <div className="form-stack">
          <label className="field-label">{t('decisionReason')}<textarea className="field-control textarea" maxLength={500} required value={reason} disabled={Boolean(intent)} onChange={(event) => setReason(event.target.value)} /></label>
          <button className="button button-primary button-wide" type="button" onClick={() => doReview('ACCEPT')} disabled={busy || !reason.trim() || !etag}>{busy ? t('loading') : writeError?.uncertain ? t('retrySame') : t('accept')}</button>
        </div>}
        {detail.allowedActions?.includes('RECORD_RECEIPT') && <Link className="button button-primary button-wide" to={`/review/${encodeURIComponent(detail.caseId)}/support`}>{t('recordReceipt')}<ArrowRight size={17} /></Link>}
        {detail.pendingCorrectionId && <Link className="button button-outline button-wide" to={`/review/${encodeURIComponent(detail.caseId)}/correction/${encodeURIComponent(detail.pendingCorrectionId)}`}>{t('reviewCorrection')}<ArrowRight size={17} /></Link>}
        {!detail.allowedActions?.length && <p className="inline-note">{t('noAction')}</p>}
        <p className="small-print">{t('queueOpeningNote')}</p>
      </aside>
    </div>
  </Shell>;
}

function ReceiptPage() {
  const { caseId } = useParams();
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const [form, setForm] = useState({ providerId: 'NGO1', providerReference: '', amountRupees: '', receivedOn: '', evidenceRef: '' });
  const [intent, setIntent] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const remote = useRemote(() => reviewerApi.caseDetail(caseId), [caseId]);
  const update = (key) => (event) => setForm((value) => ({ ...value, [key]: event.target.value }));
  const submit = async (event) => {
    event.preventDefault();
    const next = intent || {
      key: newIdempotencyKey(),
      body: {
        providerId: form.providerId,
        providerReference: form.providerReference,
        amountPaise: rupeesToPaise(form.amountRupees),
        receivedOn: form.receivedOn,
        evidenceRef: form.evidenceRef,
      },
      etag: etagFrom(remote.response),
    };
    setIntent(next); setBusy(true); setError(null);
    try {
      await reviewerApi.recordReceipt(caseId, next.body, next.key, next.etag);
      navigate(`/review/${encodeURIComponent(caseId)}`, { replace: true });
    } catch (failure) {
      const safeError = safeApiError(failure);
      setError(safeError);
      if (!safeError.uncertain) setIntent(null);
    }
    finally { setBusy(false); }
  };
  if (remote.loading) return <Shell coordinator><Loading label={t('loading')} /></Shell>;
  if (remote.error) return <Shell coordinator><ErrorState error={remote.error} onRetry={remote.reload} t={t} /></Shell>;
  return <Shell coordinator>
    <PageHeading backTo={`/review/${encodeURIComponent(caseId)}`} backLabel={t('review')} eyebrow={`${caseId} · ${formatRupees(remote.data.remainingGapPaise, i18n.language)} ${t('remaining')}`} title={t('recordReceipt')} />
    <form className="reading-column form-stack" onSubmit={submit}>
      {error && <ErrorState error={error} onRetry={error.status === 409 ? () => { setIntent(null); setError(null); remote.reload(); } : undefined} t={t} />}
      {error?.uncertain && <button className="button button-outline" type="button" onClick={remote.reload}>{t('checkStatus')}</button>}
      <div className="case-topline"><span>{t('status')}</span><StatusBadge status={remote.data.status} t={t} /></div>
      {remote.data.receipts?.map((receipt) => <div className="receipt-line" key={receipt.receiptId}>
        <BadgeCheck size={18} aria-hidden="true" /><span>{formatRupees(receipt.amountPaise, i18n.language)} · {dateFormat(receipt.receivedOn, i18n.language)}</span>
      </div>)}
      <p className="warning-note">{t('receiptExplanation')}</p>
      {[
        ['providerId', t('provider'), 'text'],
        ['providerReference', t('providerReference'), 'text'],
        ['amountRupees', t('amountRupees'), 'number'],
        ['receivedOn', t('receivedOn'), 'date'],
        ['evidenceRef', t('receiptEvidence'), 'text'],
      ].map(([key, label, type]) => <label className="field-label" key={key}>{label} <span className="required">{t('required')}</span>
        <input className="field-control" required type={type} min={type === 'number' ? '0.01' : undefined} step={type === 'number' ? '0.01' : undefined}
          value={form[key]} onChange={update(key)} disabled={busy || Boolean(intent)} maxLength={type === 'text' ? 100 : undefined} />
      </label>)}
      {rupeesToPaise(form.amountRupees) > remote.data.remainingGapPaise && <p className="inline-note">{t('overGapWarning')}</p>}
      <button className="button button-primary button-wide" type="submit" disabled={busy || error?.status === 409 || rupeesToPaise(form.amountRupees) === null || (!error?.uncertain && rupeesToPaise(form.amountRupees) > remote.data.remainingGapPaise) || !etagFrom(remote.response)}>{busy ? t('loading') : error?.uncertain ? t('retrySame') : t('saveReceipt')}</button>
    </form>
  </Shell>;
}

function CorrectionComparisonPage() {
  const { caseId, correctionId } = useParams();
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const [reason, setReason] = useState('');
  const [intent, setIntent] = useState(null);
  const [writeError, setWriteError] = useState(null);
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);
  const remote = useRemote(async () => {
    const [correction, detail, history] = await Promise.all([
      reviewerApi.corrections(correctionId), reviewerApi.caseDetail(caseId), reviewerApi.caseHistory(caseId),
    ]);
    return { correction, detail, history: history.data.items || [] };
  }, [caseId, correctionId]);
  const review = async (decision) => {
    if (!reason.trim()) return;
    const next = intent || {
      key: newIdempotencyKey(),
      body: { decision, expectedCaseVersion: remote.data.detail.data.caseVersion, reason: reason.trim(), evidenceRef: decision === 'VERIFY' ? 'SIM-VERIFY-CORRECTION-001' : undefined },
      etag: etagFrom(remote.data.correction),
    };
    setIntent(next); setBusy(true); setWriteError(null);
    try {
      const response = await reviewerApi.reviewCorrection(correctionId, next.body, next.key, next.etag);
      setResult(response.data);
    } catch (failure) {
      const safeError = safeApiError(failure);
      setWriteError(safeError);
      if (!safeError.uncertain) setIntent(null);
    }
    finally { setBusy(false); }
  };
  if (remote.loading) return <Shell coordinator><Loading label={t('loading')} /></Shell>;
  if (remote.error) return <Shell coordinator><ErrorState error={remote.error} onRetry={remote.reload} t={t} /></Shell>;
  const correction = remote.data.correction.data;
  const detail = remote.data.detail.data;
  const correctionStatus = result?.status || correction.status;
  const revisions = detail.revisions || [];
  const before = revisions.find((item) => item.revision === correction.beforeRevision);
  const after = correction.afterRevision ? revisions.find((item) => item.revision === correction.afterRevision) : null;
  const completed = result || (after ? {
    previousEstimatedLossPaise: before?.estimatedLossPaise,
    updatedEstimatedLossPaise: after.estimatedLossPaise,
    previousRemainingGapPaise: null,
    updatedRemainingGapPaise: detail.remainingGapPaise,
    changedShifts: correction.changes?.map((change) => change.shiftId) || [],
    explanation: correction.reviewReason,
  } : null);
  return <Shell coordinator>
    <PageHeading backTo={`/review/${encodeURIComponent(caseId)}`} backLabel={t('review')} eyebrow={`${caseId} · ${correctionId}`} title={t('correction')} />
    <div className="reading-column">
      {writeError && <ErrorState error={writeError} onRetry={writeError.status === 409 ? () => { setIntent(null); setWriteError(null); remote.reload(); } : undefined} t={t} />}
      {writeError?.uncertain && <button className="button button-outline" type="button" onClick={remote.reload}>{t('checkStatus')}</button>}
      <section className="case-card">
        <div className="case-topline"><span>{t('status')}</span><StatusBadge status={correctionStatus} t={t} /></div>
        <div className="case-topline"><span>{t('revision')}</span><strong>{correction.beforeRevision}{correction.afterRevision ? ` → ${correction.afterRevision}` : ''}</strong></div>
        <p>{correction.reason}</p>
        <div className="change-list">{correction.changes?.map((change) => <div className="change-row" key={change.shiftId}>
          <strong>{change.shiftId}</strong>          <span>{t(`code_${change.oldPayStatus}`, { defaultValue: change.oldPayStatus || '—' })} → {t(`code_${change.newPayStatus || change.proposedPayStatus}`, { defaultValue: change.newPayStatus || change.proposedPayStatus || '—' })}</span>
          <span>{formatRupees(change.proposedRetainedPayPaise, i18n.language)}</span>
        </div>)}</div>
      </section>
      {completed && <section className="comparison">
        <h2>{t('changedShifts')}: {completed.changedShifts?.join(', ') || correction.changes?.map((change) => change.shiftId).join(', ')}</h2>
        <ComparisonRow label={t('estimatedLoss')} before={completed.previousEstimatedLossPaise} after={completed.updatedEstimatedLossPaise} language={i18n.language} t={t} />
        <ComparisonRow label={t('remainingGap')} before={completed.previousRemainingGapPaise} after={completed.updatedRemainingGapPaise} language={i18n.language} t={t} />
        <div className="comparison-row"><span>{t('confirmedSupport')}</span><span>{formatRupees(detail.confirmedSupportPaise, i18n.language)} · {t('unchanged')}</span></div>
        {completed.explanation && <p className="inline-note">{completed.explanation}</p>}
      </section>}
      {!completed && correctionStatus === 'PENDING' && <div className="feedback feedback-warning"><Clock3 size={20} /><div><strong>{t('status_PENDING')}</strong><p>{t('pendingCorrectionExplanation')}</p></div></div>}
      {correctionStatus === 'PENDING' && <section className="review-actions review-correction-actions">
        <h2>{t('reviewCorrection')}</h2>
        <label className="field-label">{t('decisionReason')}<textarea className="field-control textarea" required maxLength={500} value={reason} disabled={Boolean(intent)} onChange={(event) => setReason(event.target.value)} /></label>
        <div className="action-row">
          <button className="button button-primary" type="button" disabled={busy || !reason.trim() || writeError?.status === 409} onClick={() => review('VERIFY')}>{busy ? t('loading') : writeError?.uncertain ? t('retrySame') : t('verify')}</button>
          <button className="button button-outline" type="button" disabled={busy || !reason.trim() || Boolean(intent) || writeError?.status === 409} onClick={() => review('REJECT')}>{t('reject')}</button>
        </div>
      </section>}
      {(result || correctionStatus !== 'PENDING') && <div className="action-row">
        <Link className="button button-outline" to={`/review/${encodeURIComponent(caseId)}`}>{t('review')}</Link>
        <button className="button button-primary" type="button" onClick={() => navigate('/review')}>{t('queue')}</button>
      </div>}
    </div>
  </Shell>;
}

function ComparisonRow({ label, before, after, language, t }) {
  return <div className="comparison-row"><strong>{label}</strong>
    <span><small>{t('before')}</small>{formatRupees(before, language)}</span>
    <span><small>{t('after')}</small>{formatRupees(after, language)}</span>
  </div>;
}

function WorkerHistoryPage() {
  const { t, i18n } = useTranslation();
  const remote = useRemote(async () => {
    const mine = await api.myCases(PROGRAM_ID, PERIOD_ID);
    const item = mine.data.items?.[0];
    if (!item) return null;
    const detail = await api.caseDetail(item.caseId);
    return detail.data;
  }, []);
  if (remote.loading) return <Shell><Loading label={t('loading')} /></Shell>;
  if (remote.error) return <Shell><ErrorState error={remote.error} onRetry={remote.reload} t={t} /></Shell>;
  if (!remote.data) return <Shell><PageHeading title={t('correction')} /><EmptyState title={t('noCases')} body={t('noCases')} /></Shell>;
  const revisions = remote.data.revisions || [];
  return <Shell>
    <PageHeading backTo="/worker/request" backLabel={t('request')} eyebrow={`${remote.data.caseId} · ${remote.data.periodId}`} title={t('correction')} />
    <div className="reading-column">
      {revisions.length > 1 ? <section className="comparison">
        <h2>{t('changedShifts')}: S14, S15</h2>
        <ComparisonRow label={t('estimatedLoss')} before={revisions[0].estimatedLossPaise} after={revisions[revisions.length - 1].estimatedLossPaise} language={i18n.language} t={t} />
        <ComparisonRow label={t('remainingGap')} before={null} after={remote.data.remainingGapPaise} language={i18n.language} t={t} />
        <div className="comparison-row"><span>{t('confirmedSupport')}</span><span>{formatRupees(remote.data.confirmedSupportPaise, i18n.language)} · {t('unchanged')}</span></div>
        {revisions.map((revision) => <p className="revision-line" key={revision.revision}>{t('revision')} {revision.revision} · {dateFormat(revision.calculatedAt, i18n.language, true)} · {revision.verifiedUnpaidShifts} unpaid shifts</p>)}
      </section> : <EmptyState title={t('noData')} body={t('noData')} />}
      <Link className="button button-outline" to="/worker/request">{t('trackRequest')}</Link>
    </div>
  </Shell>;
}

function App() {
  const { t } = useTranslation();
  const location = useLocation();
  const title = useMemo(() => {
    if (location.pathname.startsWith('/review')) return t('queue');
    if (location.pathname.includes('breakdown')) return t('breakdown');
    if (location.pathname.includes('request/new')) return t('requestSupport');
    if (location.pathname.includes('request')) return t('trackRequest');
    if (location.pathname.startsWith('/worker')) return t('dashboard');
    return t('brand');
  }, [location.pathname, t]);
  useEffect(() => { document.title = `${title} · ShramShield`; }, [title]);

  return <AppErrorBoundary
    title={t('appErrorTitle')}
    message={t('appErrorMessage')}
    retry={t('reloadApplication')}
  ><Routes>
    <Route path="/" element={<LandingPage />} />
    <Route path="/worker" element={<HomePage />} />
    <Route path="/worker/breakdown" element={<BreakdownPage />} />
    <Route path="/worker/request/new" element={<RequestPage />} />
    <Route path="/worker/request" element={<TrackingPage />} />
    <Route path="/worker/request/correction" element={<CorrectionReportPage />} />
    <Route path="/worker/request/history" element={<WorkerHistoryPage />} />
    <Route path="/review" element={<CoordinatorQueuePage />} />
    <Route path="/review/:caseId" element={<CaseDetailPage />} />
    <Route path="/review/:caseId/support" element={<ReceiptPage />} />
    <Route path="/review/:caseId/correction/:correctionId" element={<CorrectionComparisonPage />} />
    <Route path="*" element={<Navigate to="/" replace />} />
  </Routes></AppErrorBoundary>;
}

export default App;
