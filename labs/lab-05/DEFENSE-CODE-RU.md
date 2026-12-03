# Appointment Lab 5: как показать и объяснить код

Проверено по текущим исходникам 28.11.2026. Это сценарий объяснения реализации, а не гарантия оценки. На защите показывай конкретную проверку и результат; если функции нет, прямо называй это ограничением.

## 1. Что сказать в начале — примерно 40 секунд

> Это продолжение моего Appointment из предыдущих лабораторных. Клиент входит в аккаунт, отправляет заявку и видит только свои записи. Сотрудник видит общую очередь, подтверждает заявку или отклоняет её с причиной. Клиент может удалить свою необработанную или отклонённую заявку. Вход использует BCrypt и JWT, а доступ проверяется на сервере. Интерфейс состоит из страницы входа и рабочей страницы. PostgreSQL хранит данные, Flyway управляет схемой. Регистрацию, владение заявками, отказ и удаление я добавил как расширения учебной версии.

Важное уточнение про задание: исходный Lab 5 прямо требует **два пользователя в памяти и отсутствие таблицы аккаунтов/Flyway V2 для аккаунтов**. В текущей версии есть регистрация и `registered_account`, поэтому эта часть **не соответствует буквальному ограничению задания**. Это функциональное расширение, которое нужно согласовать с преподавателем. Наличие тестов не отменяет это отличие.

Есть и другие отличия: сейчас STAFF не создаёт заявки, хотя исходное задание оставляет создание доступным обеим ролям; интерфейс скрывает действие сотрудника от клиента, хотя задание требует показать клиенту `403` прямо на странице. Серверный запрет `403` проверяется тестами и вручную через API. Это не равнозначно выполнению требования к кнопке в интерфейсе.

## 2. Карта проекта, которую нужно понимать

```text
index.html + auth.css + auth.js
        │ fetch: JSON / Authorization: Bearer …
        ▼
SecurityConfig — проверяет токен и доступ по URL/HTTP-методу
        ▼
Controller — принимает HTTP-запрос, проверяет DTO, берёт Authentication
        ▼
AppointmentService — операции, права на методы и транзакции
        ├── domain — допустимые состояния и переходы
        └── persistence — Hibernate/JDBC → PostgreSQL
```

`domain` содержит бизнес-модель без Spring и SQL. `handler` содержит HTTP-обработчики и сервис. `persistence` работает с базой. `config` соединяет компоненты и задаёт безопасность. Не называй архитектуру идеально изолированной: например, `AppointmentRequests` сейчас возвращает DTO `AppointmentSummary` из `handler`.

В IntelliJ нажми **Shift дважды**, введи имя класса; **Ctrl+G** открывает нужную строку. Дальше указаны точные места для показа.

## 3. Маршрут по коду

### Остановка 1. Где находятся две страницы

Открой [index.html][html-login]: контейнер `login-page` — вход и переключение на регистрацию. Затем [рабочий контейнер][html-work]: `appointments-page` — список, создание, просмотр и действия.

Дальше покажи [showPage в auth.js][js-route] и [PageController][page-controller].

Что сказать:

> У меня два адреса — `/` и `/appointments`. Оба используют один HTML-документ. JavaScript переключает видимость разделов и меняет адрес через History API. Spring перенаправляет обработку `/appointments` на `index.html`. Перезагрузка страницы очищает вход, потому что токен хранится только в памяти JavaScript.

Это **два экрана и маршрута в одной HTML-оболочке**, а не два отдельных HTML-файла. Сам HTML общедоступен; данные защищаются в API.

В [auth.css][css] покажи `:root` с переменными цветов и шрифтов, правила расположения блоков через grid и media queries для узкого экрана. Что сказать: «HTML задаёт структуру, CSS — внешний вид и адаптацию, JavaScript — обработчики действий и запросы». CSS не проверяет права доступа.

### Остановка 2. Что делает фронт при входе

Открой [обработчик формы][js-login], затем [общую функцию request][js-request].

Порядок действий:

1. `event.preventDefault()` отменяет обычную отправку формы браузером.
2. В режиме регистрации выполняется `POST /api/v1/auth/register`.
3. Затем выполняется `POST /api/v1/auth/login` с введёнными данными.
4. Успешный `accessToken` сохраняется в переменной, а не в хранилище браузера.
5. `GET /api/me` возвращает имя и права, полученные сервером из проверенного токена.
6. Открывается рабочая страница и загружается список записей.

Главные строки:

```javascript
let accessToken = null;
// В request():
if (authenticated && accessToken) headers.Authorization = `Bearer ${accessToken}`;
```

Что сказать:

> Фронт отправляет логин и пароль серверу. Сам фронт не решает, правильный ли пароль, и не назначает роль. Токен передаётся в заголовке Authorization. Успешный ответ входа не выводится в интерфейсе, поскольку содержит токен.

Покажи [заполнение списка][js-list]: значения выводятся через `textContent`. Это позволяет показывать пользовательский текст без интерпретации его как HTML. Не утверждай, что это доказывает защиту от всех видов XSS.

### Остановка 3. Как сервер проверяет пароль

Открой [AuthController.login][auth-login], [DevUsersConfig][dev-users] и [AuthenticationConfig][auth-config].

```java
Authentication authentication = authenticationManager.authenticate(
        UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
return new LoginResponse(tokens.issue(authentication), "Bearer", TokenService.LIFETIME.toSeconds());
```

Что сказать:

> Контроллер передаёт непроверенные данные AuthenticationManager. DaoAuthenticationProvider загружает пользователя и через PasswordEncoder проверяет пароль по BCrypt-хешу. Только после успешной проверки выдаётся токен. Если это учебный пользователь, он берётся из памяти; иначе — из таблицы зарегистрированных аккаунтов.

`PasswordEncoderFactories.createDelegatingPasswordEncoder()` использует BCrypt по умолчанию и сохраняет идентификатор алгоритма в начале хеша, например `{bcrypt}`. BCrypt — **хеширование, не шифрование**: пароль не расшифровывают, а проверяют через `matches` внутри провайдера. Соль позволяет одинаковым паролям иметь разные хеши.

Учебные аккаунты доступны в `dev`: `client / client-dev` и `employee / employee-dev`. Пароли этих демонстрационных аккаунтов известны намеренно; они не подходят для реального развёртывания.

### Остановка 4. Регистрация и собственные учётные данные

Открой [RegistrationController.register][register], [RegisterRequest][register-dto] и [RegisteredAccounts][accounts].

Что показать:

- `@Valid` проверяет DTO: имя 3–64 символа, допустимый набор символов; пароль минимум 8 символов.
- Дополнительно контролируется максимум **72 байта UTF-8**, поскольку для BCrypt важны байты, а не только число символов.
- `encoder.encode(...)` выполняется **до** сохранения в базу.
- SQL использует `?` для значений. Имя схемы поступает из конфигурации и отдельно проверяется.
- Повторное или зарезервированное имя даёт `409`.
- При загрузке аккаунта сервер назначает `.roles("CLIENT")`.

Что сказать:

> Зарегистрированный пользователь всегда становится клиентом. В DTO регистрации нет поля роли, а RegisteredAccounts задаёт CLIENT на сервере. Добавление `role: STAFF` в JSON не даёт права сотрудника. Создания сотрудников через публичную регистрацию нет.

`@Profile("dev")` отключает компонент регистрации вне dev, но не отменяет SQL-миграции. Поэтому нельзя говорить, что профиль автоматически убирает таблицу аккаунтов или устраняет отличие от задания.

### Остановка 5. Что находится в JWT и как проверяется подлинность

Открой [TokenService.issue][token], [JwtConfig.jwtDecoder][decoder] и [JwtProperties][jwt-properties].

| Поле | Что означает |
| --- | --- |
| `iss` | Кто выпустил токен: `appointment` |
| `sub` | Имя вошедшего пользователя |
| `iat` | Время выпуска |
| `exp` | Срок действия: выпуск плюс 15 минут |
| `roles` | Роли, например `CLIENT`, без префикса `ROLE_` |

Что сказать:

> JWT подписывается HS256. Подпись защищает от незаметной подмены содержимого. Декодер проверяет подпись, алгоритм, issuer и временные ограничения. Содержимое JWT не зашифровано, поэтому пароль туда не помещается.

Покажи [prod-настройку секрета][prod-yaml]: `${CSS_JWT_SECRET}` без значения по умолчанию. В dev используется отдельный известный учебный ключ. Проверка длины ключа находится в `JwtProperties`. У стандартной проверки времени есть допуск на расхождение часов; не обещай отклонение ровно в ту же миллисекунду, когда таймер интерфейса дошёл до нуля.

### Остановка 6. Кто имеет право делать запросы

Открой [SecurityConfig][security]. Это центральный файл для объяснения Lab 5.

| Действие | CLIENT | STAFF | Без токена |
| --- | --- | --- | --- |
| Вход; регистрация в dev | Доступны | Доступны | Доступны |
| Создать заявку | Да | 403 | 401 |
| Список и чтение | Только свои | Все активные | 401 |
| Подтвердить / отказать | 403 | Да, если статус допускает | 401 |
| Удалить | Свои REQUESTED/REJECTED | 403 | 401 |

Сначала показывай узкие правила `confirm`, `reject`, `DELETE`, создание; потом общее `/api/v1/**`. **Применяется первое совпавшее правило**. Если поставить общее правило выше, оно может разрешить младшей роли действие сотрудника.

Покажи конвертер `roles` → `ROLE_`. `hasRole("STAFF")` проверяет authority `ROLE_STAFF`, поэтому преобразование необходимо.

Что сказать:

> Authentication отвечает на вопрос «кто вошёл», authorization — «что ему разрешено». Без действительного токена API отвечает 401. Если личность подтверждена, но роли недостаточно, отвечает 403. Открытый адрес рабочей HTML-страницы сам по себе не даёт доступ к данным.

Покажи `STATELESS`: сервер не использует HTTP-сессию для входа. Form login и HTTP Basic отключены. CSRF отключён при текущей схеме с явно установленным Bearer-заголовком без cookie-аутентификации. Если перейти на cookies, это решение нужно пересмотреть.

### Остановка 7. Откуда берутся владелец и сотрудник

Открой [создание в AppointmentController][create], [confirm][confirm-controller] и [проверку владельца в сервисе][ownership].

Что сказать:

> Владелец заявки и сотрудник, который принимает решение, берутся из Authentication.getName(). Это имя из проверенного токена. Клиент не может просто вписать чужое имя в тело запроса и стать владельцем или сотрудником.

При создании сервер генерирует UUID. `businessKey` — отдельный уникальный деловой номер. UUID — технический идентификатор для точного выбора записи в API, например `/appointments/{id}`. Знание UUID не даёт права чтения.

В `getFor` сначала проверяется, что запись активна, затем владение для клиента. Для чужого UUID клиент получает `404`, как для отсутствующей записи. Сотрудник читает общую очередь. В [AppointmentRequests.list][request-storage] видно условие `o.client_username=?` для клиента и `deleted_at IS NULL` для всех списков.

Уточнение про границы: HTTP-контроллер вычисляет признак сотрудника из `Authentication`. Методы чтения сервиса сейчас принимают имя и boolean-параметр от контроллера; не называй каждый внутренний метод сервиса самостоятельной полной границей авторизации.

### Остановка 8. Создание и транзакция

Открой [AppointmentService.request][request-service].

```java
@Transactional
@PreAuthorize("hasRole('CLIENT')")
public Appointment request(AppointmentId id, String businessKey, String title, String client) {
    Appointment appointment = register(id, businessKey, title);
    requests.assign(id, client);
    return appointment;
}
```

Что сказать:

> Создание записи и сохранение её владельца входят в одну транзакцию. Либо сохраняются обе части, либо при ошибке происходит откат. @PreAuthorize проверяет роль на входе в метод сервиса; @EnableMethodSecurity включает эту проверку.

Здесь Hibernate и JdbcTemplate используют один настроенный DataSource и транзакционный менеджер JPA, поддерживающий JDBC-доступ. Не объясняй атомарность тем, что «оба запроса просто идут подряд».

Вызов `register()` из `request()` идёт внутри того же объекта: его собственная аннотация не создаёт новую перехватываемую транзакцию. В данном сценарии транзакция уже открыта на внешнем `request()`. Старые методы `register`, `get`, `move`, `insertTwice` остались от предыдущих лабораторных; текущие HTTP-операции используют защищённые методы. `move()` сам по себе не обновляет строку БД.

### Остановка 9. Подтверждение и отказ

Открой [confirm/reject в сервисе][transitions], затем [AppointmentPolicy][policy] и [условное обновление Hibernate][update-status].

```text
REQUESTED ──подтверждение──> CONFIRMED
REQUESTED ──отказ──────────> REJECTED
CONFIRMED ──правило модели─> COMPLETED
```

Что сказать:

> Роль сотрудника ещё не означает, что разрешён любой переход. Сначала проверяется роль, затем бизнес-правило. Подтверждать или отклонять можно только REQUESTED. Повторное решение даёт 409. Причина отказа обязательна и ограничена 500 символами; имя сотрудника сохраняется вместе с ней.

`CONFIRMED → COMPLETED` есть в доменной модели, но отдельного HTTP-метода и кнопки завершения сейчас нет.

В Hibernate покажи условие:

```sql
where a.id = :id and a.status = :expected and a.deletedAt is null
```

Объяснение: обновление проходит, только если запись ещё в ожидаемом состоянии и не удалена. Если её уже изменил другой запрос, число обновлённых строк не равно одному и сервис сообщает конфликт. Это конкретная защита от перезаписи устаревшего статуса, а не доказательство отсутствия любых проблем параллельности.

Отказ и запись его причины выполняются в одной транзакции. Уведомление сейчас — запись в лог, без отправки email/SMS или HTTP во внешний сервис. Лог не является полноценным транзакционным журналом аудита: он может быть записан до коммита БД.

### Остановка 10. Что означает «удалить»

Открой [AppointmentService.deleteOwn][delete-service] и [AppointmentRequests.deleteOwn][delete-storage].

Что сказать:

> Удаление мягкое: устанавливается deleted_at. Из активного интерфейса запись исчезает, чтение через API даёт 404, но строка и причина отказа остаются в базе. Удалять можно только собственные REQUESTED или REJECTED. Подтверждённые и завершённые заявки удалить нельзя.

В самом UPDATE проверяются UUID, отсутствие отметки удаления, допустимый статус и владелец. Поэтому это не только проверка до запроса: условия повторяются в атомарном изменении БД. Сотруднику DELETE запрещён по роли. Восстановления удалённых записей в интерфейсе/API нет.

### Остановка 11. Ошибки и структура базы

Открой [SecurityErrorHandlers][filter-errors], [AppointmentErrorAdvice][advice] и [CorrelationIdFilter][correlation].

Что сказать:

> Ошибка токена может возникнуть до контроллера, в фильтрах, поэтому для неё есть отдельные AuthenticationEntryPoint и AccessDeniedHandler. Ошибки контроллера и бизнес-операций обрабатывает advice. В обоих случаях клиент получает code, message и correlationId.

| HTTP | Пример |
| --- | --- |
| 400 | Пустое название, неверный UUID, пустая причина отказа |
| 401 | Неверные данные входа; отсутствующий, повреждённый или просроченный токен |
| 403 | Клиент пытается подтвердить заявку |
| 404 | Нет записи; клиент запросил чужую или удалённую |
| 409 | Занятое имя/ключ; запрещённый переход или удаление |
| 500 | Неожиданная ошибка; внутренние подробности клиенту не выдаются |

Неверное имя и неверный пароль возвращают одинаковое сообщение `bad username or password`. Correlation ID связывает запрос и ответ; он не заменяет аутентификацию и не является доказательством личности.

Открой миграции:

- [V1][v1] — исходная таблица appointment; UUID, уникальный business_key, статус.
- [V2][v2] — зарегистрированные аккаунты и хеши паролей; расширение за рамками исходного задания.
- [V3][v3] — связь заявки с владельцем.
- [V4][v4] — REJECTED, причина, сотрудник и deleted_at.

В [application.yaml][base-yaml] `ddl-auto: validate`: Hibernate проверяет соответствие схемы, а не создаёт её вместо Flyway. Старые миграции не переписываются. Удалённая заявка остаётся в таблице, поэтому её уникальный businessKey остаётся занятым. Старые записи без владельца видны только сотруднику.

### Остановка 12. Доказательства в тестах

Начни с [SecurityControllerTest][slice-tests]. В тесте запрета клиенту подтверждать заявку проверяется и `403`, и отсутствие вызова сервиса. Это доказывает блокировку до бизнес-операции, а не только красивый ответ.

Затем открой [SecurityIntegrationTest][integration-tests]. Здесь есть полноценный Spring-контекст, настоящие токены и PostgreSQL. Покажи:

| Проверяемое поведение | Где открыть |
| --- | --- |
| Хеш пароля, собственные данные входа, невозможность назначить себе STAFF | [тест регистрации][test-register] |
| Два клиента видят только свои заявки, сотрудник принимает заявку | [тест владения][test-owner] |
| Отказ с причиной, ограничения ролей, чужое удаление, сохранение истории | [тест отказа и удаления][test-reject] |
| REQUESTED удаляется, CONFIRMED не удаляется | [тест состояний удаления][test-delete] |
| Прямой вызов confirm через Spring-сервис тоже проверяет роль | [тест метода сервиса][test-method] |
| Алгоритм, claims, 15 минут, неверная подпись/issuer/время | [TokenServiceTest][token-tests] |

MVC-тесты используют тестовую JWT-аутентификацию и моки зависимостей; они не доказывают проверку криптографической подписи. Для подписи есть TokenServiceTest, а для связанного сценария входа и прав — интеграционные тесты. Тестовая схема [appointment_lab5_test][test-yaml] отделена от рабочей appointment_midterm.

На 28.11.2026 сохранённые XML-отчёты Surefire показывают **73 теста, 0 ошибок, 0 падений, 0 пропусков**. При подготовке этого руководства тесты повторно не запускались: были сверены исходники и имеющиеся отчёты.

Чтобы получить новый результат из корня проекта:

```powershell
.\labs\lab-05\tools\run.ps1 -Task verify
```

## 4. Что показать в браузере — 5–7 минут

1. Запусти `.\labs\lab-05\tools\run.ps1`, если сервер ещё не работает. Открой [сайт](http://localhost:8080/). Второй процесс на том же порту запускать не нужно.
2. Зарегистрируй отдельный аккаунт для демонстрации. Покажи имя и роль CLIENT, отсутствие сырого JWT в интерфейсе.
3. Создай две заявки с разными businessKey. Покажи REQUESTED, появившийся UUID и список.
4. Выйди. Покажи 401 от запроса без токена. Войди как `employee / employee-dev`.
5. Найди заявки по имени демонстрационного клиента. Первую подтверди, вторую отклони с причиной.
6. Вернись в аккаунт клиента, обнови список: одна CONFIRMED, другая REJECTED с объяснением.
7. Удали REJECTED: 204 и исчезновение из списка. CONFIRMED остаётся, удаление через API для неё даёт 409. Кнопка в интерфейсе для этого состояния отключена.
8. Для доказательства серверного 403 открой тест `juniorCannotConfirmEvenWhenJsonClaimsSenior` либо выполни ручной API-запрос с токеном клиента. Скрытая кнопка сама по себе не доказывает запрет. Требование исходного задания показать 403 непосредственно на странице сейчас остаётся отличием.

Для отдельного ручного показа **401 и 403 без печати токена** можно использовать PowerShell. В `Read-Host` вставь UUID первой демонстрационной, уже подтверждённой заявки. `-SkipHttpErrorCheck` здесь не нужен, поэтому блок работает и в Windows PowerShell 5.1.

```powershell
$demoBase = 'http://localhost:8080'
$demoId = [guid]::Parse((Read-Host 'UUID демонстрационной заявки'))
$demoLogin = @{ username = 'client'; password = 'client-dev' } | ConvertTo-Json
$demoSession = Invoke-RestMethod -Method Post -Uri "$demoBase/api/v1/auth/login" `
    -ContentType 'application/json' -Body $demoLogin
$demoHeaders = @{ Authorization = "Bearer $($demoSession.accessToken)" }

# 401: запрос без токена.
try {
    Invoke-RestMethod -Method Get -Uri "$demoBase/api/v1/appointments/$demoId"
} catch {
    [int]$_.Exception.Response.StatusCode
    $_.ErrorDetails.Message
}

# 403: роль CLIENT не имеет права подтверждать даже при знании UUID.
try {
    Invoke-RestMethod -Method Post -Uri "$demoBase/api/v1/appointments/$demoId/confirm" `
        -Headers $demoHeaders
} catch {
    [int]$_.Exception.Response.StatusCode
    $_.ErrorDetails.Message
}

Remove-Variable demoSession, demoHeaders, demoLogin
```

Ожидаемый запрет подтверждения срабатывает в фильтре до чтения записи и не должен менять статус. Этот блок предназначен для ручной демонстрации; при написании руководства он не выполнялся. Используй демонстрационную подтверждённую запись, а не чужие реальные данные.

## 5. Короткие ответы на частые вопросы

**Почему нельзя просто разрешить любые пароли?** Тогда аккаунты перестанут подтверждать личность. У нас можно выбрать свои данные при регистрации, но при следующем входе пароль должен совпасть.

**Если изменить роль в JavaScript или включить скрытую кнопку?** Изменится интерфейс. Право на сервере берётся из проверенного JWT, затем проверяется правилом URL и для изменяющих операций аннотацией сервиса.

**Почему CLIENT в токене, но ROLE_CLIENT в Spring?** Такой формат выбрали для claims; конвертер добавляет префикс, который ожидает hasRole.

**Зачем и URL-правила, и @PreAuthorize?** Фильтр блокирует HTTP-запрос до контроллера. Аннотация защищает соответствующую операцию при вызове Spring-сервиса другим компонентом. Это работает при вызове через Spring-прокси, а не при `new AppointmentService(...)` или внутреннем вызове метода того же объекта.

**Можно украсть и использовать JWT?** Bearer означает, что владение токеном даёт доступ до окончания срока его действия. Хранение только в памяти уменьшает длительное сохранение токена в браузере, но не устраняет все риски. Для реального внешнего доступа нужен HTTPS; текущая демонстрация локальная HTTP.

**Logout отзывает токен на сервере?** Нет. Он очищает переменную браузера. Скопированный ранее токен остаётся действительным до истечения срока. Списка отзыва и refresh-токена нет.

**Почему после F5 снова вход?** Переменная JavaScript создаётся заново. Это ожидаемое следствие отказа от постоянного хранения токена.

**Зачем getName, если есть поле имени в форме?** Форму заполняет пользователь, её значения нельзя считать подтверждённой личностью. Authentication сформирован сервером после проверки токена.

**Почему 404 для чужой записи?** Операция не раскрывает клиенту, существует ли недоступная ему запись. Его список также фильтруется по владельцу.

**Зачем UUID и businessKey одновременно?** UUID — стабильный технический адрес записи. businessKey — деловой уникальный номер, унаследованный от предыдущих лабораторных. Это разные назначения.

**Почему удаление оставляет строку?** Это выбранная семантика мягкого удаления: убрать заявку из активной работы, сохранить сведения о ней. Полноценного журнала всех изменений и восстановления пока нет.

**Где дата, время приёма и свободные слоты?** Пока реализован учебный процесс заявки с названием, состоянием и владельцем. Расписания, часовые интервалы и проверка занятости не реализованы. Не называй текущую версию законченной системой бронирования времени.

**Что будет в prod?** Dev-пользователи и обработчик регистрации там не включаются. [ProdAuthConfig][prod-auth] отклоняет вход по логину/паролю: полноценное production-хранилище идентификации не реализовано. Существующий JWT-декодер остаётся; не говори, что профиль вообще выключает все API.

**Почему таблица пользователей, если её запрещает задание?** Это добавленная регистрация по изменённым требованиям проекта. Без согласования расширения нельзя заявлять полное соответствие Lab 5. Профиль dev и успешные тесты не отменяют этот пункт.

**Это уже готово к публикации?** Это локальный учебный прототип. Нет production-входа, восстановления пароля, управления сотрудниками, серверного отзыва JWT или расписания. Не приписывай ему эти возможности.

## 6. Аннотации и конструкции, о которых могут спросить

| В коде | Объяснение простыми словами |
| --- | --- |
| `@RestController` | Методы принимают HTTP-запросы и возвращают данные, обычно JSON |
| `@PostMapping`, `@GetMapping`, `@DeleteMapping` | Какой HTTP-метод и адрес вызывает метод Java |
| `@RequestBody` | Преобразовать JSON запроса в объект Java |
| `@PathVariable` | Получить значение из пути, например UUID |
| `@Valid`, `@NotBlank`, `@Size` | Проверить ограничения данных до выполнения обработчика |
| `@Service`, `@Repository` | Обозначить компоненты приложения и слой доступа к данным |
| Параметры конструктора | Spring передаёт зависимости; объект не создаёт их вручную |
| `@Transactional` | Выполнить изменения в границах транзакции |
| `@PreAuthorize` | Проверить разрешение перед вызовом метода через Spring-прокси |
| `@Bean` | Зарегистрировать возвращаемый объект как компонент Spring |
| `@Profile("dev")` | Включить компонент только при активном профиле dev |
| `record` | Компактный тип для данных; например DTO запроса/ответа |
| `sealed interface` | Ограничить набор реализаций; у AppointmentStatus известны варианты состояний |
| `@ApiResponse`, `@Operation` | Описание API для OpenAPI/Swagger; сами эти аннотации не обеспечивают доступ или обработку ошибок |

Покажи [AppointmentStatus][statuses]: состояния представлены вложенными record-типами, а `token()` переводит их в строки для хранения и ответа. В модели нет зависимости от Spring Security: кто имеет право менять статус и какой переход вообще допустим — разные проверки.

## 7. Что выучить, если времени мало

Открой по порядку **SecurityConfig → AuthController → TokenService → AppointmentController → AppointmentService → AppointmentRequests → SecurityIntegrationTest**. Для фронта добавь **index.html → auth.js**. У каждого файла объясни одну ответственность и покажи строку, которая действительно выполняет её.

Для каждой операции отвечай по одной схеме: **кто вызывает → какой HTTP-запрос → где проверяются права → что меняется в базе → какой ответ → каким тестом это подтверждается**. Если можешь провести по этому пути создание, подтверждение, отказ и удаление, у тебя есть предметное объяснение кода.

[html-login]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/static/index.html:12>
[css]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/static/auth.css:1>
[statuses]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/domain/AppointmentStatus.java:3>
[html-work]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/static/index.html:54>
[js-route]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/static/auth.js:63>
[page-controller]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/PageController.java:8>
[js-login]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/static/auth.js:203>
[js-request]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/static/auth.js:110>
[js-list]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/static/auth.js:20>
[auth-login]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/AuthController.java:37>
[dev-users]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/config/DevUsersConfig.java:18>
[auth-config]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/config/AuthenticationConfig.java:10>
[register]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/RegistrationController.java:37>
[register-dto]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/RegisterRequest.java:7>
[accounts]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/persistence/RegisteredAccounts.java:25>
[token]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/TokenService.java:30>
[decoder]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/config/JwtConfig.java:33>
[jwt-properties]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/config/JwtProperties.java:9>
[prod-yaml]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/application-prod.yaml:9>
[security]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/config/SecurityConfig.java:23>
[create]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/AppointmentController.java:52>
[confirm-controller]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/AppointmentController.java:128>
[ownership]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/AppointmentService.java:45>
[request-storage]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/persistence/AppointmentRequests.java:29>
[request-service]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/AppointmentService.java:37>
[transitions]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/AppointmentService.java:80>
[policy]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/domain/AppointmentPolicy.java:4>
[update-status]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/persistence/AppointmentHibernate.java:69>
[delete-service]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/AppointmentService.java:94>
[delete-storage]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/persistence/AppointmentRequests.java:53>
[filter-errors]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/config/SecurityErrorHandlers.java:26>
[advice]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/handler/AppointmentErrorAdvice.java:32>
[correlation]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/config/CorrelationIdFilter.java:18>
[v1]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/db/migration/V1__create_appointment.sql:1>
[v2]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/db/migration/V2__create_registered_account.sql:1>
[v3]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/db/migration/V3__appointment_request_owner.sql:1>
[v4]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/db/migration/V4__rejection_and_deletion.sql:1>
[base-yaml]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/resources/application.yaml:14>
[slice-tests]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/java/kz/study/appointment/handler/SecurityControllerTest.java:97>
[integration-tests]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/java/kz/study/appointment/handler/SecurityIntegrationTest.java:24>
[test-register]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/java/kz/study/appointment/handler/SecurityIntegrationTest.java:42>
[test-owner]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/java/kz/study/appointment/handler/SecurityIntegrationTest.java:99>
[test-reject]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/java/kz/study/appointment/handler/SecurityIntegrationTest.java:132>
[test-delete]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/java/kz/study/appointment/handler/SecurityIntegrationTest.java:170>
[test-method]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/java/kz/study/appointment/handler/SecurityIntegrationTest.java:192>
[token-tests]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/java/kz/study/appointment/handler/TokenServiceTest.java:29>
[test-yaml]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/test/resources/application-test.yaml:3>
[prod-auth]: <C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-05/src/main/java/kz/study/appointment/config/ProdAuthConfig.java:13>
