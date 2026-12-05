(() => {
  'use strict';

  const $ = (id) => document.getElementById(id);

  // The token lives only in this variable: not in the URL, not in localStorage, not on the page.
  let accessToken = null;
  let lastId = null;
  let expiresAt = 0;
  let timer = null;

  const newCorrelationId = () =>
    'purch-' + (crypto.randomUUID ? crypto.randomUUID().slice(0, 8)
                                  : Math.random().toString(16).slice(2, 10));

  async function api(method, path, body) {
    const correlationId = newCorrelationId();
    const headers = { 'X-Correlation-Id': correlationId };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (accessToken) headers['Authorization'] = 'Bearer ' + accessToken;

    let res;
    try {
      res = await fetch(path, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body)
      });
    } catch (e) {
      return { status: 0, data: { code: 'NETWORK', message: 'server not reachable', correlationId } };
    }
    const text = await res.text();
    let data = null;
    if (text) {
      try { data = JSON.parse(text); } catch (e) { data = null; }
    }
    return { status: res.status, data };
  }

  function show(action, r, extraLines) {
    const box = $('result');
    const ok = r.status >= 200 && r.status < 300;
    box.className = ok ? 'ok' : 'bad';
    const lines = [action + ' → HTTP ' + r.status];
    if (r.data && r.data.code) {
      lines.push('code: ' + r.data.code);
      lines.push('message: ' + r.data.message);
      lines.push('correlationId: ' + r.data.correlationId);
    } else if (r.data && r.data.status) {
      lines.push('status: ' + r.data.status);
      lines.push('business key: ' + r.data.businessKey);
    }
    (extraLines || []).forEach((l) => lines.push(l));
    box.textContent = lines.join('\n');
  }

  function roleNames(authorities) {
    return (authorities || []).map((a) => a.replace(/^ROLE_/, '')).join(', ');
  }

  function setSignedIn(me, expiresIn) {
    $('who-name').textContent = me.username;
    $('who-role').textContent = roleNames(me.authorities);
    expiresAt = Date.now() + expiresIn * 1000;
    tick();
    clearInterval(timer);
    timer = setInterval(tick, 1000);
    $('login-view').hidden = true;
    $('app-view').hidden = false;
    $('business-key').value = 'PR-' + String(Date.now()).slice(-6);
    $('title').value = 'Laptops for the lab';
  }

  function tick() {
    const left = Math.max(0, Math.round((expiresAt - Date.now()) / 1000));
    const mm = String(Math.floor(left / 60)).padStart(2, '0');
    const ss = String(left % 60).padStart(2, '0');
    $('who-expires').textContent = left === 0 ? 'expired (next call is 401)' : mm + ':' + ss;
  }

  function setLastId(id) {
    lastId = id;
    $('last-id').textContent = id || 'none yet';
    $('read').disabled = !id;
    $('approve').disabled = !id;
  }

  $('login-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const r = await api('POST', '/api/v1/auth/login', {
      username: $('username').value,
      password: $('password').value
    });
    $('password').value = '';
    if (r.status !== 200) {
      accessToken = null;
      show('Login', r);
      return;
    }
    accessToken = r.data.accessToken;
    const me = await api('GET', '/api/me');
    if (me.status !== 200) {
      accessToken = null;
      show('GET /api/me', me);
      return;
    }
    setSignedIn(me.data, r.data.expiresIn);
    show('Login', { status: 200, data: null }, ['signed in as ' + me.data.username]);
  });

  document.querySelectorAll('button[data-user]').forEach((b) => {
    b.addEventListener('click', () => {
      $('username').value = b.dataset.user;
      $('password').value = b.dataset.pass;
    });
  });

  $('anon-call').addEventListener('click', async () => {
    show('GET /api/me (no token)', await api('GET', '/api/me'));
  });

  $('create-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const r = await api('POST', '/api/v1/purchase-requests', {
      businessKey: $('business-key').value,
      title: $('title').value
    });
    if (r.status === 201) {
      setLastId(r.data.id);
      $('business-key').value = 'PR-' + String(Date.now()).slice(-6);
    }
    show('Create', r);
  });

  $('read').addEventListener('click', async () => {
    if (!lastId) return;
    show('Read', await api('GET', '/api/v1/purchase-requests/' + lastId));
  });

  $('approve').addEventListener('click', async () => {
    if (!lastId) return;
    const r = await api('POST', '/api/v1/purchase-requests/' + lastId + '/approve');
    const extra = [];
    if (r.status === 403) {
      const again = await api('GET', '/api/v1/purchase-requests/' + lastId);
      extra.push('row did not change: status is still ' + (again.data && again.data.status));
    }
    show('Approve (locked action)', r, extra);
  });

  $('logout').addEventListener('click', async () => {
    accessToken = null;
    clearInterval(timer);
    setLastId(null);
    $('app-view').hidden = true;
    $('login-view').hidden = false;
    $('username').value = '';
    $('password').value = '';
    show('After log out: GET /api/me', await api('GET', '/api/me'));
  });
})();
