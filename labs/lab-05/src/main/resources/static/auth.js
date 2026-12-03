(() => {
  'use strict';
  const byId = id => document.getElementById(id);
  const resource = '/api/v1/appointments';
  let accessToken = null;
  let expiresAt = 0;
  let generation = 0;
  let busy = false;
  let selected = null;
  let registering = false;
  let currentStaff = false;

  function updateActionButtons() {
    const pending = selected?.status === 'REQUESTED';
    byId('confirm-button').disabled = !currentStaff || !pending;
    byId('reject-button').disabled = !currentStaff || !pending;
    byId('delete-button').disabled = currentStaff || !selected || !['REQUESTED', 'REJECTED'].includes(selected.status);
  }

  async function loadAppointments() {
    const result = await request(resource);
    if (!result.ok) { showResult(result, 'Could not load appointments'); return; }
    const list = byId('request-items');
    list.replaceChildren();
    if (!result.body.length) {
      const empty = document.createElement('p');
      empty.className = 'muted';
      empty.textContent = currentStaff ? 'No appointment requests yet.' : 'You have no appointments yet. Send your first request below.';
      list.append(empty);
    }
    result.body.forEach(item => {
      const button = document.createElement('button');
      button.type = 'button';
      button.className = 'request-row';
      button.textContent = `${item.title} · ${item.status}${item.rejectionReason ? ` · Reason: ${item.rejectionReason}` : ''}${currentStaff ? ` · Client: ${item.client || 'Unassigned legacy record'}` : ''} · ${item.businessKey}`;
      button.addEventListener('click', () => run(async () => {
        const record = await request(`${resource}/${item.id}`);
        if (record.ok) showAppointment(record.body);
        showResult(record, 'Appointment selected');
      }));
      list.append(button);
    });
  }

  byId('refresh-appointments').addEventListener('click', () => run(loadAppointments));

  function registrationMode(enabled) {
    registering = enabled;
    byId('login-heading').textContent = enabled ? 'Create your account.' : 'Sign in to Appointment.';
    byId('login-button').textContent = enabled ? 'Create account →' : 'Sign in →';
    byId('account-mode').textContent = enabled ? 'Already have an account? Sign in' : 'New here? Create an account';
    byId('account-hint').textContent = enabled
      ? 'Username: 3–64 letters, numbers, dots, underscores or hyphens. Password: at least 8 characters. New accounts are clients.'
      : 'Use your own account, or create one with a username and password.';
    byId('password').autocomplete = enabled ? 'new-password' : 'current-password';
    byId('password').value = '';
    byId('login-form').action = enabled ? '/api/v1/auth/register' : '/api/v1/auth/login';
    byId('login-result').hidden = true;
  }

  byId('account-mode').addEventListener('click', () => registrationMode(!registering));

  function showPage(path, replace = false) {
    const workspace = path === '/appointments' && Boolean(accessToken);
    const nextPath = workspace ? '/appointments' : '/';
    const changed = !byId('appointments-page').hidden !== workspace;
    byId('login-page').hidden = workspace;
    byId('appointments-page').hidden = !workspace;
    document.body.dataset.page = workspace ? 'appointments' : 'login';
    document.title = workspace ? 'Appointment · Appointments' : 'Appointment · Sign in';
    if (window.location.pathname !== nextPath) {
      // Route changes keep the document alive; no token is written to browser history.
      window.history[replace ? 'replaceState' : 'pushState'](null, '', nextPath);
    }
    if (changed) window.scrollTo(0, 0);
  }

  function resultElement(name) {
    const prefix = byId('login-page').hidden ? '' : 'login-';
    return byId(`${prefix}result-${name}`);
  }

  function newBusinessKey() {
    byId('business-key').value = `APT-${crypto.randomUUID().slice(0, 8).toUpperCase()}`;
  }

  function forgetSession() {
    accessToken = null;
    expiresAt = 0;
    generation++;
    currentStaff = false;
    selected = null;
    byId('appointment-id').value = '';
    byId('appointment-status').textContent = 'NO RECORD SELECTED';
    byId('appointment-status').className = 'status-pill';
    byId('record-hint').textContent = 'Select an appointment from the list above.';
    byId('request-items').replaceChildren();
    byId('rejection-reason').value = '';
    byId('session-name').textContent = '';
    byId('session-role').textContent = '';
    byId('session-time').textContent = '';
    byId('logout').disabled = true;
    byId('login-button').textContent = registering ? 'Create account →' : 'Sign in →';
    byId('password').value = '';
    byId('login-feedback').className = 'inline-feedback';
    byId('login-result').hidden = true;
    showPage('/', true);
  }

  async function request(path, { method = 'GET', body } = {}, authenticated = true) {
    const correlationId = crypto.randomUUID();
    const headers = { Accept: 'application/json', 'X-Correlation-Id': correlationId };
    if (authenticated && accessToken) headers.Authorization = `Bearer ${accessToken}`;
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    const response = await fetch(path, {
      method, headers, cache: 'no-store', credentials: 'omit',
      ...(body === undefined ? {} : { body: JSON.stringify(body) })
    });
    const json = response.status === 204 ? {} : await response.json();
    const result = { ok: response.ok, status: response.status, body: json, correlationId };
    // A failed login must not be confused with expiry of an active API session.
    if (authenticated && response.status === 401) forgetSession();
    return result;
  }

  function addActivity(method, path, result, description) {
    const list = byId('activity-log');
    list.querySelector('.empty-activity')?.remove();
    const item = document.createElement('li');
    const status = document.createElement('span');
    status.className = `log-code${result.ok ? '' : ' error'}`;
    status.textContent = result.status;
    const copy = document.createElement('div');
    copy.className = 'log-copy';
    const title = document.createElement('strong');
    title.textContent = `${method} ${path}`;
    const detail = document.createElement('small');
    detail.textContent = description || result.body.code || result.body.status || 'OK';
    copy.append(title, detail);
    item.append(status, copy);
    list.prepend(item);
    while (list.children.length > 7) list.lastElementChild.remove();
  }

  function showResult(result, title, detail = '') {
    if (!byId('login-page').hidden) byId('login-result').hidden = false;
    resultElement('status').textContent = result.status;
    resultElement('status').className = `http-status ${result.ok ? 'success' : 'error-status'}`;
    resultElement('title').textContent = result.body.code || title;
    resultElement('detail').textContent = detail || result.body.message || title;
    resultElement('json').hidden = false;
    resultElement('json').textContent = JSON.stringify(result.body, null, 2);
  }

  function showAppointment(appointment) {
    selected = appointment;
    byId('appointment-id').value = appointment.id;
    byId('appointment-status').textContent = appointment.status;
    byId('appointment-status').className = `status-pill ${appointment.status.toLowerCase()}`;
    byId('record-hint').textContent = `${appointment.businessKey} · ${appointment.title}${appointment.rejectionReason ? ` · Reason: ${appointment.rejectionReason}` : ''}`;
    updateActionButtons();
  }

  function itemPath() {
    const id = byId('appointment-id').value.trim();
    // Still send an API call after logout, even if no record has been selected yet.
    return `${resource}/${encodeURIComponent(id || '00000000-0000-0000-0000-000000000000')}`;
  }

  async function run(action) {
    if (busy) return;
    busy = true;
    document.querySelectorAll('button').forEach(button => { button.disabled = true; });
    try {
      await action();
    } catch {
      if (!byId('login-page').hidden) byId('login-result').hidden = false;
      resultElement('status').textContent = 'OFFLINE';
      resultElement('status').className = 'http-status error-status';
      resultElement('title').textContent = 'The workspace could not reach the API.';
      resultElement('detail').textContent = 'Check that Appointment is running, then try again.';
      resultElement('json').hidden = true;
    } finally {
      busy = false;
      document.querySelectorAll('button').forEach(button => { button.disabled = false; });
      byId('logout').disabled = !accessToken;
      updateActionButtons();
    }
  }

  document.querySelectorAll('[data-account]').forEach(button => {
    button.addEventListener('click', () => {
      registrationMode(false);
      const username = button.dataset.account;
      byId('username').value = username;
      byId('password').value = username === 'client' ? 'client-dev' : 'employee-dev';
      byId('login-feedback').textContent = 'Dev account selected. Press Sign in when you’re ready.';
      byId('login-feedback').className = 'inline-feedback';
      byId('login-button').focus();
    });
  });

  byId('login-form').addEventListener('submit', event => {
    event.preventDefault();
    const credentials = { username: byId('username').value, password: byId('password').value };
    run(async () => {
      forgetSession();
      const attempt = generation;
      if (registering) {
        const created = await request('/api/v1/auth/register', { method: 'POST', body: credentials }, false);
        addActivity('POST', '/api/v1/auth/register', created);
        if (!created.ok) {
          showResult(created, 'Could not create account');
          byId('password').value = '';
          byId('login-feedback').textContent = `${created.status} ${created.body.code}: ${created.body.message}`;
          byId('login-feedback').className = 'inline-feedback error';
          return;
        }
        registrationMode(false);
      }
      const result = await request('/api/v1/auth/login', { method: 'POST', body: credentials }, false);
      byId('password').value = '';
      if (attempt !== generation) return;
      if (!result.ok) {
        addActivity('POST', '/api/v1/auth/login', result);
        showResult(result, 'Sign in failed');
        byId('login-feedback').textContent = `${result.status} ${result.body.code}: ${result.body.message}`;
        byId('login-feedback').className = 'inline-feedback error';
        return;
      }
      accessToken = result.body.accessToken;
      expiresAt = Date.now() + result.body.expiresIn * 1000;
      // Deliberately never send the successful login response to any renderer.
      addActivity('POST', '/api/v1/auth/login', result, 'Signed in · 15-minute access');
      let identity;
      try {
        identity = await request('/api/me');
      } catch (error) {
        forgetSession();
        throw error;
      }
      addActivity('GET', '/api/me', identity);
      if (!identity.ok) {
        forgetSession();
        showResult(identity, 'Could not verify identity');
        return;
      }
      byId('session-name').textContent = identity.body.username;
      currentStaff = identity.body.authorities.includes('ROLE_STAFF');
      byId('create-form').hidden = currentStaff;
      document.querySelectorAll('[data-staff-only]').forEach(element => { element.hidden = !currentStaff; });
      document.querySelectorAll('[data-client-only]').forEach(element => { element.hidden = currentStaff; });
      byId('requests-heading').textContent = currentStaff ? 'Incoming appointment requests' : 'My appointments';
      byId('requests-hint').textContent = currentStaff ? 'Select a client request below, then accept it.' : 'Send a request and follow its status here. Only your own appointments are shown.';
      byId('appointment-heading').textContent = currentStaff ? 'Review a client request.' : 'Request an appointment.';
      byId('transition-feedback').textContent = 'Select a request from the incoming queue, then accept it.';
      byId('session-role').textContent = identity.body.authorities.map(role => role.replace(/^ROLE_/, '')).join(' · ');
      byId('session-time').textContent = '15:00 REMAINING';
      byId('login-feedback').className = 'inline-feedback';
      byId('login-feedback').textContent = 'Signed in for 15 minutes. Your role is verified by /api/me.';
      showPage('/appointments');
      showResult(identity, 'Your identity is verified', currentStaff ? 'Review incoming client requests and accept appointments.' : 'Send an appointment request and track its status.');
      await loadAppointments();
    });
  });

  byId('create-form').addEventListener('submit', event => {
    event.preventDefault();
    run(async () => {
      const result = await request(resource, { method: 'POST', body: {
        businessKey: byId('business-key').value, title: byId('title').value
      } });
      addActivity('POST', resource, result);
      if (result.ok) {
        showAppointment(result.body);
        newBusinessKey();
        await loadAppointments();
        byId('transition-feedback').textContent = 'Your request is waiting for an employee to accept it.';
      }
      showResult(result, 'Appointment created', result.ok ? `Status: ${result.body.status}. Your request has been sent to the staff.` : '');
    });
  });

  byId('read-button').addEventListener('click', () => run(async () => {
    const path = itemPath();
    const result = await request(path);
    addActivity('GET', path, result);
    if (result.ok) showAppointment(result.body);
    showResult(result, 'Appointment found', result.ok ? `Current status: ${result.body.status}.` : '');
  }));

  document.querySelectorAll('[data-route]').forEach(link => {
    link.addEventListener('click', event => {
      if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
      event.preventDefault();
      showPage(link.dataset.route);
    });
  });

  window.addEventListener('popstate', () => {
    if (window.location.pathname === '/appointments' && accessToken) {
      showPage('/appointments', true);
    } else {
      forgetSession();
      byId('login-feedback').textContent = 'Sign in to open your appointment workspace.';
    }
  });

  byId('confirm-button').addEventListener('click', () => run(async () => {
    const path = itemPath();
    const before = selected?.id === byId('appointment-id').value.trim() ? selected.status : null;
    const result = await request(`${path}/confirm`, { method: 'POST' });
    addActivity('POST', `${path}/confirm`, result);
    let detail = '';
    if (result.ok) {
      showAppointment(result.body);
      await loadAppointments();
      detail = `Confirmed. ${before || 'REQUESTED'} → ${result.body.status}.`;
    } else if (result.status === 403) {
      const check = await request(path);
      addActivity('GET', path, check, 'Verify the stored status after the denied action');
      if (check.ok) {
        showAppointment(check.body);
        detail = before ? `Status ${before === check.body.status ? 'unchanged' : 'changed since last read'}: ${before} → ${check.body.status}. Verified by GET.`
          : `Stored status: ${check.body.status}. The role check blocked confirmation.`;
      } else detail = 'Confirmation was denied. Read the record again to verify its status.';
    }
    byId('transition-feedback').textContent = detail || `${result.status} ${result.body.code}: ${result.body.message}`;
    showResult(result, 'Appointment confirmed', result.ok ? detail : `${result.body.message}${detail ? ` · ${detail}` : ''}`);
  }));

  byId('reject-button').addEventListener('click', () => run(async () => {
    const path = `${itemPath()}/reject`;
    const result = await request(path, { method: 'POST', body: { reason: byId('rejection-reason').value } });
    addActivity('POST', path, result);
    if (result.ok) {
      showAppointment(result.body);
      await loadAppointments();
      byId('rejection-reason').value = '';
      byId('transition-feedback').textContent = 'The request was rejected. The client can see your reason.';
    }
    showResult(result, 'Appointment rejected');
  }));

  byId('delete-button').addEventListener('click', () => run(async () => {
    const path = itemPath();
    const result = await request(path, { method: 'DELETE' });
    addActivity('DELETE', path, result);
    if (result.ok) {
      selected = null;
      byId('appointment-id').value = '';
      byId('appointment-status').textContent = 'NO RECORD SELECTED';
      byId('appointment-status').className = 'status-pill';
      byId('record-hint').textContent = 'Your request was deleted.';
      await loadAppointments();
    }
    showResult(result, 'Appointment deleted', result.ok ? 'Your request was removed from the active list.' : '');
  }));

  byId('logout').addEventListener('click', () => run(async () => {
    forgetSession();
    byId('login-feedback').textContent = 'Logged out. Sign in again to resume your work.';
    byId('login-feedback').className = 'inline-feedback';
    // Prove the next allowed API call really runs without Authorization.
    const path = itemPath();
    const result = await request(path);
    addActivity('GET', path, result, 'After logout · no access token');
    showResult(result, 'Signed out', 'valid token required · Your access token was cleared. Sign in to continue.');
    byId('username').focus();
  }));

  setInterval(() => {
    if (!accessToken) return;
    const seconds = Math.max(0, Math.ceil((expiresAt - Date.now()) / 1000));
    byId('session-time').textContent = `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')} REMAINING`;
    if (!seconds) {
      forgetSession();
      byId('login-feedback').textContent = 'Your 15-minute access expired. Sign in again.';
    }
  }, 1000);
  newBusinessKey();
  showPage('/', true);
  updateActionButtons();
})();
