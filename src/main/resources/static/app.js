(() => {
  'use strict';

  const $ = (id) => document.getElementById(id);
  const STATUSES = ['DRAFT', 'APPROVED', 'ORDERED'];
  const STORE_KEY = 'css3008.requests';   // ids, keys, titles, statuses. Never the token.

  // The token lives only in this variable: not in the URL, not in localStorage, not on the page.
  let accessToken = null;
  let me = null;
  let expiresAt = 0;
  let timer = null;
  let filter = 'ALL';
  let openId = null;
  let requests = loadRequests();

  // ---------------------------------------------------------------- API
  const newCorrelationId = () =>
    'purch-' + (crypto.randomUUID ? crypto.randomUUID().slice(0, 8)
                                  : Math.random().toString(16).slice(2, 10));

  async function api(method, path, body) {
    const correlationId = newCorrelationId();
    const headers = { 'X-Correlation-Id': correlationId };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (accessToken) headers['Authorization'] = 'Bearer ' + accessToken;

    let res, r;
    try {
      res = await fetch(path, {
        method, headers,
        body: body === undefined ? undefined : JSON.stringify(body)
      });
      const text = await res.text();
      let data = null;
      if (text) { try { data = JSON.parse(text); } catch (e) { data = null; } }
      r = { status: res.status, data, correlationId: (data && data.correlationId) || correlationId };
    } catch (e) {
      r = { status: 0, data: { code: 'NETWORK', message: 'server not reachable' }, correlationId };
    }
    logCall(method, path, r);
    return r;
  }

  const ok = (r) => r.status >= 200 && r.status < 300;
  const errText = (r) => (r.data && r.data.message) ? r.data.message : 'HTTP ' + r.status;

  /** A 401 while signed in means the token expired or was rejected: back to the login screen. */
  function sessionLost(r) {
    if (r.status === 401 && accessToken) {
      signOut();
      toast('Your session ended. Please sign in again.', 'bad', r.correlationId);
      return true;
    }
    return false;
  }

  // ---------------------------------------------------------------- storage
  function loadRequests() {
    try {
      const list = JSON.parse(localStorage.getItem(STORE_KEY) || '[]');
      return Array.isArray(list) ? list.filter((x) => x && x.id) : [];
    } catch (e) { return []; }
  }
  function saveRequests() {
    localStorage.setItem(STORE_KEY, JSON.stringify(requests));
  }
  function upsert(r) {
    const i = requests.findIndex((x) => x.id === r.id);
    const row = { id: r.id, businessKey: r.businessKey, title: r.title, status: r.status };
    if (i >= 0) requests[i] = row; else requests.unshift(row);
    saveRequests();
  }
  function forget(id) {
    requests = requests.filter((x) => x.id !== id);
    saveRequests();
  }

  // ---------------------------------------------------------------- UI helpers
  function el(tag, attrs, ...children) {
    const n = document.createElement(tag);
    Object.entries(attrs || {}).forEach(([k, v]) => {
      if (k === 'class') n.className = v;
      else if (k.startsWith('on')) n.addEventListener(k.slice(2), v);
      else n.setAttribute(k, v);
    });
    children.flat().forEach((c) => n.append(c instanceof Node ? c : document.createTextNode(c)));
    return n;
  }
  const pill = (status) => el('span', { class: 'pill s-' + status }, status);

  function toast(msg, kind, cid) {
    const t = el('div', { class: 'toast ' + (kind || '') }, msg, cid ? el('small', {}, cid) : '');
    $('toasts').append(t);
    setTimeout(() => t.remove(), 4200);
  }

  function busy(btn, on) {
    if (!btn) return;
    btn.classList.toggle('busy', on);
    btn.disabled = on;
  }

  const isManager = () => !!me && me.authorities.includes('ROLE_MANAGER');
  const roleNames = (a) => (a || []).map((x) => x.replace(/^ROLE_/, '')).join(', ');

  // ---------------------------------------------------------------- API log
  function logCall(method, path, r) {
    const list = $('log-list');
    const empty = list.querySelector('.empty-log');
    if (empty) empty.remove();
    const time = new Date().toLocaleTimeString([], { hour12: false });
    const code = r.data && r.data.code ? ' · ' + r.data.code : '';
    list.prepend(el('li', { class: ok(r) ? 'ok' : 'bad' },
      el('div', { class: 'line1' },
        el('span', { class: 'm' }, method),
        el('span', { class: 'p' }, path),
        el('span', { class: 'st' }, r.status === 0 ? 'ERR' : String(r.status))),
      el('div', { class: 'line2' }, time + ' · ' + r.correlationId + code)));
    while (list.children.length > 60) list.lastChild.remove();
  }
  function resetLog() {
    $('log-list').replaceChildren(el('li', { class: 'empty-log' }, 'Calls you make show up here.'));
  }

  // ---------------------------------------------------------------- render
  function render() {
    STATUSES.forEach((s) => { $('n-' + s).textContent = requests.filter((r) => r.status === s).length; });
    $('n-all').textContent = requests.length;

    const q = $('search').value.trim().toLowerCase();
    const rows = requests.filter((r) =>
      (filter === 'ALL' || r.status === filter) &&
      (!q || r.businessKey.toLowerCase().includes(q) || r.title.toLowerCase().includes(q)));

    $('rows').replaceChildren(...rows.map(rowFor));
    const emptyBox = $('empty');
    emptyBox.hidden = rows.length > 0;
    emptyBox.querySelector('strong').textContent =
      requests.length === 0 ? 'No requests yet.' : 'Nothing matches this filter.';
  }

  function rowFor(r) {
    let action;
    if (r.status === 'DRAFT' && isManager()) {
      action = el('button', {
        class: 'btn primary sm', type: 'button',
        onclick: (e) => { e.stopPropagation(); approve(r.id, e.currentTarget); }
      }, 'Approve');
    } else if (r.status === 'DRAFT') {
      action = el('span', { class: 'locked', title: 'Approve is for MANAGER only' }, '🔒 Manager approves');
    } else {
      action = el('span', { class: 'locked' }, '—');
    }
    return el('tr', { 'data-id': r.id, onclick: () => openDetail(r.id) },
      el('td', { class: 'key' }, r.businessKey),
      el('td', { class: 'title', title: r.title }, r.title),
      el('td', {}, pill(r.status)),
      el('td', { class: 'right' }, action));
  }

  function flashRow(id) {
    const tr = document.querySelector('tr[data-id="' + id + '"]');
    if (tr) { tr.classList.remove('flash'); void tr.offsetWidth; tr.classList.add('flash'); }
  }

  // ---------------------------------------------------------------- session
  function tick() {
    const left = Math.max(0, Math.round((expiresAt - Date.now()) / 1000));
    const t = $('who-expires');
    t.textContent = left === 0 ? 'expired'
      : String(Math.floor(left / 60)).padStart(2, '0') + ':' + String(left % 60).padStart(2, '0');
    t.parentElement.classList.toggle('low', left > 0 && left < 120);
    t.parentElement.classList.toggle('out', left === 0);
  }

  function signIn(user, expiresIn) {
    me = user;
    $('who-name').textContent = me.username;
    $('who-role').textContent = roleNames(me.authorities);
    $('who-avatar').textContent = me.username.charAt(0).toUpperCase();
    $('who-avatar').className = 'avatar' + (isManager() ? ' m' : '');
    $('role-hint').textContent = isManager()
      ? 'You are a manager: you can create, read and approve requests.'
      : 'You are an employee: you can create and read requests. A manager approves them.';
    expiresAt = Date.now() + expiresIn * 1000;
    tick();
    clearInterval(timer);
    timer = setInterval(tick, 1000);
    $('login-view').hidden = true;
    $('app-view').hidden = false;
    render();
    refreshAll(true);
  }

  function signOut() {
    accessToken = null;
    me = null;
    clearInterval(timer);
    if ($('detail').open) $('detail').close();
    if ($('new-dialog').open) $('new-dialog').close();
    $('app-view').hidden = true;
    $('login-view').hidden = false;
    $('username').value = '';
    $('password').value = '';
    $('login-error').hidden = true;
  }

  // ---------------------------------------------------------------- actions
  async function refreshAll(quiet) {
    if (requests.length === 0) { if (!quiet) toast('Nothing to refresh yet.'); return; }
    const btn = $('refresh');
    busy(btn, true);
    let gone = 0;
    for (const r of [...requests]) {
      const res = await api('GET', '/api/v1/purchase-requests/' + r.id);
      if (sessionLost(res)) return;
      if (res.status === 200) upsert(res.data);
      else if (res.status === 404) { forget(r.id); gone++; }
    }
    busy(btn, false);
    render();
    if (gone) toast(gone + ' request(s) no longer exist and were removed from the list.');
    else if (!quiet) toast('Up to date.');
  }

  async function approve(id, btn) {
    busy(btn, true);
    const r = await api('POST', '/api/v1/purchase-requests/' + id + '/approve');
    busy(btn, false);
    if (sessionLost(r)) return r;

    if (r.status === 200) {
      upsert(r.data);
      render();
      flashRow(id);
      toast(r.data.businessKey + ' approved. Budget check passed.');
      return r;
    }
    const reason = {
      403: 'Only a MANAGER may approve. The request did not change.',
      409: 'This status change is not allowed.',
      422: 'The budget system rejected this request. It stays DRAFT.',
      503: 'The budget check is unavailable right now. The request stays DRAFT; try again later.',
      404: 'This request no longer exists.'
    }[r.status] || errText(r);
    toast(reason, 'bad', r.correlationId);
    if (r.status === 404) { forget(id); render(); }
    return r;
  }

  async function openDetail(id) {
    openId = id;
    const cached = requests.find((x) => x.id === id);
    if (cached) fillDetail(cached);
    $('d-msg').hidden = true;
    if (!$('detail').open) $('detail').showModal();
    await reloadDetail();
  }

  async function reloadDetail() {
    const r = await api('GET', '/api/v1/purchase-requests/' + openId);
    if (sessionLost(r)) return;
    if (r.status === 200) {
      upsert(r.data);
      fillDetail(r.data);
      render();
    } else {
      detailMsg(r.status === 404 ? 'Not found. It may have been removed from the database.' : errText(r), 'bad', r.correlationId);
      if (r.status === 404) { forget(openId); render(); }
    }
  }

  function fillDetail(r) {
    $('d-key').textContent = r.businessKey || '…';
    $('d-title').textContent = r.title || '';
    $('d-id').textContent = r.id;
    $('d-status').replaceChildren(pill(r.status));
    const idx = STATUSES.indexOf(r.status);
    document.querySelectorAll('#d-timeline li').forEach((li, i) => {
      li.classList.toggle('done', i <= idx);
      li.classList.toggle('current', i === idx);
    });
    const btn = $('d-approve');
    btn.hidden = r.status !== 'DRAFT';
    btn.className = 'btn ' + (isManager() ? 'primary' : 'ghost');
    btn.textContent = isManager() ? 'Approve' : 'Approve (manager only)';
  }

  function detailMsg(text, kind, cid) {
    const box = $('d-msg');
    box.className = 'notice ' + (kind || '');
    box.replaceChildren(text, cid ? el('span', { class: 'cid' }, 'correlationId: ' + cid) : '');
    box.hidden = false;
  }

  // ---------------------------------------------------------------- events: login
  $('login-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const errBox = $('login-error');
    errBox.hidden = true;
    const username = $('username').value.trim();
    const password = $('password').value;
    if (!username || !password) {
      errBox.textContent = 'Enter both username and password.';
      errBox.hidden = false;
      return;
    }
    const btn = $('login-btn');
    busy(btn, true);
    const r = await api('POST', '/api/v1/auth/login', { username, password });
    $('password').value = '';
    if (r.status !== 200) {
      busy(btn, false);
      errBox.textContent = r.status === 401 ? 'Wrong username or password.'
        : r.status === 0 ? 'The server is not reachable.' : errText(r);
      errBox.hidden = false;
      return;
    }
    accessToken = r.data.accessToken;
    const who = await api('GET', '/api/me');
    busy(btn, false);
    if (who.status !== 200) {
      accessToken = null;
      errBox.textContent = 'Signed in, but /api/me failed: ' + errText(who);
      errBox.hidden = false;
      return;
    }
    signIn(who.data, r.data.expiresIn);
    toast('Welcome, ' + who.data.username + '.');
  });

  document.querySelectorAll('.user-chip').forEach((b) => {
    b.addEventListener('click', () => {
      $('username').value = b.dataset.user;
      $('password').value = b.dataset.pass;
      $('login-form').requestSubmit();
    });
  });

  $('anon-call').addEventListener('click', async () => {
    const r = await api('GET', '/api/me');
    const box = $('login-error');
    box.textContent = 'GET /api/me without a token → HTTP ' + r.status +
      (r.data && r.data.code ? ' ' + r.data.code + ': ' + r.data.message : '');
    box.hidden = false;
  });

  // ---------------------------------------------------------------- events: app
  $('logout').addEventListener('click', () => { signOut(); toast('Signed out. The token is gone.'); });

  document.querySelectorAll('.chip[data-filter]').forEach((c) => {
    c.addEventListener('click', () => {
      filter = c.dataset.filter;
      document.querySelectorAll('.chip[data-filter]').forEach((x) => x.classList.toggle('active', x === c));
      render();
    });
  });
  $('search').addEventListener('input', render);
  $('refresh').addEventListener('click', () => refreshAll(false));
  $('clear-log').addEventListener('click', resetLog);

  $('open-form').addEventListener('submit', (e) => {
    e.preventDefault();
    const id = $('open-id').value.trim();
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)) {
      toast('That is not a valid UUID.', 'bad');
      return;
    }
    $('open-id').value = '';
    openDetail(id.toLowerCase());
  });

  // new request dialog
  function nextKey() { return 'PR-' + String(Date.now()).slice(-5); }
  $('new-btn').addEventListener('click', () => {
    $('business-key').value = nextKey();
    $('title').value = '';
    $('title-count').textContent = '0 / 120';
    $('create-error').hidden = true;
    $('new-dialog').showModal();
    $('title').focus();
  });
  $('cancel-new').addEventListener('click', () => $('new-dialog').close());
  $('title').addEventListener('input', () => {
    $('title-count').textContent = $('title').value.length + ' / 120';
  });

  $('create-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const errBox = $('create-error');
    errBox.hidden = true;
    const businessKey = $('business-key').value.trim();
    const title = $('title').value.trim();
    if (!businessKey || !title) {
      errBox.textContent = 'Both business key and title are required.';
      errBox.hidden = false;
      return;
    }
    const btn = e.submitter;
    busy(btn, true);
    const r = await api('POST', '/api/v1/purchase-requests', { businessKey, title });
    busy(btn, false);
    if (sessionLost(r)) return;
    if (r.status === 201) {
      upsert(r.data);
      $('new-dialog').close();
      filter = 'ALL';
      document.querySelectorAll('.chip[data-filter]').forEach((x) => x.classList.toggle('active', x.dataset.filter === 'ALL'));
      $('search').value = '';
      render();
      flashRow(r.data.id);
      toast(r.data.businessKey + ' created as DRAFT.');
      return;
    }
    errBox.textContent = r.status === 409 ? 'Business key ' + businessKey + ' already exists. Pick another.' : errText(r);
    errBox.hidden = false;
  });

  // detail drawer
  $('close-detail').addEventListener('click', () => $('detail').close());
  $('detail').addEventListener('click', (e) => { if (e.target === $('detail')) $('detail').close(); });
  $('d-reload').addEventListener('click', () => { $('d-msg').hidden = true; reloadDetail(); });
  $('copy-id').addEventListener('click', async () => {
    try { await navigator.clipboard.writeText($('d-id').textContent); toast('ID copied.'); }
    catch (e) { toast('Copy failed; select the ID by hand.', 'bad'); }
  });
  $('d-approve').addEventListener('click', async (e) => {
    const r = await approve(openId, e.currentTarget);
    if (!r) return;
    if (r.status === 200) {
      fillDetail(r.data);
      detailMsg('Approved. The budget system confirmed the spend.', 'ok');
    } else if (r.status !== 401) {
      const again = await api('GET', '/api/v1/purchase-requests/' + openId);
      if (again.status === 200) { upsert(again.data); fillDetail(again.data); render(); }
      detailMsg((r.data && r.data.code ? r.data.code + ': ' : '') + errText(r) +
        (again.status === 200 ? '. Status is still ' + again.data.status + '.' : ''), 'bad', r.correlationId);
    }
  });

  resetLog();
})();
