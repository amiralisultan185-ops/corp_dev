(() => {
  'use strict';
  const byId = id => document.getElementById(id);
  const resource = '/api/v1/appointments';
  const categories = {
    all: ['Все услуги', ''], business: ['Для бизнеса', '§'], contracts: ['Договоры', '≡'],
    disputes: ['Споры', '⚖'], family: ['Семья', '♡'], employment: ['Трудовое право', '↗'], property: ['Недвижимость', '⌂']
  };
  const statuses = { REQUESTED: 'Ждёт ответа', CONFIRMED: 'Подтверждена', REJECTED: 'Отклонена', COMPLETED: 'Завершена' };
  const roles = { CLIENT: 'Клиент', STAFF: 'Менеджер компании', ADMIN: 'Администратор' };
  let accessToken = null, expiresAt = 0, generation = 0, busy = false;
  let currentRole = null, currentUsername = '', selected = null, registering = false;
  let catalog = [], bookingServiceId = '', activeCategory = 'all', dialogServiceId = '';
  let catalogGeneration = 0;
  let registrationAllowed = false;
  const element = (tag, className, value) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (value !== undefined) node.textContent = value;
    return node;
  };
  const money = value => new Intl.NumberFormat('ru-KZ').format(value) + ' ₸';
  const format = value => ({ ONLINE: 'Онлайн', OFFICE: 'В офисе', BOTH: 'Онлайн и в офисе' }[value] || value);
  const canBook = () => !accessToken || currentRole === 'CLIENT';
  const selectedService = () => catalog.find(service => service.id === bookingServiceId);

  function notify(message = '', error = false) {
    byId('workspace-feedback').textContent = message;
    byId('workspace-feedback').className = `workspace-feedback${error ? ' error' : ''}`;
  }
  function updateActionButtons() {
    const pending = selected?.status === 'REQUESTED';
    byId('confirm-button').disabled = busy || currentRole !== 'STAFF' || !pending;
    byId('reject-button').disabled = busy || currentRole !== 'STAFF' || !pending;
    byId('delete-button').disabled = busy || currentRole !== 'CLIENT' || !selected || !['REQUESTED', 'REJECTED'].includes(selected.status);
    byId('check-permission-button').disabled = busy || currentRole !== 'CLIENT' || !selected;
    byId('create-button').disabled = busy || currentRole !== 'CLIENT' || !selectedService();
    byId('logout').disabled = busy || !accessToken;
    byId('dialog-book-button').disabled = busy || !canBook();
    document.querySelectorAll('[data-book-service]').forEach(button => {
      button.disabled = busy || !canBook();
      button.textContent = canBook() ? 'Оставить заявку ↗' : 'Для аккаунта CLIENT';
    });
    document.querySelectorAll('[data-publication-id]').forEach(button => { button.disabled = busy || currentRole !== 'ADMIN'; });
  }
  function updateIdentity() {
    document.querySelectorAll('[data-staff-only]').forEach(node => { node.hidden = currentRole !== 'STAFF'; });
    document.querySelectorAll('[data-client-only]').forEach(node => { node.hidden = currentRole !== 'CLIENT'; });
    document.querySelectorAll('[data-admin-only]').forEach(node => { node.hidden = currentRole !== 'ADMIN'; });
    byId('create-form').hidden = currentRole !== 'CLIENT';
    byId('session-name').textContent = currentUsername;
    byId('session-role').textContent = currentRole ? `${currentRole} · ${roles[currentRole]}` : '';
    byId('catalog-account').textContent = accessToken ? `${roles[currentRole]} ↗` : 'Войти в кабинет ↗';
    byId('catalog-account').dataset.route = accessToken ? (currentRole === 'ADMIN' ? '/admin' : '/appointments') : '/#login';
    byId('catalog-account').href = byId('catalog-account').dataset.route;
    byId('bookings-nav-label').textContent = currentRole === 'CLIENT' ? 'Мои заявки' : 'Все заявки';
    byId('requests-heading').textContent = currentRole === 'CLIENT' ? 'Мои заявки' : 'Входящие обращения';
    byId('requests-hint').textContent = currentRole === 'CLIENT'
      ? 'Здесь видны только ваши заявки. Выберите обращение, чтобы посмотреть ответ компании.'
      : currentRole === 'ADMIN' ? 'Обзор всех обращений. Решение по заявке принимает менеджер с ролью STAFF.'
        : 'Общая учебная очередь компаний. Выберите заявку, затем подтвердите её или укажите причину отказа.';
    byId('appointment-heading').textContent = currentRole === 'CLIENT' ? 'Оставить заявку' : 'Выбранное обращение';
    updateActionButtons();
  }
  function showPage(path, replace = false) {
    const sectionHash = window.location.hash;
    let view = path === '/#login' ? 'login' : ['/appointments', '/admin'].includes(path) ? 'workspace' : 'catalog';
    if (view === 'workspace' && !accessToken) { view = 'login'; path = '/#login'; }
    if (path === '/admin' && currentRole !== 'ADMIN' && accessToken) path = '/appointments';
    const admin = view === 'workspace' && path === '/admin';
    byId('catalog-page').hidden = view !== 'catalog';
    byId('login-page').hidden = view !== 'login';
    byId('appointments-page').hidden = view !== 'workspace';
    byId('admin-content').hidden = !admin;
    byId('appointments-content').hidden = admin;
    byId('bookings-nav').classList.toggle('active', !admin);
    byId('admin-nav').classList.toggle('active', admin);
    byId('workspace-label').textContent = admin ? 'АДМИНИСТРИРОВАНИЕ' : 'ЗАЯВКИ';
    byId('workspace-eyebrow').textContent = admin ? 'УПРАВЛЕНИЕ ПЛАТФОРМОЙ' : currentRole === 'STAFF' ? 'РАБОЧЕЕ МЕСТО МЕНЕДЖЕРА' : 'ВАШИ ОБРАЩЕНИЯ';
    byId('workspace-heading').textContent = admin ? 'Витрина под вашим управлением.' : currentRole === 'STAFF' ? 'У каждой заявки есть следующий шаг.' : currentRole === 'ADMIN' ? 'Обзор обращений платформы.' : 'Всё начинается с заявки.';
    byId('workspace-intro').textContent = admin ? 'Публикуйте услуги и следите за обращениями.' : currentRole === 'CLIENT' ? 'Выберите услугу и следите за ответом компании.' : 'Услуга, компания и статус обращения в одном месте.';
    document.body.dataset.page = view;
    document.title = `Qorgau · ${admin ? 'Администратор' : view === 'workspace' ? 'Заявки' : view === 'login' ? 'Вход' : 'Юридические услуги'}`;
    const preserveSection = replace && ['#catalog', '#companies', '#how-it-works'].includes(sectionHash);
    const target = view === 'catalog' ? `/${preserveSection ? sectionHash : ''}` : view === 'login' ? '/#login' : path;
    if (window.location.pathname + window.location.hash !== target) window.history[replace ? 'replaceState' : 'pushState'](null, '', target);
    window.scrollTo(0, 0);
    if (view === 'catalog' && preserveSection) requestAnimationFrame(() => byId(sectionHash.slice(1)).scrollIntoView());
    updateActionButtons();
  }
  function newBusinessKey() { byId('business-key').value = `LEGAL-${crypto.randomUUID().slice(0, 8).toUpperCase()}`; }
  function forgetSession() {
    accessToken = null; expiresAt = 0; generation++; currentRole = null; currentUsername = ''; selected = null;
    byId('appointment-id').value = '';
    byId('appointment-status').textContent = 'НЕ ВЫБРАНА';
    byId('appointment-status').className = 'status-pill';
    byId('record-hint').textContent = 'Выберите заявку из списка, чтобы посмотреть её статус.';
    byId('request-items').replaceChildren(); byId('admin-services').replaceChildren();
    for (const id of ['stat-published', 'stat-services', 'stat-appointments', 'stat-requested', 'stat-confirmed', 'stat-rejected']) byId(id).textContent = '—';
    byId('activity-log').replaceChildren(element('li', 'empty-activity', 'Запросов пока нет.'));
    byId('result-json').textContent = ''; byId('result-json').hidden = true;
    byId('result-status').textContent = 'ГОТОВО'; byId('result-title').textContent = 'Здесь появится результат запроса.'; byId('result-detail').textContent = '';
    byId('rejection-reason').value = ''; byId('session-time').textContent = ''; byId('password').value = ''; byId('login-result').hidden = true;
    notify(); updateIdentity(); showPage('/#login', true);
  }
  async function request(path, { method = 'GET', body } = {}, authenticated = true) {
    const correlationId = crypto.randomUUID(), attempt = generation;
    const headers = { Accept: 'application/json', 'X-Correlation-Id': correlationId };
    if (authenticated && accessToken) headers.Authorization = `Bearer ${accessToken}`;
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    const response = await fetch(path, { method, headers, cache: 'no-store', credentials: 'omit', ...(body === undefined ? {} : { body: JSON.stringify(body) }) });
    const json = response.status === 204 ? {} : await response.json();
    if (authenticated && attempt !== generation) return { ok: false, status: 401, body: { code: 'UNAUTHENTICATED', message: 'valid token required', correlationId }, correlationId };
    const result = { ok: response.ok, status: response.status, body: json, correlationId: response.headers.get('X-Correlation-Id') || correlationId };
    if (authenticated && response.status === 401) forgetSession();
    return result;
  }
  function resultElement(name) { return byId(`${byId('login-page').hidden ? '' : 'login-'}result-${name}`); }
  function addActivity(method, path, result, description) {
    const list = byId('activity-log'); list.querySelector('.empty-activity')?.remove();
    const item = element('li'), copy = element('div', 'log-copy');
    copy.append(element('strong', '', `${method} ${path}`), element('small', '', description || result.body.code || result.body.status || 'OK'));
    item.append(element('span', `log-code${result.ok ? '' : ' error'}`, result.status), copy); list.prepend(item);
    while (list.children.length > 7) list.lastElementChild.remove();
  }
  function showResult(result, title, detail = '') {
    if (!byId('login-page').hidden) byId('login-result').hidden = false;
    resultElement('status').textContent = result.status;
    resultElement('status').className = `http-status ${result.ok ? 'success' : 'error-status'}`;
    resultElement('title').textContent = result.body.code || title;
    resultElement('detail').textContent = detail || result.body.message || title;
    resultElement('json').hidden = false; resultElement('json').textContent = JSON.stringify(result.body, null, 2);
    notify(result.ok ? detail || title : `${result.status} ${result.body.code}: ${result.body.message}`, !result.ok);
  }
  async function run(action) {
    if (busy) return; busy = true;
    document.querySelectorAll('button').forEach(button => { button.disabled = true; });
    try { await action(); }
    catch {
      if (!byId('login-page').hidden) byId('login-result').hidden = false;
      resultElement('status').textContent = 'OFFLINE'; resultElement('status').className = 'http-status error-status';
      resultElement('title').textContent = 'Не удалось связаться с приложением.'; resultElement('detail').textContent = 'Проверьте подключение и попробуйте ещё раз.'; resultElement('json').hidden = true;
      notify('Не удалось связаться с приложением. Попробуйте ещё раз.', true);
    } finally {
      busy = false; document.querySelectorAll('button').forEach(button => { button.disabled = false; }); updateActionButtons();
    }
  }
  function updateBooking() {
    const service = selectedService();
    byId('booking-service').value = service?.id || '';
    byId('booking-summary').hidden = !service; byId('pending-service').hidden = !service;
    byId('title').value = service ? `${service.title} · ${service.company.name}` : '';
    byId('booking-company').textContent = service?.company.name || '';
    byId('booking-description').textContent = service ? `${service.company.city} · ${format(service.format)} · ${service.duration}` : '';
    byId('booking-price').textContent = service ? `от ${money(service.priceFrom)} · учебная цена` : '';
    byId('pending-service-title').textContent = service?.title || ''; byId('pending-service-company').textContent = service?.company.name || '';
    updateActionButtons();
  }
  function bookService(id) {
    if (!canBook()) return;
    bookingServiceId = id; updateBooking(); byId('service-dialog').close();
    if (accessToken) {
      showPage('/appointments'); run(loadAppointments); byId('create-form').scrollIntoView({ block: 'center' }); byId('booking-service').focus({ preventScroll: true });
    } else { registrationMode(false); showPage('/#login'); byId('username').focus({ preventScroll: true }); }
  }
  function openService(id) {
    const service = catalog.find(item => item.id === id); if (!service) return;
    dialogServiceId = id;
    byId('service-dialog-category').textContent = categories[service.category]?.[0] || service.category;
    byId('service-dialog-title').textContent = service.title;
    byId('service-dialog-company').textContent = `${service.company.name} · ${service.company.city} · Учебная компания`;
    byId('service-dialog-description').textContent = service.description;
    byId('service-dialog-includes').replaceChildren(...service.includes.map(item => element('li', '', item)));
    byId('service-dialog-format').textContent = format(service.format); byId('service-dialog-duration').textContent = service.duration;
    byId('service-dialog-price').textContent = `от ${money(service.priceFrom)}`;
    updateActionButtons(); byId('service-dialog').showModal();
  }
  function renderServices() {
    const query = byId('service-search').value.trim().toLocaleLowerCase('ru');
    const company = byId('company-filter').value, serviceFormat = byId('format-filter').value;
    const list = catalog.filter(service => (activeCategory === 'all' || service.category === activeCategory)
      && (company === 'all' || service.company.id === company)
      && (serviceFormat === 'all' || service.format === serviceFormat || service.format === 'BOTH')
      && `${service.title} ${service.description} ${service.company.name} ${service.company.city} ${categories[service.category]?.[0] || ''}`.toLocaleLowerCase('ru').includes(query));
    if (byId('service-sort').value === 'price-asc') list.sort((a, b) => a.priceFrom - b.priceFrom);
    if (byId('service-sort').value === 'price-desc') list.sort((a, b) => b.priceFrom - a.priceFrom);
    const grid = byId('service-grid'); grid.replaceChildren();
    for (const service of list) {
      const card = element('article', 'service-card'), top = element('div', 'service-card-top');
      top.append(element('span', 'practice-symbol', categories[service.category]?.[1] || '§'), element('span', 'service-format', format(service.format)));
      const companyRow = element('div', 'card-company'), companyCopy = element('div');
      companyCopy.append(element('strong', '', service.company.name), element('small', '', service.company.city));
      companyRow.append(element('span', 'company-monogram', service.company.initials), companyCopy);
      const pricing = element('div', 'service-pricing'), price = element('strong');
      price.append(element('small', '', 'от'), document.createTextNode(money(service.priceFrom))); pricing.append(price, element('span', '', service.duration));
      const actions = element('div', 'service-actions'), details = element('button', 'button details-service', 'Подробнее');
      details.type = 'button'; details.setAttribute('aria-label', `Подробнее: ${service.title}`); details.addEventListener('click', () => openService(service.id));
      const book = element('button', 'button dark book-service', 'Оставить заявку ↗'); book.type = 'button'; book.dataset.bookService = service.id;
      book.setAttribute('aria-label', `Оставить заявку: ${service.title}`); book.addEventListener('click', () => bookService(service.id)); actions.append(details, book);
      card.append(top, element('p', 'service-category', categories[service.category]?.[0] || service.category), element('h3', '', service.title), element('p', 'service-description', service.description), companyRow, pricing, actions);
      grid.append(card);
    }
    byId('catalog-empty').hidden = list.length > 0; byId('catalog-count').textContent = `Найдено: ${list.length} из ${catalog.length} услуг`; updateActionButtons();
  }
  function renderCatalog() {
    const companies = [...new Map(catalog.map(service => [service.company.id, service.company])).values()];
    byId('hero-service-count').textContent = catalog.length; byId('hero-company-count').textContent = companies.length;
    const companyFilter = byId('company-filter'), previousCompany = companyFilter.value;
    companyFilter.replaceChildren(new Option('Все компании', 'all'), ...companies.map(company => new Option(company.name, company.id)));
    companyFilter.value = companies.some(company => company.id === previousCompany) ? previousCompany : 'all';
    byId('booking-service').replaceChildren(new Option('Выберите услугу из каталога', ''), ...catalog.map(service => new Option(`${service.title} · ${service.company.name}`, service.id)));
    if (!catalog.some(service => service.id === bookingServiceId)) bookingServiceId = '';
    const filters = byId('category-filters'); filters.replaceChildren();
    for (const [id, [label]] of Object.entries(categories)) {
      const chip = element('button', `category-chip${id === activeCategory ? ' active' : ''}`, label);
      chip.type = 'button'; chip.dataset.category = id; chip.setAttribute('aria-pressed', String(id === activeCategory));
      chip.addEventListener('click', () => {
        activeCategory = id; filters.querySelectorAll('button').forEach(button => { const active = button.dataset.category === id; button.classList.toggle('active', active); button.setAttribute('aria-pressed', String(active)); }); renderServices();
      }); filters.append(chip);
    }
    const grid = byId('company-grid'); grid.replaceChildren();
    for (const company of companies) {
      const card = element('article', 'company-card'), button = element('button', '', 'Смотреть услуги ↗'); button.type = 'button';
      button.setAttribute('aria-label', `Услуги ${company.name}`);
      button.addEventListener('click', () => {
        activeCategory = 'all'; byId('company-filter').value = company.id; byId('service-search').value = ''; byId('format-filter').value = 'all'; renderCatalog(); byId('catalog').scrollIntoView();
      });
      card.append(element('span', 'company-monogram', company.initials), element('h3', '', company.name), element('p', 'city', company.city), element('p', '', company.description), button); grid.append(card);
    }
    updateBooking(); renderServices();
  }
  async function loadCatalog() {
    const attempt = ++catalogGeneration;
    byId('service-grid').setAttribute('aria-busy', 'true'); byId('catalog-error').hidden = true;
    try {
      const result = await request('/api/v1/catalog', {}, false); if (attempt !== catalogGeneration) return;
      if (!result.ok || !Array.isArray(result.body)) throw new Error('catalog unavailable');
      catalog = result.body; renderCatalog();
    } catch {
      if (attempt !== catalogGeneration) return;
      byId('catalog-error').hidden = false; byId('catalog-empty').hidden = true; byId('catalog-count').textContent = 'Не удалось обновить каталог';
    } finally { if (attempt === catalogGeneration) byId('service-grid').setAttribute('aria-busy', 'false'); }
  }
  async function loadEnvironment() {
    let publicInfo = {};
    try {
      const result = await request('/actuator/info', {}, false);
      if (result.ok) publicInfo = result.body.app || {};
    } catch { /* Login remains available when optional public metadata cannot be loaded. */ }
    registrationAllowed = publicInfo['registration-enabled'] === true;
    byId('account-mode').hidden = !registrationAllowed;
    byId('access-guide').hidden = publicInfo['classroom-accounts'] !== true;
    byId('account-hint').textContent = registrationAllowed
      ? 'Новый аккаунт получает роль клиента.'
      : 'Используйте логин и пароль для защиты, выданные командой.';
    document.querySelectorAll('.environment').forEach(node => {
      node.textContent = publicInfo.environment === 'prod' ? 'СЕРВЕРНАЯ ВЕРСИЯ' : 'УЧЕБНАЯ ВЕРСИЯ';
    });
    if (!registrationAllowed && registering) registrationMode(false);
  }
  function showAppointment(appointment) {
    selected = appointment; byId('appointment-id').value = appointment.id;
    byId('appointment-status').textContent = statuses[appointment.status] || appointment.status; byId('appointment-status').className = `status-pill ${appointment.status.toLowerCase()}`;
    byId('record-hint').textContent = `${appointment.title} · ${appointment.businessKey}${appointment.rejectionReason ? ` · Причина отказа: ${appointment.rejectionReason}` : ''}`; updateActionButtons();
  }
  async function loadAppointments() {
    const result = await request(resource); if (!result.ok) { showResult(result, 'Не удалось загрузить заявки'); return; }
    const list = byId('request-items'); list.replaceChildren();
    if (!result.body.length) list.append(element('p', 'muted', currentRole === 'CLIENT' ? 'У вас пока нет заявок. Выберите услугу и отправьте первое обращение.' : 'Новых обращений пока нет.'));
    for (const item of result.body) {
      const button = element('button', 'request-row'); button.type = 'button'; const copy = element('span', 'request-copy');
      copy.append(element('strong', '', item.title), element('small', '', `${item.businessKey}${currentRole !== 'CLIENT' ? ` · Клиент: ${item.client || 'историческая запись'}` : ''}${item.rejectionReason ? ` · Причина: ${item.rejectionReason}` : ''}`));
      button.append(copy, element('span', `request-status ${item.status.toLowerCase()}`, statuses[item.status] || item.status));
      button.addEventListener('click', () => run(async () => {
        const record = await request(`${resource}/${item.id}`); if (record.ok) showAppointment(record.body);
        showResult(record, 'Заявка выбрана', record.ok ? `${record.body.title} · ${statuses[record.body.status] || record.body.status}` : '');
      })); list.append(button);
    }
  }
  async function loadAdmin() {
    const results = await Promise.all([request('/api/v1/admin/overview'), request('/api/v1/admin/catalog')]);
    const failure = results.find(result => !result.ok); if (failure) { showResult(failure, 'Не удалось загрузить кабинет'); return; }
    if (currentRole !== 'ADMIN') return;
    const [overview, services] = results.map(result => result.body);
    byId('stat-published').textContent = overview.publishedServices; byId('stat-services').textContent = `из ${overview.services} в каталоге`;
    byId('stat-appointments').textContent = overview.appointments; byId('stat-requested').textContent = overview.requested;
    byId('stat-confirmed').textContent = overview.confirmed; byId('stat-rejected').textContent = `отклонено: ${overview.rejected}`;
    const list = byId('admin-services'); list.replaceChildren();
    for (const service of services) {
      const row = element('div', 'admin-service-row'), copy = element('div');
      copy.append(element('strong', '', service.title), element('small', '', `${service.company.name} · от ${money(service.priceFrom)}`));
      const button = element('button', 'button secondary', service.published ? 'Скрыть' : 'Опубликовать'); button.type = 'button'; button.dataset.publicationId = service.id;
      button.setAttribute('aria-label', `${service.published ? 'Скрыть' : 'Опубликовать'}: ${service.title}`);
      button.addEventListener('click', () => run(async () => {
        const path = `/api/v1/admin/catalog/${encodeURIComponent(service.id)}/publication`;
        const result = await request(path, { method: 'POST', body: { published: !service.published } }); addActivity('POST', path, result);
        if (result.ok) { await loadAdmin(); await loadCatalog(); }
        showResult(result, service.published ? 'Услуга скрыта' : 'Услуга опубликована', result.ok ? `${service.title}: ${service.published ? 'скрыта из каталога' : 'снова доступна в каталоге'}. Изменение сохранено.` : '');
      }));
      row.append(copy, element('span', `publication-state${service.published ? '' : ' hidden-state'}`, service.published ? 'Опубликована' : 'Скрыта'), button); list.append(row);
    } updateActionButtons();
  }
  function registrationMode(enabled) {
    if (enabled && !registrationAllowed) return;
    registering = enabled;
    byId('login-heading').textContent = enabled ? 'Создать аккаунт клиента' : 'Войти в Qorgau';
    byId('login-button').textContent = enabled ? 'Зарегистрироваться →' : 'Войти →';
    byId('account-mode').textContent = enabled ? 'Уже есть аккаунт? Войти' : 'Нет аккаунта? Зарегистрироваться';
    byId('account-hint').textContent = enabled
      ? 'Логин: 3–64 латинских символа, цифры, точка, дефис или подчёркивание. Пароль: от 8 символов. Роль — CLIENT.'
      : registrationAllowed ? 'Новый аккаунт получает роль клиента.' : 'Используйте логин и пароль для защиты, выданные командой.';
    byId('password').autocomplete = enabled ? 'new-password' : 'current-password'; byId('password').value = '';
    byId('login-form').action = enabled ? '/api/v1/auth/register' : '/api/v1/auth/login'; byId('login-result').hidden = true;
  }
  byId('login-form').addEventListener('submit', event => {
    event.preventDefault(); const credentials = { username: byId('username').value, password: byId('password').value };
    run(async () => {
      forgetSession(); const attempt = generation;
      if (registering) {
        const created = await request('/api/v1/auth/register', { method: 'POST', body: credentials }, false);
        if (!created.ok) { showResult(created, 'Не удалось зарегистрироваться'); byId('password').value = ''; return; }
        registrationMode(false);
      }
      const result = await request('/api/v1/auth/login', { method: 'POST', body: credentials }, false); byId('password').value = '';
      if (attempt !== generation) return;
      if (!result.ok) {
        addActivity('POST', '/api/v1/auth/login', result); showResult(result, 'Вход не выполнен');
        byId('login-feedback').textContent = `${result.status} ${result.body.code}: ${result.body.message}`; byId('login-feedback').className = 'inline-feedback error'; return;
      }
      accessToken = result.body.accessToken; expiresAt = Date.now() + result.body.expiresIn * 1000;
      // The successful login payload contains a JWT and is never sent to a renderer.
      let identity;
      try { identity = await request('/api/me'); } catch (error) { forgetSession(); throw error; }
      if (!identity.ok) { forgetSession(); showResult(identity, 'Не удалось проверить роль'); return; }
      currentUsername = identity.body.username; currentRole = ['ADMIN', 'STAFF', 'CLIENT'].find(role => identity.body.authorities.includes(`ROLE_${role}`));
      byId('session-time').textContent = '15:00'; byId('login-feedback').textContent = 'Сеанс длится 15 минут.'; byId('login-feedback').className = 'inline-feedback';
      updateIdentity(); showPage(currentRole === 'ADMIN' ? '/admin' : '/appointments');
      showResult(identity, 'Вход выполнен', `Добро пожаловать, ${currentUsername}. ${roles[currentRole]}.`);
      await loadCatalog(); if (currentRole === 'ADMIN') await loadAdmin(); else await loadAppointments();
    });
  });
  byId('account-mode').addEventListener('click', () => registrationMode(!registering));
  document.querySelectorAll('[data-account]').forEach(button => button.addEventListener('click', () => {
    registrationMode(false); const username = button.dataset.account;
    byId('username').value = username; byId('password').value = `${username}-dev`;
    byId('login-feedback').textContent = 'Учебный аккаунт выбран. Нажмите «Войти».'; byId('login-feedback').className = 'inline-feedback'; byId('login-button').focus();
  }));
  byId('create-form').addEventListener('submit', event => {
    event.preventDefault(); if (!selectedService()) return;
    run(async () => {
      const result = await request(resource, { method: 'POST', body: { businessKey: byId('business-key').value, title: byId('title').value, serviceId: bookingServiceId } });
      addActivity('POST', resource, result);
      if (result.ok) { showAppointment(result.body); newBusinessKey(); await loadAppointments(); }
      else if (result.status === 404) await loadCatalog();
      showResult(result, 'Заявка отправлена', result.ok ? `Обращение «${result.body.title}» отправлено. Статус: ${statuses[result.body.status]}.` : '');
    });
  });
  const itemPath = () => `${resource}/${encodeURIComponent(byId('appointment-id').value.trim() || '00000000-0000-0000-0000-000000000000')}`;
  byId('read-button').addEventListener('click', () => run(async () => {
    const path = itemPath(), result = await request(path); addActivity('GET', path, result); if (result.ok) showAppointment(result.body);
    showResult(result, 'Заявка найдена', result.ok ? `${result.body.title} · ${statuses[result.body.status] || result.body.status}` : '');
  }));
  byId('confirm-button').addEventListener('click', () => run(async () => {
    const path = `${itemPath()}/confirm`, result = await request(path, { method: 'POST' }); addActivity('POST', path, result);
    if (result.ok) { showAppointment(result.body); await loadAppointments(); }
    byId('transition-feedback').textContent = result.ok ? 'Обращение подтверждено. Клиент увидит новый статус.' : result.body.message; showResult(result, 'Заявка подтверждена');
  }));
  byId('reject-button').addEventListener('click', () => run(async () => {
    const path = `${itemPath()}/reject`, result = await request(path, { method: 'POST', body: { reason: byId('rejection-reason').value } }); addActivity('POST', path, result);
    if (result.ok) { showAppointment(result.body); await loadAppointments(); byId('rejection-reason').value = ''; }
    byId('transition-feedback').textContent = result.ok ? 'Заявка отклонена. Причина доступна клиенту.' : result.body.message; showResult(result, 'Заявка отклонена');
  }));
  byId('delete-button').addEventListener('click', () => run(async () => {
    const path = itemPath(), result = await request(path, { method: 'DELETE' }); addActivity('DELETE', path, result);
    if (result.ok) {
      selected = null; byId('appointment-id').value = ''; byId('appointment-status').textContent = 'НЕ ВЫБРАНА'; byId('appointment-status').className = 'status-pill';
      byId('record-hint').textContent = 'Заявка удалена из активного списка.'; await loadAppointments();
    } showResult(result, 'Заявка удалена');
  }));
  byId('check-permission-button').addEventListener('click', () => run(async () => {
    const path = itemPath(), before = selected?.status, result = await request(`${path}/confirm`, { method: 'POST' }); addActivity('POST', `${path}/confirm`, result);
    const check = await request(path); if (check.ok) showAppointment(check.body);
    showResult(result, 'Проверка прав', `${result.body.message}. ${check.ok ? `Статус ${before === check.body.status ? 'не изменился' : 'обновился'}: ${before} → ${check.body.status}.` : 'Не удалось повторно прочитать заявку.'}`);
  }));
  byId('logout').addEventListener('click', () => run(async () => {
    forgetSession(); byId('login-feedback').textContent = 'Вы вышли. Для продолжения войдите снова.'; byId('login-feedback').className = 'inline-feedback';
    const result = await request('/api/me'); addActivity('GET', '/api/me', result, 'После выхода · без токена');
    showResult(result, 'Выход выполнен', 'valid token required · Сеанс завершён. Для доступа к заявкам войдите снова.'); byId('username').focus();
  }));
  document.querySelector('a[href="#role-guide"]').addEventListener('click', event => {
    event.preventDefault();
    if (busy) return;
    showPage('/appointments');
    run(async () => { await loadAppointments(); byId('role-guide').scrollIntoView({ block: 'center' }); });
  });
  document.querySelectorAll('[data-route]').forEach(link => link.addEventListener('click', event => {
    if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    event.preventDefault(); if (busy) return;
    const route = link.dataset.route; showPage(route);
    if (route === '/admin' && currentRole === 'ADMIN') run(loadAdmin);
    else if (route === '/appointments' && accessToken) run(loadAppointments);
    else if (route === '/') loadCatalog();
  }));
  const syncLocation = () => {
    const path = window.location.pathname;
    showPage(['/appointments', '/admin'].includes(path) ? path : window.location.hash === '#login' ? '/#login' : '/', true);
    if (window.location.pathname === '/admin' && currentRole === 'ADMIN') run(loadAdmin);
    else if (window.location.pathname === '/appointments' && accessToken) run(loadAppointments);
  };
  window.addEventListener('popstate', syncLocation);
  window.addEventListener('hashchange', () => { if (window.location.hash === '#login') showPage('/#login', true); });
  byId('refresh-appointments').addEventListener('click', () => run(loadAppointments)); byId('refresh-admin').addEventListener('click', () => run(loadAdmin));
  byId('booking-service').addEventListener('change', () => { bookingServiceId = byId('booking-service').value; updateBooking(); });
  byId('service-search').addEventListener('input', renderServices);
  ['company-filter', 'format-filter', 'service-sort'].forEach(id => byId(id).addEventListener('change', renderServices));
  byId('reset-filters').addEventListener('click', () => {
    activeCategory = 'all'; byId('service-search').value = ''; byId('company-filter').value = 'all'; byId('format-filter').value = 'all'; byId('service-sort').value = 'recommended'; renderCatalog();
  });
  byId('retry-catalog').addEventListener('click', loadCatalog);
  byId('close-service-dialog').addEventListener('click', () => byId('service-dialog').close());
  byId('service-dialog').addEventListener('click', event => { if (event.target === byId('service-dialog')) byId('service-dialog').close(); });
  byId('dialog-book-button').addEventListener('click', () => bookService(dialogServiceId));
  setInterval(() => {
    if (!accessToken) return;
    const seconds = Math.max(0, Math.ceil((expiresAt - Date.now()) / 1000));
    byId('session-time').textContent = `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')} · из 15 минут`;
    if (!seconds) { forgetSession(); byId('login-feedback').textContent = 'Сеанс истёк. Войдите снова.'; }
  }, 1000);
  newBusinessKey(); updateIdentity(); syncLocation(); loadEnvironment(); loadCatalog();
})();
