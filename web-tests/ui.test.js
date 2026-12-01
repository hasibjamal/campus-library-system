// Website tests: the real index.html and app.js run in jsdom (a browser simulation)
// against an in-memory stand-in for the REST API with the same JSON shapes.
// Run: cd web-tests && npm install && npm test
'use strict';

const { JSDOM } = require('jsdom');
const fs = require('fs');
const path = require('path');
const PUB = path.join(__dirname, '..', 'src', 'main', 'resources', 'public') + path.sep;
const html = fs.readFileSync(PUB + 'index.html', 'utf8').replace('<script src="/app.js"></script>', '').replace(/<link[^>]+fonts[^>]+>/g, '');
const appJs = fs.readFileSync(PUB + 'app.js', 'utf8');

// ---- stand-in API with the same JSON shapes as ApiServer ----
let today = '2026-09-01', seq = 1000;
const books = [{ id: 'B-1', title: 'Design Patterns', author: 'Gamma', year: 1994, section: 'Science/Computing' },
               { id: 'B-2', title: 'Sapiens', author: 'Harari', year: 2011, section: 'Humanities' }];
const members = [{ id: 'M-1', name: 'Aigerim', email: 'a@campus.edu', type: 'STUDENT', active: true, fineBalance: '0.00' }];
const loans = [], res = [], undo = [], log = [];
const holds = id => loans.some(l => l.bookId === id && ['RESERVED', 'BORROWED', 'OVERDUE'].includes(l.state));
const waitlist = [];
const openHolds = id => waitlist.filter(h => h.bookId === id && ['WAITING', 'READY'].includes(h.status));
const outCount = id => loans.filter(l => l.bookId === id && ['RESERVED', 'BORROWED', 'OVERDUE'].includes(l.state)).length;
const bookView = b => { const copies = b.copies || 1, free = Math.max(0, copies - outCount(b.id));
  return { ...b, copies, copiesFree: free, available: free > 0, waitlist: openHolds(b.id).length }; };
const holdView = h => ({ ...h, bookTitle: (books.find(b => b.id === h.bookId) || {}).title, memberName: (members.find(m => m.id === h.memberId) || {}).name,
  position: openHolds(h.bookId).indexOf(h) + 1 });
const memberView = m => ({ ...m, activeLoans: loans.filter(l => l.memberId === m.id && ['RESERVED','BORROWED','OVERDUE'].includes(l.state)).length });
const loanView = l => ({ ...l, bookTitle: (books.find(b => b.id === l.bookId) || {}).title, memberName: members.find(m => m.id === l.memberId).name, daysLate: 0 });
const calls = [];
let m0;
const notices = [], restores = [];
const defaultSettings = { student: { loanDays: 14, maxLoans: 3, finePerDay: '0.50', graceDays: 0, fineCap: '20.00' },
  staff: { loanDays: 28, maxLoans: 10, finePerDay: '0.25', graceDays: 2, fineCap: '10.00' }, fineLimit: '5.00' };
let settings = JSON.parse(JSON.stringify(defaultSettings));
const accounts = [{ username: 'librarian', role: 'LIBRARIAN', memberId: null, createdOn: '2026-08-01' },
  { username: 'aigerim', role: 'MEMBER', memberId: 'M-1', createdOn: '2026-08-20' }];
const rangeCalls = [];
let signedIn = true, passwordChanges = 0, who = 'librarian';
const reportCalls = [];
function handle(method, path, body) {
  calls.push(method + ' ' + path);
  const [p, q] = path.split('?');
  const json = (status, data) => ({ status, data });
  if (p === '/api/auth/me') return signedIn ? json(200, { username: who, role: who === 'aigerim' ? 'MEMBER' : 'LIBRARIAN', memberId: who === 'aigerim' ? 'M-1' : null, loginRequired: true }) : json(401, { error: 'Please sign in' });
  if (p === '/api/auth/login') {
    const okPass = body.username === 'aigerim' ? 'reading-rocks' : 'library123';
    if (body.password !== okPass) return json(401, { error: 'Wrong username or password' });
    signedIn = true; who = body.username;
    return json(200, { username: who, role: who === 'aigerim' ? 'MEMBER' : 'LIBRARIAN', memberId: who === 'aigerim' ? 'M-1' : null, token: 't' });
  }
  if (p === '/api/auth/signup') {
    const m = members.find(x => x.id === body.memberId && x.email === body.email);
    if (!m) return json(400, { error: 'Member id and e-mail do not match our records' });
    return json(201, { username: body.username, role: 'MEMBER', memberId: m.id });
  }
  if (p === '/api/auth/password') { if (body.oldPassword !== 'library123') return json(400, { error: 'The current password is wrong' }); passwordChanges++; return json(200, { changed: true, token: 't' }); }
  if (p === '/api/auth/logout') { signedIn = false; return json(204, null); }
  if (!signedIn) return json(401, { error: 'Please sign in' });
  if (who === 'aigerim' && !p.startsWith('/api/me')) return json(403, { error: 'This part of the library is for librarians' });
  if (p === '/api/me') return json(200, { member: memberView(members[0]), today, loans: loans.filter(l => l.memberId === 'M-1').map(loanView),
    holds: waitlist.filter(h => h.memberId === 'M-1').map(holdView), notices: notices.filter(n => n.memberId === 'M-1').reverse() });
  if (p === '/api/me/books') return json(200, books.map(bookView));
  if (p === '/api/me/reservations') { const l = { id: 'L-' + (++seq), bookId: body.bookId, memberId: 'M-1', state: 'RESERVED', dueDate: null, fine: '0.00', renewals: 0 }; loans.push(l); return json(201, loanView(l)); }
  if ((m0 = p.match(/^\/api\/me\/loans\/(L-\d+)\/renew$/))) { const l = loans.find(x => x.id === m0[1]); l.dueDate = '2026-09-29'; l.renewals = 1; return json(200, loanView(l)); }
  if ((m0 = p.match(/^\/api\/me\/loans\/(L-\d+)\/cancel$/))) { const l = loans.find(x => x.id === m0[1]); l.state = 'CANCELLED'; return json(200, loanView(l)); }
  if (p === '/api/me/holds') { const h = { id: 'H-' + (++seq), bookId: body.bookId, memberId: 'M-1', joinedOn: today, status: 'WAITING', readyOn: null }; waitlist.push(h); return json(201, holdView(h)); }
  if ((m0 = p.match(/^\/api\/me\/holds\/(H-\d+)$/))) { const h = waitlist.find(x => x.id === m0[1]); h.status = 'CANCELLED'; return json(200, holdView(h)); }
  if (p === '/api/holds' && method === 'GET') { const b = new URLSearchParams(q).get('bookId'); return json(200, openHolds(b).map(holdView)); }
  if (p === '/api/holds' && method === 'POST') {
    if (!holds(body.bookId)) return json(409, { error: 'The book is on the shelf' });
    const h = { id: 'H-' + (waitlist.length + 1), bookId: body.bookId, memberId: body.memberId, joinedOn: today, status: 'WAITING', readyOn: null };
    waitlist.push(h); log.push(today + ' WAITLIST hold=' + h.id + ' member=' + h.memberId + ' book=' + h.bookId); return json(201, holdView(h));
  }
  if ((m0 = p.match(/^\/api\/holds\/(H-\d+)$/))) { const h = waitlist.find(x => x.id === m0[1]); const v = holdView(h); h.status = 'CANCELLED'; return json(200, { ...v, status: 'CANCELLED' }); }
  if (p === '/api/reports') {
    const months = Number(new URLSearchParams(q).get('months') || 6);
    reportCalls.push(months);
    const list = Array.from({ length: months }, (_, i) => '2026-' + String(9 - months + 1 + i).padStart(2, '0'));
    return json(200, { from: list[0] + '-01', to: today,
      loansPerMonth: list.map((m, i) => ({ month: m, count: i === months - 1 ? loans.filter(l => l.state !== 'RESERVED').length : i })),
      finesPerMonth: list.map((m, i) => ({ month: m, amount: (i * 0.5).toFixed(2) })),
      busiestRooms: [{ roomId: 'RM-1', roomName: 'Study Room A', bookings: 2, hours: 5 }, { roomId: 'RM-2', roomName: 'Study Room B', bookings: 0, hours: 0 }],
      topReaders: members.slice(0, 2).map((m, i) => ({ memberId: m.id, name: m.name, loans: 3 - i })) });
  }
  if (p === '/api/restore') { restores.push(body); return json(200, { restored: true, books: 2, members: (body.members || []).length, loans: 0 }); }
  if (p === '/api/settings' && method === 'GET') return json(200, settings);
  if (p === '/api/settings' && method === 'PUT') {
    if (body.student.loanDays < 1) return json(400, { error: 'Loan days must be between 1 and 365' });
    settings = { ...body, fineLimit: Number(body.fineLimit).toFixed(2) }; return json(200, settings);
  }
  if (p === '/api/settings/reset') { settings = JSON.parse(JSON.stringify(defaultSettings)); return json(200, settings); }
  if (p === '/api/notices') return json(200, notices.slice().reverse());
  if (p === '/api/accounts' && method === 'GET') return json(200, accounts);
  if (p === '/api/accounts' && method === 'POST') {
    if ((body.password || '').length < 8) return json(400, { error: 'Password must be at least 8 characters' });
    const a = { username: body.username, role: 'LIBRARIAN', memberId: null, createdOn: today }; accounts.push(a); return json(201, a);
  }
  if ((m0 = p.match(/^\/api\/accounts\/(.+)$/)) && method === 'DELETE') { accounts.splice(accounts.findIndex(a => a.username === m0[1]), 1); return json(204, null); }
  if (p === '/api/health') return json(200, { status: 'ok', store: 'sqlite', today });
  if (p === '/api/stats') return json(200, { today, books: books.length, available: books.filter(b => !holds(b.id)).length, members: members.length,
     borrowed: loans.filter(l => l.state === 'BORROWED').length, reserved: loans.filter(l => l.state === 'RESERVED').length,
     overdue: loans.filter(l => l.state === 'OVERDUE').length, dueSoon: 0, finesOwed: members.reduce((a, m) => a + Number(m.fineBalance), 0).toFixed(2),
     roomBookingsToday: res.filter(r => r.date === today).length, rooms: 2 });
  if (p === '/api/stats/sections') { const m = {}; books.forEach(b => { const t = b.section.split('/')[0] || '(root)'; m[t] = m[t] || { section: t, books: 0, available: 0 }; m[t].books++; if (!holds(b.id)) m[t].available++; }); return json(200, Object.values(m)); }
  if (p === '/api/stats/popular') { const c = {}; loans.filter(l => l.state !== 'CANCELLED').forEach(l => c[l.bookId] = (c[l.bookId] || 0) + 1); return json(200, Object.entries(c).sort((a, b) => b[1] - a[1]).slice(0, 5).map(([id, n]) => ({ bookId: id, title: (books.find(b => b.id === id) || {}).title, loans: n }))); }
  if ((m0 = p.match(/^\/api\/members\/(M-\d+)\/loans$/))) return json(200, loans.filter(l => l.memberId === m0[1]).map(loanView));
  if ((m0 = p.match(/^\/api\/members\/(M-\d+)\/active$/))) { const x = members.find(y => y.id === m0[1]); x.active = body.active; return json(200, memberView(x)); }
  if (p === '/api/catalogue/authors') return json(200, { Gamma: ['Design Patterns'], Harari: ['Sapiens'] });
  if (p === '/api/books' && method === 'GET') {
    const n = new URLSearchParams(q || '').get('q');
    return json(200, books.filter(b => !n || (b.title + b.author).toLowerCase().includes(n.toLowerCase())).map(bookView));
  }
  if (p === '/api/books' && method === 'POST') { const b = { id: 'B-' + seq++, ...body }; books.push(b); return json(201, bookView(b)); }
  let m;
  if ((m = p.match(/^\/api\/books\/(B-\d+)$/))) {
    const b = books.find(x => x.id === m[1]);
    if (method === 'PUT') { Object.assign(b, { title: body.title, author: body.author, year: body.year });
      if (body.copies !== undefined) b.copies = body.copies; if (body.isbn !== undefined) b.isbn = body.isbn.replace(/[\s-]/g, '');
      if (body.description !== undefined) b.description = body.description; if (body.coverUrl !== undefined) b.coverUrl = body.coverUrl; return json(200, bookView(b)); }
    if (method === 'DELETE') { if (holds(b.id)) return json(409, { error: 'Book is on loan' }); books.splice(books.indexOf(b), 1); return json(204); }
  }
  if (p === '/api/books/import') return json(200, { imported: 1, errors: ['line 3: expected 4 fields but found 1'] });
  if (p === '/api/members' && method === 'GET') return json(200, members.map(memberView));
  if (p === '/api/members' && method === 'POST') { const x = { id: 'M-' + seq++, name: body.name, email: body.email, type: body.type, active: true, fineBalance: '0.00' }; members.push(x); return json(201, memberView(x)); }
  if ((m = p.match(/^\/api\/members\/(M-\d+)$/))) {
    const x = members.find(y => y.id === m[1]);
    if (method === 'PUT') { x.name = body.name; x.email = body.email; return json(200, memberView(x)); }
    if (method === 'DELETE') { members.splice(members.indexOf(x), 1); return json(204); }
  }
  if ((m = p.match(/^\/api\/members\/(M-\d+)\/payments$/))) { const x = members.find(y => y.id === m[1]); const paid = x.fineBalance; x.fineBalance = '0.00'; return json(200, { paid, member: memberView(x) }); }
  if (p === '/api/loans' && method === 'GET') return json(200, loans.map(loanView).reverse());
  if (p === '/api/loans' && method === 'POST') {
    if (holds(body.bookId)) return json(409, { error: 'Book ' + body.bookId + ' is already on loan or reserved' });
    const l = { id: 'L-' + seq++, bookId: body.bookId, memberId: body.memberId, state: body.reserveOnly ? 'RESERVED' : 'BORROWED',
      dueDate: body.reserveOnly ? null : '2026-09-15', fine: '0.00', renewals: 0 };
    loans.push(l); log.push(today + ' ' + l.state + ' loan=' + l.id); return json(201, loanView(l));
  }
  if ((m = p.match(/^\/api\/loans\/(L-\d+)\/(\w+)$/))) {
    const l = loans.find(x => x.id === m[1]);
    if (m[2] === 'pickup') { l.state = 'BORROWED'; l.dueDate = '2026-09-15'; }
    if (m[2] === 'renew') { if (l.renewals) return json(409, { error: 'Loan ' + l.id + ' was already renewed 1 time(s)' }); l.renewals = 1; l.dueDate = '2026-09-29'; }
    if (m[2] === 'return') { l.state = 'RETURNED'; l.fine = '3.00'; members.find(x => x.id === l.memberId).fineBalance = '3.00'; }
    if (m[2] === 'cancel') l.state = 'CANCELLED';
    log.push(today + ' ' + m[2].toUpperCase() + ' loan=' + l.id);
    return json(200, loanView(l));
  }
  if (p === '/api/loans/overdue-scan') return json(200, []);
  if (p === '/api/rooms') return json(200, [{ id: 'RM-1', name: 'Study Room A', capacity: 4, staffOnly: false }, { id: 'RM-3', name: 'Faculty Seminar Room', capacity: 20, staffOnly: true }]);
  if (p === '/api/reservations' && method === 'GET' && new URLSearchParams(q).get('from')) {
    const sp = new URLSearchParams(q); rangeCalls.push(sp.get('from') + '..' + sp.get('to'));
    return json(200, res.filter(r => r.date >= sp.get('from') && r.date <= sp.get('to')));
  }
  if (p === '/api/reservations' && method === 'GET') { const d = new URLSearchParams(q || '').get('date'); return json(200, res.filter(r => r.date === d)); }
  if (p === '/api/reservations' && method === 'POST') {
    if (body.roomId === 'RM-3') return json(403, { error: 'Room Faculty Seminar Room is for staff only' });
    const r = { id: 'R-' + seq++, roomId: body.roomId, roomName: 'Study Room A', memberId: body.memberId, date: body.date, startHour: body.from, endHour: body.to, purpose: body.purpose };
    res.push(r); undo.push(['reserve', r]); return json(201, r);
  }
  if ((m = p.match(/^\/api\/reservations\/(R-\d+)$/))) { const i = res.findIndex(r => r.id === m[1]); undo.push(['cancel', res[i]]); res.splice(i, 1); return json(204); }
  if (p === '/api/undo' && method === 'POST') {
    const last = undo.pop(); if (!last) return json(200, { undone: '' });
    if (last[0] === 'cancel') res.push(last[1]); else res.splice(res.indexOf(last[1]), 1);
    return json(200, { undone: last[0] + ' ' + last[1].id });
  }
  if (p === '/api/activity') return json(200, log);
  if (p === '/api/catalogue/tree') return { status: 200, text: '[Catalogue] (2 books)\n' };
  if (p === '/api/clock/advance') { today = '2026-09-08'; return json(200, { today }); }
  return json(404, { error: 'No route ' + method + ' ' + p });
}
function fakeFetch(path, opts = {}) {
  const method = opts.method || 'GET';
  const body = opts.body ? (opts.headers['Content-Type'] === 'application/json' ? JSON.parse(opts.body) : opts.body) : undefined;
  const r = handle(method, path, body);
  return Promise.resolve({
    ok: r.status < 400, status: r.status, statusText: String(r.status),
    headers: { get: () => (r.text !== undefined ? 'text/plain' : 'application/json') },
    json: async () => r.data, text: async () => r.text,
  });
}


const dom = new JSDOM(html, { runScripts: 'outside-only', url: 'http://localhost:7070/' });
const w = dom.window;
w.fetch = fakeFetch;
w.matchMedia = () => ({ matches: false });
const errors = [];
w.addEventListener('error', e => errors.push(e.message));
w.eval(appJs);
const $ = s => w.document.querySelector(s);
const $$ = s => [...w.document.querySelectorAll(s)];
const tick = () => new Promise(r => setTimeout(r, 40));
const lastToast = () => { const t = $$('.toast'); return t.length ? t[t.length - 1].textContent + (t[t.length - 1].classList.contains('error') ? ' [ERROR]' : '') : ''; };
const click = el => el.dispatchEvent(new w.MouseEvent('click', { bubbles: true }));
const submitModal = () => $('#modal-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true }));
const setField = (name, v) => { const el = $(`#modal-body [name="${name}"]`); if (el.type === 'checkbox') el.checked = v; else el.value = v; };
const results = [];
const check = (name, cond) => results.push((cond ? 'PASS ' : 'FAIL ') + name);

(async () => {
  await tick(); await tick();
  check('dashboard KPIs', $$('.kpi').length === 6 && $('#kpis').textContent.includes('Books in catalogue'));
  check('icons painted', $('#nav [data-icon="grid"] svg') !== null);
  check('store label', $('#store').textContent === 'sqlite database');
  check('empty attention', $('#attention').textContent.includes('Nothing overdue'));

  // navigation
  click($('#nav [data-view="books"]'));
  check('nav to catalogue', $('#view-books').classList.contains('active') && $('#page-title').textContent === 'Catalogue');
  check('book cards', $$('.book').length === 2 && $('#book-grid').textContent.includes('Available'));
  check('section filter options', $('#book-section').options.length === 3);

  // add book via modal
  click($('#open-add-book'));
  check('modal open', !$('#modal').hidden && $('#modal-title').textContent === 'Add a book');
  submitModal(); await tick();
  check('required validation', !$('#modal-error').hidden && $('#modal-error').textContent.includes('Section'));
  setField('section', 'Art/Painting'); setField('title', 'Ways of Seeing'); setField('author', 'John Berger'); setField('year', '1972');
  submitModal(); await tick(); await tick();
  check('book added: ' + lastToast(), $('#modal').hidden && lastToast().includes('Added Ways of Seeing') && $$('.book').length === 3);
  // edit
  click($('[data-edit-book="B-1000"]'));
  check('edit prefilled', $('#modal-body [name="title"]').value === 'Ways of Seeing' && $('#modal-body [name="section"]').disabled);
  setField('year', '1973'); submitModal(); await tick(); await tick();
  check('book updated', lastToast().includes('Updated') && $('#book-grid').textContent.includes('1973'));
  // filter + search
  $('#book-search').value = 'harari'; $('#book-search').dispatchEvent(new w.Event('input')); 
  check('search', $$('.book').length === 1);
  $('#book-search').value = ''; $('#book-search').dispatchEvent(new w.Event('input'));
  $('#book-section').value = 'Art'; $('#book-section').dispatchEvent(new w.Event('change'));
  check('section filter', $$('.book').length === 1);
  $('#book-section').value = ''; $('#book-section').dispatchEvent(new w.Event('change'));
  // delete via confirm
  click($('[data-delete-book="B-1000"]'));
  check('confirm modal', $('#modal-title').textContent === 'Delete book?' && $('#modal-submit').classList.contains('danger'));
  submitModal(); await tick(); await tick();
  check('book deleted', lastToast().includes('Deleted Ways of Seeing') && $$('.book').length === 2);
  // import
  click($('#open-import')); setField('body', 's,t,a,y\nArt,SPQR,Beard,2015\nbad'); submitModal(); await tick(); await tick();
  check('import: ' + lastToast(), lastToast().includes('Imported 1'));

  // members
  click($('#nav [data-view="members"]'));
  click($('#open-add-member')); setField('name', 'Nur Ali'); setField('email', 'nur@campus.edu'); setField('type', 'STAFF');
  submitModal(); await tick(); await tick();
  check('member registered: ' + lastToast(), lastToast().includes('Registered Nur Ali') && $('#member-rows').textContent.includes('Nur Ali'));
  click($$('#member-type button')[2]);
  check('type filter staff', $('#member-rows').textContent.includes('Nur Ali') && !$('#member-rows').textContent.includes('Aigerim'));
  click($$('#member-type button')[0]);
  const nid = members[1].id;
  click($(`[data-edit-member="${nid}"]`)); setField('name', 'Nur Alieva'); submitModal(); await tick(); await tick();
  check('member updated', lastToast().includes('Updated Nur Alieva'));

  // lend from book card
  click($('#nav [data-view="books"]'));
  click($('[data-borrow="B-1"]'));
  check('loan modal preselects book', $('#modal-body [name="bookId"]').value === 'B-1');
  setField('memberId', 'M-1'); submitModal(); await tick(); await tick();
  check('loan created: ' + lastToast(), lastToast().includes('lent to Aigerim'));
  check('card shows on loan', $('#book-grid').textContent.includes('On loan'));
  const lid = loans[0].id;
  click($('#nav [data-view="loans"]'));
  check('loan chips with counts', $('#loan-state').textContent.includes('Borrowed 1'));
  click($(`[data-loan="${lid}"][data-action="renew"]`)); await tick(); await tick();
  check('renew: ' + lastToast(), lastToast().includes('now due 2026-09-29'));
  click($(`[data-loan="${lid}"][data-action="renew"]`)); await tick(); await tick();
  check('renew refused', lastToast().includes('already renewed') && lastToast().includes('[ERROR]'));
  click($(`[data-loan="${lid}"][data-action="return"]`)); await tick(); await tick();
  check('return with fine: ' + lastToast(), lastToast().includes('fine of 3.00'));
  click($$('#loan-state button')[4]);
  check('filter returned', $('#loan-rows').textContent.includes('Returned'));
  check('KPI fines', $('#kpis').textContent.includes('3.00'));
  // pay
  click($('#nav [data-view="members"]'));
  click($('[data-pay="M-1"]'));
  check('pay modal', $('#modal-title').textContent === 'Pay fine' && $('#modal-body [name="amount"]').value === '3.00');
  submitModal(); await tick(); await tick();
  check('paid: ' + lastToast(), lastToast().includes('Payment of 3.00'));

  // rooms
  click($('#nav [data-view="rooms"]'));
  check('schedule rows', $$('.sched-row').length === 2 && $('#schedule').textContent.includes('staff only'));
  click($('#open-book-room')); setField('memberId', 'M-1'); setField('roomId', 'RM-3'); submitModal(); await tick(); await tick();
  check('proxy refusal shown in modal', !$('#modal').hidden && $('#modal-error').textContent.includes('staff only'));
  setField('roomId', 'RM-1'); setField('purpose', 'exam prep'); submitModal(); await tick(); await tick();
  check('room booked: ' + lastToast(), lastToast().includes('Booked Study Room A') && $$('.slot').length === 1);
  check('dashboard today rooms', $('#today-rooms').textContent.includes('exam prep'));
  click($('.slot')); submitModal(); await tick(); await tick();
  check('booking cancelled', $$('.slot').length === 0);
  click($('#undo')); await tick(); await tick();
  check('undo: ' + lastToast(), lastToast().includes('Undone') && $$('.slot').length === 1);
  click($('#day-next')); await tick(); await tick();
  check('next day empty', $('#room-date').value === '2026-09-02' && $$('.slot').length === 0);

  // clock, theme, activity, global search
  click($('[data-advance="7"]')); await tick(); await tick();
  check('clock', $('#today').textContent === '2026-09-08');
  click($('#theme-toggle'));
  check('dark mode', w.document.documentElement.dataset.theme === 'dark');
  check('activity timeline', $$('#activity li').length >= 3 && $('#authors').textContent.includes('Gamma'));
  $('#global-search').value = 'sapiens'; $('#global-search').dispatchEvent(new w.Event('input'));
  check('global search', $('#view-books').classList.contains('active') && $$('.book').length === 1);
  check('escape closes modal', (() => { click($('#open-add-book')); w.document.dispatchEvent(new w.KeyboardEvent('keydown', { key: 'Escape' })); return $('#modal').hidden; })());
  // sort menu
  click($('#nav [data-view="books"]'));
  $('#global-search').value = ''; $('#book-search').value = ''; $('#book-search').dispatchEvent(new w.Event('input'));
  $('#book-sort').value = 'title'; $('#book-sort').dispatchEvent(new w.Event('change'));
  check('sort by title', $$('.book-title')[0].textContent <= $$('.book-title')[1].textContent);
  $('#book-sort').value = 'year-desc'; $('#book-sort').dispatchEvent(new w.Event('change'));
  check('sort newest first', $$('.book-title')[0].textContent === 'Sapiens');
  $('#book-sort').value = ''; $('#book-sort').dispatchEvent(new w.Event('change'));
  // result count and clear filters
  check('count without filters', /^\d+ books$/.test($('#book-count').textContent) && $('#clear-book-filters').hidden);
  $('#book-search').value = 'sapiens'; $('#book-search').dispatchEvent(new w.Event('input'));
  check('count with filter', $('#book-count').textContent.startsWith('Showing 1 of') && !$('#clear-book-filters').hidden);
  click($('#clear-book-filters'));
  check('clear filters', $('#book-search').value === '' && $('#clear-book-filters').hidden && $$('.book').length === books.length);
  // pagination: add books until there are more than 12
  for (let i = 0; i < 14; i++) books.push({ id: 'B-9' + i, title: 'Extra ' + i, author: 'A', year: 2000 + i, section: 'Extra' });
  click($('#undo')); await tick(); await tick();
  check('pager appears', $$('#book-pager button').length > 2 && $$('.book').length === 12);
  w.HTMLElement.prototype.scrollIntoView = () => {};
  click($('#book-pager button[data-page="2"]'));
  check('page 2', $$('.book').length === books.length - 12 && $('#book-pager .on').textContent === '2');
  $('#book-search').value = 'extra 1'; $('#book-search').dispatchEvent(new w.Event('input'));
  check('filter resets page', $('#book-pager').innerHTML === '' && $$('.book').length >= 1);
  click($('#clear-book-filters'));
  books.splice(books.findIndex(b => b.id === 'B-90'), 14);
  click($('#undo')); await tick(); await tick();
  // remembered filters
  click($('#nav [data-view="members"]'));
  click($$('#member-type button')[1]);
  const saved = JSON.parse(w.localStorage.getItem('campus-library-prefs'));
  check('prefs saved', saved.view === 'members' && saved.memberType === 'STUDENT');
  click($$('#member-type button')[0]);
  // member details with loan history
  click($('#nav [data-view="members"]'));
  click($('[data-details="M-1"]')); await tick(); await tick();
  check('member details open', !$('#modal').hidden && $('#modal-title').textContent.startsWith('Aigerim') && $('#modal-submit').hidden);
  check('history listed', $('#modal-body').textContent.includes('Loan history (') && $('#modal-body').textContent.includes('Design Patterns'));
  check('close label', $('#modal-form [data-close].btn').textContent === 'Close');
  click($('#modal-form [data-close].btn'));
  check('details closed', $('#modal').hidden);
  click($('#open-add-member'));
  check('form modal restores submit', !$('#modal-submit').hidden && $('#modal-form [data-close].btn').textContent === 'Cancel');
  click($('#modal-form [data-close].btn'));
  // activate / deactivate
  click($('[data-toggle-active="M-1"]')); await tick(); await tick();
  check('deactivated: ' + lastToast(), lastToast().includes('deactivated') && $('#member-rows').textContent.includes('Inactive'));
  click($('[data-toggle-active="M-1"]')); await tick(); await tick();
  check('reactivated', lastToast().includes('can borrow again') && !$('#member-rows').textContent.includes('Inactive'));
  // export links
  check('export links', $('#export-books').getAttribute('href') === '/api/export/books.csv' && $('#export-loans').hasAttribute('download') && $('#export-books svg') !== null);
  // section chart
  click($('#nav [data-view="dashboard"]'));
  check('section chart', $$('#section-chart .bar-row').length >= 2 && /\d+\/\d+/.test($('#section-chart .bar-value').textContent));
  // most borrowed
  check('popular list', $$('#popular li').length >= 1 && $('#popular').textContent.includes('loan'));
  // keyboard shortcuts
  const key = (k) => w.document.body.dispatchEvent(new w.KeyboardEvent('keydown', { key: k, bubbles: true }));
  key('2'); check('shortcut 2 = catalogue', $('#view-books').classList.contains('active'));
  key('?'); check('shortcut help', !$('#modal').hidden && $('#modal-title').textContent === 'Keyboard shortcuts' && $$('#modal-body kbd').length === 12);
  w.document.dispatchEvent(new w.KeyboardEvent('keydown', { key: 'Escape' }));
  key('b'); check('shortcut b = add book', $('#modal-title').textContent === 'Add a book');
  w.document.dispatchEvent(new w.KeyboardEvent('keydown', { key: 'Escape' }));
  key('1'); check('shortcut 1 = dashboard', $('#view-dashboard').classList.contains('active'));
  // loading bar hides when idle
  check('loading bar idle', $('#loading').hidden);
  // undo inside the toast
  click($('#nav [data-view="rooms"]'));
  click($('#day-today')); await tick(); await tick();
  click($('#open-book-room')); setField('memberId', 'M-1'); setField('roomId', 'RM-1'); setField('from', '15'); setField('to', '16');
  submitModal(); await tick(); await tick(); await tick();
  const before = $$('.slot').length;
  click($$('.slot')[before - 1]); submitModal(); await tick(); await tick();
  const undoBtn = $$('.toast-action').pop();
  check('toast has Undo', !!undoBtn && $$('.slot').length === before - 1);
  click(undoBtn); await tick(); await tick();
  check('toast Undo restores', $$('.slot').length === before && lastToast().includes('Undone'));
  // return receipt
  click($('#nav [data-view="loans"]'));
  click($$('#loan-state button')[0]);
  const lf2 = $('#open-new-loan'); click(lf2); setField('memberId', 'M-1'); setField('bookId', 'B-2'); submitModal(); await tick(); await tick();
  const newLoan = loans[loans.length - 1].id;
  click($(`[data-loan="${newLoan}"][data-action="return"]`)); await tick(); await tick(); await tick();
  const rbtn = $$('.toast-action').pop();
  check('receipt offered', rbtn && rbtn.textContent === 'Receipt');
  let printed = false; w.print = () => { printed = true; };
  click(rbtn);
  check('receipt shown', $('#modal-title').textContent === 'Return receipt' && $('#modal-body').textContent.includes(newLoan) && $('#modal-submit').textContent === 'Print');
  submitModal(); await tick(); await tick();
  check('receipt printed', printed && $('#modal').hidden);
  // loan search
  $('#loan-search').value = 'sapiens'; $('#loan-search').dispatchEvent(new w.Event('input'));
  check('loan search', $$('#loan-rows tr').length >= 1 && !$('#loan-rows').textContent.includes('Design Patterns'));
  $('#loan-search').value = ''; $('#loan-search').dispatchEvent(new w.Event('input'));
  // accessibility
  click($('#nav [data-view="members"]'));
  check('aria-current on nav', $('#nav [data-view="members"]').getAttribute('aria-current') === 'page' && !$('#nav [data-view="books"]').hasAttribute('aria-current'));
  const opener = $('#open-add-member'); opener.focus(); click(opener);
  w.document.dispatchEvent(new w.KeyboardEvent('keydown', { key: 'Escape' }));
  check('focus returns to opener', w.document.activeElement === opener);
  // overdue rows highlighted
  loans.push({ id: 'L-777', bookId: 'B-1', memberId: 'M-1', state: 'OVERDUE', dueDate: '2026-08-20', fine: '0.00', renewals: 0 });
  click($('#undo')); await tick(); await tick();
  click($('#nav [data-view="loans"]')); click($$('#loan-state button')[0]);
  check('overdue row tinted', $$('#loan-rows tr.row-late').length >= 1);
  loans.pop(); click($('#undo')); await tick(); await tick();

  // waitlist
  click($('#nav [data-view="books"]'));
  const lend = $('#book-grid [data-borrow="B-1"]');
  check('available book has no waitlist button', lend && !$('#book-grid [data-waitlist="B-1"]'));
  loans.push({ id: 'L-900', bookId: 'B-1', memberId: 'M-1', state: 'BORROWED', dueDate: '2026-09-15', fine: '0.00', renewals: 0 });
  click($('#undo')); await tick(); await tick();
  const wl = $('#book-grid [data-waitlist="B-1"]');
  check('on-loan book offers waitlist', !!wl);
  click(wl); await tick(); await tick();
  check('empty waitlist dialog', !$('#modal').hidden && $('#modal-title').textContent.includes('Waitlist') && $('#modal-body').textContent.includes('Nobody is waiting'));
  setField('memberId', 'M-1'); submitModal(); await tick(); await tick();
  check('joined waitlist toast', lastToast().includes('number 1 on the waitlist'));
  check('waitlist count on card', $('#book-grid [data-waitlist="B-1"] .count') && $('#book-grid [data-waitlist="B-1"] .count').textContent === '1');
  click($('#book-grid [data-waitlist="B-1"]')); await tick(); await tick();
  check('queue listed', $$('#modal-body .waitlist li').length === 1 && $('#modal-body .waitlist').textContent.includes('Aigerim'));
  click($('#modal-body [data-leave-hold]')); await tick(); await tick(); await tick();
  check('left waitlist', lastToast().includes('left the waitlist') && $$('#modal-body .waitlist li').length === 0);
  $('#modal-form [data-close].btn').click();
  loans.pop(); click($('#undo')); await tick(); await tick();

  // description and cover
  click($('#nav [data-view="books"]'));
  click($('#book-grid [data-edit-book="B-2"]'));
  check('book form has description and cover', !!$('#modal-body [name="description"]') && $('#modal-body [name="coverUrl"]').type === 'url');
  setField('description', 'A short history of our species.'); setField('coverUrl', 'https://example.org/sapiens.jpg');
  submitModal(); await tick(); await tick();
  check('description sent and shown', $('#book-grid').textContent.includes('A short history of our species.'));
  check('cover image used', $('#book-grid .cover.has-image img.cover-img') && $('#book-grid .cover-img').getAttribute('src') === 'https://example.org/sapiens.jpg');
  click($('#book-grid [data-book-details="B-2"]'));
  check('book details dialog', !$('#modal').hidden && $('#modal-title').textContent === 'Sapiens' && $('#modal-body .details-desc').textContent.includes('short history'));
  $('#modal-form [data-close].btn').click();

  // members table: sort and pages
  for (let i = 0; i < 12; i++) members.push({ id: 'M-5' + String(i).padStart(2, '0'), name: 'Reader ' + String.fromCharCode(76 - i), email: 'r' + i + '@campus.edu', type: i % 2 ? 'STAFF' : 'STUDENT', active: true, fineBalance: (i / 2).toFixed(2) });
  click($('#undo')); await tick(); await tick();
  click($('#nav [data-view="members"]'));
  check('members paged at 10', $$('#member-rows tr').length === 10 && $$('#member-pager button[data-page]').length === 4);
  click($('#member-head [data-sort="fines"]'));
  const finesShown = () => $$('#member-rows tr').map(r => Number((r.textContent.match(/(\d+\.\d\d) owed/) || [0, 0])[1]));
  check('sort by fines ascending', $('#member-head [data-sort="fines"]').dataset.dir === 'asc' && finesShown().every((v, i, a) => !i || a[i - 1] <= v));
  click($('#member-head [data-sort="fines"]'));
  check('sort by fines descending', $('#member-rows').textContent.indexOf('5.50 owed') < $('#member-rows').textContent.indexOf('5.00 owed')
    && $('#member-head th:nth-child(4)').getAttribute('aria-sort') === 'descending');
  click($('#member-pager [data-page="2"]'));
  check('second page of members', $$('#member-rows tr').length === members.length - 10 && $('#member-rows').textContent.includes('No fines'));
  click($('#member-head [data-sort="fines"]'));
  check('third click restores default order', !$('#member-head .th-sort.on') && $('#member-rows tr td').textContent.includes(members[0].name));
  check('sort remembered', JSON.parse(w.localStorage.getItem(Object.keys(w.localStorage).find(k => k.includes('pref')) || 'x') || '{}').sorts !== undefined);
  for (let i = members.length - 1; i >= 0; i--) if (members[i].id.startsWith('M-5')) members.splice(i, 1);
  click($('#undo')); await tick(); await tick();
  check('pager gone with few members', $('#member-pager').innerHTML === '');

  // loans table: sort and pages
  for (let i = 0; i < 11; i++) loans.push({ id: 'L-6' + String(i).padStart(2, '0'), bookId: i % 2 ? 'B-1' : 'B-2', memberId: 'M-1', state: 'RETURNED',
    dueDate: '2026-08-' + String(10 + i), fine: (i % 3).toFixed(2), renewals: 0 });
  click($('#undo')); await tick(); await tick();
  click($('#nav [data-view="loans"]')); click($$('#loan-state button')[0]);
  check('loans paged at 10', $$('#loan-rows tr').length === 10 && !!$('#loan-pager [data-page="2"]'));
  click($('#loan-head [data-sort="due"]'));
  const dues = () => $$('#loan-rows tr').map(r => (r.textContent.match(/2026-\d\d-\d\d/) || ['9999'])[0]);
  check('loans sorted by due date', dues()[0] === '2026-08-10' && dues().every((v, i, a) => !i || a[i - 1] <= v));
  click($('#loan-head [data-sort="due"]'));
  check('loans sorted by due date, latest first', dues().every((v, i, a) => !i || a[i - 1] >= v) && $('#loan-head th:nth-child(4)').getAttribute('aria-sort') === 'descending');
  click($('#loan-pager [data-page="2"]'));
  check('second page of loans', $$('#loan-rows tr').length === loans.length - 10);
  $('#loan-search').value = 'L-605'; $('#loan-search').dispatchEvent(new w.Event('input'));
  check('search goes back to page 1', $$('#loan-rows tr').length === 1 && $('#loan-pager').innerHTML === '');
  $('#loan-search').value = ''; $('#loan-search').dispatchEvent(new w.Event('input'));
  click($('#loan-head [data-sort="due"]'));
  for (let i = loans.length - 1; i >= 0; i--) if (loans[i].id.startsWith('L-6')) loans.splice(i, 1);
  click($('#undo')); await tick(); await tick();

  // reports
  click($('#nav [data-view="reports"]')); await tick(); await tick();
  check('reports page', $('#view-reports').classList.contains('active') && $('#page-title').textContent === 'Reports' && reportCalls[reportCalls.length - 1] === 6);
  check('six month columns', $$('#report-loans .column').length === 6 && $$('#report-fines .column').length === 6);
  check('report kpis', $$('#report-kpis .kpi').length === 4 && $('#report-kpis').textContent.includes('Fines charged'));
  check('busiest rooms bars', $$('#report-rooms .bar-row').length === 2 && $('#report-rooms').textContent.includes('5 h'));
  check('top readers', $$('#report-readers li').length === 2 && $('#report-readers').textContent.includes('3 books'));
  click($('#report-months [data-months="3"]')); await tick(); await tick();
  check('period switch', reportCalls[reportCalls.length - 1] === 3 && $$('#report-loans .column').length === 3 && $('#report-months [data-months="3"]').classList.contains('on'));
  check('period label', $('#report-period').textContent.startsWith('2026-07-01'));

  // notices
  click($('#nav [data-view="notices"]')); await tick(); await tick();
  check('empty notices page', $('#notice-list').textContent.includes('No notices sent yet'));
  notices.push({ number: 1, date: '2026-09-01', channel: 'email', memberId: 'M-1', memberName: 'Aigerim', subject: 'Overdue: Design Patterns', body: 'Please return it.' },
    { number: 2, date: '2026-09-01', channel: 'sms', memberId: 'M-1', memberName: 'Aigerim', subject: 'Overdue: Design Patterns', body: 'Please return it.' },
    { number: 3, date: '2026-09-02', channel: 'email', memberId: 'M-1001', memberName: 'Nur Alieva', subject: 'Your book is ready', body: 'Collect it at the desk.' });
  click($('#undo')); await tick(); await tick();
  check('notices listed newest first', $$('#notice-list li').length === 3 && $('#notice-list li').textContent.includes('Your book is ready'));
  click($('#notice-channel [data-channel="sms"]'));
  check('notices by channel', $$('#notice-list li').length === 1 && $('#notice-count').textContent === '1 notice');
  click($('#notice-channel [data-channel=""]'));
  $('#notice-search').value = 'nur'; $('#notice-search').dispatchEvent(new w.Event('input'));
  check('notices search', $$('#notice-list li').length === 1 && $('#notice-list').textContent.includes('Nur Alieva'));
  $('#notice-search').value = ''; $('#notice-search').dispatchEvent(new w.Event('input'));

  // settings
  click($('#nav [data-view="settings"]')); await tick(); await tick();
  check('settings form filled', $('#set-student-loanDays').value === '14' && $('#set-staff-maxLoans').value === '10' && $('#set-fineLimit').value === '5.00');
  $('#set-student-loanDays').value = '0';
  $('#settings-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick();
  check('settings error shown', !$('#settings-error').hidden && $('#settings-error').textContent.includes('between 1 and 365'));
  $('#set-student-loanDays').value = '21';
  $('#settings-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick();
  check('settings saved', settings.student.loanDays === 21 && lastToast().includes('rules saved') && $('#settings-error').hidden);
  click($('#settings-reset')); submitModal(); await tick(); await tick();
  check('settings reset', $('#set-student-loanDays').value === '14' && settings.student.loanDays === 14);

  // activity filters
  click($('#nav [data-view="activity"]'));
  log.push('2026-09-01 BORROWED loan=L-1 member=M-1 book=B-1', '2026-09-02 RETURNED loan=L-1 member=M-1 book=B-1', '2026-09-02 BORROWED loan=L-2 member=M-1001 book=B-2');
  click($('#undo')); await tick(); await tick();
  $('#activity-type').value = 'BORROWED'; $('#activity-type').dispatchEvent(new w.Event('change'));
  check('activity by type', $$('#activity li').every(li => li.textContent.includes('borrowed')) && $('#activity-count').textContent.includes(' of '));
  $('#activity-search').value = 'M-1001'; $('#activity-search').dispatchEvent(new w.Event('input'));
  check('activity search', $$('#activity li').length === 1);
  check('activity csv link follows filters', $('#export-activity').getAttribute('href') === '/api/export/activity.csv?type=BORROWED&q=m-1001');
  $('#activity-type').value = ''; $('#activity-type').dispatchEvent(new w.Event('change'));
  $('#activity-search').value = ''; $('#activity-search').dispatchEvent(new w.Event('input'));
  check('activity filters cleared', $('#export-activity').getAttribute('href') === '/api/export/activity.csv' && $('#activity-count').textContent === 'Every loan event');

  // backup and restore
  check('backup download link', $('#download-backup').getAttribute('href') === '/api/backup' && $('#download-backup').hasAttribute('download'));
  const fakeFile = (text) => ({ text: async () => text });
  const restoresBefore = restores.length;
  const pick = (text) => { Object.defineProperty($('#restore-file'), 'files', { value: [fakeFile(text)], configurable: true });
    $('#restore-file').dispatchEvent(new w.Event('change')); };
  pick('not json'); await tick();
  check('restore refuses non-JSON', lastToast().includes('not JSON') && restores.length === restoresBefore);
  pick('{"app":"campus-library","format":1,"takenOn":"2026-09-01","members":[{"id":"M-1"}],"loans":[]}'); await tick();
  check('restore asks first', !$('#modal').hidden && $('#modal-body').textContent.includes('1 members'));
  submitModal(); await tick(); await tick();
  check('restore sent', restores.length === restoresBefore + 1 && lastToast().includes('Backup restored'));

  // staff accounts
  click($('#nav [data-view="accounts"]')); await tick(); await tick();
  check('accounts page lists logins', $$('#account-rows tr').length === 2 && $('#account-rows').textContent.includes('Member') && $('#account-rows').textContent.includes('you'));
  click($('#open-add-librarian'));
  setField('username', 'dana'); setField('password', 'short'); submitModal(); await tick();
  check('librarian password rule shown', $('#modal-error').textContent.includes('8 characters'));
  setField('password', 'desk-shift-2'); submitModal(); await tick(); await tick();
  check('librarian added', lastToast().includes('dana created') && $$('#account-rows tr').length === 3);
  click($('#account-rows [data-remove-account="dana"]')); submitModal(); await tick(); await tick();
  check('account removed', lastToast().includes('Removed dana') && $$('#account-rows tr').length === 2);

  // ISBN and copies
  click($('#nav [data-view="books"]'));
  click($('#book-grid [data-edit-book="B-1"]'));
  check('book form has isbn and copies', !!$('#modal-body [name="isbn"]') && $('#modal-body [name="copies"]').value === '1');
  setField('isbn', '978-0-201-63361-0'); setField('copies', '3'); submitModal(); await tick(); await tick();
  check('copies shown on the card', $('#book-grid').textContent.includes('Available · 3/3'));
  $('#book-search').value = '63361'; $('#book-search').dispatchEvent(new w.Event('input'));
  check('search by isbn', $$('.book').length === 1 && $('.book').textContent.includes('Design Patterns'));
  $('#book-search').value = ''; $('#book-search').dispatchEvent(new w.Event('input'));
  click($('#book-grid [data-book-details="B-1"]'));
  check('details show copies and isbn', $('#modal-body').textContent.includes('3 of 3 on the shelf') && $('#modal-body').textContent.includes('9780201633610'));
  $('#modal-form [data-close].btn').click();

  // week calendar
  const isoPlus = (iso, n) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
  const monday = (() => { const d = new Date(today + 'T00:00:00Z'); return isoPlus(today, -((d.getUTCDay() + 6) % 7)); })();
  click($('#nav [data-view="rooms"]'));
  res.push({ id: 'R-801', roomId: 'RM-1', roomName: 'Study Room A', memberId: 'M-1', date: isoPlus(monday, 2), startHour: 9, endHour: 11, purpose: 'group work' });
  click($('#day-today')); await tick(); await tick();
  click($('#room-mode [data-mode="week"]')); await tick(); await tick();
  check('week view asks for Monday to Sunday', rangeCalls[rangeCalls.length - 1] === monday + '..' + isoPlus(monday, 6));
  check('week has seven days', $$('#schedule .week-day').length === 7 && $('#schedule .week-day.today') !== null);
  check('booking in its day', $$('#schedule .week-day')[2].textContent.includes('Study Room A') && $$('#schedule .week-day')[2].textContent.includes('09–11'));
  click($('#day-next')); await tick(); await tick(); await tick();
  check('next week', rangeCalls[rangeCalls.length - 1] === isoPlus(monday, 7) + '..' + isoPlus(monday, 13));
  click($('#day-prev')); await tick(); await tick(); await tick();
  click($$('#schedule [data-week-day]')[2]); await tick(); await tick();
  check('click a day opens it', $('#room-date').value === isoPlus(monday, 2) && $('#room-mode [data-mode="day"]').classList.contains('on'));
  res.pop(); click($('#day-today')); await tick(); await tick();

  // sign-in
  check('signed-in name shown', $('#user-name').textContent === 'librarian' && $('#login-screen').hidden);
  click($('#logout')); await tick();
  check('sign out shows login', !$('#login-screen').hidden);
  $('#login-pass').value = 'nope';
  $('#login-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick();
  check('wrong password message', !$('#login-error').hidden && $('#login-error').textContent.includes('Wrong'));
  $('#login-pass').value = 'library123';
  $('#login-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick(); await tick();
  // sign-up and password change
  click($('#logout')); await tick();
  click($('#show-signup'));
  check('sign-up form shown', !$('#signup-form').hidden && $('#login-form').hidden);
  $('#signup-member').value = 'M-1'; $('#signup-user').value = 'aigerim'; $('#signup-email').value = 'wrong@x.edu'; $('#signup-pass').value = 'short';
  $('#signup-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick();
  check('sign-up checks password length', $('#signup-error').textContent.includes('8 characters'));
  $('#signup-pass').value = 'reading-rocks';
  $('#signup-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick();
  check('sign-up shows server error', $('#signup-error').textContent.includes('do not match'));
  $('#signup-email').value = 'a@campus.edu';
  $('#signup-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick();
  check('sign-up done, back to sign-in', !$('#login-form').hidden && $('#login-user').value === 'aigerim' && !$('#login-ok').hidden);
  $('#login-user').value = 'librarian'; $('#login-pass').value = 'library123';
  $('#login-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick(); await tick();
  click($('#change-password'));
  setField('oldPassword', 'library123'); setField('newPassword', 'brand-new-pass'); setField('confirm', 'different-pass');
  submitModal(); await tick();
  check('password confirm must match', !$('#modal').hidden && $('#modal-error').textContent.includes('different'));
  setField('confirm', 'brand-new-pass'); submitModal(); await tick(); await tick();
  check('password changed', $('#modal').hidden && passwordChanges === 1 && lastToast().includes('Password changed'));
  // member portal
  click($('#logout')); await tick();
  loans.push({ id: 'L-950', bookId: 'B-1', memberId: 'M-1', state: 'BORROWED', dueDate: '2026-09-15', fine: '0.00', renewals: 0 });
  $('#login-user').value = 'aigerim'; $('#login-pass').value = 'reading-rocks';
  $('#login-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick(); await tick(); await tick();
  check('member sees the portal, not the desk', !$('#portal').hidden && $('.app').hidden && $('#portal-hello').textContent.includes('M-1'));
  check('portal messages show e-mails only', $$('#portal-notices li').length === 1 && $('#portal-notices').textContent.includes('Overdue'));
  check('portal kpis', $$('#portal-kpis .kpi').length === 4 && $('#portal-kpis').textContent.includes('Books with me'));
  check('portal shows own loan', $('#portal-loans').textContent.includes('Design Patterns') && !!$('#portal [data-my-renew="L-950"]'));
  click($('#portal [data-my-renew="L-950"]')); await tick(); await tick(); await tick();
  check('member renews', lastToast().includes('Renewed, now due 2026-09-29'));
  check('book on loan offers waitlist or shows with you', $('#portal-books').textContent.includes('With you'));
  $('#portal-search').value = 'sapiens'; $('#portal-search').dispatchEvent(new w.Event('input'));
  check('portal search', $$('#portal-books li').length === 1 && !!$('#portal [data-my-reserve="B-2"]'));
  click($('#portal [data-my-reserve="B-2"]')); await tick(); await tick(); await tick();
  check('member reserves', lastToast().includes('reserved for you') && !!$('#portal [data-my-cancel]'));
  click($('#portal [data-my-cancel]')); await tick(); await tick(); await tick();
  check('member cancels reservation', lastToast().includes('Reservation cancelled'));
  check('no librarian calls from the portal', !calls.slice(-12).some(c => / \/api\/(books|stats|members)/.test(c)));
  $('#portal-search').value = ''; $('#portal-search').dispatchEvent(new w.Event('input'));
  loans.splice(loans.findIndex(l => l.id === 'L-950'), 1);
  click($('#portal-logout')); await tick();
  check('member signs out', !$('#login-screen').hidden);
  $('#login-user').value = 'librarian'; $('#login-pass').value = 'library123';
  $('#login-form').dispatchEvent(new w.Event('submit', { cancelable: true, bubbles: true })); await tick(); await tick();
  check('librarian back at the desk', $('#portal').hidden && !$('.app').hidden);
  check('sign in hides login', $('#login-screen').hidden && $('#user-name').textContent === 'librarian');

  // API reference page
  const docsHtml = fs.readFileSync(PUB + 'api-docs.html', 'utf8');
  const openapi = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'src', 'main', 'resources', 'openapi.json'), 'utf8'));
  const docs = new JSDOM(docsHtml.replace(/<link[^>]+>/g, ''), { runScripts: 'dangerously', url: 'http://localhost:7070/api-docs.html',
    beforeParse(win) { win.fetch = async (u) => ({ status: 200, json: async () => openapi, text: async () => JSON.stringify({ ok: true, url: u }) }); } });
  await tick(); await tick();
  const d$ = s2 => docs.window.document.querySelector(s2), d$$ = s2 => [...docs.window.document.querySelectorAll(s2)];
  const totalOps = Object.values(openapi.paths).reduce((a, m) => a + Object.keys(m).length, 0);
  check('docs list every operation', d$$('details.op').length === totalOps && totalOps >= 48);
  check('docs show version', d$('#api-version').textContent === 'v' + openapi.info.version);
  d$('#filter').value = 'hold'; d$('#filter').dispatchEvent(new docs.window.Event('input'));
  check('docs filter', d$$('details.op').length === 5 && d$$('details.op').every(x => x.dataset.path.includes('hold')));
  d$('#filter').value = ''; d$('#filter').dispatchEvent(new docs.window.Event('input'));
  d$('#tags [data-tag="Loans"]').dispatchEvent(new docs.window.MouseEvent('click', { bubbles: true }));
  check('docs tag chip', d$$('section.group').length === 1 && d$('section.group h2').textContent === 'Loans');
  check('docs request body shape', d$('details[data-path="/api/loans"][data-verb="post"] .schema').textContent.includes('memberId: string'));
  d$('#tags [data-tag="Reports"]').dispatchEvent(new docs.window.MouseEvent('click', { bubbles: true }));
  d$('[data-try="/api/reports"]').dispatchEvent(new docs.window.MouseEvent('click', { bubbles: true })); await tick();
  check('docs try it', d$('.try-out').textContent.startsWith('HTTP 200'));

  check('no script errors ' + JSON.stringify(errors), errors.length === 0);
  console.log(results.join('\n'));
  const failed = results.filter(r => r.startsWith('FAIL')).length;
  console.log(failed + ' failed of ' + results.length);
  process.exit(failed ? 1 : 0);
})();
