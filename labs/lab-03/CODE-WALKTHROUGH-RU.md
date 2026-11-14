# Лабораторная 3: подробный разбор каждого файла

Разбор подготовлен по текущим исходникам 16 октября 2026 года. В каждом разделе есть назначение файла, снимок кода с номерами строк и пояснение важных участков. Номера слева в блоках нужны только для чтения: они не являются частью Java, SQL или PowerShell.

Ссылки ведут к настоящим исходным файлам. Если позднее изменить код, номера строк могут сместиться.

## Порядок чтения

Данные (1–3) → правила и договоры (4–11) → Spring (12–14) → сервис и SQL (15–18) → тесты (19–23) → сборка и окружение (24–28) → документация (29–31).

Цепочка сохранения:

```mermaid
flowchart LR
    Test["Тест вызывает register"] --> Proxy["Spring-прокси: начать транзакцию"]
    Proxy --> Service["AppointmentService"]
    Service --> Repo["AppointmentJdbc"]
    Repo --> JDBC["JdbcTemplate"]
    JDBC --> PG["PostgreSQL"]
```

После выполнения метода Spring-прокси завершает транзакцию и только затем возвращает управление вызывающему коду. Это схема наших тестов без внешней транзакции.

У move другая цепочка: проверить переданные статусы → вызвать уведомитель → вернуть целевой статус. Текущий move не делает SQL UPDATE.

## Небольшой словарь Java

| Синтаксис | Как читать |
| --- | --- |
| class | Описание типа объекта и его поведения; объект создаётся через new или получается от Spring. |
| record | Тип для данных; Java добавляет конструктор, методы чтения и сравнение по компонентам. |
| interface | Договор: какие методы должна предоставить реализация. |
| implements | Реализация договора интерфейса. |
| extends | Наследование от класса, например RuntimeException. |
| public / private | Доступ извне или только внутри класса. |
| final | Поле: ссылку нельзя переназначить. Класс: нельзя создать подкласс. |
| static | Член относится к классу и вызывается через имя типа. |
| this | Текущий объект: this.rules — его поле, rules без this может быть параметром. |
| void | Метод не возвращает значение, но может выполнять действия или выбрасывать исключение. |
| return | Вернуть значение и сразу завершить метод. |
| throw | Выбросить исключение и прервать обычное выполнение. |
| boolean | Только true или false, а не название статуса. |
| instanceof | Проверка принадлежности типу; результат boolean. |
| && / &#124;&#124; / ! | И / или / не. |
| List&lt;AppointmentRule&gt; | Список объектов AppointmentRule. |
| Optional&lt;Appointment&gt; | Найденная запись или явное отсутствие результата. |
| x -> действие | Лямбда с аргументом x. |
| () -> действие | Передаваемое действие без аргументов. |
| @Аннотация | Метка для компилятора или библиотеки, обрабатывающей её. |

package и import задают имена типов. Они не создают объекты и не подключаются к сети.

## Содержание

- [1. AppointmentId.java — внутренний идентификатор](#file-1)
- [2. AppointmentStatus.java — допустимые статусы](#file-2)
- [3. Appointment.java — одна запись на приём](#file-3)
- [4. AppointmentPolicy.java — правила перехода статуса](#file-4)
- [5. AppointmentRule.java — общий договор для проверок](#file-5)
- [6. AppointmentTransitionRule.java — подключение policy к общему договору](#file-6)
- [7. CompletedAppointmentCannotMoveRule.java — запрет менять завершённую запись](#file-7)
- [8. CompositeAppointmentRule.java — цепочка правил](#file-8)
- [9. AppointmentNotifier.java — исходящий порт уведомлений](#file-9)
- [10. AppointmentRepository.java — договор с хранилищем](#file-10)
- [11. DuplicateAppointment.java — понятная приложению ошибка дубликата](#file-11)
- [12. Application.java — точка входа Spring](#file-12)
- [13. AppointmentRulesConfig.java — сборка цепочки правил](#file-13)
- [14. LoggingAppointmentNotifier.java — локальная реализация уведомлений](#file-14)
- [15. AppointmentService.java — действия приложения и транзакции](#file-15)
- [16. AppointmentJdbc.java — SQL и преобразование строк](#file-16)
- [17. schema.sql — таблица PostgreSQL](#file-17)
- [18. application.properties — настройки приложения](#file-18)
- [19. AppointmentPolicyTest.java — четыре перехода из задания](#file-19)
- [20. AppointmentIdTest.java — проверка UUID](#file-20)
- [21. AppointmentServiceTest.java — mock исходящего уведомителя](#file-21)
- [22. AppointmentJdbcTest.java — реальная PostgreSQL и транзакции](#file-22)
- [23. application-test.properties — изоляция тестовых таблиц](#file-23)
- [24. pom.xml — зависимости и сборка Maven](#file-24)
- [25. rollback-demo.sql — ручное доказательство отката](#file-25)
- [26. start-local-postgres.ps1 — запуск отдельного локального PostgreSQL](#file-26)
- [27. compose.yaml — альтернативный PostgreSQL в Docker](#file-27)
- [28. .gitignore — исключение локальных данных из Git](#file-28)
- [29. README.md — техническая инструкция](#file-29)
- [30. DEFENSE-RU.md — короткая подготовка к защите](#file-30)
- [31. VERIFICATION.md — запись наблюдавшейся проверки](#file-31)

<a id="file-1"></a>
## 1. AppointmentId.java — внутренний идентификатор

Файл: [src/main/java/kz/study/appointment/domain/AppointmentId.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentId.java>)

Описывает техническую личность записи на приём. В третьей лабораторной это UUID, а понятный человеку номер вроде APT-1042 хранится отдельно в businessKey.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | import java.util.UUID;
  4 | 
  5 | public record AppointmentId(UUID value) {
  6 |     public AppointmentId {
  7 |         if (value == null) {
  8 |             throw new IllegalArgumentException("Appointment id must not be null");
  9 |         }
 10 |     }
 11 | 
 12 |     public static AppointmentId newId() {
 13 |         return new AppointmentId(UUID.randomUUID());
 14 |     }
 15 | 
 16 |     public static AppointmentId parse(String value) {
 17 |         if (value == null || value.isBlank()) {
 18 |             throw new IllegalArgumentException("Appointment id must not be blank");
 19 |         }
 20 |         UUID uuid = UUID.fromString(value);
 21 |         if (!uuid.toString().equalsIgnoreCase(value)) {
 22 |             throw new IllegalArgumentException("Appointment id must be a full UUID");
 23 |         }
 24 |         return new AppointmentId(uuid);
 25 |     }
 26 | }
```

**[Строки 1–3](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentId.java:1>)**. `package` задаёт пространство имён. `import java.util.UUID` позволяет писать коротко `UUID`, без полного имени `java.util.UUID`. Импорт ничего не создаёт и не запускает.

**[Строки 5–10](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentId.java:5>)**. **ВАЖНО: `record AppointmentId(UUID value)`.** Это тип данных с одним полем `value`. Для record Java создаёт конструктор, метод `value()`, а также сравнение `equals`, `hashCode` и текстовое представление. Например, `id.value()` возвращает UUID. Поле record нельзя переназначить после создания.

**[Строки 6–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentId.java:6>)**. `public AppointmentId { ... }` — компактный конструктор record. Он выполняет проверку при каждом `new AppointmentId(...)`. `null` означает отсутствие значения; здесь вместо него выбрасывается `IllegalArgumentException`. Объект с null-ID не создаётся.

**[Строки 12–14](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentId.java:12>)**. `static` означает вызов через имя типа: `AppointmentId.newId()`, без готового объекта AppointmentId. `UUID.randomUUID()` генерирует UUID; вероятность совпадения крайне мала. `new AppointmentId(...)` оборачивает его в наш бизнес-тип, а `return` отдаёт результат вызывающему коду. Уникальность в хранилище дополнительно защищает PRIMARY KEY.

**[Строки 16–20](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentId.java:16>)**. `parse` принимает текст и превращает его в AppointmentId. В условии `value == null || value.isBlank()` оператор `||` означает «или». Если слева уже true, справа ничего не вычисляется: у null не вызывается isBlank. Пустая строка и строка из пробелов отклоняются.

**[Строки 20–24](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentId.java:20>)**. **ВАЖНО: проверка после `UUID.fromString`.** Парсер может принимать сокращённые группы UUID. Мы сравниваем его результат с исходной строкой и требуем полную запись. `equalsIgnoreCase` допускает разные регистры букв. `!` означает отрицание: если строки НЕ совпали — ошибка. Это преобразование текста в ID, без запроса в базу.

Пример: `AppointmentId id = AppointmentId.newId();` создаёт технический ID. `APT-1042` сюда передавать не надо: это бизнес-номер.


<a id="file-2"></a>
## 2. AppointmentStatus.java — допустимые статусы

Файл: [src/main/java/kz/study/appointment/domain/AppointmentStatus.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentStatus.java>)

Определяет три возможных состояния записи: Requested — запросили приём; Confirmed — подтвердили; Completed — приём состоялся.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | public sealed interface AppointmentStatus permits AppointmentStatus.Requested, AppointmentStatus.Confirmed, AppointmentStatus.Completed {
  4 |     record Requested() implements AppointmentStatus{}
  5 |     record Confirmed() implements AppointmentStatus{}
  6 |     record Completed() implements AppointmentStatus{}
  7 | }
```

**[Строка 3](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentStatus.java:3>)**. **ВАЖНО: `sealed interface ... permits ...`.** Интерфейс ограничивает набор реализаций: здесь разрешены только три перечисленных типа. Это закрытая модель статусов, а не произвольная строка.

**[Строки 4–6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentStatus.java:4>)**. `record Requested() implements AppointmentStatus` объявляет отдельный тип статуса без полей. `implements` означает соответствие интерфейсу. Вложенный тип используется как `new AppointmentStatus.Requested()`. Объект статуса и строка `"REQUESTED"` — разные представления; преобразование между ними делает репозиторий.

**[Строки 4–6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentStatus.java:4>)**. Все три record сейчас пустые: они несут только факт состояния. Поэтому дополнительных SQL-колонок вроде имени сотрудника или причины закрытия в этой модели нет. Это не enum: каждый вариант — собственный record.


<a id="file-3"></a>
## 3. Appointment.java — одна запись на приём

Файл: [src/main/java/kz/study/appointment/domain/Appointment.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/Appointment.java>)

Собирает данные одного приёма: технический ID, бизнес-номер, статус и заголовок.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | import java.util.Objects;
  4 | 
  5 | public record Appointment(AppointmentId id, String businessKey,
  6 |                           AppointmentStatus status, String title) {
  7 |     public Appointment {
  8 |         Objects.requireNonNull(id, "Appointment id is required");
  9 |         Objects.requireNonNull(status, "Appointment status is required");
 10 |         if (businessKey == null || businessKey.isBlank()) {
 11 |             throw new IllegalArgumentException("Appointment business key must not be blank");
 12 |         }
 13 |         if (title == null || title.isBlank()) {
 14 |             throw new IllegalArgumentException("Appointment title must not be blank");
 15 |         }
 16 |     }
 17 | }
```

**[Строки 5–6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/Appointment.java:5>)**. `record Appointment(...)` задаёт четыре компонента. Их методы чтения: `id()`, `businessKey()`, `status()`, `title()`. Пример бизнес-номера — APT-1042, заголовка — «Повторный приём». PostgreSQL отдельно добавляет время created_at; это поле сейчас не входит в Java-record.

**[Строки 7–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/Appointment.java:7>)**. Компактный конструктор проверяет аргументы. `Objects.requireNonNull` выбрасывает именно NullPointerException при null. Это отличается от явного IllegalArgumentException ниже: не все наши проверки используют один тип исключения.

**[Строки 10–14](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/Appointment.java:10>)**. **ВАЖНО: `null || isBlank()`.** Java отсекает отсутствующий, пустой и пробельный businessKey и title до SQL. В PostgreSQL NOT NULL запрещает null, но сам по себе не запрещает `''` или `'   '`. Поэтому нужны проверки на уровне Java.

**[Строки 5–16](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/Appointment.java:5>)**. Record даёт сравнение по значениям всех компонентов. Именно поэтому тест `assertEquals(first, loaded)` проверяет и ID, и бизнес-номер, и статус, и заголовок после чтения из базы.


<a id="file-4"></a>
## 4. AppointmentPolicy.java — правила перехода статуса

Файл: [src/main/java/kz/study/appointment/domain/AppointmentPolicy.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentPolicy.java>)

Решает, разрешён ли переход из from в to. Разрешены Requested → Confirmed и Confirmed → Completed.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | public class AppointmentPolicy {
  4 |     public AppointmentStatus move(AppointmentStatus from, AppointmentStatus to){
  5 |         boolean fromRequested = from instanceof AppointmentStatus.Requested;
  6 |         boolean toConfirmed = to instanceof AppointmentStatus.Confirmed;
  7 |         if (fromRequested && toConfirmed){
  8 |             return to;
  9 |         }
 10 |         boolean fromConfirmed = from instanceof AppointmentStatus.Confirmed;
 11 |         boolean toCompleted = to instanceof AppointmentStatus.Completed;
 12 |         if (fromConfirmed && toCompleted){
 13 |             return to;
 14 |         }else {
 15 |             throw new IllegalStateException("Transition is not allowed");
 16 |         }
 17 |     }
 18 | }
```

**[Строка 4](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentPolicy.java:4>)**. В объявлении `public AppointmentStatus move(AppointmentStatus from, AppointmentStatus to)` слово public задаёт доступность; AppointmentStatus перед move — тип результата; move — имя метода; from и to — входные параметры.

**[Строки 5–6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentPolicy.java:5>)**. **ВАЖНО: `instanceof` возвращает boolean.** Если from — Confirmed, то `from instanceof Requested` даёт false. Переменная fromRequested получает true или false, а не значение Completed или другой статус. Проверка не изменяет from.

**[Строки 7–8](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentPolicy.java:7>)**. `&&` означает «и»: должны быть true обе проверки. Для Requested → Confirmed это `true && true`, поэтому выполняется `return to`. `return` сразу завершает весь метод: второй блок проверок уже не выполняется.

**[Строки 10–13](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentPolicy.java:10>)**. Вторая разрешённая пара: исходный Confirmed и целевой Completed. Для неё метод возвращает to.

**[Строки 14–15](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentPolicy.java:14>)**. Если ни одна пара не подошла, `throw new IllegalStateException(...)` создаёт и выбрасывает ошибку. Это выход из обычного потока выполнения; после throw этот вызов move не возвращает статус.

**[Строки 4–15](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentPolicy.java:4>)**. **Ограничение текущего метода:** он проверяет два переданных объекта и возвращает целевой. Здесь нет изменения поля объекта, UPDATE в базе или сохранения истории. Передаваемые статусы надо понимать отдельно от сохранённой строки PostgreSQL.

Пример: Requested → Completed: первая пара не подходит, вторая тоже; результат — IllegalStateException. Запись сначала должна пройти Confirmed.


<a id="file-5"></a>
## 5. AppointmentRule.java — общий договор для проверок

Файл: [src/main/java/kz/study/appointment/domain/AppointmentRule.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentRule.java>)

Позволяет сервису запускать разные проверки одинаковым вызовом check.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | public interface AppointmentRule {
  4 |     void check(AppointmentId appointmentId, AppointmentStatus from, AppointmentStatus to);
  5 | }
```

**[Строки 3–4](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentRule.java:3>)**. Интерфейс говорит, какой метод должен быть у реализации. `void` означает отсутствие возвращаемого значения. В этом контракте нормальное завершение означает, что правило не возражает; исключение означает запрет.

**[Строка 4](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentRule.java:4>)**. У метода заканчивается объявление точкой с запятой. Здесь нет тела `{}`. Реализацию напишут AppointmentTransitionRule, CompletedAppointmentCannotMoveRule и CompositeAppointmentRule. Параметр appointmentId нужен, например, для понятного сообщения об ошибке.


<a id="file-6"></a>
## 6. AppointmentTransitionRule.java — подключение policy к общему договору

Файл: [src/main/java/kz/study/appointment/domain/AppointmentTransitionRule.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentTransitionRule.java>)

Оборачивает AppointmentPolicy так, чтобы её можно было использовать как AppointmentRule.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | public final class AppointmentTransitionRule implements AppointmentRule {
  4 |     private final AppointmentPolicy policy;
  5 | 
  6 |     public AppointmentTransitionRule(AppointmentPolicy policy) {
  7 |         this.policy = policy;
  8 |     }
  9 | 
 10 |     @Override
 11 |     public void check(AppointmentId appointmentId, AppointmentStatus from, AppointmentStatus to) {
 12 |         policy.move(from, to);
 13 |     }
 14 | }
```

**[Строки 3–4](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentTransitionRule.java:3>)**. `implements AppointmentRule` обязывает реализовать check. `final class` запрещает наследование от этого класса. `private final AppointmentPolicy policy` — ссылка на политику, доступная внутри класса и назначаемая при создании.

**[Строки 6–7](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentTransitionRule.java:6>)**. Конструктор получает policy снаружи. `this.policy` — поле создаваемого объекта, а `policy` справа — параметр конструктора. После присваивания поле хранит переданный объект.

**[Строки 10–12](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentTransitionRule.java:10>)**. `@Override` просит компилятор проверить, что метод действительно реализует контракт. Внутри вызывается `policy.move(from, to)`. Возвращаемое значение здесь не используется: нам важно, пройдёт проверка или выйдет исключение. Исключение не перехватывается и идёт вверх к вызывающему коду.


<a id="file-7"></a>
## 7. CompletedAppointmentCannotMoveRule.java — запрет менять завершённую запись

Файл: [src/main/java/kz/study/appointment/domain/CompletedAppointmentCannotMoveRule.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompletedAppointmentCannotMoveRule.java>)

Явно выражает бизнес-ограничение: завершённый приём остаётся историей.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | public final class CompletedAppointmentCannotMoveRule implements AppointmentRule {
  4 |     @Override
  5 |     public void check(AppointmentId appointmentId, AppointmentStatus from, AppointmentStatus to) {
  6 |         if (from instanceof AppointmentStatus.Completed) {
  7 |             throw new IllegalStateException(
  8 |                     "Completed appointment " + appointmentId.value() + " cannot be moved"
  9 |             );
 10 |         }
 11 | 
 12 |     }
 13 | 
 14 | }
```

**[Строки 3–5](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompletedAppointmentCannotMoveRule.java:3>)**. Это ещё одна реализация AppointmentRule. Сервису не надо менять способ вызова: он по-прежнему вызывает check.

**[Строки 6–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompletedAppointmentCannotMoveRule.java:6>)**. Если исходный статус Completed, выбрасывается IllegalStateException. В сообщение добавляется `appointmentId.value()`, чтобы было понятно, какую запись пытались изменить.

**[Строки 6–12](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompletedAppointmentCannotMoveRule.java:6>)**. Если статус другой, метод достигает конца и завершается без результата. Это означает, что именно это правило разрешает продолжить. Следующее правило всё равно может запретить переход.

**[Строки 6–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompletedAppointmentCannotMoveRule.java:6>)**. AppointmentPolicy уже не разрешает переходы из Completed. Отдельное правило делает этот запрет явным и даёт более точное сообщение; в текущей маленькой модели проверки частично перекрываются.


<a id="file-8"></a>
## 8. CompositeAppointmentRule.java — цепочка правил

Файл: [src/main/java/kz/study/appointment/domain/CompositeAppointmentRule.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompositeAppointmentRule.java>)

Собирает несколько правил в один объект, который сам тоже является AppointmentRule.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | import java.util.List;
  4 | 
  5 | public final class CompositeAppointmentRule implements AppointmentRule {
  6 |     private final List<AppointmentRule> rules;
  7 | 
  8 |     public CompositeAppointmentRule(AppointmentRule... rules) {
  9 |         this.rules = List.of(rules);
 10 |     }
 11 | 
 12 |     @Override
 13 |     public void check(AppointmentId appointmentId, AppointmentStatus from, AppointmentStatus to) {
 14 |         rules.forEach(rule -> rule.check(appointmentId, from, to));
 15 |     }
 16 | }
```

**[Строки 5–6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompositeAppointmentRule.java:5>)**. `List<AppointmentRule>` — список объектов, каждый из которых поддерживает check. Угловые скобки задают тип элементов. Поле rules хранит всю цепочку.

**[Строки 8–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompositeAppointmentRule.java:8>)**. **ВАЖНО: `AppointmentRule... rules` — varargs.** В конструктор можно передать несколько правил через запятую. Java соберёт их в массив. `List.of(rules)` создаёт неизменяемый список этих правил; добавлять или удалять элементы в нём нельзя.

**[Строки 13–14](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompositeAppointmentRule.java:13>)**. **ВАЖНО: лямбда `rule -> rule.check(...)`.** `forEach` по очереди берёт каждое правило. Имя rule означает текущее правило, стрелка — действие для него. Это можно читать как «для каждого правила вызвать check с этими аргументами».

**[Строка 14](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/CompositeAppointmentRule.java:14>)**. Если первая проверка выбросит исключение, обход прервётся. Следующие проверки не выполнятся. Если все завершились нормально, composite тоже завершится нормально.

Пример: Смысл строки forEach эквивалентен циклу: `for (AppointmentRule rule : rules) { rule.check(appointmentId, from, to); }`.


<a id="file-9"></a>
## 9. AppointmentNotifier.java — исходящий порт уведомлений

Файл: [src/main/java/kz/study/appointment/domain/AppointmentNotifier.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentNotifier.java>)

Объявляет действие «сообщить об изменении статуса», не привязывая бизнес-код к почте, HTTP или журналу.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | public interface AppointmentNotifier {
  4 |     void statusChanged(AppointmentId id, AppointmentStatus status);
  5 | }
```

**[Строки 3–4](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentNotifier.java:3>)**. `statusChanged` принимает ID записи и новый статус. `void` — результат не возвращается. Это контракт, а не реальная отправка сообщения.

**[Строка 4](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentNotifier.java:4>)**. Сервис работает через этот интерфейс. В обычном Spring-запуске реализацией будет LoggingAppointmentNotifier, а в unit-тесте — Mockito mock. «Порт» здесь означает программную границу, а не сетевой порт 55432.


<a id="file-10"></a>
## 10. AppointmentRepository.java — договор с хранилищем

Файл: [src/main/java/kz/study/appointment/domain/AppointmentRepository.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentRepository.java>)

Описывает три операции, которые приложение ожидает от хранилища записей.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | import java.util.Optional;
  4 | 
  5 | public interface AppointmentRepository {
  6 |     void insert(Appointment appointment);
  7 | 
  8 |     int count(String businessKey);
  9 | 
 10 |     Optional<Appointment> findByBusinessKey(String businessKey);
 11 | }
```

**[Строки 5–6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentRepository.java:5>)**. `insert(Appointment appointment)` — сохранить одну запись. void не сообщает ID: он уже есть внутри Appointment.

**[Строка 8](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentRepository.java:8>)**. `int count(String businessKey)` возвращает количество записей с указанным бизнес-номером. При UNIQUE это обычно 0 или 1. Это счётчик по конкретному номеру, а не по всей таблице.

**[Строка 10](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentRepository.java:10>)**. **ВАЖНО: `Optional<Appointment>`.** Это контейнер «запись найдена» или «записи нет». Он позволяет явно выразить отсутствие результата. `orElseThrow()` достаёт запись или выбрасывает исключение, а `isEmpty()` проверяет отсутствие.

**[Строки 5–10](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/AppointmentRepository.java:5>)**. Интерфейс содержит только типы Java и domain. Здесь нет Connection, ResultSet, SQL и Spring. Реализация AppointmentJdbc живёт в другом пакете. Благодаря этому unit-тест может подменить хранилище.


<a id="file-11"></a>
## 11. DuplicateAppointment.java — понятная приложению ошибка дубликата

Файл: [src/main/java/kz/study/appointment/domain/DuplicateAppointment.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/DuplicateAppointment.java>)

Представляет неудачную регистрацию, в которой PostgreSQL обнаружил повтор ключа.

Код с номерами строк:

```text
  1 | package kz.study.appointment.domain;
  2 | 
  3 | public class DuplicateAppointment extends RuntimeException {
  4 |     public DuplicateAppointment(String businessKey, Throwable cause) {
  5 |         super("Duplicate appointment: " + businessKey, cause);
  6 |     }
  7 | }
```

**[Строка 3](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/DuplicateAppointment.java:3>)**. **ВАЖНО: `extends RuntimeException`.** Класс наследует unchecked-исключение. В наших транзакционных методах такая ошибка, выходя через Spring-прокси, приводит к откату по стандартным правилам Spring.

**[Строки 4–5](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/DuplicateAppointment.java:4>)**. `businessKey` нужен для текста ошибки. `Throwable cause` — исходная техническая причина. Вызов `super(message, cause)` передаёт сообщение и причину конструктору родительского RuntimeException.

**[Строка 5](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/DuplicateAppointment.java:5>)**. Причину не теряем: тест проходит по цепочке getCause() и находит SQLState 23505. Domain при этом ничего не импортирует из PostgreSQL, JDBC или Spring.

**[Строки 3–5](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/domain/DuplicateAppointment.java:3>)**. Нюанс текущей реализации сервиса: он переводит DuplicateKeyException как от бизнес-номера, так и от повторного первичного UUID. Это общая ошибка повторного ключа, а не разбор конкретного имени ограничения.


<a id="file-12"></a>
## 12. Application.java — точка входа Spring

Файл: [src/main/java/kz/study/appointment/config/Application.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/Application.java>)

Запускает Spring Boot и определяет, где искать компоненты нашего приложения.

Код с номерами строк:

```text
  1 | package kz.study.appointment.config;
  2 | 
  3 | import org.springframework.boot.SpringApplication;
  4 | import org.springframework.boot.autoconfigure.SpringBootApplication;
  5 | 
  6 | @SpringBootApplication(scanBasePackages = "kz.study.appointment")
  7 | public class Application {
  8 |     public static void main(String[] args) {
  9 |         SpringApplication.run(Application.class, args);
 10 |     }
 11 | }
```

**[Строка 6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/Application.java:6>)**. **ВАЖНО: `scanBasePackages = "kz.study.appointment"`.** Application лежит в подпакете config. Мы явно просим Spring сканировать весь общий пакет, чтобы он нашёл и handler, и persistence, и config. Иначе сканирование от одной только config не охватило бы соседние пакеты.

**[Строки 8–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/Application.java:8>)**. `public static void main(String[] args)` — точка входа обычного Java-приложения. args — аргументы запуска. `SpringApplication.run(Application.class, args)` создаёт Spring-контекст: контейнер объектов и настроек. `Application.class` — ссылка на описание класса, а не созданный экземпляр.

**[Строки 6–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/Application.java:6>)**. В этом main нет вызовов register или insertTwice. Сам запуск приложения не добавляет приём. Запись и откат демонстрируются тестами; веб-сервер отключён настройкой приложения.


<a id="file-13"></a>
## 13. AppointmentRulesConfig.java — сборка цепочки правил

Файл: [src/main/java/kz/study/appointment/config/AppointmentRulesConfig.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/AppointmentRulesConfig.java>)

Показывает Spring, какой объект передать там, где требуется AppointmentRule.

Код с номерами строк:

```text
  1 | package kz.study.appointment.config;
  2 | 
  3 | import kz.study.appointment.domain.AppointmentPolicy;
  4 | import kz.study.appointment.domain.AppointmentRule;
  5 | import kz.study.appointment.domain.AppointmentTransitionRule;
  6 | import kz.study.appointment.domain.CompletedAppointmentCannotMoveRule;
  7 | import kz.study.appointment.domain.CompositeAppointmentRule;
  8 | import org.springframework.context.annotation.Bean;
  9 | import org.springframework.context.annotation.Configuration;
 10 | 
 11 | @Configuration
 12 | public class AppointmentRulesConfig {
 13 |     @Bean
 14 |     AppointmentRule appointmentRule() {
 15 |         return new CompositeAppointmentRule(
 16 |                 new CompletedAppointmentCannotMoveRule(),
 17 |                 new AppointmentTransitionRule(new AppointmentPolicy())
 18 |         );
 19 |     }
 20 | }
```

**[Строки 11–14](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/AppointmentRulesConfig.java:11>)**. `@Configuration` отмечает класс настроек. `@Bean` над методом означает: результат метода нужно зарегистрировать в Spring-контейнере. Bean — обычный объект, жизненным циклом и предоставлением которого управляет Spring.

**[Строки 14–18](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/AppointmentRulesConfig.java:14>)**. **ВАЖНО: метод обещает AppointmentRule, а возвращает CompositeAppointmentRule.** Так можно, потому что composite реализует интерфейс. Он содержит два правила, причём CompletedAppointmentCannotMoveRule идёт первым.

**[Строки 15–17](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/AppointmentRulesConfig.java:15>)**. `new AppointmentTransitionRule(new AppointmentPolicy())` создаёт policy и сразу передаёт её в конструктор правила. `new` создаёт объекты обычной Java. Эти внутренние объекты не становятся отдельными Spring-bean автоматически: bean здесь — результат метода, то есть composite.

**[Строки 13–18](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/AppointmentRulesConfig.java:13>)**. Когда Spring создаёт AppointmentService, параметр конструктора AppointmentRule связывается с этим bean. Это и есть соединение конфигурации с сервисом, при этом domain остаётся без Spring-аннотаций.


<a id="file-14"></a>
## 14. LoggingAppointmentNotifier.java — локальная реализация уведомлений

Файл: [src/main/java/kz/study/appointment/config/LoggingAppointmentNotifier.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/LoggingAppointmentNotifier.java>)

Реализует исходящий порт записью сообщения в журнал приложения.

Код с номерами строк:

```text
  1 | package kz.study.appointment.config;
  2 | 
  3 | import kz.study.appointment.domain.AppointmentId;
  4 | import kz.study.appointment.domain.AppointmentNotifier;
  5 | import kz.study.appointment.domain.AppointmentStatus;
  6 | import org.slf4j.Logger;
  7 | import org.slf4j.LoggerFactory;
  8 | import org.springframework.stereotype.Component;
  9 | 
 10 | @Component
 11 | public class LoggingAppointmentNotifier implements AppointmentNotifier {
 12 |     private static final Logger LOG = LoggerFactory.getLogger(LoggingAppointmentNotifier.class);
 13 | 
 14 |     @Override
 15 |     public void statusChanged(AppointmentId id, AppointmentStatus status) {
 16 |         LOG.info("Appointment {} status changed to {}", id.value(), status);
 17 |     }
 18 | }
```

**[Строки 10–11](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/LoggingAppointmentNotifier.java:10>)**. `@Component` позволяет Spring найти класс при сканировании и создать объект. `implements AppointmentNotifier` делает этот объект подходящей зависимостью для соответствующего параметра сервиса.

**[Строка 12](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/LoggingAppointmentNotifier.java:12>)**. `private static final Logger LOG` — один логгер класса. private — доступен внутри класса; static — относится к классу; final — ссылка не переназначается. LoggerFactory создаёт/предоставляет логгер с именем этого класса.

**[Строки 14–16](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/LoggingAppointmentNotifier.java:14>)**. Метод реализует интерфейс. В строке журнала `{}` — места для аргументов: первый заменяется значением id, второй — статусом. Это синтаксис логгера, он не связан с SQL-параметрами `?`.

**[Строка 16](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/config/LoggingAppointmentNotifier.java:16>)**. Реальная реализация сейчас пишет в консоль/журнал. Она не отправляет письмо и не вызывает внешний HTTP-сервер. На тестах и этот объект подменяется mock, чтобы проверять факт обращения к порту.


<a id="file-15"></a>
## 15. AppointmentService.java — действия приложения и транзакции

Файл: [src/main/java/kz/study/appointment/handler/AppointmentService.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java>)

Координирует правила, уведомления и хранилище. Здесь находятся два главных сценария третьей лабораторной.

Код с номерами строк:

```text
  1 | package kz.study.appointment.handler;
  2 | 
  3 | import kz.study.appointment.domain.AppointmentId;
  4 | import kz.study.appointment.domain.AppointmentRule;
  5 | import kz.study.appointment.domain.AppointmentStatus;
  6 | import kz.study.appointment.domain.Appointment;
  7 | import kz.study.appointment.domain.AppointmentNotifier;
  8 | import kz.study.appointment.domain.AppointmentRepository;
  9 | import kz.study.appointment.domain.DuplicateAppointment;
 10 | import org.springframework.dao.DuplicateKeyException;
 11 | import org.springframework.stereotype.Service;
 12 | import org.springframework.transaction.annotation.Transactional;
 13 | 
 14 | @Service
 15 | public class AppointmentService {
 16 |     private final AppointmentRule rules;
 17 |     private final AppointmentNotifier notifier;
 18 |     private final AppointmentRepository appointments;
 19 | 
 20 |     public AppointmentService(AppointmentRule rules, AppointmentNotifier notifier,
 21 |                               AppointmentRepository appointments) {
 22 |         this.rules = rules;
 23 |         this.notifier = notifier;
 24 |         this.appointments = appointments;
 25 |     }
 26 | 
 27 |     public AppointmentStatus move(AppointmentId appointmentId, AppointmentStatus from, AppointmentStatus to) {
 28 |         rules.check(appointmentId, from, to);
 29 |         notifier.statusChanged(appointmentId, to);
 30 |         return to;
 31 |     }
 32 | 
 33 |     @Transactional
 34 |     public Appointment register(AppointmentId id, String businessKey, String title) {
 35 |         Appointment appointment = new Appointment(id, businessKey,
 36 |                 new AppointmentStatus.Requested(), title);
 37 |         try {
 38 |             appointments.insert(appointment);
 39 |         } catch (DuplicateKeyException ex) {
 40 |             throw new DuplicateAppointment(businessKey, ex);
 41 |         }
 42 |         return appointment;
 43 |     }
 44 | 
 45 |     // Both INSERTs belong to this one transaction, entered through the Spring proxy.
 46 |     @Transactional
 47 |     public void insertTwice(String businessKey) {
 48 |         try {
 49 |             appointments.insert(new Appointment(AppointmentId.newId(), businessKey,
 50 |                     new AppointmentStatus.Requested(), "First appointment"));
 51 |             appointments.insert(new Appointment(AppointmentId.newId(), businessKey,
 52 |                     new AppointmentStatus.Requested(), "Duplicate appointment"));
 53 |         } catch (DuplicateKeyException ex) {
 54 |             throw new DuplicateAppointment(businessKey, ex);
 55 |         }
 56 |     }
 57 | 
 58 |     public int count(String businessKey) {
 59 |         return appointments.count(businessKey);
 60 |     }
 61 | }
```

**[Строки 14–18](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:14>)**. `@Service` делает класс компонентом Spring с ролью сервиса. Три private final поля — зависимости: rules проверяет переход, notifier уведомляет, appointments хранит данные. final фиксирует ссылки, но само по себе не делает любой переданный объект неизменяемым.

**[Строки 20–24](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:20>)**. **ВАЖНО: внедрение через конструктор.** Spring передаёт готовые реализации трёх интерфейсов. Благодаря одному конструктору отдельная аннотация @Autowired здесь не нужна. `this.rules = rules` означает «сохрани параметр rules в поле данного объекта».

**[Строки 27–30](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:27>)**. `move` сначала вызывает check. Если проверка выбросила исключение, строка с notifier не выполняется. При успехе вызывается уведомитель и возвращается to. Здесь нет INSERT или UPDATE: эта операция работает с переданными статусами в памяти.

**[Строки 33–34](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:33>)**. **ГЛАВНОЕ: `@Transactional` над register.** Вызов через Spring-объект проходит через специальную обёртку — прокси. В тестах внешней транзакции нет, поэтому Spring начинает новую перед методом. По умолчанию используется REQUIRED: если бы внешняя транзакция уже была, метод присоединился бы к ней, а не обязательно создал новую.

**[Строки 35–38](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:35>)**. Создаётся Appointment с Requested, затем репозиторий выполняет INSERT. Компактный конструктор проверяет данные до обращения к SQL. Даже после успешного INSERT транзакция метода ещё не завершена.

**[Строки 39–40](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:39>)**. **ГЛАВНОЕ: `catch` плюс повторный `throw`.** DuplicateKeyException — специальный подтип DataIntegrityViolationException для повторных ключей. Мы переводим техническую ошибку в DuplicateAppointment и сохраняем исходную причину. Остальные ошибки ограничений этим catch не перехватываются.

**[Строки 40–42](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:40>)**. Если unchecked-исключение выходит из транзакционного метода через прокси, Spring выполняет rollback по стандартным правилам. При нормальном завершении прокси пытается сделать commit. Строка `return appointment` находится внутри метода: вызывающий код получает результат только после завершения обработки прокси; commit тоже может завершиться ошибкой.

**[Строки 46–54](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:46>)**. **ГЛАВНОЕ: одна аннотация охватывает обе вставки insertTwice.** Два вызова newId дают разные UUID, но businessKey одинаков. Поэтому второй INSERT нарушает UNIQUE бизнес-номера. Выходит DuplicateAppointment, и откатывается также первый INSERT этого вызова.

**[Строки 49–52](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:49>)**. insertTwice — намеренно неуспешная демонстрация атомарности. Для повседневной регистрации используется register. Здесь нет удаления первой строки или изменения номера ради обхода ограничения.

**[Строки 58–59](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:58>)**. `count` просто делегирует запрос репозиторию. Когда тест вызывает его после завершения register/insertTwice, счётчик видит уже итог завершившейся транзакции.

**[Строки 33–54](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/handler/AppointmentService.java:33>)**. **Нюанс прокси.** Если написать `new AppointmentService(...)`, Java сама не включит транзакцию из-за аннотации. Внутренний вызов метода через `this` также не проходит повторно через прокси; при существующей внешней транзакции он остаётся внутри неё. В JDBC-тестах сервис получен от Spring, а в unit-тестах через new проверяется только move.

### Трассировка двух обязательных сценариев

| Шаг | Один вызов insertTwice | Два вызова register |
| --- | --- | --- |
| Начало | Начинается транзакция A | Начинается транзакция A |
| Первая вставка | Внутри A, ещё не зафиксирована | Внутри A, затем commit при завершении первого вызова |
| Вторая вставка | В той же A, повтор номера | В новой транзакции B, повтор номера |
| Ошибка | Откат A целиком | Откат B; A уже зафиксирована |
| count | 0 | 1 |

Границы транзакций и стандартные правила исключений сверены с [документацией Spring о @Transactional](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/annotations.html) и [правилами отката](https://docs.spring.io/spring-framework/reference/6.2/data-access/transaction/declarative/rolling-back.html). В наших тестах оба результата также наблюдались при выполнении, а не только следуют из чтения аннотаций.


<a id="file-16"></a>
## 16. AppointmentJdbc.java — SQL и преобразование строк

Файл: [src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java>)

Реализует AppointmentRepository с помощью JdbcTemplate и PostgreSQL. Это единственный основной Java-класс, который знает SQL нашей таблицы.

Код с номерами строк:

```text
  1 | package kz.study.appointment.persistence;
  2 | 
  3 | import kz.study.appointment.domain.Appointment;
  4 | import kz.study.appointment.domain.AppointmentId;
  5 | import kz.study.appointment.domain.AppointmentRepository;
  6 | import kz.study.appointment.domain.AppointmentStatus;
  7 | import org.springframework.jdbc.core.JdbcTemplate;
  8 | import org.springframework.stereotype.Repository;
  9 | 
 10 | import java.util.Optional;
 11 | import java.util.UUID;
 12 | 
 13 | @Repository
 14 | public class AppointmentJdbc implements AppointmentRepository {
 15 |     private final JdbcTemplate jdbc;
 16 | 
 17 |     public AppointmentJdbc(JdbcTemplate jdbc) {
 18 |         this.jdbc = jdbc;
 19 |     }
 20 | 
 21 |     @Override
 22 |     public void insert(Appointment appointment) {
 23 |         jdbc.update("""
 24 |                 INSERT INTO appointment (id, business_key, status, title)
 25 |                 VALUES (?, ?, ?, ?)
 26 |                 """, appointment.id().value(), appointment.businessKey(),
 27 |                 statusToText(appointment.status()), appointment.title());
 28 |     }
 29 | 
 30 |     @Override
 31 |     public int count(String businessKey) {
 32 |         Integer count = jdbc.queryForObject(
 33 |                 "SELECT count(*) FROM appointment WHERE business_key = ?",
 34 |                 Integer.class, businessKey);
 35 |         return count == null ? 0 : count;
 36 |     }
 37 | 
 38 |     @Override
 39 |     public Optional<Appointment> findByBusinessKey(String businessKey) {
 40 |         return jdbc.query("""
 41 |                 SELECT id, business_key, status, title FROM appointment
 42 |                 WHERE business_key = ?
 43 |                 """, (row, number) -> new Appointment(
 44 |                 new AppointmentId(row.getObject("id", UUID.class)),
 45 |                 row.getString("business_key"),
 46 |                 statusFromText(row.getString("status")),
 47 |                 row.getString("title")), businessKey).stream().findFirst();
 48 |     }
 49 | 
 50 |     static String statusToText(AppointmentStatus status) {
 51 |         return switch (status) {
 52 |             case AppointmentStatus.Requested ignored -> "REQUESTED";
 53 |             case AppointmentStatus.Confirmed ignored -> "CONFIRMED";
 54 |             case AppointmentStatus.Completed ignored -> "COMPLETED";
 55 |         };
 56 |     }
 57 | 
 58 |     static AppointmentStatus statusFromText(String status) {
 59 |         return switch (status) {
 60 |             case "REQUESTED" -> new AppointmentStatus.Requested();
 61 |             case "CONFIRMED" -> new AppointmentStatus.Confirmed();
 62 |             case "COMPLETED" -> new AppointmentStatus.Completed();
 63 |             default -> throw new IllegalArgumentException("Unknown appointment status: " + status);
 64 |         };
 65 |     }
 66 | }
```

**[Строки 13–18](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:13>)**. `@Repository` отмечает слой хранения и позволяет Spring создать его компонент. JdbcTemplate приходит через конструктор. Он использует DataSource, настроенный Spring Boot из application.properties и JDBC-зависимостей.

**[Строки 21–27](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:21>)**. **ГЛАВНОЕ: `jdbc.update` и `VALUES (?, ?, ?, ?)`.** update — имя метода JdbcTemplate для команд изменения данных; выполняемая команда здесь INSERT. Четыре значения передаются отдельно от SQL и подставляются по порядку: UUID, businessKey, текст статуса, title. Строки не склеиваются в SQL.

**[Строки 23–26](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:23>)**. `"""` открывает многострочную Java-строку — text block. Текст между тройными кавычками и есть SQL. Сами тройные кавычки в PostgreSQL не отправляются.

**[Строки 26–27](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:26>)**. `appointment.id().value()` читается по шагам: получить AppointmentId из Appointment, затем UUID из AppointmentId. PostgreSQL получает UUID как значение параметра.

**[Строки 31–35](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:31>)**. `queryForObject` ожидает одно значение результата. SQL считает строки с данным ключом. Integer.class сообщает нужный Java-тип. `count == null ? 0 : count` — тернарный оператор: если count равен null, вернуть 0, иначе вернуть count. Для обычного SELECT count(*) база возвращает число даже при отсутствии совпадений; проверка null здесь защитная.

**[Строки 39–47](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:39>)**. **ГЛАВНОЕ: mapper `(row, number) -> new Appointment(...)`.** Для каждой строки JdbcTemplate передаёт row — JDBC ResultSet, и number — номер строки. Мы собираем domain-объект из колонок. number не используется. JDBC-типы остаются в persistence, наружу отдаётся Appointment.

**[Строки 44–46](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:44>)**. UUID читается из колонки id и оборачивается в AppointmentId; business_key читается как String; status проходит через statusFromText. Порядок аргументов соответствует конструктору Appointment.

**[Строка 47](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:47>)**. jdbc.query даёт список. `stream().findFirst()` превращает первую найденную запись в Optional. Если строк нет, Optional пустой. UNIQUE business_key гарантирует максимум одну строку для данного номера.

**[Строки 50–55](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:50>)**. **ВАЖНО: switch по sealed-статусу.** Requested переводится в REQUESTED и так далее. Переменная ignored — обычное имя переменной совпавшего образца; её значение нам не нужно. Так как перечислены все варианты sealed-интерфейса, default сейчас не требуется.

**[Строки 58–64](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:58>)**. Обратный switch превращает текст базы в Java-record. Неизвестная строка вызывает IllegalArgumentException. Это отдельная защита чтения: мы не выдаём неизвестный статус за Requested.

**[Строки 50–58](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:50>)**. У методов statusToText/statusFromText нет public/private. Это доступ в пределах пакета. JDBC-тест лежит в том же пакете persistence и может использовать преобразователь.

**[Строки 23–47](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/java/kz/study/appointment/persistence/AppointmentJdbc.java:23>)**. В рамках транзакции JdbcTemplate использует соединение, привязанное к этой транзакции. Поэтому две вставки сервиса входят в одну операцию базы. Общая роль JdbcTemplate описана в [официальном API](https://docs.spring.io/spring-framework/docs/6.2.x/javadoc-api/org/springframework/jdbc/core/JdbcTemplate.html).


<a id="file-17"></a>
## 17. schema.sql — таблица PostgreSQL

Файл: [src/main/resources/db/schema.sql](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/db/schema.sql>)

Содержит вручную написанный DDL: описание структуры одной таблицы appointment.

Код с номерами строк:

```text
  1 | CREATE TABLE appointment (
  2 |     id           uuid PRIMARY KEY,
  3 |     business_key text NOT NULL,
  4 |     status       text NOT NULL,
  5 |     title        text NOT NULL,
  6 |     created_at   timestamptz NOT NULL DEFAULT now(),
  7 |     CONSTRAINT appointment_business_key_unique UNIQUE (business_key),
  8 |     CONSTRAINT appointment_status_known
  9 |         CHECK (status IN ('REQUESTED', 'CONFIRMED', 'COMPLETED'))
 10 | );
```

**[Строки 1–2](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/db/schema.sql:1>)**. `CREATE TABLE appointment` создаёт таблицу в текущей схеме. `id uuid PRIMARY KEY` задаёт технический UUID, который нельзя повторить или сделать null. UUID генерирует Java, SQL DEFAULT для id здесь нет.

**[Строки 3–7](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/db/schema.sql:3>)**. **ГЛАВНОЕ: NOT NULL и UNIQUE решают разные задачи.** NOT NULL запрещает отсутствие business_key; UNIQUE запрещает повтор одного значения. Строка из пробелов при этом сама по себе остаётся строкой — её отклоняет Java.

**[Строки 4–5](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/db/schema.sql:4>)**. status и title — обязательные текстовые колонки. NOT NULL не проверяет, входит ли статус в разрешённый список.

**[Строка 6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/db/schema.sql:6>)**. created_at — момент создания, с обработкой часового пояса средствами PostgreSQL. Если INSERT не передал эту колонку, DEFAULT now() заполняет её на стороне базы. Поэтому в INSERT репозитория только четыре параметра.

**[Строки 8–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/db/schema.sql:8>)**. **ГЛАВНОЕ: CHECK.** PostgreSQL принимает только REQUESTED, CONFIRMED, COMPLETED. Даже прямой SQL в обход Java не должен сохранить UNKNOWN. Имена CONSTRAINT позволяют понять ошибку, например appointment_business_key_unique.

**[Строки 1–10](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/db/schema.sql:1>)**. Файл не описывает само содержимое базы и не содержит таблиц в бинарном виде. Его нужно выполнить через SQL-клиент или тест. В приложении автоматическое выполнение отключено; интеграционный тест читает этот же файл и выполняет явно.


<a id="file-18"></a>
## 18. application.properties — настройки приложения

Файл: [src/main/resources/application.properties](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/application.properties>)

Определяет тип приложения и подключение к локальной учебной базе.

Код с номерами строк:

```text
  1 | spring.main.web-application-type=none
  2 | spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:55432/css}
  3 | spring.datasource.username=${DB_USER:css}
  4 | spring.datasource.password=${DB_PASSWORD:css}
  5 | # Apply the authored DDL explicitly; do not silently recreate existing tables.
  6 | spring.sql.init.mode=never
```

**[Строка 1](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/application.properties:1>)**. `spring.main.web-application-type=none` задаёт запуск без веб-сервера. В этой лабораторной нет страницы по localhost:8080 или REST-контроллера.

**[Строки 2–4](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/application.properties:2>)**. **ВАЖНО: `${DB_URL:...}`.** Это настройка Spring: взять DB_URL, если значение задано в окружении/настройках; иначе использовать строку после двоеточия. То же для DB_USER и DB_PASSWORD. В стандартном случае подключаемся к localhost:55432/css с css/css.

**[Строка 2](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/application.properties:2>)**. Разбор JDBC URL: jdbc — доступ через JDBC; postgresql — драйвер PostgreSQL; localhost — этот компьютер; 55432 — порт процесса PostgreSQL; css — имя базы. Этот порт не имеет отношения к Java-интерфейсу, который мы называем «портом».

**[Строка 6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/main/resources/application.properties:6>)**. **ВАЖНО: `spring.sql.init.mode=never`.** Spring Boot не создаёт таблицу автоматически при запуске приложения. Таблица public была создана вручную, а тестовая схема создаётся кодом теста.


<a id="file-19"></a>
## 19. AppointmentPolicyTest.java — четыре перехода из задания

Файл: [src/test/java/kz/study/appointment/AppointmentPolicyTest.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentPolicyTest.java>)

Автоматически проверяет таблицу разрешённых и запрещённых переходов статуса.

Код с номерами строк:

```text
  1 | package kz.study.appointment;
  2 | import kz.study.appointment.domain.AppointmentPolicy;
  3 | import kz.study.appointment.domain.AppointmentStatus;
  4 | 
  5 | import org.junit.jupiter.params.ParameterizedTest;
  6 | import org.junit.jupiter.params.provider.CsvSource;
  7 | 
  8 | import static org.junit.jupiter.api.Assertions.assertEquals;
  9 | import static org.junit.jupiter.api.Assertions.assertThrows;
 10 | 
 11 | class AppointmentPolicyTest {
 12 | 
 13 |     private AppointmentStatus statusOf(String name) {
 14 |         return switch (name) {
 15 |             case "Requested" -> new AppointmentStatus.Requested();
 16 |             case "Confirmed" -> new AppointmentStatus.Confirmed();
 17 |             case "Completed" -> new AppointmentStatus.Completed();
 18 |             default -> throw new IllegalArgumentException(
 19 |                     "Unknown status: " + name
 20 |             );
 21 |         };
 22 |     }
 23 | 
 24 |     @ParameterizedTest
 25 |     @CsvSource({
 26 |             "Requested, Confirmed, true",
 27 |             "Confirmed, Completed, true",
 28 |             "Requested, Completed, false",
 29 |             "Completed, Requested, false"
 30 |     })
 31 |     void checksTransition(String fromName, String toName, boolean allowed) {
 32 |         AppointmentStatus from = statusOf(fromName);
 33 |         AppointmentStatus to = statusOf(toName);
 34 |         AppointmentPolicy policy = new AppointmentPolicy();
 35 | 
 36 |         if (allowed) {
 37 |             AppointmentStatus result = policy.move(from, to);
 38 |             assertEquals(to, result);
 39 |         } else {
 40 |             assertThrows(
 41 |                     IllegalStateException.class,
 42 |                     () -> policy.move(from, to)
 43 |             );
 44 |         }
 45 |     }
 46 | }
```

**[Строки 5–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentPolicyTest.java:5>)**. Импорты добавляют аннотации JUnit и проверки assertEquals/assertThrows. `import static` позволяет вызывать проверки без префикса Assertions. Само слово assertEquals не является специальной командой Java: это метод тестовой библиотеки.

**[Строки 13–21](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentPolicyTest.java:13>)**. statusOf — вспомогательный метод теста. Он превращает имя Requested из CSV в объект Requested. switch выбирает нужную ветку. Неизвестное имя — ошибка подготовки теста, поэтому IllegalArgumentException.

**[Строки 24–31](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentPolicyTest.java:24>)**. **ГЛАВНОЕ: `@ParameterizedTest` и `@CsvSource`.** Один метод запускается четыре раза. Каждая строка CSV даёт три аргумента: исходный статус, целевой статус и boolean allowed. JUnit преобразует текст true/false в boolean.

**[Строки 32–34](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentPolicyTest.java:32>)**. Для каждого запуска создаются два объекта статуса и новая AppointmentPolicy. Тест проверяет саму policy без Spring и базы.

**[Строки 36–38](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentPolicyTest.java:36>)**. Если allowed=true, переход должен вернуть ожидаемый to. `assertEquals(expected, actual)` означает «сравни ожидаемое и фактическое». При несовпадении JUnit пометит тест как упавший.

**[Строки 40–43](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentPolicyTest.java:40>)**. **ГЛАВНОЕ: `assertThrows(..., () -> policy.move(...))`.** Это ожидаемая ошибка, поэтому она означает успешный тест. Лямбда без параметров `() ->` передаёт действие, которое JUnit выполнит внутри проверки. Если нужного исключения нет или тип другой, тест упадёт.

**[Строки 26–29](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentPolicyTest.java:26>)**. Для строки Requested, Completed, false тест не ожидает Completed в результате. Он ожидает IllegalStateException. Это та же разница между boolean-проверкой и статусом, которую мы разбирали раньше.


<a id="file-20"></a>
## 20. AppointmentIdTest.java — проверка UUID

Файл: [src/test/java/kz/study/appointment/AppointmentIdTest.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentIdTest.java>)

Показывает, какие значения разрешено использовать как технический идентификатор.

Код с номерами строк:

```text
  1 | package kz.study.appointment;
  2 | 
  3 | import kz.study.appointment.domain.AppointmentId;
  4 | import org.junit.jupiter.api.Test;
  5 | import org.junit.jupiter.params.ParameterizedTest;
  6 | import org.junit.jupiter.params.provider.NullAndEmptySource;
  7 | import org.junit.jupiter.params.provider.ValueSource;
  8 | 
  9 | import java.util.UUID;
 10 | 
 11 | import static org.junit.jupiter.api.Assertions.*;
 12 | 
 13 | class AppointmentIdTest {
 14 |     @Test
 15 |     void keepsValidValue() {
 16 |         UUID value = UUID.fromString("11111111-1111-1111-1111-111111111111");
 17 |         assertEquals(value, AppointmentId.parse(value.toString()).value());
 18 |     }
 19 | 
 20 |     @Test
 21 |     void generatesSurrogateIds() {
 22 |         AppointmentId first = AppointmentId.newId();
 23 |         assertNotNull(first.value());
 24 |         assertNotEquals(first, AppointmentId.newId());
 25 |     }
 26 | 
 27 |     @Test
 28 |     void rejectsNullUuid() {
 29 |         assertThrows(IllegalArgumentException.class, () -> new AppointmentId(null));
 30 |     }
 31 | 
 32 |     @ParameterizedTest
 33 |     @NullAndEmptySource
 34 |     @ValueSource(strings = {"   ", "apt-001", "1-1-1-1-1"})
 35 |     void rejectsMissingOrMalformedId(String value) {
 36 |         assertThrows(IllegalArgumentException.class, () -> AppointmentId.parse(value));
 37 |     }
 38 | }
```

**[Строки 14–17](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentIdTest.java:14>)**. keepsValidValue проверяет, что разбор полной корректной строки UUID не меняет её значение. Вложенные вызовы читаются изнутри: UUID → строка → AppointmentId.parse → value → сравнение UUID.

**[Строки 20–24](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentIdTest.java:20>)**. generatesSurrogateIds проверяет наличие UUID и различие двух сгенерированных значений. Это проверка работы нашей фабрики, а не математическое доказательство невозможности случайной коллизии.

**[Строки 27–29](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentIdTest.java:27>)**. rejectsNullUuid проверяет компактный конструктор напрямую: new AppointmentId(null) должен выбросить IllegalArgumentException.

**[Строки 32–36](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentIdTest.java:32>)**. **ВАЖНО: источники аргументов складываются.** @NullAndEmptySource даёт два запуска: null и пустую строку. @ValueSource добавляет ещё три: пробелы, бизнес-номер вместо UUID и сокращённую запись UUID. Всего этот метод запускается пять раз.

**[Строки 14–36](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/AppointmentIdTest.java:14>)**. Суммарно в отчёте 8 проверок: три обычных @Test и пять параметризованных запусков. Поэтому число тестов в Maven может быть больше числа методов.


<a id="file-21"></a>
## 21. AppointmentServiceTest.java — mock исходящего уведомителя

Файл: [src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java>)

Проверяет действия сервиса в изоляции: разрешённый переход уведомляет, запрещённый — нет.

Код с номерами строк:

```text
  1 | package kz.study.appointment.handler;
  2 | 
  3 | import kz.study.appointment.domain.*;
  4 | import org.junit.jupiter.api.BeforeEach;
  5 | import org.junit.jupiter.api.Test;
  6 | 
  7 | import static org.junit.jupiter.api.Assertions.*;
  8 | import static org.mockito.Mockito.*;
  9 | 
 10 | // A plain unit test: no Spring context, database, or real notification endpoint.
 11 | class AppointmentServiceTest {
 12 |     private AppointmentNotifier notifier;
 13 |     private AppointmentRepository appointments;
 14 |     private AppointmentService service;
 15 | 
 16 |     @BeforeEach
 17 |     void setUp() {
 18 |         notifier = mock(AppointmentNotifier.class);
 19 |         appointments = mock(AppointmentRepository.class);
 20 |         AppointmentRule rules = new CompositeAppointmentRule(
 21 |                 new CompletedAppointmentCannotMoveRule(),
 22 |                 new AppointmentTransitionRule(new AppointmentPolicy()));
 23 |         service = new AppointmentService(rules, notifier, appointments);
 24 |     }
 25 | 
 26 |     @Test
 27 |     void allowedMoveNotifiesOutboundPort() {
 28 |         AppointmentId id = AppointmentId.newId();
 29 |         AppointmentStatus target = new AppointmentStatus.Confirmed();
 30 | 
 31 |         AppointmentStatus result = service.move(id, new AppointmentStatus.Requested(), target);
 32 | 
 33 |         assertEquals(target, result);
 34 |         verify(notifier).statusChanged(id, target);
 35 |         verifyNoMoreInteractions(notifier);
 36 |         verifyNoInteractions(appointments);
 37 |     }
 38 | 
 39 |     @Test
 40 |     void forbiddenMoveDoesNotNotify() {
 41 |         assertThrows(IllegalStateException.class, () -> service.move(
 42 |                 AppointmentId.newId(), new AppointmentStatus.Requested(),
 43 |                 new AppointmentStatus.Completed()));
 44 | 
 45 |         verifyNoInteractions(notifier, appointments);
 46 |     }
 47 | }
```

**[Строки 16–23](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java:16>)**. @BeforeEach запускает setUp перед каждым тестом. Каждый тест получает свежие mock-объекты и сервис; вызовы предыдущего теста не влияют на следующий.

**[Строки 18–19](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java:18>)**. **ГЛАВНОЕ: `mock(AppointmentNotifier.class)`.** Mockito создаёт объект, который поддерживает этот интерфейс и записывает обращения к нему. Он не использует LoggingAppointmentNotifier, не отправляет письмо и не открывает сеть. Репозиторий здесь тоже mock, потому что для операции move база не нужна.

**[Строки 20–23](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java:20>)**. Правила оставлены настоящими: composite, запрет для Completed и policy. Затем сервис создаётся через обычный new. Для этого unit-теста это правильно: он проверяет move, у которого нет @Transactional.

**[Строки 28–33](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java:28>)**. Первый тест вызывает Requested → Confirmed и сравнивает результат с Confirmed. Это проверяет ответ сервиса.

**[Строки 34–36](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java:34>)**. **ГЛАВНОЕ: `verify(notifier).statusChanged(id, target)`.** Проверяется, что mock получил именно такой вызов один раз. verifyNoMoreInteractions запрещает оставшиеся непроверенные обращения к уведомителю. verifyNoInteractions(appointments) подтверждает, что move не использовал хранилище.

**[Строки 40–45](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java:40>)**. Второй тест ожидает исключение для Requested → Completed. Затем verifyNoInteractions проверяет отсутствие обращений и к уведомителю, и к репозиторию. Это доказывает порядок: сначала правила, затем уведомление.

**[Строка 34](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/handler/AppointmentServiceTest.java:34>)**. Слово verify здесь — метод Mockito. Оно отличается от Maven-фазы verify: названия совпадают, назначение разное.


<a id="file-22"></a>
## 22. AppointmentJdbcTest.java — реальная PostgreSQL и транзакции

Файл: [src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java>)

Связывает Spring-сервис, JDBC-репозиторий и настоящую PostgreSQL. Это основное доказательство требований недель 5–6.

Код с номерами строк:

```text
  1 | package kz.study.appointment.persistence;
  2 | 
  3 | import kz.study.appointment.config.Application;
  4 | import kz.study.appointment.domain.*;
  5 | import kz.study.appointment.handler.AppointmentService;
  6 | import org.junit.jupiter.api.BeforeEach;
  7 | import org.junit.jupiter.api.Test;
  8 | import org.junit.jupiter.params.ParameterizedTest;
  9 | import org.junit.jupiter.params.provider.NullAndEmptySource;
 10 | import org.junit.jupiter.params.provider.ValueSource;
 11 | import org.springframework.beans.factory.annotation.Autowired;
 12 | import org.springframework.boot.test.context.SpringBootTest;
 13 | import org.springframework.core.io.ClassPathResource;
 14 | import org.springframework.dao.DataIntegrityViolationException;
 15 | import org.springframework.jdbc.core.JdbcTemplate;
 16 | import org.springframework.test.context.ActiveProfiles;
 17 | import org.springframework.transaction.support.TransactionSynchronizationManager;
 18 | 
 19 | import java.nio.charset.StandardCharsets;
 20 | import java.sql.SQLException;
 21 | import java.util.UUID;
 22 | 
 23 | import static org.junit.jupiter.api.Assertions.*;
 24 | 
 25 | @SpringBootTest(classes = Application.class)
 26 | @ActiveProfiles("test")
 27 | // Intentionally NO @Transactional: count must observe the committed outcome.
 28 | class AppointmentJdbcTest {
 29 |     @Autowired private AppointmentService service;
 30 |     @Autowired private AppointmentJdbc appointments;
 31 |     @Autowired private JdbcTemplate jdbc;
 32 | 
 33 |     @BeforeEach
 34 |     void cleanSchema() throws Exception {
 35 |         assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
 36 |         jdbc.execute("CREATE SCHEMA IF NOT EXISTS appointment_lab3_test");
 37 |         assertEquals("appointment_lab3_test",
 38 |                 jdbc.queryForObject("SELECT current_schema()", String.class));
 39 |         jdbc.execute("DROP TABLE IF EXISTS appointment_lab3_test.appointment");
 40 |         String schema = new ClassPathResource("db/schema.sql")
 41 |                 .getContentAsString(StandardCharsets.UTF_8);
 42 |         jdbc.execute(schema);
 43 |     }
 44 | 
 45 |     @Test
 46 |     void secondStatementRollsBack() {
 47 |         DuplicateAppointment error = assertThrows(DuplicateAppointment.class,
 48 |                 () -> service.insertTwice("APT-1042"));
 49 | 
 50 |         assertSqlState("23505", error);
 51 |         assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
 52 |         assertEquals(0, appointments.count("APT-1042"));
 53 |         assertTrue(appointments.findByBusinessKey("APT-1042").isEmpty());
 54 |     }
 55 | 
 56 |     @Test
 57 |     void secondRequestKeepsTheFirst() {
 58 |         Appointment first = service.register(AppointmentId.newId(), "APT-1042", "First visit");
 59 | 
 60 |         assertThrows(DuplicateAppointment.class,
 61 |                 () -> service.register(AppointmentId.newId(), "APT-1042", "Duplicate visit"));
 62 | 
 63 |         assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
 64 |         assertEquals(1, service.count("APT-1042"));
 65 |         assertEquals(first, appointments.findByBusinessKey("APT-1042").orElseThrow());
 66 |     }
 67 | 
 68 |     @ParameterizedTest
 69 |     @ValueSource(strings = {"REQUESTED", "CONFIRMED", "COMPLETED"})
 70 |     void roundTripsEverySealedStatus(String status) {
 71 |         Appointment appointment = new Appointment(AppointmentId.newId(), "APT-STATUS",
 72 |                 AppointmentJdbc.statusFromText(status), "Follow-up visit");
 73 |         appointments.insert(appointment);
 74 | 
 75 |         assertEquals(appointment, appointments.findByBusinessKey("APT-STATUS").orElseThrow());
 76 |         assertNotNull(jdbc.queryForObject(
 77 |                 "SELECT created_at FROM appointment WHERE business_key = ?",
 78 |                 Object.class, "APT-STATUS"));
 79 |     }
 80 | 
 81 |     @Test
 82 |     void postgresRejectsUnknownStatus() {
 83 |         DataIntegrityViolationException error = assertThrows(DataIntegrityViolationException.class,
 84 |                 () -> jdbc.update("""
 85 |                         INSERT INTO appointment (id, business_key, status, title)
 86 |                         VALUES (?, ?, ?, ?)
 87 |                         """, UUID.randomUUID(), "APT-BAD", "UNKNOWN", "Invalid status"));
 88 |         assertSqlState("23514", error);
 89 |         assertEquals(0, appointments.count("APT-BAD"));
 90 |     }
 91 | 
 92 |     @Test
 93 |     void postgresRejectsNullBusinessKey() {
 94 |         DataIntegrityViolationException error = assertThrows(DataIntegrityViolationException.class,
 95 |                 () -> jdbc.update("""
 96 |                         INSERT INTO appointment (id, business_key, status, title)
 97 |                         VALUES (?, ?, ?, ?)
 98 |                         """, UUID.randomUUID(), null, "REQUESTED", "Missing key"));
 99 |         assertSqlState("23502", error);
100 |     }
101 | 
102 |     @ParameterizedTest
103 |     @NullAndEmptySource
104 |     @ValueSource(strings = {"   "})
105 |     void javaRejectsBlankBusinessKey(String key) {
106 |         assertThrows(IllegalArgumentException.class,
107 |                 () -> service.register(AppointmentId.newId(), key, "Visit"));
108 |         assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM appointment", Integer.class));
109 |     }
110 | 
111 |     @Test
112 |     void placeholdersPreserveQuotedInput() {
113 |         String key = "APT-' OR 1=1 --";
114 |         Appointment saved = service.register(AppointmentId.newId(), key, "Patient's visit");
115 | 
116 |         assertEquals(1, appointments.count(key));
117 |         assertEquals(0, appointments.count("APT-other"));
118 |         assertEquals(saved, appointments.findByBusinessKey(key).orElseThrow());
119 |     }
120 | 
121 |     @Test
122 |     void mapperRejectsUnknownDatabaseText() {
123 |         // Simulate a legacy/corrupt database after deliberately removing its CHECK.
124 |         jdbc.execute("ALTER TABLE appointment DROP CONSTRAINT appointment_status_known");
125 |         jdbc.update("""
126 |                 INSERT INTO appointment (id, business_key, status, title)
127 |                 VALUES (?, ?, ?, ?)
128 |                 """, UUID.randomUUID(), "APT-LEGACY", "UNKNOWN", "Corrupt status");
129 | 
130 |         assertThrows(IllegalArgumentException.class,
131 |                 () -> appointments.findByBusinessKey("APT-LEGACY"));
132 |     }
133 | 
134 |     private static void assertSqlState(String expected, Throwable failure) {
135 |         Throwable cause = failure;
136 |         while (cause != null && !(cause instanceof SQLException)) {
137 |             cause = cause.getCause();
138 |         }
139 |         assertInstanceOf(SQLException.class, cause);
140 |         assertEquals(expected, ((SQLException) cause).getSQLState());
141 |     }
142 | }
```

**[Строки 25–31](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:25>)**. **ВАЖНО: `@SpringBootTest(classes = Application.class)`.** Поднимается Spring-контекст нашего приложения. @ActiveProfiles("test") подключает application-test.properties. @Autowired передаёт реальные Spring-объекты сервиса, репозитория и JdbcTemplate. База не подменена mock или H2.

**[Строки 27–35](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:27>)**. **ГЛАВНОЕ: на классе и методах нет @Transactional.** Проверка assertFalse дополнительно убеждается, что тест не находится внутри общей Spring-транзакции. Благодаря этому транзакция сервиса успевает завершиться до SELECT, и мы проверяем её настоящий итог.

**[Строки 33–39](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:33>)**. @BeforeEach готовит независимое начальное состояние. Создаётся только схема appointment_lab3_test. Затем current_schema() проверяет, что SQL действительно попадёт в неё, и удаляется только её тестовая таблица. Это не очистка public.appointment.

**[Строки 40–42](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:40>)**. **ВАЖНО: таблица создаётся тем же schema.sql.** ClassPathResource ищет ресурс db/schema.sql в classpath, читает UTF-8 текст, затем jdbc.execute выполняет CREATE TABLE. Тест не полагается на таблицу, которую кто-то вручную заранее сделал в тестовой схеме.

**[Строки 46–53](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:46>)**. **ГЛАВНОЕ: secondStatementRollsBack.** Лямбда вызывает Spring-сервис insertTwice. assertThrows возвращает перехваченную DuplicateAppointment в переменную error. Проверяем SQLState 23505, отсутствие внешней транзакции, count=0 и отсутствие найденной записи.

**[Строки 57–65](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:57>)**. **ГЛАВНОЕ: secondRequestKeepsTheFirst.** Первый register вызывается отдельно и успешно завершается. Второй register должен упасть. Затем count=1, а найденная запись equals первой. Последнее сравнение доказывает сохранность оригинальных ID, статуса и заголовка, а не просто наличие любой строки.

**[Строки 68–78](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:68>)**. roundTripsEverySealedStatus запускается трижды: для каждого допустимого текста. Объект записывается и читается обратно. Проверяем полное равенство и наличие created_at, которое сама заполнила PostgreSQL.

**[Строки 82–89](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:82>)**. postgresRejectsUnknownStatus выполняет SQL напрямую, минуя Java-модель, чтобы проверить CHECK самой базы. UNKNOWN должен дать DataIntegrityViolationException со SQLState 23514. Нельзя подменить эту проверку только тестом Java-switch.

**[Строки 93–99](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:93>)**. postgresRejectsNullBusinessKey тоже идёт напрямую в SQL и проверяет NOT NULL на уровне PostgreSQL. Ожидаемый SQLState — 23502.

**[Строки 102–108](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:102>)**. javaRejectsBlankBusinessKey запускается для null, пустой строки и пробелов. Здесь проверяется уже Java-валидация через register. Во всей тестовой таблице должно остаться 0 строк.

**[Строки 112–118](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:112>)**. placeholdersPreserveQuotedInput передаёт бизнес-номер с апострофом и SQL-похожим текстом. Он должен сохраниться как обычные данные. Другой номер возвращает count=0. Это проверяет корректность параметров `?`, а не склеивания SQL.

**[Строки 122–131](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:122>)**. **ВАЖНО: тест намеренно убирает CHECK только из тестовой таблицы.** Иначе нельзя вставить UNKNOWN и проверить защиту mapper при чтении старых/повреждённых данных. После вставки findByBusinessKey должен выбросить IllegalArgumentException. Перед следующим тестом таблица снова создаётся из schema.sql. В конце всей серии не стоит считать тестовые строки постоянными данными.

**[Строки 134–140](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:134>)**. **СЛОЖНАЯ СТРОКА: обход причин исключения.** Сначала cause — сама ошибка. Пока она не null и не SQLException, берём getCause(). Так из DuplicateAppointment доходим через Spring-ошибку до JDBC-ошибки PostgreSQL. После assertInstanceOf можно безопасно привести `(SQLException) cause` и проверить getSQLState().

**[Строка 20](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:20>)**. java.sql импортирован в интеграционном тесте, чтобы проверить SQLState. Запрет задания относится к основному пакету domain; он не запрещает JDBC в тесте хранения.

**[Строки 46–131](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/java/kz/study/appointment/persistence/AppointmentJdbcTest.java:46>)**. Итого 12 запусков: два транзакционных, три статуса, один CHECK, один NOT NULL, три значения пустого ключа, один тест параметров и один тест неизвестного текста mapper. Общие аннотации параметризованных проверок описаны в [JUnit User Guide](https://docs.junit.org/5.11.4/user-guide/).


<a id="file-23"></a>
## 23. application-test.properties — изоляция тестовых таблиц

Файл: [src/test/resources/application-test.properties](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/resources/application-test.properties>)

Дополняет основные настройки только при активном профиле test.

Код с номерами строк:

```text
  1 | # Only this test schema is recreated. The public schema is not touched.
  2 | spring.datasource.hikari.connection-init-sql=SET search_path TO appointment_lab3_test
```

**[Строка 2](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/resources/application-test.properties:2>)**. **ГЛАВНОЕ: `SET search_path TO appointment_lab3_test`.** Hikari выполняет эту команду при создании каждого соединения. Поэтому SQL `INSERT INTO appointment` обращается к тестовой схеме, а не к public.

**[Строка 2](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/resources/application-test.properties:2>)**. Это отдельная схема внутри той же базы css и того же сервера на 55432. Отдельная схема не означает отдельный процесс PostgreSQL или отдельную базу. Саму схему создаёт @BeforeEach интеграционного теста.

**[Строка 2](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/src/test/resources/application-test.properties:2>)**. Путь поиска таблиц и текущая схема — механизм PostgreSQL. Его описание есть в [документации о схемах и search_path](https://www.postgresql.org/docs/18/ddl-schemas.html).


<a id="file-24"></a>
## 24. pom.xml — зависимости и сборка Maven

Файл: [pom.xml](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml>)

Описывает проект, Java-версию, библиотеки, запуск тестов и сборку исполняемого JAR.

Код с номерами строк:

```text
  1 | <?xml version="1.0" encoding="UTF-8"?>
  2 | <project xmlns="http://maven.apache.org/POM/4.0.0"
  3 |          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
  4 |          xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  5 | 
  6 |     <modelVersion>4.0.0</modelVersion>
  7 | 
  8 |     <parent>
  9 |         <groupId>org.springframework.boot</groupId>
 10 |         <artifactId>spring-boot-starter-parent</artifactId>
 11 |         <version>3.5.7</version>
 12 |         <relativePath/>
 13 |     </parent>
 14 | 
 15 |     <groupId>kz.study</groupId>
 16 |     <artifactId>appointment-system</artifactId>
 17 |     <version>1.0-SNAPSHOT</version>
 18 | 
 19 |     <properties>
 20 |         <java.version>21</java.version>
 21 |         <argLine></argLine>
 22 |     </properties>
 23 | 
 24 |     <dependencies>
 25 |         <dependency>
 26 |             <groupId>org.springframework.boot</groupId>
 27 |             <artifactId>spring-boot-starter</artifactId>
 28 |         </dependency>
 29 | 
 30 |         <dependency>
 31 |             <groupId>org.springframework.boot</groupId>
 32 |             <artifactId>spring-boot-starter-test</artifactId>
 33 |             <scope>test</scope>
 34 |         </dependency>
 35 |         <dependency>
 36 |             <groupId>org.springframework.boot</groupId>
 37 |             <artifactId>spring-boot-starter-jdbc</artifactId>
 38 |         </dependency>
 39 |         <dependency>
 40 |             <groupId>org.postgresql</groupId>
 41 |             <artifactId>postgresql</artifactId>
 42 |             <scope>runtime</scope>
 43 |         </dependency>
 44 |     </dependencies>
 45 | 
 46 |     <build>
 47 |         <plugins>
 48 |             <plugin>
 49 |                 <groupId>org.apache.maven.plugins</groupId>
 50 |                 <artifactId>maven-dependency-plugin</artifactId>
 51 |                 <executions>
 52 |                     <execution>
 53 |                         <id>mockito-agent-path</id>
 54 |                         <goals><goal>properties</goal></goals>
 55 |                     </execution>
 56 |                 </executions>
 57 |             </plugin>
 58 |             <plugin>
 59 |                 <groupId>org.apache.maven.plugins</groupId>
 60 |                 <artifactId>maven-surefire-plugin</artifactId>
 61 |                 <configuration>
 62 |                     <argLine>@{argLine} -javaagent:"${org.mockito:mockito-core:jar}"</argLine>
 63 |                 </configuration>
 64 |             </plugin>
 65 |             <plugin>
 66 |                 <groupId>org.springframework.boot</groupId>
 67 |                 <artifactId>spring-boot-maven-plugin</artifactId>
 68 |             </plugin>
 69 |         </plugins>
 70 |     </build>
 71 | 
 72 | </project>
```

**[Строки 1–6](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:1>)**. Это XML. Вложенные теги образуют настройки Maven; modelVersion — версия формата POM, а не версия нашей Java.

**[Строки 8–13](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:8>)**. parent spring-boot-starter-parent 3.5.7 предоставляет согласованные версии зависимостей и настройки сборки. relativePath пустой: родитель не ищется в соседнем локальном pom.xml. Это та же версия Boot, что была во второй лабораторной.

**[Строки 15–17](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:15>)**. groupId — пространство организации kz.study; artifactId — имя артефакта appointment-system; version — версия нашей сборки 1.0-SNAPSHOT. SNAPSHOT обозначает разрабатываемую версию, а не успешность тестов.

**[Строки 19–21](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:19>)**. java.version=21 задаёт целевую версию Java для сборки с настройками Boot. Сам Maven может работать на установленной JDK 22, как при нашей проверке; байткод при этом собран для 21. Пустой argLine нужен для последующей конфигурации JVM тестов.

**[Строки 25–28](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:25>)**. spring-boot-starter даёт базовый Spring Boot, механизм конфигурации и журналирование.

**[Строки 30–34](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:30>)**. spring-boot-starter-test включает тестовые библиотеки: JUnit, Mockito и поддержку Spring-тестов. scope=test означает использование при компиляции и выполнении тестов, без включения этих библиотек в основное приложение.

**[Строки 35–38](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:35>)**. spring-boot-starter-jdbc добавляет JdbcTemplate, инфраструктуру транзакций и пул соединений. Благодаря нему и настройкам datasource Spring Boot создаёт необходимые объекты.

**[Строки 39–43](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:39>)**. Драйвер postgresql нужен во время выполнения, поэтому scope=runtime. Наш основной код работает с JdbcTemplate и стандартными типами, а не напрямую с классами драйвера.

**[Строки 48–57](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:48>)**. maven-dependency-plugin с целью properties предоставляет пути к JAR-файлам зависимостей в виде Maven-свойств. Здесь нужен путь к Mockito.

**[Строки 58–63](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:58>)**. **СЛОЖНОЕ МЕСТО: `-javaagent`.** Surefire запускает тестовую JVM с агентом Mockito. `${org.mockito:mockito-core:jar}` — путь к JAR, полученный предыдущим плагином; `@{argLine}` сохраняет дополнительную строку JVM-аргументов через позднюю подстановку Surefire. Это техническая настройка запуска тестов, не бизнес-логика и не агент отправки уведомлений.

**[Строки 65–68](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:65>)**. spring-boot-maven-plugin упаковывает приложение с зависимостями в исполняемый JAR. Результаты сборки находятся в target; эту папку не включаем в исходники Git.

**[Строки 46–70](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/pom.xml:46>)**. Фаза Maven test компилирует код и запускает тесты. Фаза verify проходит также упаковку и проверки жизненного цикла до verify включительно. Методы Mockito verify(...) внутри теста и Maven-фаза verify — разные вещи.


<a id="file-25"></a>
## 25. rollback-demo.sql — ручное доказательство отката

Файл: [sql/rollback-demo.sql](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/sql/rollback-demo.sql>)

Показывает то же правило атомарности в psql, ещё до участия Java.

Код с номерами строк:

```text
  1 | -- Use only the Lab 3 database, with the table from schema.sql already applied.
  2 | -- The first count must be 0; otherwise choose another unused demo key.
  3 | SELECT count(*) AS before_demo FROM appointment WHERE business_key = 'APT-ROLLBACK-DEMO';
  4 | BEGIN;
  5 | INSERT INTO appointment (id, business_key, status, title)
  6 | VALUES ('11111111-1111-1111-1111-111111111111',
  7 |         'APT-ROLLBACK-DEMO', 'REQUESTED', 'First appointment');
  8 | INSERT INTO appointment (id, business_key, status, title)
  9 | VALUES ('22222222-2222-2222-2222-222222222222',
 10 |         'APT-ROLLBACK-DEMO', 'REQUESTED', 'Duplicate appointment');
 11 | -- Expected error: duplicate key. Continue to the explicit ROLLBACK.
 12 | ROLLBACK;
 13 | SELECT count(*) AS after_rollback FROM appointment WHERE business_key = 'APT-ROLLBACK-DEMO';
```

**[Строка 3](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/sql/rollback-demo.sql:3>)**. Начальный SELECT проверяет, что выбранный бизнес-номер ещё свободен. Имена before_demo и after_rollback — подписи колонок результата, а не новые таблицы.

**[Строки 4–7](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/sql/rollback-demo.sql:4>)**. BEGIN начинает транзакцию. Первая вставка использует первый UUID и бизнес-номер APT-ROLLBACK-DEMO. При свободных ключах INSERT проходит, но ещё не зафиксирован.

**[Строки 8–10](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/sql/rollback-demo.sql:8>)**. Вторая вставка использует другой UUID, но тот же business_key. Поэтому ошибка должна быть именно из-за UNIQUE бизнес-номера. Отличающийся заголовок не помогает: ограничение действует на номер.

**[Строки 12–13](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/sql/rollback-demo.sql:12>)**. **ГЛАВНОЕ: явный ROLLBACK.** Он отменяет текущую транзакцию целиком. После него SELECT по бизнес-номеру должен показать 0.

**[Строки 11–13](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/sql/rollback-demo.sql:11>)**. psql запускаем с ON_ERROR_STOP=0 для этого демонстрационного файла: ошибка второй вставки ожидаема, а команда ROLLBACK всё равно должна выполниться. Нельзя считать сообщение duplicate key само по себе доказательством правильного итогового count.


<a id="file-26"></a>
## 26. start-local-postgres.ps1 — запуск отдельного локального PostgreSQL

Файл: [tools/start-local-postgres.ps1](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1>)

PowerShell-скрипт создаёт и запускает учебный кластер на 55432, не используя стандартный экземпляр сервиса на 5432.

Код с номерами строк:

```text
  1 | param(
  2 |     [string]$PgBin = 'C:\Program Files\PostgreSQL\18\bin',
  3 |     [int]$Port = 55432
  4 | )
  5 | $ErrorActionPreference = 'Stop'
  6 | $labDirectory = Split-Path -Parent $PSScriptRoot
  7 | $dataDirectory = Join-Path $labDirectory '.local-postgres'
  8 | $logPath = Join-Path $labDirectory '.local-postgres.log'
  9 | 
 10 | if (-not (Test-Path -LiteralPath (Join-Path $PgBin 'initdb.exe'))) {
 11 |     throw "PostgreSQL binaries not found. Set -PgBin or use docker compose up -d --wait."
 12 | }
 13 | 
 14 | if (-not (Test-Path -LiteralPath (Join-Path $dataDirectory 'PG_VERSION'))) {
 15 |     $passwordPath = Join-Path $labDirectory '.pg-password.tmp'
 16 |     try {
 17 |         [IO.File]::WriteAllText($passwordPath, "css`n")
 18 |         & "$PgBin\initdb.exe" -D $dataDirectory -U css --pwfile=$passwordPath --auth-host=scram-sha-256 --auth-local=trust --encoding=UTF8 --locale=C
 19 |         if ($LASTEXITCODE -ne 0) { throw 'initdb failed' }
 20 |     } finally {
 21 |         Remove-Item -LiteralPath $passwordPath -ErrorAction SilentlyContinue
 22 |     }
 23 | }
 24 | 
 25 | & "$PgBin\pg_ctl.exe" -D $dataDirectory status
 26 | if ($LASTEXITCODE -ne 0) {
 27 |     & "$PgBin\pg_ctl.exe" -D $dataDirectory -l $logPath -o "-p $Port -h 127.0.0.1" -w start
 28 |     if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL failed to start; check .local-postgres.log' }
 29 | }
 30 | 
 31 | $previousPassword = $env:PGPASSWORD
 32 | try {
 33 |     $env:PGPASSWORD = 'css'
 34 |     $exists = & "$PgBin\psql.exe" -X -h 127.0.0.1 -p $Port -U css -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = 'css'"
 35 |     if ($LASTEXITCODE -ne 0) { throw 'Cannot connect to the local PostgreSQL cluster' }
 36 |     if ($exists -ne '1') {
 37 |         & "$PgBin\createdb.exe" -h 127.0.0.1 -p $Port -U css css
 38 |         if ($LASTEXITCODE -ne 0) { throw 'Cannot create css database' }
 39 |     }
 40 | } finally {
 41 |     $env:PGPASSWORD = $previousPassword
 42 | }
 43 | Write-Host "Ready: jdbc:postgresql://localhost:$Port/css (css / css)."
```

**[Строки 1–5](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:1>)**. param объявляет два настраиваемых параметра: путь к PostgreSQL и порт. [string]/[int] — типы. PowerShell использует переменные с `$`. ErrorActionPreference=Stop останавливает скрипт при ошибках PowerShell; для внешних exe коды проверяются явно.

**[Строки 6–8](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:6>)**. PSScriptRoot — папка самого скрипта tools. Split-Path -Parent получает папку lab-03. Затем Join-Path собирает расположение .local-postgres и файла журнала. Скрипт не обязан запускаться именно из tools: пути вычисляются от его местонахождения.

**[Строки 10–12](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:10>)**. Проверяется наличие initdb.exe. Если PostgreSQL установлен в другом месте, можно передать -PgBin. Если исполняемого файла нет, скрипт прекращает работу с понятным сообщением.

**[Строки 14–18](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:14>)**. **ВАЖНО: PG_VERSION — признак уже созданного кластера.** Если его нет, initdb создаёт новый каталог данных. Это не CREATE TABLE: сначала подготавливается сам PostgreSQL-кластер, способный содержать базы данных.

**[Строки 17–22](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:17>)**. Временный файл с учебным паролем передаётся через --pwfile. Ключ -D задаёт каталог данных, -U — начального пользователя css. Для TCP-подключений настроена парольная аутентификация SCRAM. finally удаляет только этот временный файл даже при ошибке.

**[Строки 18–19](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:18>)**. Символ `&` вызывает внешний exe. LASTEXITCODE хранит код его завершения: 0 — успех, иное значение — ошибка. Во всех вызовах важно явно проверять этот код.

**[Строки 25–28](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:25>)**. **ВАЖНО: status проверяет наш каталог данных.** Если кластер не работает, pg_ctl запускает его: -D — данные, -l — лог, -o — параметры сервера, -p 55432 — порт, -h 127.0.0.1 — локальный адрес, -w — дождаться запуска.

**[Строки 31–35](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:31>)**. Сохраняется прежний PGPASSWORD, затем временно задаётся css для подключения psql. Запрос в системный каталог pg_database проверяет наличие базы css. Параметр -X не читает пользовательский psqlrc, -tAc делает результат удобным для сравнения.

**[Строки 36–38](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:36>)**. Если база css отсутствует, createdb создаёт её. Это создание базы, а не таблицы appointment; таблица описана отдельным schema.sql.

**[Строки 40–43](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:40>)**. finally восстанавливает прежнюю переменную окружения пароля. Последняя строка печатает готовый JDBC URL. После завершения скрипта запущенный процесс PostgreSQL продолжает работать.

**[Строки 6–8](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/tools/start-local-postgres.ps1:6>)**. На этом компьютере каталог данных — `C:\Users\Амир\Documents\ChatGPT\корп разработка\labs\lab-03\.local-postgres`. В нём PostgreSQL хранит внутренние бинарные данные. Основные параметры подключения совпадают с application.properties.


<a id="file-27"></a>
## 27. compose.yaml — альтернативный PostgreSQL в Docker

Файл: [compose.yaml](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/compose.yaml>)

Позволяет запустить только PostgreSQL, если выбран контейнерный вариант. При фактической проверке использовался локальный установленный PostgreSQL.

Код с номерами строк:

```text
  1 | services:
  2 |   postgres:
  3 |     image: postgres:18
  4 |     environment:
  5 |       POSTGRES_DB: css
  6 |       POSTGRES_USER: css
  7 |       POSTGRES_PASSWORD: css
  8 |     ports:
  9 |       - "127.0.0.1:55432:5432"
 10 |     volumes:
 11 |       - appointment-postgres:/var/lib/postgresql
 12 |     healthcheck:
 13 |       test: ["CMD-SHELL", "pg_isready -U css -d css"]
 14 |       interval: 2s
 15 |       timeout: 3s
 16 |       retries: 30
 17 | 
 18 | volumes:
 19 |   appointment-postgres:
```

**[Строки 1–3](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/compose.yaml:1>)**. Описан один сервис postgres с образом postgres:18. Сборки Docker-образа Java-приложения здесь нет.

**[Строки 4–7](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/compose.yaml:4>)**. POSTGRES_DB, POSTGRES_USER и POSTGRES_PASSWORD задают начальную базу и учебного пользователя при первой инициализации пустого хранилища контейнера.

**[Строки 8–9](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/compose.yaml:8>)**. **ВАЖНО: `127.0.0.1:55432:5432`.** На компьютере подключаемся к 55432, внутри контейнера PostgreSQL слушает 5432. Привязка к 127.0.0.1 даёт локальную точку подключения.

**[Строки 10–11](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/compose.yaml:10>)**. Том appointment-postgres хранит данные Docker-варианта отдельно от жизни контейнера. Это не папка .local-postgres нативного запуска. Путь /var/lib/postgresql относится к файловой системе контейнера.

**[Строки 12–16](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/compose.yaml:12>)**. healthcheck вызывает pg_isready, чтобы проверять готовность сервера. Интервал — 2 секунды, таймаут одной проверки — 3 секунды, число повторов — 30. Готовность сервера не означает, что таблица appointment уже создана.

**[Строки 18–19](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/compose.yaml:18>)**. Объявляется именованный том. Одновременно нативный вариант и этот Compose на одном порту не запускаются: выбирается один источник PostgreSQL для приложения.


<a id="file-28"></a>
## 28. .gitignore — исключение локальных данных из Git

Файл: [.gitignore](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/.gitignore>)

Не даёт случайно добавить PostgreSQL-хранилище, лог сервера и временный пароль в исходный код.

Код с номерами строк:

```text
  1 | /.local-postgres/
  2 | /.local-postgres.log
  3 | /.pg-password.tmp
```

**[Строки 1–3](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/.gitignore:1>)**. Начальный `/` привязывает правило к папке этого .gitignore, то есть к lab-03. Исключены .local-postgres, .local-postgres.log и .pg-password.tmp. Это правила Git, а не команды удаления.

**[Строки 1–3](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/.gitignore:1>)**. Папка target и настройки IDE исключаются ещё и корневым .gitignore репозитория. Исключение из Git не удаляет файлы с диска: локальная база остаётся и после закрытия IntelliJ.


<a id="file-29"></a>
## 29. README.md — техническая инструкция

Файл: [README.md](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/README.md>)

Основная инструкция по лабораторной: требования к окружению, старт базы, запуск Maven, схема архитектуры и проверяемые сценарии.

**[Строки 1–4](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/README.md:1>)**. Описывает связь третьей лабораторной с тем же Appointment-продуктом из первых двух.

**[Строки 16–47](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/README.md:16>)**. Содержит два варианта запуска PostgreSQL и параметры подключения. Они альтернативны: проверяли нативный вариант, Docker предоставлен для переносимости.

**[Строки 48–70](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/README.md:48>)**. Объясняет полный verify, запуск unit-тестов и назначение тестовой схемы.

**[Строки 72–123](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/README.md:72>)**. Фиксирует четыре перехода статусов, различие UUID и бизнес-номера, а также роли пакетов и методов.

**[Строки 125–172](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/README.md:125>)**. Даёт SQL-команды создания таблицы, ручную демонстрацию rollback и таблицу результатов 0/1.

**[Строки 174–201](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/README.md:174>)**. Описывает запуск приложения, остановку сервера и список требований сдачи. README читают разработчик и преподаватель; JVM не выполняет его как программу.


<a id="file-30"></a>
## 30. DEFENSE-RU.md — короткая подготовка к защите

Файл: [DEFENSE-RU.md](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/DEFENSE-RU.md>)

Памятка на русском с порядком чтения кода, объяснением транзакций и планом демонстрации преподавателю.

**[Строки 3–14](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/DEFENSE-RU.md:3>)**. Подсказывает, какие классы открыть и в каком порядке.

**[Строки 16–53](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/DEFENSE-RU.md:16>)**. Объясняет два идентификатора, основные понятия Java и шаги регистрации.

**[Строки 55–111](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/DEFENSE-RU.md:55>)**. Разбирает разные результаты транзакций, JDBC, ограничения PostgreSQL и mock порта.

**[Строки 113–126](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/DEFENSE-RU.md:113>)**. Даёт последовательность демонстрации и параметры подключения. Это краткая шпаргалка; текущий подробный разбор объясняет синтаксис и строки глубже.


<a id="file-31"></a>
## 31. VERIFICATION.md — запись наблюдавшейся проверки

Файл: [VERIFICATION.md](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/VERIFICATION.md>)

Отделяет то, что было реально выполнено, от простого наличия написанного кода.

**[Строки 1–7](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/VERIFICATION.md:1>)**. Содержит дату проверки, версию PostgreSQL, использованную JDK и целевую версию Java. Запуск был на JDK 22.0.1 с компиляцией для Java 21; это разные характеристики.

**[Строки 9–16](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/VERIFICATION.md:9>)**. Фиксирует число успешных проверок: 8 ID, 4 перехода, 2 mock-сценария, 12 PostgreSQL-сценариев — всего 26.

**[Строки 18–27](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/VERIFICATION.md:18>)**. Описывает наблюдавшиеся count=0 и count=1 и ручной прогон psql.

**[Строки 29–34](<C:/Users/Амир/Documents/ChatGPT/корп разработка/labs/lab-03/VERIFICATION.md:29>)**. Указывает статические проверки, расположение отчётов и то, что Docker не использовался для этого прогона. Это снимок результата на указанную дату; при изменениях кода тесты следует запускать заново.


## Что хранится в автоматически созданных папках

Каталог данных PostgreSQL:
`C:\Users\Амир\Documents\ChatGPT\корп разработка\labs\lab-03\.local-postgres`.

Это кластер PostgreSQL с внутренними служебными файлами и данными баз.
Его файлы не являются написанными нами Java- или SQL-файлами.
Строки таблицы читают через PostgreSQL запросом SELECT.

Папка target содержит скомпилированные классы, исполняемый JAR и отчёты Surefire.
Maven создаёт их из исходников. Папка .idea хранит настройки IntelliJ.
Они не входят в 31 исходный, конфигурационный и документационный файл,
разобранный выше.

Корневой README перечисляет все лабораторные. Корневой .gitignore исключает
результаты сборки и настройки IDE. Подробный разбор выше относится к lab-03.

## Что уметь объяснить на защите

1. UUID — внутренний ID; businessKey — номер для человека.
2. Интерфейс задаёт договор; реализация передаётся сервису через конструктор.
3. VALUES (?, ?, ?, ?) отделяет SQL-команду от переданных значений.
4. insertTwice — одна транзакция и итог 0; два отдельных register — две
   транзакции и итог 1.
5. SELECT count выполняется после окончания транзакции сервиса; сам тест
   не объединяет действия общей @Transactional.

## Частые вопросы преподавателя

**Почему нельзя просто выполнить SELECT перед INSERT и проверить отсутствие номера?**
Другой запрос мог бы вставить тот же номер между этими двумя действиями.
Окончательную гарантию уникальности даёт UNIQUE на стороне PostgreSQL.

**Почему исключение дубликата находится в domain?**
Это понятная приложению ошибка. Domain не должен зависеть от Spring или JDBC.

**Почему не удалить первую запись, когда пришёл дубликат?**
Она уже была успешно зарегистрирована. Второй сценарий специально проверяет
сохранение первой записи.

**Зачем CHECK при закрытом наборе Java-статусов?**
В базу могут писать и вне нашего Java-кода. Ограничение защищает таблицу.

**Почему есть ещё проверка неизвестного статуса в mapper?**
Это защита чтения старых или некорректных данных. Тест моделирует такой случай
в своей таблице, намеренно снимая CHECK.

**Почему в unit-тесте есть new AppointmentService, а для rollback нужен Spring?**
Unit-тест проверяет move и mock, без транзакций. Проверка @Transactional требует
вызова через Spring-объект с инфраструктурой транзакций.

**Появляется ли запись от запуска Application?**
В main нет вызова register. В этой лабораторной регистрацию вызывают
интеграционные тесты.

## О наблюдавшемся результате

В последнем выполненном прогоне было 26 тестов, 0 ошибок и 0 пропусков.
Проверяли PostgreSQL 18.3; Maven запускался на JDK 22.0.1 с компиляцией
для Java 21. Ручной SQL-сценарий также подтвердил rollback и count=0.
Подробности записаны в VERIFICATION.md.

При подготовке этого руководства изменена только документация:
исходная логика и тесты остались прежними. Нового прогона это объяснение
не заменяет; после будущих изменений запускай verify снова.

Сведения об автоматически создаваемых компонентах record можно сверить с
[руководством Java 21](https://docs.oracle.com/en/java/javase/21/language/records.html).
