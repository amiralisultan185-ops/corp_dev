# Проверка всех критериев курсового проекта — 14.12.2026

**Итог: все требования пока не выполнены.** Проверены все 80 нумерованных пунктов присланного задания. Ниже сохранены отдельные результаты по каждому пункту, включая условные и неподтверждённые. Это проверка соответствия заданию, а не расчёт оценки и не полный аудит безопасности.

Исходник: [прикреплённое задание](<C:/Users/Амир/.codex/attachments/899e6446-840e-4f6d-9255-0026d06724f6/Вставленный текст.txt>). Для сверки точного текста и строк сохранена [матрица JSON](../../outputs/course-audit-2026-12-14/criteria-review.json).

## Сводка

| Статус | Пунктов |
| --- | --- |
| Выполнено | 55 |
| Частично | 10 |
| Не выполнено | 10 |
| Не подтверждено | 2 |
| Условный пункт / не применяется сейчас | 3 |

Статус «частично» означает, что составной пункт выполнен не целиком или реализация отличается от точной формулировки. «Не подтверждено» не означает отсутствия результата: доказательство получить не удалось. Статус frontend учитывает текущий исходный код, новые серверные тесты и отдельный браузерный протокол от 13.12; он не означает нового полного UI-прогона 14.12.

## Выполненные проверки

- На отдельной новой PostgreSQL-базе: `mvn -B -ntp verify` — **112 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**. Java для этой сборки — JBR 21.0.5.
- При обычном вызове `java -version` в текущем окружении обнаружена **Java 1.8.0_401**; helper использует Java 21 отдельно.
- Свежие live HTTP-проверки на 8081: **35 проверок, 31 совпадение с ожиданиями, 4 несовпадения**. Все четыре несовпадения относятся к двум Actuator paths в двух режимах авторизации.
- Собран отдельный образ `qorgau:course-audit-20261214` из текущего рабочего дерева. Старые образы не заменялись.
- Временный Docker-контейнер `prod` подключился к отдельной базе через `host.docker.internal`, применил V1–V5 с нуля, дал health **200 UP**, `/actuator/env` и `/actuator/heapdump` **404**, frontend **200**. UID — **10001**, jar есть, Maven и `/src` отсутствуют.
- В этом же prod-контейнере вход `client`, `employee`, `admin` даёт **401**: ProdAuthConfig отвергает все credentials.
- Публичный GitHub PR API с `state=all` вернул `[]`. Последние два Actions runs от 10.12 успешны; они проверяли прежние коммиты, не новые незакоммиченные изменения Qorgau.
- Чтение Jira заблокировано: Rovo Search — исчерпан лимит, прямое чтение MD-3 — 401.

## Что мешает считать проект готовым

1. Отдельного Maven-модуля domain нет. Дополнительно отсутствует пакет dto и есть зависимость persistence от DTO в handler.
2. В `prod` отсутствует рабочая авторизация. Простой деплой текущего контейнера не даст выполнить вход и показ ролей.
3. Публичный Render web service/PostgreSQL, URL и дата создания серверной БД не подтверждены; deploy-job отсутствует.
4. `/actuator/beans` и `/actuator/shutdown` возвращают 401 без JWT, 403 с CLIENT вместо 404. Закрытые данные при этом не раскрываются: несоответствие касается требуемого HTTP-контракта.
5. Обычная команда java использует Java 8. Для защиты нужно обеспечить требуемый Java 21 в выбранном терминале/IDE.
6. PR не найдены, текущая ветка без Jira Story ID, новые файлы и изменения ещё не закоммичены. Наличие полноценной Jira-доски не удалось проверить.
7. По просьбе пользователя добавлены ADMIN, registration/account table, list/delete/reject и каталог. Это расширения сверх строгих ограничений задания. Согласование с преподавателем не установлено.
8. После согласования объёма и успешного публичного запуска нужно зафиксировать финальную версию и соблюдать freeze. Не включать отдельный untracked Secure Notes (quiz-2) в PR курсового.

## Полная матрица 80 пунктов

### Git

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Git.1 | Выполнено | **Один репозиторий весь семестр**. Есть история Appointment с сентября 2026; текущий продукт собирается из этого же репозитория. | [Git: состояние, ветка, история](../../outputs/course-audit-2026-12-14/git-evidence.txt) |
| Git.2 | Частично | **Java 21, содержательный первый commit и история продукта**. Первый commit: Implement appointment status rules and tests; история есть. Обычная java -version показывает 1.8.0_401. Helper и новая Maven-проверка используют JBR 21.0.5. | [Git: состояние, ветка, история](../../outputs/course-audit-2026-12-14/git-evidence.txt), [Java: helper vs PATH](../../outputs/course-audit-2026-12-14/environment.txt), [Новый Maven verify](../../outputs/course-audit-2026-12-14/maven-verify.log) |
| Git.3 | Частично | **Ветка по Jira Story и pull перед началом**. Текущая codex/lab-06-integrations-docker-ci не содержит Story ID. В reflog есть старый pull origin master, но pull перед каждой работой не подтверждён. | [Git: состояние, ветка, история](../../outputs/course-audit-2026-12-14/git-evidence.txt) |
| Git.4 | Не выполнено | **PR для каждой лабораторной, Story ID, checklist и review**. Публичный GitHub API для state=all вернул []; PR, checklist на PR и review не подтверждены. | [GitHub PR API snapshot](../../outputs/course-audit-2026-12-14/github-pulls.json) |
| Git.5 | Частично | **Отсутствие секретов, .env и target в Git**. В tracked HEAD не найдены .env/target и явные сигнатуры private keys, GitHub/AWS tokens. Prod читает секреты из env. Полный поиск секретов по всей истории не выполнен; .env не добавлен в .gitignore. | [Git: состояние, ветка, история](../../outputs/course-audit-2026-12-14/git-evidence.txt), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java) |
| Git.6 | Выполнено | **Один продукт, без второго backend и замены starter**. Root POM собирает один текущий Java backend. Старые lab-папки — снимки того же продукта. Отдельный Secure Notes в labs/quiz-2 пока untracked и исключён из Docker; не включать его в PR курсового. | [Maven модули](../../pom.xml), [Git: состояние, ветка, история](../../outputs/course-audit-2026-12-14/git-evidence.txt) |

### Jira

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Jira.1 | Не подтверждено | **Доска команды с первой недели**. Подключённый сайт обнаружен, но Rovo Search исчерпал лимит, прямой запрос MD-3 вернул 401. Доска и дата начала работы не проверены. | [Ограничения Jira](../../outputs/course-audit-2026-12-14/external-checks.json) |
| Jira.2 | Не подтверждено | **На story записаны кто, что и критерий завершения**. Получить описание и состояние story через доступный Jira API не удалось; наличие корректных stories не подтверждено и не опровергнуто. | [Ограничения Jira](../../outputs/course-audit-2026-12-14/external-checks.json) |
| Jira.3 | Не выполнено | **Story IDs в заголовке PR**. PR не найдены; в LAB6-CHECKLIST пункт actual Story IDs остаётся незакрытым. | [GitHub PR API snapshot](../../outputs/course-audit-2026-12-14/github-pulls.json), [Lab6 checklist](LAB6-CHECKLIST.md) |
| Jira.4 | Условный пункт / не применяется сейчас | **Пояснение об оценивании Lab 1 и поздних labs**. Это разъяснение задания, а не отдельная функция. Status machine проверена; Story IDs для поздних PR оценены отдельно выше. | [Domain](src/main/java/kz/study/appointment/domain), [GitHub PR API snapshot](../../outputs/course-audit-2026-12-14/github-pulls.json) |

### Доменная модель

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Domain.1 | Выполнено | **README: Product, Core item, Status table, Forbidden — why**. Все четыре заголовка есть; описаны Qorgau и отслеживаемая заявка Appointment. | [Корневой README](../../README.md) |
| Domain.2 | Выполнено | **Таблица ровно из четырёх переходов и причины запрета**. В основной таблице две разрешённые и две запрещённые строки с бизнес-причинами. Отдельно описано расширение REJECTED. | [Корневой README](../../README.md), [Domain](src/main/java/kz/study/appointment/domain) |
| Domain.3 | Выполнено | **Id — record; null и blank запрещены**. AppointmentId — record UUID; constructor проверяет null, parse проверяет null/blank и полный UUID. Тесты прошли. | [Domain](src/main/java/kz/study/appointment/domain), [Тесты](src/test/java/kz/study/appointment) |
| Domain.4 | Выполнено | **Sealed Status минимум с тремя вариантами**. AppointmentStatus sealed: Requested, Confirmed, Completed, Rejected; не строка и не boolean flags. | [Domain](src/main/java/kz/study/appointment/domain) |
| Domain.5 | Выполнено | **Policy.move возвращает статус либо бросает IllegalStateException**. Два основных разрешённых перехода возвращают to, запрещённые бросают исключение. Четыре строки CsvSource прошли. | [Domain](src/main/java/kz/study/appointment/domain), [Тесты](src/test/java/kz/study/appointment) |
| Domain.6 | Выполнено | **Два продуктовых правила: переходы и stop-factor**. AppointmentTransitionRule и CompletedAppointmentCannotMoveRule соединены через CompositeAppointmentRule. | [Domain](src/main/java/kz/study/appointment/domain), [Конфигурация](src/main/resources/application.yaml) |
| Domain.7 | Выполнено | **Domain без Spring, JPA, validation, SQL и HTTP**. В текущем domain не найдены запрещённые импорты; классы и порты — обычная Java. | [Domain](src/main/java/kz/study/appointment/domain) |

### Maven и Spring Boot

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Maven.1 | Выполнено | **Spring Boot 3.4, Application в config, прежние типы**. Parent 3.4.13; entrypoint config.Application; работающий dev и свежий Docker используют Appointment domain. | [Maven модули](../../pom.xml), [Конфигурация](src/main/resources/application.yaml), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json) |
| Maven.2 | Выполнено | **Service injects Rule, цепочка Bean, domain без Component**. AppointmentService получает AppointmentRule через constructor; AppointmentRulesConfig задаёт Bean. В domain нет Service/Component. | [AppointmentService](src/main/java/kz/study/appointment/handler/AppointmentService.java), [Конфигурация](src/main/resources/application.yaml) |
| Maven.3 | Частично | **Пакеты dto/domain/client/handler/config и inward dependencies**. Есть domain/client/handler/config/persistence. Пакета dto нет, DTO лежат в handler; persistence импортирует handler.AppointmentSummary и использует CatalogOverview. | [Структура Java](src/main/java/kz/study/appointment) |
| Maven.4 | Не выполнено | **Два Maven-модуля; domain без spring-web**. Root aggregator включает только labs/lab-05. Отдельного domain-модуля нет; parent POM не заменяет второй Maven-модуль. | [Maven модули](../../pom.xml) |
| Maven.5 | Выполнено | **Зелёный Maven verify**. 14.12.2026 root mvn -B -ntp verify прошёл на новой отдельной PostgreSQL-базе: 112 tests, 0 failures/errors/skipped. | [Новый Maven verify](../../outputs/course-audit-2026-12-14/maven-verify.log) |

### Тесты

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Tests.1 | Выполнено | **ParameterizedTest/CsvSource с четырьмя строками и тесты Id**. AppointmentPolicyTest повторяет основную таблицу README; AppointmentIdTest проверяет недопустимые значения. | [Тесты](src/test/java/kz/study/appointment), [Корневой README](../../README.md) |
| Tests.2 | Выполнено | **Mock outbound port; real socket test без Spring**. AppointmentServiceTest использует mock AppointmentNotifier; HttpAppointmentNotifierTest использует JDK HttpServer без Spring context. | [Тесты](src/test/java/kz/study/appointment) |
| Tests.3 | Выполнено | **Rollback при ошибке второго statement; count=0; DELETE, не DROP**. AppointmentHibernateTest.secondStatementRollsBack прошёл. Класс без Transactional, test schema проверяется, очистка делает DELETE. | [Тесты](src/test/java/kz/study/appointment) |
| Tests.4 | Выполнено | **Повторный register даёт domain exception и сохраняет первую строку**. secondRequestKeepsTheFirst и duplicateIdDoesNotOverwriteOriginal прошли; проверены DuplicateAppointment и count=1. | [Тесты](src/test/java/kz/study/appointment), [AppointmentService](src/main/java/kz/study/appointment/handler/AppointmentService.java), [JPA adapter](src/main/java/kz/study/appointment/persistence/AppointmentHibernate.java) |
| Tests.5 | Выполнено | **WebMvcTest 201/400/404/409, 401/403 и senior call**. AppointmentControllerTest и SecurityControllerTest прошли; service mocked, security filters включены, PostgreSQL для slice не нужен. | [Тесты](src/test/java/kz/study/appointment) |
| Tests.6 | Выполнено | **JWT subject/roles/exp и прежние REST статусы**. TokenServiceTest проверяет HS256, subject, roles, exp/iat и 900 секунд; security/REST regression прошла. | [Тесты](src/test/java/kz/study/appointment), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java) |

### PostgreSQL, SQL, JPA и Flyway

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| SQL.1 | Выполнено | **CREATE TABLE написан вручную; Hibernate не создаёт схему**. V1 создаёт appointment; ddl-auto=validate и sql.init.mode=never. | [Flyway](src/main/resources/db/migration), [Конфигурация](src/main/resources/application.yaml) |
| SQL.2 | Выполнено | **UUID, UNIQUE business key и CHECK статусов**. V1 задаёт UUID PK, unique business_key и status CHECK; V4 расширяет CHECK через новую миграцию. | [Flyway](src/main/resources/db/migration) |
| SQL.3 | Выполнено | **Entity в persistence, ddl-auto validate**. AppointmentEntity в persistence отображает appointment; dev/test/Docker стартовали с validate. | [JPA adapter](src/main/java/kz/study/appointment/persistence/AppointmentHibernate.java), [Конфигурация](src/main/resources/application.yaml), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json) |
| SQL.4 | Выполнено | **Transactional service, JPA persist/count, возврат domain**. register/insertTwice и операции заявок транзакционны; AppointmentHibernate использует persist и JPQL count, service возвращает Appointment. | [AppointmentService](src/main/java/kz/study/appointment/handler/AppointmentService.java), [JPA adapter](src/main/java/kz/study/appointment/persistence/AppointmentHibernate.java), [Тесты](src/test/java/kz/study/appointment) |
| SQL.5 | Выполнено | **Flyway V1, новый PostgreSQL стартует, изменения новыми версиями**. На новой audit DB тесты применили V1–V5 в test schema; Docker с нуля применил V1–V5 в appointment_midterm. V1 в рабочем diff не изменён. | [Новый Maven verify](../../outputs/course-audit-2026-12-14/maven-verify.log), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json), [Flyway](src/main/resources/db/migration) |
| SQL.6 | Выполнено | **Реальный PostgreSQL; локальные css/css, без cloud password в Git**. Проверены PostgreSQL 18.3, реальные JDBC/JPA транзакции и Docker host.docker.internal. H2 нет; prod читает пароль из env. Публичная база ещё не подтверждена. | [Новый Maven verify](../../outputs/course-audit-2026-12-14/maven-verify.log), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json), [Конфигурация](src/main/resources/application.yaml) |

### REST

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| REST.1 | Выполнено | **POST через register, GET по UUID, 201 и Location**. Controller использует AppointmentId UUID; legacy request вызывает register; catalog request также вызывает register внутри транзакции. Тесты 201/Location прошли. | [REST controller](src/main/java/kz/study/appointment/handler/AppointmentController.java), [AppointmentService](src/main/java/kz/study/appointment/handler/AppointmentService.java), [Тесты](src/test/java/kz/study/appointment) |
| REST.2 | Выполнено | **201/400/404/409 и сохранение первой записи при duplicate**. MVC и PostgreSQL tests прошли; live invalid create=400, missing UUID=404. | [Тесты](src/test/java/kz/study/appointment), [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json) |
| REST.3 | Выполнено | **ApiError code/message/correlationId и безопасный INTERNAL 500**. Advice и security handlers возвращают общий record; MVC test проверяет отсутствие внутренних деталей; server.error исключает stacktrace/binding dump. | [REST controller](src/main/java/kz/study/appointment/handler/AppointmentController.java), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java), [Тесты](src/test/java/kz/study/appointment) |
| REST.4 | Выполнено | **Response record вместо JPA entity**. AppointmentResponse, AppointmentSummary, MeResponse и ApiError — records; наружу не возвращается AppointmentEntity. | [REST controller](src/main/java/kz/study/appointment/handler/AppointmentController.java) |
| REST.5 | Выполнено | **springdoc create 201/400/409; get 200/404; открытый Swagger**. Свежий /v3/api-docs содержит требуемые response codes; /swagger-ui.html возвращает 200. | [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json), [REST controller](src/main/java/kz/study/appointment/handler/AppointmentController.java) |
| REST.6 | Не выполнено | **Только create/get/locked verb; без DELETE и list**. Добавлены GET списка, DELETE, reject, registration, catalog/admin API. Это рабочие расширения по запросу пользователя, но они превышают явно ограниченный REST-объём ТЗ. | [REST controller](src/main/java/kz/study/appointment/handler/AppointmentController.java), [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json) |

### Конфигурация и Actuator

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Config.1 | Выполнено | **URL и downstream в yaml, ConfigurationProperties, без Java literals**. Datasource в yaml, DownstreamProperties — ConfigurationProperties. В main Java не найдены http:// или JDBC URL literals. | [Конфигурация](src/main/resources/application.yaml) |
| Config.2 | Выполнено | **dev/prod и binding downstream=2s без HTTP socket**. DevProfileTest проверяет localhost:9090 и Duration 2s, WebEnvironment.NONE; prod использует env. Новый verify прошёл. | [Конфигурация](src/main/resources/application.yaml), [Тесты](src/test/java/kz/study/appointment) |
| Config.3 | Не выполнено | **Только health/info; env/beans/heapdump/shutdown/metrics=404**. Health=200 UP; env/heapdump/metrics=404. Но beans и shutdown дают 401 без JWT и 403 с CLIENT вместо обязательных 404 — четыре live-проверки не прошли. | [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java) |

### Spring Security и JWT

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Security.1 | Выполнено | **Security/resource-server, без oauth2-client, form/basic/Google login**. Нужные зависимости присутствуют; oauth2-client нет; formLogin/httpBasic отключены. | [Maven модули](../../pom.xml), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java) |
| Security.2 | Частично | **Две продуктовые роли и senior-only переход**. CLIENT/STAFF и locked confirm реализованы, но добавлен третий ADMIN. Функции работают; расширение нужно согласовать с преподавателем. | [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java), [Корневой README](../../README.md), [Тесты](src/test/java/kz/study/appointment) |
| Security.3 | Не выполнено | **Два dev users, BCrypt, dev profile, без account table**. BCrypt и dev profile есть, но пользователей три; зарегистрированные аккаунты сохраняются в registered_account через V2, что прямо расходится с условием. | [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java), [Flyway](src/main/resources/db/migration) |
| Security.4 | Выполнено | **Login: Bearer HS256, expiresIn=900, issuer и roles без ROLE_**. Свежие dev login всех трёх ролей вернули Bearer и expiresIn=900; decoded payload lifetime=900, issuer=appointment, roles без префикса. Подпись/expiry проверены тестами. | [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json), [Тесты](src/test/java/kz/study/appointment), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java) |
| Security.5 | Выполнено | **Одинаковые 401; junior 403 до service, строка сохраняется**. Свежие unknown user/wrong password дают одинаковый ApiError; missing/bad token=401; CLIENT confirm=403. Отсутствие вызова service и неизменность строки проверены тестами. | [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json), [Тесты](src/test/java/kz/study/appointment) |
| Security.6 | Выполнено | **Locked POST UUID/verb; actor из Authentication; PreAuthorize; me**. Controller берёт actor из authentication.getName(); service @PreAuthorize требует STAFF; GET /api/me возвращает проверенные authorities. | [REST controller](src/main/java/kz/study/appointment/handler/AppointmentController.java), [AppointmentService](src/main/java/kz/study/appointment/handler/AppointmentService.java), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java) |
| Security.7 | Частично | **Stateless narrow-before-wide, denyAll, обе роли, без CORS ***. Основной порядок и stateless/denyAll верны. Однако wide rule допускает ADMIN, а отдельное POST create ограничено CLIENT, поэтому STAFF не может create, в отличие от точной схемы ТЗ. | [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java), [Тесты](src/test/java/kz/study/appointment) |
| Security.8 | Выполнено | **JWT secret >=32, yaml/env, без PII/token leaks**. JwtProperties валидирует длину/UTF-8; prod CSS_JWT_SECRET; token claims только iss/sub/iat/exp/roles. Frontend хранит JWT в closure, не в URL/DOM/storage. | [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java), [Frontend JS](src/main/resources/static/auth.js), [Тесты](src/test/java/kz/study/appointment) |
| Security.9 | Выполнено | **Публичный корень для frontend**. GET / без токена даёт 200 Qorgau; assets открыты. | [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java) |

### Frontend

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Frontend.1 | Выполнено | **Собственная страница в static; React не обязателен**. Собственные HTML, CSS, JS обслуживаются этим же Spring Boot процессом. | [Frontend JS](src/main/resources/static/auth.js), [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json) |
| Frontend.2 | Частично | **Frontend на том же публичном сервере или указанном origin**. Локально и в свежем Docker frontend работает в том же процессе. Публичный URL в README отсутствует, серверный показ не подтверждён. | [Frontend JS](src/main/resources/static/auth.js), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json), [Корневой README](../../README.md) |
| Frontend.3 | Частично | **Название, две роли, dev usernames до входа**. Название, роли и dev-only аккаунты показаны, но ролей/аккаунтов три вместо двух. | [Frontend JS](src/main/resources/static/auth.js) |
| Frontend.4 | Выполнено | **JSON login, password input, видимый UNAUTHENTICATED и сохранение формы**. Реализовано в auth.js/index.html; HTTP login проверен 14.12, успешный браузерный сценарий записан 13.12. Новый полный UI-прогон 14.12 не выполнен. | [Frontend JS](src/main/resources/static/auth.js), [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json), [Браузерные проверки 13.12](MARKETPLACE-VERIFICATION.md) |
| Frontend.5 | Выполнено | **JWT в переменной; /api/me; имя/роль; 15 минут**. JWT остаётся в closure, successful login payload не рендерится; identity берётся из /api/me, показан таймер 15 минут. | [Frontend JS](src/main/resources/static/auth.js), [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json), [Браузерные проверки 13.12](MARKETPLACE-VERIFICATION.md) |
| Frontend.6 | Выполнено | **Bearer call, junior 403 без изменения, senior update, смена через logout**. Код интерфейса и прежний браузерный прогон подтверждают сценарий; fresh integration tests повторили запрет/смену статуса. Свежий полный UI-прогон ограничен инструментом. | [Frontend JS](src/main/resources/static/auth.js), [Тесты](src/test/java/kz/study/appointment), [Браузерные проверки 13.12](MARKETPLACE-VERIFICATION.md) |
| Frontend.7 | Выполнено | **Logout очищает переменную, следующий API=401 и виден на странице**. forgetSession обнуляет JWT; logout вызывает /api/me без токена и показывает 401. Сценарий подтверждён браузером 13.12 и статическим чтением текущего кода. | [Frontend JS](src/main/resources/static/auth.js), [Браузерные проверки 13.12](MARKETPLACE-VERIFICATION.md), [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json) |
| Frontend.8 | Выполнено | **X-Correlation-Id и code/message/correlationId для 400/401/403**. Каждый fetch задаёт correlation header; showResult показывает ApiError. Live 400/401/403 возвращают единый correlation id. | [Frontend JS](src/main/resources/static/auth.js), [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json), [Тесты](src/test/java/kz/study/appointment) |

### Архитектура

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Architecture.1 | Частично | **README: modular monolith, модули, external systems, возможный service**. README описывает пакеты, notification client и потенциальное выделение каталога. Реальных двух Maven-модулей пока нет. | [Корневой README](../../README.md), [Maven модули](../../pom.xml) |
| Architecture.2 | Выполнено | **Одна программа и одна БД, без второго сервиса для защиты**. Один Spring Boot backend с PostgreSQL; frontend внутри него. Временная audit DB использована только для изолированной проверки. | [Maven модули](../../pom.xml), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json) |
| Architecture.3 | Не выполнено | **Domain module компилируется без spring-web**. Чистые domain-классы есть, но отдельного Maven-модуля нет, независимо собрать его как модуль невозможно. | [Maven модули](../../pom.xml), [Domain](src/main/java/kz/study/appointment/domain) |

### Интеграции

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Integrations.1 | Выполнено | **README Downstream выбирает required или side effect и фиксирует timeout**. Выбран side effect after commit: остаётся CONFIRMED и ответ 200. Контракт и повторная идемпотентная confirm проверены. | [Корневой README](../../README.md), [Тесты](src/test/java/kz/study/appointment) |
| Integrations.2 | Условный пункт / не применяется сейчас | **Required call: до transition; timeout/5xx=503, 4xx=422**. К этому проекту не применяется: выбран разрешённый альтернативный режим side effect after commit. Отсутствие 503/422 в этом сценарии не является ошибкой. | [Корневой README](../../README.md), [Тесты](src/test/java/kz/study/appointment) |
| Integrations.3 | Выполнено | **After-commit side effect, статус/успех сохраняются, без повтора**. TransactionSynchronization.afterCommit ловит domain downstream errors; повтор CONFIRMED не уведомляет. Integration tests прошли. | [AppointmentService](src/main/java/kz/study/appointment/handler/AppointmentService.java), [Тесты](src/test/java/kz/study/appointment) |
| Integrations.4 | Выполнено | **Domain port, RestClient adapter и оба timeout из Duration**. AppointmentNotifier в domain; HttpAppointmentNotifier и DownstreamClientConfig используют RestClient и setConnectTimeout/setReadTimeout. | [Domain](src/main/java/kz/study/appointment/domain), [HTTP adapter](src/main/java/kz/study/appointment/client) |
| Integrations.5 | Выполнено | **Timeout/429/5xx unavailable, прочие 4xx rejected, RuntimeException, один POST**. Обе ошибки в domain; adapter делает один POST без retry loop; real-socket tests считают ровно один вызов. | [HTTP adapter](src/main/java/kz/study/appointment/client), [Тесты](src/test/java/kz/study/appointment) |
| Integrations.6 | Выполнено | **dev=2s, JDK HttpServer 1s/200ms без Spring, один fast 503**. Все указанные сценарии присутствуют в HttpAppointmentNotifierTest и прошли в новом verify. | [Конфигурация](src/main/resources/application.yaml), [Тесты](src/test/java/kz/study/appointment) |
| Integrations.7 | Выполнено | **CorrelationFilter highest precedence, один id везде, outbound header**. Фильтр устанавливает MDC и ответ, handlers/advice читают тот же id, interceptor переносит его наружу. Fresh tests и live HTTP подтверждают. | [Конфигурация](src/main/resources/application.yaml), [HTTP adapter](src/main/java/kz/study/appointment/client), [Тесты](src/test/java/kz/study/appointment), [Свежие HTTP-проверки](../../outputs/course-audit-2026-12-14/runtime-checks.json) |
| Integrations.8 | Выполнено | **Log correlationId без title/IIN/password/bearer**. Настроен logging.pattern.level; notification lines содержат только UUID/status/result type. Payload содержит только appointmentId/status. | [Конфигурация](src/main/resources/application.yaml), [AppointmentService](src/main/java/kz/study/appointment/handler/AppointmentService.java), [HTTP adapter](src/main/java/kz/study/appointment/client), [Тесты](src/test/java/kz/study/appointment) |

### Docker, CI, CD и серверная защита

| Пункт | Статус | Критерий и результат | Доказательство |
| --- | --- | --- | --- |
| Docker.1 | Выполнено | **Dockerfile/dockerignore root, JRE+jar, app user, только pom/src, без secrets**. Свежий образ собран из текущих файлов. Runtime USER app, UID 10001, app.jar есть; Maven и /src отсутствуют. | [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json) |
| Docker.2 | Выполнено | **PORT placeholder, docker build, host.docker.internal для host PostgreSQL**. Свежий docker build успешен; prod-контейнер подключился к host.docker.internal:55432 и новой audit DB; server.port=${PORT:8080}. | [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json), [Конфигурация](src/main/resources/application.yaml) |
| Docker.3 | Выполнено | **Локальный контейнер health=200 и env=404 до host deployment**. Свежий контейнер дал health 200 UP, env и heapdump 404. Это проверка локального Docker, не публичного сервера. | [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json) |
| Docker.4 | Выполнено | **CI push/PR, Postgres16, Temurin21, Maven verify без skipTests**. ci.yml соответствует этим условиям. Два последних remote runs 10.12 зелёные; новая незакоммиченная версия ещё не проверена удалённым CI. | [GitHub Actions workflow](../../.github/workflows/ci.yml), [GitHub PR API snapshot](../../outputs/course-audit-2026-12-14/github-pulls.json) |
| Docker.5 | Не выполнено | **CD вторым job после verify только push main, hook в secrets**. В workflow есть только verify. Deploy job и управление auto-deploy хостинга не настроены/не подтверждены. | [GitHub Actions workflow](../../.github/workflows/ci.yml) |
| Docker.6 | Не выполнено | **Render Docker web service и PostgreSQL, профиль prod**. В текущем README deployment не выполнен, публичного URL нет. Дополнительно живой prod-контейнер отвергает все три classroom login с 401. | [Корневой README](../../README.md), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json), [SecurityConfig](src/main/java/kz/study/appointment/config/SecurityConfig.java) |
| Docker.7 | Частично | **Переменные на dashboard, только имена в Git, prod secret/password**. Yaml читает env, runtime работает с переданными значениями. Dashboard хостинга и безопасные серверные значения не проверены; публичная конфигурация отсутствует в подтверждениях. | [Конфигурация](src/main/resources/application.yaml), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json) |
| Docker.8 | Не выполнено | **Защита на публичном сервере: health, frontend, роли, Flyway, URLs и DB date**. Локальные проверки прошли, но публичный сервер и дата создания его БД не указаны; prod login не реализован, поэтому серверный сценарий не готов. | [Корневой README](../../README.md), [Свежий prod Docker](../../outputs/course-audit-2026-12-14/docker-runtime-checks.json) |
| Docker.9 | Условный пункт / не применяется сейчас | **После публичного health=200 только bugfix/docs, без новых endpoints/table/role**. Публичный health=200 не подтверждён, условие freeze ещё не наступило по этому пункту. Исторический локальный freeze 10.12 и расширение 13.12 описаны в CHANGELOG; согласование преподавателя не подтверждено. | [Корневой README](../../README.md), [CHANGELOG](../../CHANGELOG.md) |

## Дополнительные условия и границы

- Состав команды 2–4 студента, реальное распределение вклада, доска с первой недели и согласование преподавателя не установлены из доступных доказательств. Их нельзя заменить демонстрационными аккаунтами приложения.
- В текущем dev-каталоге HTTP показал 5 опубликованных услуг. Это сохранённое состояние публикации; тестовый seed на новой базе содержит шесть услуг. Пользовательское состояние каталога и реальные текущие заявки в ходе аудита не менялись.
- Полный новый прогон кнопок через браузер 14.12 не выполнен. Native Computer Use вернул окно, озаглавленное Chrome, но screenshot показал встроенный браузер Codex. Входные действия в нём не выполнялись. [Computer Use SKILL.md](<C:/Users/Амир/.codex/plugins/cache/openai-bundled/computer-use/26.1209.21633/skills/computer-use/SKILL.md>) требует соблюдать [guidance](<C:/Users/Амир/.codex/plugins/cache/openai-bundled/computer-use/26.1209.21633/docs/guidance.md>), где прямо сказано: "Do not automate the ChatGPT desktop app UI or Codex CLI or Codex extensions within Windows apps." Поэтому использованы свежие HTTP/серверные тесты, чтение текущего JS и явно датированный браузерный протокол 13.12.
- Скан явных provider/private-key signatures ограничен tracked HEAD и не является полной проверкой всех возможных секретов во всей истории Git.
- Код приложения, роли, бизнес-правила, workflow и данные действующей базы не исправлялись: сохранены только материалы проверки, собран проверочный образ и использованы временные тестовые ресурсы.

## Порядок доведения до финала

1. Согласовать с преподавателем сохранение расширенного маркетплейса и ADMIN.
2. Выделить domain/app модули, привести dto и зависимости в соответствие; обеспечить Java 21.
3. Исправить Actuator HTTP-контракт и добавить адресные регрессионные проверки.
4. Настроить работающую prod-авторизацию, затем публичные Docker web service и PostgreSQL.
5. Оформить Jira stories, commit/PR/checklist/review, получить зелёный CI для текущей версии.
6. Настроить CD по успешному verify и push main, добавить URL и дату БД в README, провести показ на сервере и объявить freeze.

## Завершение проверки

Временный audit-контейнер и созданная для него отдельная PostgreSQL-база удалены после сохранения доказательств. Образ qorgau:course-audit-20261214 и логи сохранены. Основной Qorgau на 8081 продолжает работать. Исходники приложения и состояние публикации услуг не изменялись.
