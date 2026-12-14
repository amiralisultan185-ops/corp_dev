# Qorgau: сервер и подготовка защиты

Один Docker web service и одна PostgreSQL 16 в Render, регион Frankfurt.
База `qorgau-db` создана 14.12.2026; срок бесплатной базы — до 13.01.2027.
Frontend и API обслуживаются одним Spring Boot процессом с профилем `prod`.
Публичный сайт: https://qorgau-marketplace.onrender.com/.
API health: https://qorgau-marketplace.onrender.com/actuator/health.
Jira: https://narxoz-team-qgaop9kr.atlassian.net/jira/software/projects/QORG/boards/3.

14.12.2026, 15:52 Asia/Qyzylorda: Render deploy live, public health 200 UP,
frontend/info/catalog 200; вход CLIENT/STAFF/ADMIN и повторный вход 200;
все пять закрытых actuator endpoints 404 с токеном и без токена;
создание 201, CLIENT/ADMIN на confirm 403 без изменения REQUESTED,
STAFF confirm 200 CONFIRMED, сводка ADMIN 200. Ревизия:
`b026beb1859224796e1c62db882b509190a4ba27`.
GitHub verify для этой ревизии успешен:
https://github.com/amiralisultan185-ops/corp_dev/actions/runs/49268640953.

## Переменные окружения

| Имя | Назначение |
| --- | --- |
| SPRING_PROFILES_ACTIVE | prod |
| CSS_DB_URL | jdbc:postgresql://INTERNAL_HOST:5432/DATABASE, без пароля |
| CSS_DB_USER | Имя пользователя облачной базы |
| CSS_DB_PASSWORD | Пароль облачной базы |
| CSS_JWT_SECRET | Случайный секрет не короче 32 символов |
| APP_DOWNSTREAM_BASEURL | Адрес получателя уведомлений |
| QORGAU_CLIENT_USERNAME | defense-client |
| QORGAU_CLIENT_PASSWORD_HASH | BCrypt с префиксом {bcrypt} |
| QORGAU_STAFF_USERNAME | defense-staff |
| QORGAU_STAFF_PASSWORD_HASH | BCrypt с префиксом {bcrypt} |
| QORGAU_ADMIN_USERNAME | defense-admin |
| QORGAU_ADMIN_PASSWORD_HASH | BCrypt с префиксом {bcrypt} |

Render сам задаёт PORT и RENDER_GIT_COMMIT. Пароль базы не является `css`.
Учебные client/client-dev, employee/employee-dev, admin/admin-dev в prod не работают.
Регистрация доступна в prod: на форме входа нажать «Нет аккаунта?
Зарегистрироваться», выбрать логин и пароль. После создания аккаунта сайт
сразу выполняет вход под новым пользователем.
Новый аккаунт сохраняется в PostgreSQL и всегда получает CLIENT, независимо
от присланного role. Логин — 3–64 буквы/цифры/точки/дефисы/подчёркивания;
пароль — 8–72 символа и не более 72 байт UTF-8. Повтор имени даёт 409.
Имена настроенных CLIENT, STAFF и ADMIN зарезервированы и не перезаписываются.

`tools/run.ps1 -Task prepare-prod` генерирует уникальные пароли, их BCrypt-хеши
и JWT-секрет в игнорируемом `.env.render.local` в корне репозитория. Файл не
попадает в Git и Docker context. Сырые пароли нужны только оператору для входа;
в Render передаются имена, хеши и JWT-секрет. Повторный запуск файл не перезаписывает.

## CI и CD

`.github/workflows/ci.yml`: verify на каждом push и PR, PostgreSQL 16,
Temurin 21, `mvn -B -ntp verify`. Задание deploy зависит от verify и запускается
только при push в main. Оно использует GitHub secret RENDER_DEPLOY_HOOK и
repository variable QORGAU_PUBLIC_URL. Hook не печатается в лог. Скрипт передаёт
Render конкретный GITHUB_SHA и проверяет health UP и ту же ревизию в info.
Auto-deploy в Render выключен. GitHub secret и публичный адрес настроены.
Первый запуск сервера был ручным; следующий прошёл через полный CI/CD.

Ветка main создана из опубликованного `4dd7ccd`; история не переписана,
прежняя ветка master сохранена. 14.12.2026 оба задания verify и deploy прошли:
https://github.com/amiralisultan185-ops/corp_dev/actions/runs/49270632334.
verify завершился в 16:00:33, deploy — в 16:04:07 Asia/Qyzylorda.
Render deploy `dep-dcfsom0473hc73dogg3g` имеет status live и trigger deploy_hook.
Публичный health UP и info.revision совпали с полным SHA main
`4dd7ccda95a06ba21cbbf4b018f20b630ad15a79`.
Настройка branch в Render остаётся codex/qorgau-server-readiness; hook передаёт
явный SHA из main, поэтому развёртывается проверенная main-ревизия.

## Что показать

1. Открыть публичную главную страницу и `/actuator/health`: 200, UP.
2. `/actuator/env`, `/actuator/beans`, `/actuator/heapdump`, `/actuator/shutdown`,
   `/actuator/metrics`: 404 без токена и после входа.
3. Войти как defense-client, выбрать услугу и создать заявку: 201.
4. Вызов подтверждения под CLIENT: 403; заявка остаётся REQUESTED.
5. Войти как defense-staff и подтвердить: 200, CONFIRMED.
6. Войти как defense-admin: сводка и управление публикацией; подтверждение запрещено.

При отсутствии отдельного получателя уведомлений используется адрес localhost:9090;
после commit будет одна неудачная попытка уведомления. Подтверждение сохраняется,
его HTTP-ответ остаётся успешным. Доставку уведомления в этом случае не заявляем.

14.12.2026: локально прошли 124 теста без ошибок, включая production login,
повторный вход, три роли и закрытые Actuator endpoints. Это результат локальной
проверки; публичная работоспособность проверяется отдельно после запуска.

Docker-образ `qorgau:server-20261214` собран и проверен с лимитом памяти 512 МБ
и отдельной проверочной базой. HTTP: главная/health/info 200, health UP;
вход и повторный вход 200; все пять скрытых actuator endpoints 404;
создание 201; CLIENT и ADMIN на подтверждении 403 без изменения заявки;
STAFF подтверждает 200 CONFIRMED; ADMIN читает сводку 200.
Учебный вход в prod возвращает 401.

Повторить проверку: `tools/CheckServer.ps1 -BaseUrl https://PUBLIC_HOST` из
каталога `labs/lab-05`. Скрипт читает закрытый файл `.env.render.local`, не
печатает пароли и токены и создаёт одну демонстрационную заявку для проверки.
Для HTTP-проверки оставлен отдельный локальный контейнер на 127.0.0.1:18083.

Изменения опубликованы в ветке `codex/qorgau-server-readiness`.
[Draft pull request №1](https://github.com/amiralisultan185-ops/corp_dev/pull/1).
Задачи с критериями приёмки: [CSV для Jira](jira/qorgau-import.csv),
[порядок импорта](jira/IMPORT-RU.md). Доска QORG создана пользователем;
импорт выполняется вручную, потому что OAuth-подключение пока разрешает
только прежний Jira-сайт. Полный CD main подтверждён указанным успешным run;
Jira story keys ещё нужно вписать в заголовок PR после ручного импорта.
