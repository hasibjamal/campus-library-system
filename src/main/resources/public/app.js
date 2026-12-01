// Campus Library — single-page frontend for the REST API under /api
'use strict';

// ------------------------------------------------------------------ helpers
const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const pad = (n) => String(n).padStart(2, '0');

const ICONS = {
  grid: '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>',
  book: '<path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v15H6.5A2.5 2.5 0 0 0 4 20.5z"/><path d="M4 20.5A2.5 2.5 0 0 0 6.5 23H20v-5"/>',
  users: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20a6.5 6.5 0 0 1 13 0"/><path d="M16 4.5a3.5 3.5 0 0 1 0 7"/><path d="M18 14.5a6 6 0 0 1 3.5 5.5"/>',
  'user-plus': '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20a6.5 6.5 0 0 1 13 0"/><path d="M19 8v6M16 11h6"/>',
  swap: '<path d="M4 8h13l-3-3M20 16H7l3 3"/>',
  calendar: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M3 10h18M8 3v4M16 3v4"/>',
  pulse: '<path d="M3 12h4l3-7 4 14 3-7h4"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  moon: '<path d="M20 14.5A8 8 0 0 1 9.5 4 8 8 0 1 0 20 14.5z"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  upload: '<path d="M12 16V4M7 9l5-5 5 5"/><path d="M4 16v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3"/>',
  download: '<path d="M12 4v12M7 11l5 5 5-5"/><path d="M4 16v3a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-3"/>',
  bell: '<path d="M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8"/><path d="M10 20a2 2 0 0 0 4 0"/>',
  undo: '<path d="M9 14 4 9l5-5"/><path d="M4 9h11a5 5 0 0 1 0 10h-3"/>',
  x: '<path d="M6 6l12 12M18 6 6 18"/>',
  edit: '<path d="M4 20h4L19 9l-4-4L4 16z"/><path d="m13.5 6.5 4 4"/>',
  trash: '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/>',
  check: '<path d="m5 12 5 5 9-10"/>',
  alert: '<circle cx="12" cy="12" r="9"/><path d="M12 8v5M12 16h.01"/>',
  coin: '<circle cx="12" cy="12" r="9"/><path d="M15 9.5c-.5-1-1.6-1.5-3-1.5-1.7 0-3 .9-3 2s1.3 1.7 3 2 3 .9 3 2-1.3 2-3 2c-1.4 0-2.5-.5-3-1.5M12 6v2M12 16v2"/>',
  'chev-left': '<path d="m15 6-6 6 6 6"/>',
  'chev-right': '<path d="m9 6 6 6-6 6"/>',
  lock: '<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V8a4 4 0 0 1 8 0v3"/>',
  logout: '<path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3"/><path d="M10 17l-5-5 5-5M5 12h11"/>',
  keyboard: '<rect x="2" y="6" width="20" height="12" rx="2"/><path d="M6 10h.01M10 10h.01M14 10h.01M18 10h.01M7 14h10"/>',
  sliders: '<path d="M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M20 18h0"/><circle cx="16" cy="6" r="2"/><circle cx="10" cy="12" r="2"/><circle cx="18" cy="18" r="2"/>',
  mail: '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3 7 9 6 9-6"/>',
  code: '<path d="m8 8-5 4 5 4M16 8l5 4-5 4M14 4l-4 16"/>',
  chart: '<path d="M4 20V11M10 20V5M16 20v-6M21 20H3"/>',
  refresh: '<path d="M20 11a8 8 0 0 0-14.5-4.5L4 8M4 4v4h4M4 13a8 8 0 0 0 14.5 4.5L20 16M20 20v-4h-4"/>',
};
const icon = (name) => `<svg viewBox="0 0 24 24" aria-hidden="true">${ICONS[name] || ''}</svg>`;
const paintIcons = (root = document) => $$('[data-icon]', root).forEach(el => { if (!el.firstChild) el.innerHTML = icon(el.dataset.icon); });

let pending = 0;
function loading(delta) {
  pending = Math.max(0, pending + delta);
  $('#loading').hidden = pending === 0;
}

async function api(method, path, body, raw = false) {
  loading(+1);
  try {
    return await request(method, path, body, raw);
  } finally {
    loading(-1);
  }
}

async function request(method, path, body, raw) {
  const options = { method, headers: {} };
  if (body !== undefined) {
    options.body = raw ? body : JSON.stringify(body);
    options.headers['Content-Type'] = raw ? 'text/plain' : 'application/json';
  }
  const res = await fetch(path, options);
  if (res.status === 401 && !path.startsWith('/api/auth/login')) showLogin();
  if (res.status === 204) return null;
  const type = res.headers.get('Content-Type') || '';
  const data = type.includes('application/json') ? await res.json() : await res.text();
  if (!res.ok) throw new Error((data && data.error) || ('Request failed (' + res.status + ')'));
  return data;
}

function toast(message, isError = false, action) {
  const el = document.createElement('div');
  el.className = 'toast' + (isError ? ' error' : '');
  el.innerHTML = `<span class="t-icon">${icon(isError ? 'alert' : 'check')}</span><div class="grow">${esc(message)}</div>`;
  if (action) {
    const b = document.createElement('button');
    b.className = 'toast-action';
    b.textContent = action.label;
    b.addEventListener('click', () => { el.remove(); action.run(); });
    el.appendChild(b);
  }
  $('#toasts').appendChild(el);
  setTimeout(() => el.remove(), action ? 7000 : 4000);
}
const undoAction = { label: 'Undo', run: () => act(() => api('POST', '/api/undo'), r => r.undone ? 'Undone: ' + r.undone : 'Nothing to undo') };

/** Runs an action, shows the result, refreshes everything. Returns the result or undefined on error. */
async function act(action, success) {
  try {
    const result = await action();
    if (success) toast(typeof success === 'function' ? success(result) : success);
    await refresh();
    return result;
  } catch (e) {
    toast(e.message, true);
    return undefined;
  }
}

const PALETTE = [['#6366F1', '#22D3EE'], ['#F97316', '#F43F5E'], ['#10B981', '#3B82F6'], ['#8B5CF6', '#EC4899'],
  ['#0EA5E9', '#6366F1'], ['#F59E0B', '#EF4444'], ['#14B8A6', '#84CC16'], ['#334155', '#64748B']];
const hash = (s) => [...String(s)].reduce((h, c) => (h * 31 + c.charCodeAt(0)) >>> 0, 7);
const gradient = (key) => { const [a, b] = PALETTE[hash(key) % PALETTE.length]; return `linear-gradient(135deg, ${a}, ${b})`; };
const initials = (text) => text.split(/\s+/).filter(Boolean).slice(0, 2).map(w => w[0].toUpperCase()).join('');
const emptyState = (iconName, text) => `<div class="empty">${icon(iconName)}${esc(text)}</div>`;

// ------------------------------------------------------------------ modal
const modal = { onSubmit: null };
let lastFocus = null;
function openModal({ title, fields = [], submit = 'Save', danger = false, text = '', html = '', onSubmit }) {
  $('#modal-title').textContent = title;
  const body = (text ? `<p class="confirm-text">${esc(text)}</p>` : '') + html + fields.map(fieldHtml).join('');
  $('#modal-body').innerHTML = body + '<div class="form-error" id="modal-error" hidden></div>';
  const btn = $('#modal-submit');
  btn.textContent = submit;
  btn.className = 'btn ' + (danger ? 'danger' : 'primary');
  modal.onSubmit = onSubmit;
  if ($('#modal').hidden) lastFocus = document.activeElement;
  btn.hidden = !onSubmit;
  $('#modal-form [data-close].btn').textContent = onSubmit ? 'Cancel' : 'Close';
  $('#modal').hidden = false;
  const first = $('#modal-body input:not([type=hidden]):not([disabled]), #modal-body select, #modal-body textarea');
  if (first) first.focus();
}
function closeModal() {
  $('#modal').hidden = true;
  modal.onSubmit = null;
  if (lastFocus && lastFocus.focus) lastFocus.focus();   // return focus to the button that opened the dialog
}
function fieldHtml(f) {
  if (f.row) return `<div class="field-row">${f.row.map(fieldHtml).join('')}</div>`;
  const id = 'f-' + f.name;
  const common = `id="${id}" name="${esc(f.name)}" ${f.required ? 'required' : ''} ${f.disabled ? 'disabled' : ''}`;
  let input;
  if (f.type === 'select') {
    input = `<select ${common}>${f.options.map(o => `<option value="${esc(o.value)}" ${String(o.value) === String(f.value ?? '') ? 'selected' : ''}>${esc(o.label)}</option>`).join('')}</select>`;
  } else if (f.type === 'textarea') {
    input = `<textarea ${common} rows="${f.rows || 6}" placeholder="${esc(f.placeholder || '')}">${esc(f.value || '')}</textarea>`;
  } else if (f.type === 'checkbox') {
    return `<label class="check"><input type="checkbox" ${common} ${f.value ? 'checked' : ''}> ${esc(f.label)}</label>`;
  } else {
    input = `<input type="${f.type || 'text'}" ${common} value="${esc(f.value ?? '')}" placeholder="${esc(f.placeholder || '')}"
      ${f.min !== undefined ? `min="${f.min}"` : ''} ${f.max !== undefined ? `max="${f.max}"` : ''} ${f.list ? `list="${f.list}"` : ''}>`;
  }
  const datalist = f.datalist ? `<datalist id="${f.list}">${f.datalist.map(v => `<option value="${esc(v)}">`).join('')}</datalist>` : '';
  return `<div class="field"><label for="${id}">${esc(f.label)}</label>${input}${datalist}${f.hint ? `<span class="hint">${esc(f.hint)}</span>` : ''}</div>`;
}
$('#modal-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  if (!modal.onSubmit) return;
  const form = e.target;
  const data = {};
  $$('input, select, textarea', form).forEach(el => {
    if (el.disabled || !el.name) return;
    data[el.name] = el.type === 'checkbox' ? el.checked : el.value.trim();
  });
  const missing = $$('[required]', form).find(el => !el.disabled && !el.value.trim());
  const err = $('#modal-error');
  if (missing) {
    err.textContent = 'Please fill in: ' + $(`label[for="${missing.id}"]`, form).textContent;
    err.hidden = false;
    return;
  }
  const btn = $('#modal-submit');
  btn.disabled = true;
  try {
    const message = await modal.onSubmit(data);
    closeModal();
    if (message) toast(message);
    await refresh();
  } catch (ex) {
    err.textContent = ex.message;
    err.hidden = false;
  } finally {
    btn.disabled = false;
  }
});
$$('[data-close]').forEach(b => b.addEventListener('click', closeModal));
$('#modal').addEventListener('click', (e) => { if (e.target.id === 'modal') closeModal(); });
document.addEventListener('keydown', (e) => {
  if ($('#modal').hidden) return;
  if (e.key === 'Escape') { closeModal(); return; }
  if (e.key === 'Tab') {   // keep keyboard focus inside the open dialog
    const items = $$('#modal button:not([disabled]):not([hidden]), #modal input:not([disabled]), #modal select:not([disabled]), #modal textarea:not([disabled]), #modal a[href]')
      .filter(el => el.offsetParent !== null || el === document.activeElement || !('offsetParent' in el));
    if (!items.length) return;
    const first = items[0], last = items[items.length - 1];
    if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
    else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
  }
});
const confirmDialog = (title, text, label, run) =>
  openModal({ title, text, submit: label, danger: true, onSubmit: run });

// ------------------------------------------------------------------ state + navigation
const state = { today: '', stats: {}, books: [], members: [], loans: [], rooms: [], reservations: [], todayReservations: [],
  activity: [], bookFilter: '', memberType: '', loanState: '', roomDate: '' };
const TITLES = {
  dashboard: ['Dashboard', 'Overview of the library today'],
  books: ['Catalogue', 'Search, add, edit and remove books'],
  members: ['Members', 'Students and staff who use the library'],
  loans: ['Loans', 'Reservations, borrowed books, returns and fines'],
  rooms: ['Study rooms', 'Day or week schedule and bookings'],
  reports: ['Reports', 'Lending, fines and room use month by month'],
  accounts: ['Accounts', 'Who can sign in to the website'],
  notices: ['Notices', 'Every message sent to members, newest first'],
  settings: ['Settings', 'Lending rules and backups'],
  activity: ['Activity', 'Everything that happened, newest first'],
};
function setView(name) {
  state.view = name;
  savePrefs();
  $$('#nav button').forEach(b => {
    b.classList.toggle('active', b.dataset.view === name);
    if (b.dataset.view === name) b.setAttribute('aria-current', 'page'); else b.removeAttribute('aria-current');
  });
  $$('.view').forEach(v => v.classList.toggle('active', v.id === 'view-' + name));
  const [t, s] = TITLES[name];
  $('#page-title').textContent = t;
  $('#page-sub').textContent = s;
  if (name === 'reports' && state.today) loadReport().catch(ex => toast(ex.message, true));
  if (name === 'accounts' && state.today) loadAccounts();
  if (name === 'settings' && state.today) loadSettings().catch(ex => toast(ex.message, true));
  if (name === 'notices' && state.today) loadNotices().catch(ex => toast(ex.message, true));
}
$$('#nav button').forEach(b => b.addEventListener('click', () => setView(b.dataset.view)));
document.addEventListener('click', (e) => {
  const go = e.target.closest('[data-go]');
  if (go) { e.preventDefault(); setView(go.dataset.go); }
});

// theme
function applyTheme(t) {
  document.documentElement.dataset.theme = t;
  $('#theme-toggle').innerHTML = icon(t === 'dark' ? 'sun' : 'moon');
}
let savedTheme = 'light';
try { savedTheme = localStorage.getItem('theme') || (window.matchMedia && matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'); } catch (e) { /* storage unavailable */ }
applyTheme(savedTheme);
$('#theme-toggle').addEventListener('click', () => {
  const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
  applyTheme(next);
  try { localStorage.setItem('theme', next); } catch (e) { /* ignore */ }
});

// clock
$$('[data-advance]').forEach(b => b.addEventListener('click', () =>
  act(() => api('POST', '/api/clock/advance', { days: Number(b.dataset.advance) }), r => 'Date moved to ' + r.today)));

// global search jumps to the catalogue
$('#global-search').addEventListener('input', (e) => {
  $('#book-search').value = e.target.value;
  setView('books');
  renderBooks();
});

// ------------------------------------------------------------------ data
async function refresh() {
  if (state.role === 'MEMBER') return loadPortal();
  const health = await api('GET', '/api/health');
  state.today = health.today;
  if (!state.roomDate) state.roomDate = health.today;
  $('#today').textContent = health.today;
  $('#store').textContent = health.store + ' database';
  const [stats, books, members, loans, rooms, reservations, todayRes, activity, tree, authors, sections, popular] = await Promise.all([
    api('GET', '/api/stats'), api('GET', '/api/books'), api('GET', '/api/members'), api('GET', '/api/loans'),
    api('GET', '/api/rooms'), api('GET', '/api/reservations?date=' + state.roomDate),
    api('GET', '/api/reservations?date=' + health.today), api('GET', '/api/activity'),
    api('GET', '/api/catalogue/tree'), api('GET', '/api/catalogue/authors'), api('GET', '/api/stats/sections'),
    api('GET', '/api/stats/popular?limit=5')]);
  Object.assign(state, { stats, books, members, loans, rooms, reservations, todayReservations: todayRes, activity, sections, popular });
  renderDashboard();
  renderBooks();
  renderMembers();
  renderLoans();
  renderSchedule();
  state.activity = activity;
  renderActivityLog();
  $('#tree').textContent = tree;
  $('#authors').innerHTML = Object.entries(authors).map(([a, titles]) =>
    `<div class="author"><b>${esc(a)}</b><span class="muted">${titles.map(esc).join(' · ')}</span></div>`).join('');
  const overdue = stats.overdue;
  $('#nav-overdue').hidden = !overdue;
  $('#nav-overdue').textContent = overdue;
  if (state.view === 'reports') await loadReport();
  if (state.view === 'accounts') await loadAccounts();
  if (state.view === 'notices') await loadNotices();
}

// ------------------------------------------------------------------ settings
const RULE_FIELDS = [
  ['loanDays', 'Loan length (days)', 1, 365, 1], ['maxLoans', 'Books at the same time', 1, 50, 1],
  ['finePerDay', 'Fine per late day', 0, 100, 0.01], ['graceDays', 'Free late days', 0, 60, 1],
  ['fineCap', 'Highest fine per book', 0, 1000, 0.01],
];
function fillSettings(s) {
  ['student', 'staff'].forEach(who => {
    $('#rules-' + who).innerHTML = `<legend>${who === 'student' ? 'Students' : 'Staff'}</legend>` + RULE_FIELDS.map(([k, label, min, max, step]) =>
      `<div class="field"><label for="set-${who}-${k}">${label}</label>
        <input id="set-${who}-${k}" name="${who}.${k}" type="number" min="${min}" max="${max}" step="${step}" value="${esc(s[who][k])}" required></div>`).join('');
  });
  $('#set-fineLimit').value = s.fineLimit;
  $('#settings-error').hidden = true;
}
async function loadSettings() {
  fillSettings(await api('GET', '/api/settings'));
}
$('#settings-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const body = { student: {}, staff: {}, fineLimit: Number($('#set-fineLimit').value) };
  for (const who of ['student', 'staff']) {
    for (const [k] of RULE_FIELDS) {
      const v = $(`#set-${who}-${k}`).value;
      if (v === '') { $('#settings-error').textContent = 'Please fill in every field.'; $('#settings-error').hidden = false; return; }
      body[who][k] = Number(v);
    }
  }
  try {
    fillSettings(await api('PUT', '/api/settings', body));
    toast('Lending rules saved');
  } catch (ex) {
    $('#settings-error').textContent = ex.message;
    $('#settings-error').hidden = false;
  }
});
$('#settings-reset').addEventListener('click', () => confirmDialog('Back to the default rules?',
  'Students 14 days and 3 books, staff 28 days and 10 books, fines 0.50 and 0.25 per day, borrowing stops above 5.00.', 'Reset',
  async () => { fillSettings(await api('POST', '/api/settings/reset')); return 'Default rules restored'; }));

async function restoreFromFile(file) {
  let data;
  try {
    data = JSON.parse(await file.text());
  } catch (ex) {
    toast('That file is not a backup (it is not JSON).', true);
    return;
  }
  if (data.app !== 'campus-library') { toast('That file is not a Campus Library backup.', true); return; }
  confirmDialog('Restore this backup?',
    `Backup from ${data.takenOn}: ${(data.members || []).length} members, ${(data.loans || []).length} loans. Everything stored now will be replaced, and undo history is cleared.`,
    'Replace all data', async () => {
      const r = await api('POST', '/api/restore', data);
      return `Backup restored: ${r.books} books, ${r.members} members, ${r.loans} loans`;
    });
}
$('#restore-file').addEventListener('change', (e) => {
  const f = e.target.files && e.target.files[0];
  e.target.value = '';
  if (f) restoreFromFile(f);
});

// ------------------------------------------------------------------ notices
state.noticeChannel = '';
function noticeHtml(n, showMember) {
  return `<li><div class="tl-dot ${n.channel === 'sms' ? 'tone-info' : 'tone-primary'}">${icon(n.channel === 'sms' ? 'bell' : 'mail')}</div>
    <div class="grow"><div class="notice-top"><b>${esc(n.subject)}</b><span class="badge mute">${esc(n.channel === 'sms' ? 'SMS' : 'E-mail')}</span>
      <span class="muted small">${esc(n.date)}</span></div>
      ${showMember ? `<div class="sub">to ${esc(n.memberName)} · ${esc(n.memberId)}</div>` : ''}
      <div class="notice-body">${esc(n.body)}</div></div></li>`;
}
async function loadNotices() {
  state.notices = await api('GET', '/api/notices');
  renderNotices();
}
function renderNotices() {
  const q = $('#notice-search').value.trim().toLowerCase();
  const list = (state.notices || []).filter(n => (!state.noticeChannel || n.channel === state.noticeChannel) &&
    (!q || [n.memberName, n.memberId, n.subject, n.body].join(' ').toLowerCase().includes(q)));
  $('#notice-count').textContent = `${list.length} notice${list.length === 1 ? '' : 's'}`;
  $('#notice-list').innerHTML = list.length ? list.map(n => noticeHtml(n, true)).join('')
    : `<li>${emptyState('bell', state.notices && state.notices.length ? 'No notice matches.' : 'No notices sent yet. Run the overdue scan or return a book someone is waiting for.')}</li>`;
}
$('#notice-search').addEventListener('input', renderNotices);
$('#notice-channel').addEventListener('click', (e) => {
  const b = e.target.closest('button[data-channel]');
  if (!b) return;
  state.noticeChannel = b.dataset.channel;
  $$('#notice-channel button').forEach(x => x.classList.toggle('on', x === b));
  renderNotices();
});

// ------------------------------------------------------------------ accounts
async function loadAccounts() {
  let list;
  try {
    list = await api('GET', '/api/accounts');
  } catch (ex) {
    $('#account-rows').innerHTML = `<tr><td colspan="5">${emptyState('lock', ex.message)}</td></tr>`;
    return;
  }
  const me = $('#user-name').textContent;
  $('#account-rows').innerHTML = list.map(a => `<tr>
    <td><div class="person"><div class="avatar" style="background:${gradient(a.username)}">${esc(a.username[0].toUpperCase())}</div>
      <div><b>${esc(a.username)}</b>${a.username === me ? ' <span class="badge mute">you</span>' : ''}</div></div></td>
    <td><span class="badge ${a.role === 'LIBRARIAN' ? 'primary' : 'info'}">${a.role === 'LIBRARIAN' ? 'Librarian' : 'Member'}</span></td>
    <td>${a.memberId ? `${esc(memberName(a.memberId))} <span class="sub">${esc(a.memberId)}</span>` : '<span class="muted">—</span>'}</td>
    <td>${esc(a.createdOn)}</td>
    <td><div class="actions"><button class="btn small danger" data-remove-account="${esc(a.username)}">${icon('trash')}Remove</button></div></td>
  </tr>`).join('');
}
$('#open-add-librarian').addEventListener('click', () => openModal({
  title: 'Add a librarian', submit: 'Create account',
  fields: [
    { name: 'username', label: 'Username', required: true, hint: '3-30 letters, digits, dots, dashes or underscores.' },
    { name: 'password', label: 'First password', type: 'password', required: true, hint: 'At least 8 characters. They can change it after signing in.' },
  ],
  onSubmit: async (d) => {
    const a = await api('POST', '/api/accounts', d);
    await loadAccounts();
    return `Librarian account ${a.username} created`;
  },
}));
$('#account-rows').addEventListener('click', (e) => {
  const b = e.target.closest('[data-remove-account]');
  if (!b) return;
  const name = b.dataset.removeAccount;
  confirmDialog('Remove account?', `${name} will no longer be able to sign in. Their loans and history stay.`, 'Remove',
    async () => { await api('DELETE', '/api/accounts/' + encodeURIComponent(name)); await loadAccounts(); return 'Removed ' + name; });
});

// ------------------------------------------------------------------ reports
state.reportMonths = 6;
const monthName = (ym) => new Date(ym + '-01T00:00:00').toLocaleString('en', { month: 'short' });
function columnsHtml(points, label) {
  const max = Math.max(1, ...points.map(p => p.value));
  return points.map(p => `
    <div class="column" title="${esc(p.month)}: ${esc(label(p.value))}">
      <div class="column-plot">
        <span class="column-bar" style="height:${Math.max(p.value ? 3 : 0, p.value / max * 100)}%" role="img" aria-label="${esc(p.month)}: ${esc(label(p.value))}">
          <span class="column-value">${esc(label(p.value))}</span></span>
      </div>
      <span class="column-name">${esc(monthName(p.month))}</span>
    </div>`).join('');
}
async function loadReport() {
  const r = await api('GET', '/api/reports?months=' + state.reportMonths);
  $$('#report-months button').forEach(b => b.classList.toggle('on', Number(b.dataset.months) === state.reportMonths));
  $('#report-period').textContent = `${r.from} – ${r.to}`;
  const lent = r.loansPerMonth.reduce((a, m) => a + m.count, 0);
  const fined = r.finesPerMonth.reduce((a, m) => a + Number(m.amount), 0);
  const hours = r.busiestRooms.reduce((a, m) => a + m.hours, 0);
  $('#report-kpis').innerHTML = [
    ['swap', 'tone-primary', lent, 'Books lent'],
    ['coin', 'tone-warn', fined.toFixed(2), 'Fines charged'],
    ['calendar', 'tone-info', hours, 'Room hours booked'],
    ['users', 'tone-ok', hours ? r.busiestRooms[0].roomName : '—', 'Busiest room'],
  ].map(([ic, tone, value, label]) => `<div class="kpi static"><div class="kpi-icon ${tone}">${icon(ic)}</div>
    <div><div class="kpi-value">${esc(value)}</div><div class="kpi-label">${esc(label)}</div></div></div>`).join('');
  $('#report-loans').innerHTML = columnsHtml(r.loansPerMonth.map(m => ({ month: m.month, value: m.count })), v => String(v));
  $('#report-fines').innerHTML = columnsHtml(r.finesPerMonth.map(m => ({ month: m.month, value: Number(m.amount) })), v => v.toFixed(2));
  const maxHours = Math.max(1, ...r.busiestRooms.map(x => x.hours));
  $('#report-rooms').innerHTML = r.busiestRooms.length ? r.busiestRooms.map(x => `
    <div class="bar-row" title="${esc(x.roomName)}: ${x.hours} h in ${x.bookings} booking(s)">
      <span class="bar-name">${esc(x.roomName)}</span>
      <span class="bar-track" role="img" aria-label="${esc(x.roomName)}: ${x.hours} hours"><span class="bar-avail" style="width:${x.hours / maxHours * 100}%"></span></span>
      <span class="bar-value">${x.hours} h</span>
    </div>`).join('') : emptyState('calendar', 'No rooms yet.');
  $('#report-readers').innerHTML = r.topReaders.length ? r.topReaders.map(x => `
    <li><div class="avatar" style="background:${gradient(x.name)}">${esc(initials(x.name))}</div>
      <div class="grow"><b>${esc(x.name)}</b><div class="sub">${esc(x.memberId)}</div></div>
      <span class="badge primary">${x.loans} book${x.loans === 1 ? '' : 's'}</span></li>`).join('')
    : `<li>${emptyState('users', 'Nobody has borrowed a book in this period.')}</li>`;
}
$('#report-months').addEventListener('click', (e) => {
  const b = e.target.closest('button[data-months]');
  if (!b) return;
  state.reportMonths = Number(b.dataset.months);
  loadReport().catch(ex => toast(ex.message, true));
});

// ------------------------------------------------------------------ dashboard
function renderDashboard() {
  const s = state.stats;
  const kpis = [
    ['book', 'tone-primary', s.books, 'Books in catalogue', 'books'],
    ['check', 'tone-ok', s.available, 'Available now', 'books'],
    ['swap', 'tone-info', s.borrowed + s.reserved, `On loan · ${s.reserved} reserved`, 'loans'],
    ['alert', s.overdue ? 'tone-bad' : 'tone-ok', s.overdue, 'Overdue', 'loans'],
    ['users', 'tone-primary', s.members, 'Members', 'members'],
    ['coin', Number(s.finesOwed) > 0 ? 'tone-warn' : 'tone-ok', s.finesOwed, 'Fines owed', 'members'],
  ];
  $('#kpis').innerHTML = kpis.map(([ic, tone, value, label, go]) => `
    <div class="kpi" data-go="${go}"><div class="kpi-icon ${tone}">${icon(ic)}</div>
    <div><div class="kpi-value">${esc(value)}</div><div class="kpi-label">${esc(label)}</div></div></div>`).join('');

  const soon = new Date(state.today); soon.setDate(soon.getDate() + 3);
  const soonIso = soon.toISOString().slice(0, 10);
  const attention = state.loans.filter(l => l.state === 'OVERDUE' || (l.state === 'BORROWED' && l.dueDate && l.dueDate <= soonIso));
  $('#attention').innerHTML = attention.length ? attention.map(l => `
    <div class="row-item">
      <div class="avatar" style="background:${gradient(l.bookTitle)}">${esc(initials(l.bookTitle))}</div>
      <div class="grow"><div class="row-title">${esc(l.bookTitle)}</div>
        <div class="sub">${esc(l.memberName)} · due ${esc(l.dueDate)}</div></div>
      ${l.state === 'OVERDUE' || l.daysLate > 0 ? `<span class="badge bad">${l.daysLate > 0 ? l.daysLate + ' d late' : 'Overdue'}</span>` : '<span class="badge warn">Due soon</span>'}
      <button class="btn small" data-loan="${esc(l.id)}" data-action="return">Return</button>
    </div>`).join('') : emptyState('check', 'Nothing overdue or due soon.');

  $('#today-rooms').innerHTML = state.todayReservations.length ? state.todayReservations.map(r => `
    <div class="row-item">
      <div class="kpi-icon tone-info" style="width:36px;height:36px">${icon('calendar')}</div>
      <div class="grow"><div class="row-title">${esc(r.roomName)}</div><div class="sub">${esc(memberName(r.memberId))} · ${esc(r.purpose)}</div></div>
      <span class="badge primary">${pad(r.startHour)}:00–${pad(r.endHour)}:00</span>
    </div>`).join('') : emptyState('calendar', 'No rooms booked today.');
  renderActivity(state.activity.slice(-6), $('#recent-activity'));
  renderSectionChart();
  $('#popular').innerHTML = state.popular.length
    ? state.popular.map(p => `<li><span class="grow">${esc(p.title)}</span><span class="badge primary">${p.loans} loan${p.loans === 1 ? '' : 's'}</span></li>`).join('')
    : `<li>${emptyState('book', 'No loans yet.')}</li>`;
}

function renderSectionChart() {
  const max = Math.max(1, ...state.sections.map(s => s.books));
  $('#section-chart').innerHTML = state.sections.length ? state.sections.map(s => `
    <div class="bar-row" title="${esc(s.section)}: ${s.available} of ${s.books} books available">
      <span class="bar-name">${esc(s.section)}</span>
      <span class="bar-track" role="img" aria-label="${esc(s.section)}: ${s.available} of ${s.books} available">
        <span class="bar-total" style="width:${s.books / max * 100}%"></span>
        <span class="bar-avail" style="width:${s.available / max * 100}%"></span>
      </span>
      <span class="bar-value">${s.available}/${s.books}</span>
    </div>`).join('') : emptyState('book', 'No books yet.');
}
$$('[data-quick]').forEach(b => b.addEventListener('click', () => ({
  loan: () => openNewLoan(), book: () => openBookForm(), member: () => openMemberForm(),
  room: () => openBookRoom(), scan: () => runOverdueScan(),
}[b.dataset.quick])()));

function renderActivity(lines, el) {
  const kinds = { RESERVED: ['calendar', 'tone-info'], BORROWED: ['swap', 'tone-primary'], RENEWED: ['refresh', 'tone-primary'],
    RETURNED: ['check', 'tone-ok'], OVERDUE: ['alert', 'tone-bad'], FINE_CHARGED: ['coin', 'tone-warn'],
    CANCELLED: ['x', 'tone-mute'], WAITLIST: ['users', 'tone-info'], UNWAITLIST: ['users', 'tone-mute'] };
  el.innerHTML = lines.length ? lines.slice().reverse().map(line => {
    const [date, type, ...rest] = line.split(' ');
    const [ic, tone] = kinds[type] || ['pulse', 'tone-info'];
    const nice = type.replace('_', ' ').toLowerCase();
    return `<li><div class="tl-dot ${tone}">${icon(ic)}</div><div><div class="tl-text"><b>${esc(nice)}</b> ${esc(rest.join(' '))}</div><div class="tl-date">${esc(date)}</div></div></li>`;
  }).join('') : `<li>${emptyState('pulse', 'No activity yet.')}</li>`;
}
/** The Activity page: filters the log in the browser; the CSV link asks the server for the same filter. */
function renderActivityLog() {
  const type = $('#activity-type').value;
  const q = $('#activity-search').value.trim().toLowerCase();
  const lines = (state.activity || []).filter(l => (!type || l.split(' ')[1] === type) && (!q || l.toLowerCase().includes(q)));
  renderActivity(lines, $('#activity'));
  $('#activity-count').textContent = type || q ? `${lines.length} of ${(state.activity || []).length} events` : 'Every loan event';
  const params = new URLSearchParams();
  if (type) params.set('type', type);
  if (q) params.set('q', q);
  $('#export-activity').href = '/api/export/activity.csv' + (params.toString() ? '?' + params : '');
}
$('#activity-type').addEventListener('change', renderActivityLog);
$('#activity-search').addEventListener('input', renderActivityLog);
const memberName = (id) => (state.members.find(m => m.id === id) || { name: id }).name;

// ------------------------------------------------------------------ books
const PAGE_SIZE = 12;
state.bookPage = 1;
const resetPage = () => { state.bookPage = 1; };
function renderBooks() {
  const q = $('#book-search').value.trim().toLowerCase();
  const section = state.bookSection || '';
  const sections = [...new Set(state.books.map(b => b.section.split('/')[0]).filter(Boolean))].sort();
  const sel = $('#book-section');
  sel.innerHTML = '<option value="">All sections</option>' + sections.map(s => `<option ${s === section ? 'selected' : ''}>${esc(s)}</option>`).join('');
  const list = state.books.filter(b =>
    (!q || (b.title + ' ' + b.author + ' ' + b.section + ' ' + b.id + ' ' + (b.isbn || '')).toLowerCase().includes(q)) &&
    (!section || b.section === section || b.section.startsWith(section + '/')) &&
    (!state.bookFilter || (state.bookFilter === 'available') === b.available));
  const sorters = {
    title: (a, b) => a.title.localeCompare(b.title),
    author: (a, b) => a.author.localeCompare(b.author),
    year: (a, b) => a.year - b.year,
    'year-desc': (a, b) => b.year - a.year,
  };
  const sorter = sorters[$('#book-sort').value];
  if (sorter) list.sort(sorter);
  const filtered = q || section || state.bookFilter;
  $('#book-count').textContent = filtered
    ? `Showing ${list.length} of ${state.books.length} books`
    : `${state.books.length} books`;
  $('#clear-book-filters').hidden = !filtered;
  const pages = Math.max(1, Math.ceil(list.length / PAGE_SIZE));
  state.bookPage = Math.min(state.bookPage, pages);
  const page = list.slice((state.bookPage - 1) * PAGE_SIZE, state.bookPage * PAGE_SIZE);
  $('#book-pager').innerHTML = pages > 1
    ? `<button data-page="${state.bookPage - 1}" ${state.bookPage === 1 ? 'disabled' : ''} aria-label="Previous page">‹</button>`
      + Array.from({ length: pages }, (_, i) => `<button data-page="${i + 1}" class="${i + 1 === state.bookPage ? 'on' : ''}">${i + 1}</button>`).join('')
      + `<button data-page="${state.bookPage + 1}" ${state.bookPage === pages ? 'disabled' : ''} aria-label="Next page">›</button>`
    : '';
  $('#book-grid').innerHTML = page.length ? page.map(b => `
    <article class="book">
      <div class="cover ${b.coverUrl ? 'has-image' : ''}" style="background:${gradient(b.title)}">
        ${b.coverUrl ? `<img class="cover-img" src="${esc(b.coverUrl)}" alt="" loading="lazy" referrerpolicy="no-referrer">` : ''}
        <span class="badge ${b.available ? 'ok' : 'warn'}">${b.available ? 'Available' : 'On loan'}${b.copies > 1 ? ` · ${b.copiesFree}/${b.copies}` : ''}</span>
        <div class="cover-initials">${esc(initials(b.title))}</div>
        <div class="cover-section">${esc(b.section.replaceAll('/', ' › ') || 'Catalogue')}</div>
      </div>
      <div class="book-body">
        <button type="button" class="book-title link" data-book-details="${esc(b.id)}">${esc(b.title)}</button>
        ${b.description ? `<p class="book-desc">${esc(b.description)}</p>` : ''}
        <div class="book-meta">${esc(b.author)} · ${b.year} · <span class="muted">${esc(b.id)}</span></div>
        <div class="book-foot">
          ${b.available ? `<button class="btn small primary" data-borrow="${esc(b.id)}">${icon('swap')}Lend</button>` : `<button class="btn small" data-waitlist="${esc(b.id)}">${icon('users')}Waitlist${b.waitlist ? ` <span class="count">${b.waitlist}</span>` : ''}</button>`}
          <button class="btn small icon" title="Edit" data-edit-book="${esc(b.id)}">${icon('edit')}</button>
          <button class="btn small icon danger" title="Delete" data-delete-book="${esc(b.id)}">${icon('trash')}</button>
        </div>
      </div>
    </article>`).join('') : emptyState('book', 'No books match your filters.');
}
$('#book-search').addEventListener('input', () => { resetPage(); renderBooks(); });
$('#book-section').addEventListener('change', (e) => { state.bookSection = e.target.value; resetPage(); renderBooks(); savePrefs(); });
$('#book-sort').addEventListener('change', () => { resetPage(); renderBooks(); savePrefs(); });
$('#book-pager').addEventListener('click', (e) => {
  const b = e.target.closest('button[data-page]');
  if (!b || b.disabled) return;
  state.bookPage = Number(b.dataset.page);
  renderBooks();
  $('#view-books').scrollIntoView({ block: 'start' });
});
$('#clear-book-filters').addEventListener('click', () => {
  $('#book-search').value = '';
  $('#global-search').value = '';
  $('#book-section').value = '';
  state.bookSection = '';
  state.bookFilter = '';
  $$('#book-availability button').forEach(x => x.classList.toggle('on', x.dataset.filter === ''));
  renderBooks();
});
$$('#book-availability button').forEach(b => b.addEventListener('click', () => {
  state.bookFilter = b.dataset.filter;
  $$('#book-availability button').forEach(x => x.classList.toggle('on', x === b));
  resetPage();
  renderBooks();
  savePrefs();
}));
$('#book-grid').addEventListener('click', (e) => {
  const t = e.target.closest('button');
  if (!t) return;
  if (t.dataset.borrow) openNewLoan(null, t.dataset.borrow);
  if (t.dataset.waitlist) openWaitlist(t.dataset.waitlist);
  if (t.dataset.bookDetails) openBookDetails(t.dataset.bookDetails);
  if (t.dataset.editBook) openBookForm(state.books.find(b => b.id === t.dataset.editBook));
  if (t.dataset.deleteBook) {
    const b = state.books.find(x => x.id === t.dataset.deleteBook);
    confirmDialog('Delete book?', `“${b.title}” (${b.id}) will be removed from the catalogue.`, 'Delete',
      async () => { await api('DELETE', '/api/books/' + b.id); return 'Deleted ' + b.title; });
  }
});
function openBookDetails(bookId) {
  const b = state.books.find(x => x.id === bookId);
  if (!b) return;
  openModal({
    title: b.title,
    html: `<div class="details">
      <div class="details-cover" style="background:${gradient(b.title)}">${b.coverUrl
        ? `<img src="${esc(b.coverUrl)}" alt="Cover of ${esc(b.title)}" referrerpolicy="no-referrer">`
        : `<span>${esc(initials(b.title))}</span>`}</div>
      <div>
        <dl>
          <dt>Author</dt><dd>${esc(b.author)}</dd>
          <dt>Year</dt><dd>${b.year}</dd>
          <dt>Section</dt><dd>${esc(b.section.replaceAll('/', ' › ') || 'Catalogue')}</dd>
          <dt>Status</dt><dd><span class="badge ${b.available ? 'ok' : 'warn'}">${b.available ? 'Available' : 'On loan'}</span>${b.waitlist ? ` · ${b.waitlist} waiting` : ''}</dd>
          <dt>Copies</dt><dd>${b.copiesFree ?? (b.available ? 1 : 0)} of ${b.copies || 1} on the shelf</dd>
          ${b.isbn ? `<dt>ISBN</dt><dd>${esc(b.isbn)}</dd>` : ''}
          <dt>Id</dt><dd class="muted">${esc(b.id)}</dd>
        </dl>
        <p class="details-desc">${b.description ? esc(b.description) : '<span class="muted">No description yet.</span>'}</p>
      </div>
    </div>`,
  });
}

// ------------------------------------------------------------------ waitlist
const HOLD_LABEL = { WAITING: ['info', 'Waiting'], READY: ['ok', 'Ready to collect'] };
async function openWaitlist(bookId) {
  const book = state.books.find(b => b.id === bookId) || { id: bookId, title: bookId };
  const queue = await api('GET', '/api/holds?bookId=' + encodeURIComponent(bookId));
  const waiting = new Set(queue.map(h => h.memberId));
  const rows = queue.length ? `<ol class="waitlist">${queue.map(h => {
    const [tone, label] = HOLD_LABEL[h.status] || ['mute', h.status];
    return `<li><div class="grow"><b>${esc(h.memberName)}</b> <span class="muted">${esc(h.memberId)} · since ${esc(h.joinedOn)}</span></div>
      <span class="badge ${tone}">${esc(label)}</span>
      <button type="button" class="btn small icon danger" title="Remove from waitlist" data-leave-hold="${esc(h.id)}">${icon('trash')}</button></li>`;
  }).join('')}</ol>` : `<p class="muted">Nobody is waiting for this book yet.</p>`;
  const options = state.members.filter(m => m.active !== false && !waiting.has(m.id))
    .map(m => ({ value: m.id, label: `${m.name} (${m.id})` }));
  openModal({
    title: 'Waitlist · ' + book.title,
    submit: 'Add to waitlist',
    html: `<p class="hint">When the book comes back, the first reader is told it is ready and it is kept for them.</p>${rows}`,
    fields: [{ name: 'memberId', label: 'Add a member', type: 'select', required: true,
      options: [{ value: '', label: 'Choose a member…' }, ...options] }],
    onSubmit: async (d) => {
      const h = await api('POST', '/api/holds', { memberId: d.memberId, bookId });
      return `${h.memberName} is number ${h.position} on the waitlist for ${h.bookTitle}`;
    },
  });
}
$('#modal-body').addEventListener('click', async (e) => {
  const t = e.target.closest('button[data-leave-hold]');
  if (!t) return;
  try {
    const h = await api('DELETE', '/api/holds/' + t.dataset.leaveHold);
    toast(`${h.memberName} left the waitlist`);
    await refresh();
    await openWaitlist(h.bookId);
  } catch (ex) {
    toast(ex.message, true);
  }
});

function openBookForm(book) {
  const sections = [...new Set(state.books.map(b => b.section).filter(Boolean))].sort();
  openModal({
    title: book ? 'Edit book' : 'Add a book',
    submit: book ? 'Save changes' : 'Add book',
    fields: [
      { name: 'section', label: 'Section', value: book ? book.section : '', required: !book, disabled: !!book,
        placeholder: 'Science/Computing', hint: book ? 'The section of an existing book is fixed.' : 'Use / for sub-sections; new ones are created.',
        list: 'section-list', datalist: sections },
      { name: 'title', label: 'Title', value: book ? book.title : '', required: true },
      { row: [
        { name: 'author', label: 'Author', value: book ? book.author : '', required: true },
        { name: 'year', label: 'Year', type: 'number', min: 1450, max: 2100, value: book ? book.year : '', required: true }] },
      { row: [
        { name: 'isbn', label: 'ISBN', value: book ? book.isbn || '' : '', placeholder: '978-0-201-63361-0', hint: 'Optional, ISBN-10 or ISBN-13.' },
        { name: 'copies', label: 'Copies', type: 'number', min: 1, max: 99, value: book ? book.copies || 1 : 1, required: true }] },
      { name: 'description', label: 'Description', type: 'textarea', rows: 3, value: book ? book.description || '' : '',
        placeholder: 'A sentence or two about the book (optional)' },
      { name: 'coverUrl', label: 'Cover picture address', type: 'url', value: book ? book.coverUrl || '' : '',
        placeholder: 'https://…', hint: 'Optional. Without one, a coloured cover is drawn from the title.' },
    ],
    onSubmit: async (d) => {
      const body = { section: d.section, title: d.title, author: d.author, year: Number(d.year),
        description: d.description, coverUrl: d.coverUrl, isbn: d.isbn, copies: Number(d.copies) };
      const saved = book ? await api('PUT', '/api/books/' + book.id, body) : await api('POST', '/api/books', body);
      return (book ? 'Updated ' : 'Added ') + saved.title;
    },
  });
}
$('#open-add-book').addEventListener('click', () => openBookForm());
$('#open-import').addEventListener('click', () => openModal({
  title: 'Import books', submit: 'Import',
  fields: [
    { name: 'format', label: 'Format', type: 'select', options: [{ value: 'csv', label: 'CSV — section,title,author,year (with header)' }, { value: 'tsv', label: 'TSV — tab separated (no header)' }] },
    { name: 'body', label: 'Content', type: 'textarea', required: true, rows: 7, placeholder: 'section,title,author,year\nArt,Ways of Seeing,John Berger,1972' },
  ],
  onSubmit: async (d) => {
    const r = await api('POST', '/api/books/import?format=' + d.format, d.body, true);
    return `Imported ${r.imported} book(s)` + (r.errors.length ? ` · skipped ${r.errors.length}: ${r.errors.join('; ')}` : '');
  },
}));

// ------------------------------------------------------------------ members
// ------------------------------------------------------------------ table sorting and paging
const TABLE_PAGE = 10;
state.tables = { members: { key: '', dir: 1, page: 1 }, loans: { key: '', dir: 1, page: 1 } };
function pagerHtml(page, pages) {
  return `<button data-page="${page - 1}" ${page === 1 ? 'disabled' : ''} aria-label="Previous page">‹</button>`
    + Array.from({ length: pages }, (_, i) => `<button data-page="${i + 1}" class="${i + 1 === page ? 'on' : ''}" ${i + 1 === page ? 'aria-current="page"' : ''}>${i + 1}</button>`).join('')
    + `<button data-page="${page + 1}" ${page === pages ? 'disabled' : ''} aria-label="Next page">›</button>`;
}
/** Sorts a copy of the list by the column chosen in the table header (numbers by value, text A–Z). */
function sortRows(list, table, getters) {
  const t = state.tables[table];
  const get = getters[t.key];
  if (!get) return list;
  return list.slice().sort((a, b) => {
    const x = get(a), y = get(b);
    const c = typeof x === 'number' && typeof y === 'number' ? x - y : String(x).localeCompare(String(y), undefined, { numeric: true });
    return c * t.dir;
  });
}
/** Returns the rows of the current page and draws the pager under the table. */
function pageRows(list, table, pagerSel) {
  const t = state.tables[table];
  const pages = Math.max(1, Math.ceil(list.length / TABLE_PAGE));
  t.page = Math.min(Math.max(1, t.page), pages);
  $(pagerSel).innerHTML = pages > 1 ? pagerHtml(t.page, pages) : '';
  return list.slice((t.page - 1) * TABLE_PAGE, t.page * TABLE_PAGE);
}
function markSorted(headSel, table) {
  const t = state.tables[table];
  $$(headSel + ' [data-sort]').forEach(b => {
    const on = b.dataset.sort === t.key;
    b.classList.toggle('on', on);
    b.dataset.dir = on ? (t.dir > 0 ? 'asc' : 'desc') : '';
    b.closest('th').setAttribute('aria-sort', on ? (t.dir > 0 ? 'ascending' : 'descending') : 'none');
  });
}
/** Header clicks cycle a column: ascending, descending, then back to the default order. */
function wireTable(table, headSel, pagerSel, render) {
  $(headSel).addEventListener('click', (e) => {
    const b = e.target.closest('[data-sort]');
    if (!b) return;
    const t = state.tables[table];
    if (t.key !== b.dataset.sort) { t.key = b.dataset.sort; t.dir = 1; } else if (t.dir === 1) { t.dir = -1; } else { t.key = ''; t.dir = 1; }
    t.page = 1;
    render();
    savePrefs();
  });
  $(pagerSel).addEventListener('click', (e) => {
    const b = e.target.closest('button[data-page]');
    if (!b || b.disabled) return;
    state.tables[table].page = Number(b.dataset.page);
    render();
  });
}

function renderMembers() {
  const q = $('#member-search').value.trim().toLowerCase();
  const list = state.members.filter(m =>
    (!q || (m.name + ' ' + m.email + ' ' + m.id).toLowerCase().includes(q)) &&
    (!state.memberType || m.type === state.memberType));
  const sorted = sortRows(list, 'members', {
    name: m => m.name.toLowerCase(), type: m => m.type, loans: m => m.activeLoans, fines: m => Number(m.fineBalance) });
  markSorted('#member-head', 'members');
  const rows = pageRows(sorted, 'members', '#member-pager');
  $('#member-rows').innerHTML = rows.length ? rows.map(m => {
    const owes = Number(m.fineBalance) > 0;
    return `<tr>
      <td><button class="person person-btn" data-details="${esc(m.id)}" title="Show details and loan history"><div class="avatar" style="background:${gradient(m.name)}">${esc(initials(m.name))}</div>
        <div><b>${esc(m.name)}</b><div class="sub">${esc(m.email)} · ${esc(m.id)}</div></div></button></td>
      <td><span class="badge ${m.type === 'STAFF' ? 'primary' : 'info'}">${m.type === 'STAFF' ? 'Staff' : 'Student'}</span>${m.active ? '' : ' <span class="badge mute">Inactive</span>'}</td>
      <td>${m.activeLoans}</td>
      <td>${owes ? `<span class="badge bad">${esc(m.fineBalance)} owed</span>` : '<span class="badge ok">No fines</span>'}</td>
      <td><div class="actions">
        ${owes ? `<button class="btn small" data-pay="${esc(m.id)}">${icon('coin')}Pay</button>` : ''}
        <button class="btn small" data-toggle-active="${esc(m.id)}" title="${m.active ? 'Block borrowing and room booking' : 'Allow borrowing again'}">${icon(m.active ? 'lock' : 'check')}${m.active ? 'Deactivate' : 'Activate'}</button>
        <button class="btn small" data-edit-member="${esc(m.id)}">${icon('edit')}Edit</button>
        <button class="btn small danger" data-delete-member="${esc(m.id)}">${icon('trash')}</button>
      </div></td></tr>`;
  }).join('') : `<tr><td colspan="5">${emptyState('users', 'No members match.')}</td></tr>`;
}
$('#member-search').addEventListener('input', () => { state.tables.members.page = 1; renderMembers(); });
wireTable('members', '#member-head', '#member-pager', renderMembers);
$$('#member-type button').forEach(b => b.addEventListener('click', () => {
  state.memberType = b.dataset.filter;
  state.tables.members.page = 1;
  $$('#member-type button').forEach(x => x.classList.toggle('on', x === b));
  renderMembers();
  savePrefs();
}));
function openMemberForm(member) {
  openModal({
    title: member ? 'Edit member' : 'Register a member',
    submit: member ? 'Save changes' : 'Register',
    fields: [
      { name: 'name', label: 'Full name', value: member ? member.name : '', required: true },
      { name: 'email', label: 'E-mail', type: 'email', value: member ? member.email : '', required: true },
      { name: 'type', label: 'Type', type: 'select', value: member ? member.type : 'STUDENT', disabled: !!member,
        options: [{ value: 'STUDENT', label: 'Student — 14-day loans, up to 3 books' }, { value: 'STAFF', label: 'Staff — 28-day loans, up to 10 books' }] },
    ],
    onSubmit: async (d) => {
      const saved = member
        ? await api('PUT', '/api/members/' + member.id, { name: d.name, email: d.email })
        : await api('POST', '/api/members', { name: d.name, email: d.email, type: d.type });
      return (member ? 'Updated ' : 'Registered ') + saved.name + ' (' + saved.id + ')';
    },
  });
}
$('#open-add-member').addEventListener('click', () => openMemberForm());
$('#member-rows').addEventListener('click', (e) => {
  const t = e.target.closest('button');
  if (!t) return;
  const find = (id) => state.members.find(m => m.id === id);
  if (t.dataset.details) showMemberDetails(find(t.dataset.details));
  if (t.dataset.toggleActive) {
    const m = find(t.dataset.toggleActive);
    act(() => api('PUT', `/api/members/${m.id}/active`, { active: !m.active }),
      r => r.active ? `${r.name} can borrow again` : `${r.name} is deactivated — no new loans or room bookings`);
  }
  if (t.dataset.editMember) openMemberForm(find(t.dataset.editMember));
  if (t.dataset.deleteMember) {
    const m = find(t.dataset.deleteMember);
    confirmDialog('Delete member?', `${m.name} (${m.id}) will be removed. Members with active loans or unpaid fines cannot be deleted.`, 'Delete',
      async () => { await api('DELETE', '/api/members/' + m.id); return 'Deleted ' + m.name; });
  }
  if (t.dataset.pay) {
    const m = find(t.dataset.pay);
    openModal({
      title: 'Pay fine', submit: 'Record payment', text: `${m.name} owes ${m.fineBalance}.`,
      fields: [{ name: 'amount', label: 'Amount', type: 'number', value: m.fineBalance, min: 0.01, required: true }],
      onSubmit: async (d) => { const r = await api('POST', `/api/members/${m.id}/payments`, { amount: d.amount }); return 'Payment of ' + r.paid + ' recorded'; },
    });
  }
});

async function showMemberDetails(m) {
  let history = [];
  try { history = await api('GET', `/api/members/${m.id}/loans`); } catch (e) { toast(e.message, true); return; }
  const rows = history.length ? history.map(l => `
    <div class="row-item">
      <div class="grow"><div class="row-title">${esc(l.bookTitle)}</div>
        <div class="sub">${esc(l.createdOn)}${l.dueDate ? ' · due ' + esc(l.dueDate) : ''}${l.returnedOn ? ' · returned ' + esc(l.returnedOn) : ''}</div></div>
      ${Number(l.fine) > 0 ? `<span class="badge warn">${esc(l.fine)}</span>` : ''}
      <span class="badge ${STATE_BADGE[l.state]}">${l.state[0] + l.state.slice(1).toLowerCase()}</span>
    </div>`).join('') : emptyState('swap', 'No loans yet.');
  openModal({
    title: m.name,
    html: `<div class="member-head">
        <div class="avatar big" style="background:${gradient(m.name)}">${esc(initials(m.name))}</div>
        <div><div>${esc(m.email)}</div><div class="sub">${esc(m.id)} · ${m.type === 'STAFF' ? 'Staff' : 'Student'} · ${m.active ? 'Active' : 'Inactive'}</div></div>
        <span class="badge ${Number(m.fineBalance) > 0 ? 'bad' : 'ok'}">${Number(m.fineBalance) > 0 ? m.fineBalance + ' owed' : 'No fines'}</span>
      </div>
      <h4 class="section-label">Loan history (${history.length})</h4>
      <div class="history">${rows}</div>`,
  });
}

// ------------------------------------------------------------------ loans
const STATE_BADGE = { RESERVED: 'info', BORROWED: 'primary', OVERDUE: 'bad', RETURNED: 'ok', CANCELLED: 'mute' };
function renderLoans() {
  const states = ['', 'RESERVED', 'BORROWED', 'OVERDUE', 'RETURNED', 'CANCELLED'];
  $('#loan-state').innerHTML = states.map(s => {
    const n = s ? state.loans.filter(l => l.state === s).length : state.loans.length;
    return `<button data-filter="${s}" class="${s === state.loanState ? 'on' : ''}">${s ? s[0] + s.slice(1).toLowerCase() : 'All'} <span class="count">${n}</span></button>`;
  }).join('');
  const q = $('#loan-search').value.trim().toLowerCase();
  const list = state.loans.filter(l => (!state.loanState || l.state === state.loanState) &&
    (!q || [l.bookTitle, l.bookId, l.memberName, l.memberId, l.id].join(' ').toLowerCase().includes(q)));
  const sorted = sortRows(list, 'loans', {
    book: l => (l.bookTitle || '').toLowerCase(), member: l => (l.memberName || '').toLowerCase(), state: l => l.state,
    due: l => l.dueDate || '9999-12-31', fine: l => Number(l.fine) });   // loans without a due date go last
  markSorted('#loan-head', 'loans');
  const rows = pageRows(sorted, 'loans', '#loan-pager');
  $('#loan-rows').innerHTML = rows.length ? rows.map(l => {
    const buttons = [];
    if (l.state === 'RESERVED') buttons.push(['pickup', 'Pick up', ''], ['cancel', 'Cancel', 'danger']);
    if (l.state === 'BORROWED') buttons.push(['renew', 'Renew', ''], ['return', 'Return', 'primary']);
    if (l.state === 'OVERDUE') buttons.push(['return', 'Return', 'primary']);
    const due = l.dueDate
      ? `${esc(l.dueDate)}${l.daysLate > 0 ? ` <span class="badge bad">${l.daysLate} d late</span>` : ''}${l.renewals ? ' <span class="badge mute">renewed</span>' : ''}`
      : '<span class="muted">—</span>';
    const late = l.state === 'OVERDUE' || l.daysLate > 0;
    return `<tr class="${late ? 'row-late' : ''}">
      <td><div class="person"><div class="avatar" style="background:${gradient(l.bookTitle)}">${esc(initials(l.bookTitle))}</div>
        <div><b>${esc(l.bookTitle)}</b><div class="sub">${esc(l.bookId)} · ${esc(l.id)}</div></div></div></td>
      <td>${esc(l.memberName)}<div class="sub">${esc(l.memberId)}</div></td>
      <td><span class="badge ${STATE_BADGE[l.state]}">${l.state[0] + l.state.slice(1).toLowerCase()}</span></td>
      <td>${due}</td>
      <td>${Number(l.fine) > 0 ? `<b>${esc(l.fine)}</b>` : '<span class="muted">—</span>'}</td>
      <td><div class="actions">${buttons.map(([a, t, cls]) => `<button class="btn small ${cls}" data-loan="${esc(l.id)}" data-action="${a}">${t}</button>`).join('')}</div></td>
    </tr>`;
  }).join('') : `<tr><td colspan="6">${emptyState('swap', 'No loans here.')}</td></tr>`;
}
$('#loan-search').addEventListener('input', () => { state.tables.loans.page = 1; renderLoans(); });
wireTable('loans', '#loan-head', '#loan-pager', renderLoans);
$('#loan-state').addEventListener('click', (e) => {
  const b = e.target.closest('button');
  if (!b) return;
  state.loanState = b.dataset.filter;
  state.tables.loans.page = 1;
  renderLoans();
  savePrefs();
});
document.addEventListener('click', (e) => {
  const t = e.target.closest('[data-loan]');
  if (!t) return;
  const action = t.dataset.action;
  if (action === 'return') {
    act(() => api('POST', `/api/loans/${t.dataset.loan}/return`)).then(l => {
      if (l) toast(Number(l.fine) > 0 ? `Returned late — fine of ${l.fine} charged` : 'Returned on time', false,
        { label: 'Receipt', run: () => showReceipt(l) });
    });
    return;
  }
  act(() => api('POST', `/api/loans/${t.dataset.loan}/${action}`), l => ({
    pickup: `${l.bookTitle} picked up, due ${l.dueDate}`,
    renew: `Renewed — now due ${l.dueDate}`,
    return: Number(l.fine) > 0 ? `Returned late — fine of ${l.fine} charged` : 'Returned on time',
    cancel: 'Reservation cancelled',
  }[action]));
});
function openNewLoan(memberId, bookId) {
  const free = state.books.filter(b => b.available);
  if (!free.length) { toast('No books are available right now.', true); return; }
  openModal({
    title: 'New loan', submit: 'Create loan',
    fields: [
      { name: 'memberId', label: 'Member', type: 'select', value: memberId || '', required: true,
        options: state.members.map(m => ({ value: m.id, label: `${m.name} (${m.id}) — ${m.type.toLowerCase()}${Number(m.fineBalance) > 0 ? ', owes ' + m.fineBalance : ''}` })) },
      { name: 'bookId', label: 'Book', type: 'select', value: bookId || '', required: true,
        options: free.map(b => ({ value: b.id, label: `${b.title} — ${b.author} (${b.id})` })) },
      { name: 'reserveOnly', label: 'Reserve only — the member picks it up later', type: 'checkbox' },
    ],
    onSubmit: async (d) => {
      const l = await api('POST', '/api/loans', { memberId: d.memberId, bookId: d.bookId, reserveOnly: d.reserveOnly });
      return l.state === 'RESERVED' ? `${l.bookTitle} reserved for ${l.memberName}` : `${l.bookTitle} lent to ${l.memberName}, due ${l.dueDate}`;
    },
  });
}
$('#open-new-loan').addEventListener('click', () => openNewLoan());
function showReceipt(l) {
  const late = Number(l.fine) > 0;
  openModal({
    title: 'Return receipt',
    submit: 'Print',
    html: `<div class="receipt">
      <div class="receipt-head"><b>Campus Library</b><span>${esc(l.returnedOn || state.today)}</span></div>
      <dl>
        <dt>Receipt for loan</dt><dd>${esc(l.id)}</dd>
        <dt>Book</dt><dd>${esc(l.bookTitle)} (${esc(l.bookId)})</dd>
        <dt>Member</dt><dd>${esc(l.memberName)} (${esc(l.memberId)})</dd>
        <dt>Borrowed</dt><dd>${esc(l.borrowedOn || '—')}</dd>
        <dt>Due</dt><dd>${esc(l.dueDate || '—')}</dd>
        <dt>Returned</dt><dd>${esc(l.returnedOn || '—')}</dd>
      </dl>
      <div class="receipt-total ${late ? 'late' : ''}"><span>${late ? 'Late fine' : 'No fine'}</span><b>${esc(l.fine)}</b></div>
      <p class="sub">Thank you for returning your book.</p>
    </div>`,
    onSubmit: async () => { window.print(); },
  });
}

const runOverdueScan = () => act(() => api('POST', '/api/loans/overdue-scan'),
  list => list.length ? `${list.length} loan(s) flagged overdue — notices sent` : 'No new overdue loans');
$('#scan-overdue').addEventListener('click', runOverdueScan);

// ------------------------------------------------------------------ rooms
state.roomMode = 'day';
/** Monday of the week that contains the given yyyy-MM-dd day. */
function mondayOf(iso) {
  const d = new Date(iso + 'T00:00:00Z');
  d.setUTCDate(d.getUTCDate() - ((d.getUTCDay() + 6) % 7));
  return d.toISOString().slice(0, 10);
}
function addDays(iso, n) {
  const d = new Date(iso + 'T00:00:00Z');
  d.setUTCDate(d.getUTCDate() + n);
  return d.toISOString().slice(0, 10);
}
async function renderWeek() {
  const start = mondayOf(state.roomDate);
  const list = await api('GET', `/api/reservations?from=${start}&to=${addDays(start, 6)}`);
  state.weekReservations = list;
  const days = Array.from({ length: 7 }, (_, i) => addDays(start, i));
  $('#schedule').innerHTML = `<div class="week">${days.map(day => {
    const items = list.filter(r => r.date === day);
    const label = new Date(day + 'T00:00:00Z').toLocaleDateString('en', { weekday: 'short', day: 'numeric', month: 'short', timeZone: 'UTC' });
    return `<div class="week-day ${day === state.today ? 'today' : ''}">
      <button class="week-head" data-week-day="${day}" title="Open this day">${esc(label)}<span class="count">${items.length}</span></button>
      ${items.map(r => `<button class="week-slot" data-cancel-room="${esc(r.id)}" title="Click to cancel">
        <b>${pad(r.startHour)}–${pad(r.endHour)}</b> ${esc(r.roomName)}<span class="sub">${esc(memberName(r.memberId))}</span></button>`).join('')
        || '<span class="muted small week-free">Free</span>'}
    </div>`;
  }).join('')}</div>`;
}
function renderSchedule() {
  $('#room-date').value = state.roomDate;
  if (state.roomMode === 'week') { renderWeek().catch(ex => toast(ex.message, true)); return; }
  const hours = Array.from({ length: 14 }, (_, i) => 8 + i);
  const rows = state.rooms.map(room => {
    const slots = state.reservations.filter(r => r.roomId === room.id).map(r => {
      const left = (r.startHour - 8) / 14 * 100, width = (r.endHour - r.startHour) / 14 * 100;
      return `<button class="slot" style="left:${left}%;width:calc(${width}% - 4px)" data-cancel-room="${esc(r.id)}" title="Click to cancel">
        <b>${pad(r.startHour)}:00–${pad(r.endHour)}:00</b>${esc(memberName(r.memberId))} · ${esc(r.purpose)}</button>`;
    }).join('');
    return `<div class="sched-row">
      <div class="room-name">${esc(room.name)}<div class="sub">${room.capacity} seats${room.staffOnly ? ` · <span class="lock">${icon('lock')}staff only</span>` : ''}</div></div>
      <div class="lane">${slots}</div></div>`;
  }).join('');
  $('#schedule').innerHTML = `<div class="sched-grid">
    <div class="sched-hours"><div></div><div class="hours">${hours.map(h => `<span>${pad(h)}:00</span>`).join('')}</div></div>${rows}</div>`;
}
function shiftDay(days) {
  state.roomDate = addDays(state.roomDate, state.roomMode === 'week' ? days * 7 : days);
  refresh().catch(e => toast(e.message, true));
}
$('#day-prev').addEventListener('click', () => shiftDay(-1));
$('#day-next').addEventListener('click', () => shiftDay(1));
$('#day-today').addEventListener('click', () => { state.roomDate = state.today; refresh(); });
$('#room-date').addEventListener('change', (e) => { state.roomDate = e.target.value || state.today; refresh(); });
$('#schedule').addEventListener('click', (e) => {
  const day = e.target.closest('[data-week-day]');
  if (day) { state.roomDate = day.dataset.weekDay; setRoomMode('day'); refresh(); return; }
  const t = e.target.closest('[data-cancel-room]');
  if (!t) return;
  const r = [...state.reservations, ...(state.weekReservations || [])].find(x => x.id === t.dataset.cancelRoom);
  confirmDialog('Cancel booking?', `${r.roomName}, ${r.date} ${pad(r.startHour)}:00–${pad(r.endHour)}:00 for ${memberName(r.memberId)}. You can undo this.`, 'Cancel booking',
    async () => { await api('DELETE', '/api/reservations/' + r.id); toast('Booking cancelled', false, undoAction); });
});
function setRoomMode(mode) {
  state.roomMode = mode;
  $$('#room-mode button').forEach(x => x.classList.toggle('on', x.dataset.mode === mode));
  $('#day-prev').title = mode === 'week' ? 'Previous week' : 'Previous day';
  $('#day-next').title = mode === 'week' ? 'Next week' : 'Next day';
}
$('#room-mode').addEventListener('click', (e) => {
  const b = e.target.closest('button[data-mode]');
  if (!b) return;
  setRoomMode(b.dataset.mode);
  renderSchedule();
});
function openBookRoom() {
  openModal({
    title: 'Book a study room', submit: 'Book room',
    fields: [
      { name: 'memberId', label: 'Member', type: 'select', required: true,
        options: state.members.map(m => ({ value: m.id, label: `${m.name} (${m.id}) — ${m.type.toLowerCase()}` })) },
      { name: 'roomId', label: 'Room', type: 'select', required: true,
        options: state.rooms.map(r => ({ value: r.id, label: `${r.name} — ${r.capacity} seats${r.staffOnly ? ', staff only' : ''}` })) },
      { name: 'date', label: 'Date', type: 'date', value: state.roomDate, required: true },
      { row: [
        { name: 'from', label: 'From (hour)', type: 'number', min: 8, max: 21, value: 10, required: true },
        { name: 'to', label: 'To (hour)', type: 'number', min: 9, max: 22, value: 12, required: true }] },
      { name: 'purpose', label: 'Purpose', placeholder: 'study', value: '' },
    ],
    onSubmit: async (d) => {
      const r = await api('POST', '/api/reservations', { memberId: d.memberId, roomId: d.roomId, date: d.date,
        from: Number(d.from), to: Number(d.to), purpose: d.purpose || 'study' });
      state.roomDate = r.date;
      setView('rooms');
      return `Booked ${r.roomName}, ${r.date} ${pad(r.startHour)}:00–${pad(r.endHour)}:00`;
    },
  });
}
$('#open-book-room').addEventListener('click', openBookRoom);
$('#undo').addEventListener('click', () =>
  act(() => api('POST', '/api/undo'), r => r.undone ? 'Undone: ' + r.undone : 'Nothing to undo'));

// ------------------------------------------------------------------ remembered filters
const PREFS_KEY = 'campus-library-prefs';
function savePrefs() {
  const prefs = { view: state.view, bookSort: $('#book-sort').value, bookFilter: state.bookFilter,
    bookSection: state.bookSection, memberType: state.memberType, loanState: state.loanState,
    sorts: Object.fromEntries(Object.entries(state.tables).map(([k, t]) => [k, { key: t.key, dir: t.dir }])) };
  try { localStorage.setItem(PREFS_KEY, JSON.stringify(prefs)); } catch (e) { /* storage unavailable */ }
}
function restorePrefs() {
  let p = {};
  try { p = JSON.parse(localStorage.getItem(PREFS_KEY) || '{}') || {}; } catch (e) { p = {}; }
  state.bookFilter = p.bookFilter || '';
  state.bookSection = p.bookSection || '';
  state.memberType = p.memberType || '';
  state.loanState = p.loanState || '';
  Object.entries(p.sorts || {}).forEach(([k, v]) => {
    if (state.tables[k] && v && typeof v.key === 'string') Object.assign(state.tables[k], { key: v.key, dir: v.dir === -1 ? -1 : 1 });
  });
  $('#book-sort').value = p.bookSort || '';
  $$('#book-availability button').forEach(x => x.classList.toggle('on', x.dataset.filter === state.bookFilter));
  $$('#member-type button').forEach(x => x.classList.toggle('on', x.dataset.filter === state.memberType));
  setView(TITLES[p.view] ? p.view : 'dashboard');
}

// ------------------------------------------------------------------ keyboard shortcuts
const SHORTCUTS = [
  ['/', 'Search books', () => { $('#global-search').focus(); }],
  ['n', 'New loan', () => openNewLoan()],
  ['b', 'Add book', () => openBookForm()],
  ['m', 'Register member', () => openMemberForm()],
  ['r', 'Book a room', () => openBookRoom()],
  ['1', 'Dashboard', () => setView('dashboard')],
  ['2', 'Catalogue', () => setView('books')],
  ['3', 'Members', () => setView('members')],
  ['4', 'Loans', () => setView('loans')],
  ['5', 'Study rooms', () => setView('rooms')],
  ['6', 'Activity', () => setView('activity')],
  ['?', 'Show this help', () => showShortcuts()],
];
function showShortcuts() {
  openModal({ title: 'Keyboard shortcuts', html: `<div class="shortcuts">${SHORTCUTS.map(([k, label]) =>
    `<div><kbd>${esc(k)}</kbd><span>${esc(label)}</span></div>`).join('')}</div>` });
}
$('#shortcuts-btn').addEventListener('click', showShortcuts);
document.addEventListener('keydown', (e) => {
  if (e.ctrlKey || e.metaKey || e.altKey || !$('#modal').hidden) return;
  const tag = (e.target.tagName || '').toLowerCase();
  if (['input', 'select', 'textarea'].includes(tag)) return;
  const hit = SHORTCUTS.find(([k]) => k === e.key);
  if (hit) { e.preventDefault(); hit[2](); }
});

// ------------------------------------------------------------------ login
function showLogin(message) {
  $('#login-screen').hidden = false;
  $('#login-form').hidden = false;
  $('#signup-form').hidden = true;
  $('#user-box').hidden = true;
  $('#login-error').hidden = !message;
  $('#login-error').textContent = message || '';
  setTimeout(() => $('#login-pass').focus(), 0);
}
function showUser(name) {
  $('#login-screen').hidden = true;
  $('#user-box').hidden = !name;
  $('#user-name').textContent = name || '';
  $('#user-avatar').textContent = (name || '?')[0].toUpperCase();
}
$('#login-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const username = $('#login-user').value.trim(), password = $('#login-pass').value;
  if (!username || !password) { showLogin('Enter your username and password.'); return; }
  try {
    const r = await api('POST', '/api/auth/login', { username, password });
    $('#login-pass').value = '';
    $('#login-ok').hidden = true;
    enterAs(r);
    await refresh();
  } catch (ex) {
    showLogin(ex.message);
  }
});
function showSignup(show) {
  $('#signup-form').hidden = !show;
  $('#login-form').hidden = show;
  $('#signup-error').hidden = true;
  setTimeout(() => (show ? $('#signup-member') : $('#login-pass')).focus(), 0);
}
$('#show-signup').addEventListener('click', () => showSignup(true));
$('#show-login').addEventListener('click', () => showSignup(false));
$('#signup-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const body = { memberId: $('#signup-member').value.trim(), username: $('#signup-user').value.trim(),
    email: $('#signup-email').value.trim(), password: $('#signup-pass').value };
  const err = $('#signup-error');
  if (!body.memberId || !body.username || !body.email || !body.password) {
    err.textContent = 'Please fill in every field.'; err.hidden = false; return;
  }
  if (body.password.length < 8) { err.textContent = 'The password needs at least 8 characters.'; err.hidden = false; return; }
  try {
    const a = await api('POST', '/api/auth/signup', body);
    $('#signup-pass').value = '';
    showSignup(false);
    $('#login-user').value = a.username;
    $('#login-ok').textContent = 'Account created. Sign in with your new password.';
    $('#login-ok').hidden = false;
  } catch (ex) {
    err.textContent = ex.message; err.hidden = false;
  }
});
$('#change-password').addEventListener('click', () => openChangePassword());
const openChangePassword = () => openModal({
  title: 'Change password', submit: 'Change password',
  fields: [
    { name: 'oldPassword', label: 'Current password', type: 'password', required: true },
    { name: 'newPassword', label: 'New password', type: 'password', required: true, hint: 'At least 8 characters. You stay signed in here; other devices are signed out.' },
    { name: 'confirm', label: 'Repeat the new password', type: 'password', required: true },
  ],
  onSubmit: async (d) => {
    if (d.newPassword !== d.confirm) throw new Error('The two new passwords are different.');
    await api('POST', '/api/auth/password', { oldPassword: d.oldPassword, newPassword: d.newPassword });
    return 'Password changed';
  },
});
$('#portal-password').addEventListener('click', () => openChangePassword());
$('#portal-logout').addEventListener('click', () => $('#logout').click());

// ------------------------------------------------------------------ member portal
state.role = 'LIBRARIAN';
/** Librarians get the full desk; member accounts get their own page instead. */
function enterAs(who) {
  state.role = who.role || 'LIBRARIAN';
  showUser(who.username);
  $('.app').hidden = state.role === 'MEMBER';
  $('#portal').hidden = state.role !== 'MEMBER';
}
const LOAN_LABEL = { RESERVED: 'Ready to collect at the desk', BORROWED: 'Borrowed', OVERDUE: 'Overdue', RETURNED: 'Returned', CANCELLED: 'Cancelled' };
async function loadPortal() {
  const [me, books] = await Promise.all([api('GET', '/api/me'), api('GET', '/api/me/books')]);
  state.portal = { me, books };
  const m = me.member;
  const open = me.loans.filter(l => ['RESERVED', 'BORROWED', 'OVERDUE'].includes(l.state));
  const past = me.loans.filter(l => !open.includes(l));
  const waiting = me.holds.filter(h => ['WAITING', 'READY'].includes(h.status));
  $('#portal-hello').textContent = `Hello, ${m.name} · ${m.id}`;
  $('#portal-today').textContent = 'Today ' + me.today;
  $('#portal-kpis').innerHTML = [
    ['swap', 'tone-primary', open.filter(l => l.state !== 'RESERVED').length, 'Books with me'],
    ['calendar', 'tone-info', open.filter(l => l.state === 'RESERVED').length, 'Reserved for me'],
    ['users', 'tone-ok', waiting.length, 'Waitlists I am on'],
    ['coin', Number(m.fineBalance) > 0 ? 'tone-bad' : 'tone-ok', m.fineBalance, 'Fines to pay at the desk'],
  ].map(([ic, tone, value, label]) => `<div class="kpi static"><div class="kpi-icon ${tone}">${icon(ic)}</div>
    <div><div class="kpi-value">${esc(value)}</div><div class="kpi-label">${esc(label)}</div></div></div>`).join('');
  $('#portal-loans').innerHTML = open.length ? `<ul class="portal-list">${open.map(l => `
    <li class="${l.state === 'OVERDUE' || l.daysLate > 0 ? 'row-late' : ''}">
      <div class="grow"><b>${esc(l.bookTitle)}</b>
        <div class="sub">${esc(LOAN_LABEL[l.state])}${l.dueDate ? ' · due ' + esc(l.dueDate) : ''}${l.daysLate > 0 ? ` · <span class="badge bad">${l.daysLate} d late</span>` : ''}</div></div>
      ${l.state === 'BORROWED' ? `<button class="btn small" data-my-renew="${esc(l.id)}">${icon('refresh')}Renew</button>` : ''}
      ${l.state === 'RESERVED' ? `<button class="btn small danger" data-my-cancel="${esc(l.id)}">Cancel</button>` : ''}
    </li>`).join('')}</ul>` : emptyState('book', 'You have no books right now.');
  $('#portal-history').innerHTML = past.length ? `<ul class="portal-list">${past.map(l => `
    <li><div class="grow">${esc(l.bookTitle)}<div class="sub">${esc(LOAN_LABEL[l.state])}${l.returnedOn ? ' ' + esc(l.returnedOn) : ''}${Number(l.fine) > 0 ? ' · fine ' + esc(l.fine) : ''}</div></div></li>`).join('')}</ul>`
    : '<p class="muted">No past loans yet.</p>';
  $('#portal-holds').innerHTML = waiting.length ? waiting.map(h => `
    <li><div class="grow"><b>${esc(h.bookTitle)}</b><div class="sub">${h.status === 'READY' ? 'Ready for you, collect it at the desk' : `Number ${h.position} in the queue`}</div></div>
      <span class="badge ${h.status === 'READY' ? 'ok' : 'info'}">${h.status === 'READY' ? 'Ready' : 'Waiting'}</span>
      <button class="btn small icon danger" title="Leave the waitlist" data-my-leave="${esc(h.id)}">${icon('x')}</button></li>`).join('')
    : `<li>${emptyState('users', 'You are not waiting for any book.')}</li>`;
  const mail = me.notices.filter(n => n.channel === 'email');   // one copy per message is enough here
  $('#portal-notices').innerHTML = mail.length ? mail.slice(0, 5).map(n => noticeHtml(n, false)).join('')
    : `<li>${emptyState('bell', 'No messages yet.')}</li>`;
  renderPortalBooks();
}
function renderPortalBooks() {
  const { me, books } = state.portal;
  const q = $('#portal-search').value.trim().toLowerCase();
  const mineOpen = new Set(me.loans.filter(l => ['RESERVED', 'BORROWED', 'OVERDUE'].includes(l.state)).map(l => l.bookId));
  const queued = new Set(me.holds.filter(h => ['WAITING', 'READY'].includes(h.status)).map(h => h.bookId));
  const list = books.filter(b => !q || (b.title + ' ' + b.author + ' ' + (b.isbn || '')).toLowerCase().includes(q.replace(/-/g, '')) ||
    (b.title + ' ' + b.author).toLowerCase().includes(q)).slice(0, 30);
  $('#portal-books').innerHTML = list.length ? list.map(b => {
    let action;
    if (mineOpen.has(b.id)) action = '<span class="badge primary">With you</span>';
    else if (queued.has(b.id)) action = '<span class="badge info">On your waitlist</span>';
    else if (b.available) action = `<button class="btn small primary" data-my-reserve="${esc(b.id)}">Reserve</button>`;
    else action = `<button class="btn small" data-my-queue="${esc(b.id)}">Join waitlist${b.waitlist ? ` (${b.waitlist})` : ''}</button>`;
    return `<li><div class="avatar" style="background:${gradient(b.title)}">${esc(initials(b.title))}</div>
      <div class="grow"><b>${esc(b.title)}</b><div class="sub">${esc(b.author)} · ${b.year} · ${b.available ? (b.copies > 1 ? `${b.copiesFree} of ${b.copies} on the shelf` : 'on the shelf') : 'on loan'}</div></div>${action}</li>`;
  }).join('') : `<li>${emptyState('book', 'No book matches.')}</li>`;
}
$('#portal-search').addEventListener('input', () => { if (state.portal) renderPortalBooks(); });
$('#portal').addEventListener('click', async (e) => {
  const b = e.target.closest('button');
  if (!b) return;
  const actions = {
    myRenew: async (id) => `Renewed, now due ${(await api('POST', `/api/me/loans/${id}/renew`)).dueDate}`,
    myCancel: async (id) => { await api('POST', `/api/me/loans/${id}/cancel`); return 'Reservation cancelled'; },
    myLeave: async (id) => { await api('DELETE', '/api/me/holds/' + id); return 'You left the waitlist'; },
    myReserve: async (id) => `${(await api('POST', '/api/me/reservations', { bookId: id })).bookTitle} is reserved for you. Collect it at the desk.`,
    myQueue: async (id) => { const h = await api('POST', '/api/me/holds', { bookId: id }); return `You are number ${h.position} on the waitlist`; },
  };
  const key = Object.keys(actions).find(k => b.dataset[k]);
  if (!key) return;
  try {
    toast(await actions[key](b.dataset[key]));
    await loadPortal();
  } catch (ex) {
    toast(ex.message, true);
  }
});

$('#logout').addEventListener('click', async () => {
  try { await api('POST', '/api/auth/logout'); } catch (e) { /* already signed out */ }
  showLogin();
});
async function start() {
  try {
    const me = await api('GET', '/api/auth/me');
    enterAs(me.loginRequired ? me : { username: '', role: 'LIBRARIAN' });
  } catch (e) {
    return;   // the login screen is showing
  }
  await refresh();
}

// ------------------------------------------------------------------ start
restorePrefs();
paintIcons();
start().catch(e => toast('Cannot reach the server: ' + e.message, true));
