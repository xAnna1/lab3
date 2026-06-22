# ЛР3 — Учёт реактивов и склада

Продолжение ЛР2. К программе учёта химических реактивов добавлены:

- **Этап 5** — пользователи и авторизация (хранение в отдельном файле, в кодовой базе остался как переходный слой);
- **Этап 6** — миграция хранения данных на **PostgreSQL через JDBC** (ручной SQL, без ORM).

UI остался **master-detail** (как в ЛР2) и получил **окно входа** + **колонку Owner** + права на кнопки «Изменить/Архивировать/Удалить».

## Предметная область

- **Реактив** (`Reagent`) — вид химического вещества.
- **Партия** (`ReagentBatch`) — конкретная физическая бутылка/упаковка реактива.
- **Движение** (`StockMove`) — изменение остатка партии: приход (`IN`), расход (`OUT`), списание (`DISCARD`).
- **Пользователь** (`User`) — логин + хеш пароля (SHA-256).

## Требования

- **Java 17** или новее (компиляция под уровень 17).
- **Maven 3.8+**.
- **JavaFX** и **PostgreSQL JDBC** подключены через `pom.xml` и подтягиваются автоматически — устанавливать отдельно ничего не нужно.
- **PostgreSQL** 13+ (локально или удалённо).
- IDE не требуется: сборка и запуск выполняются командами Maven.

## Подготовка базы данных

Самый быстрый путь — через Docker (см. ниже). Если PostgreSQL уже стоит локально, используйте обычные `psql`-команды.

### Вариант A. PostgreSQL в Docker (рекомендуется)

В корне `lr3/` лежит готовый `docker-compose.yml`. Он поднимает PostgreSQL 16 на `localhost:5432` с БД `lab3` / логином `lab3` / паролем `lab3` и **автоматически** накатывает `schema.sql` при первом старте.

```sh
# 1) поднять PostgreSQL
docker compose up -d

# 2) подготовить конфиг приложения (значения уже совпадают с docker-compose)
cp config.properties.example config.properties

# 3) собрать и запустить — см. раздел «Сборка» и «Запуск» ниже
mvn clean package
mvn javafx:run        # UI с окном входа
```

Полезные команды:

```sh
docker compose ps                # статус контейнера
docker compose logs -f postgres  # логи (полезно при первом запуске)
docker compose exec postgres psql -U lab3 -d lab3   # psql внутри контейнера
docker compose down              # остановить (данные сохраняются в volume)
docker compose down -v           # остановить и снести данные
```

> Если меняете `schema.sql`, выполните `docker compose down -v` и снова `docker compose up -d` — schema.sql применяется только при первой инициализации тома.

### Вариант B. Локально установленный PostgreSQL

1. Создайте базу и пользователя:

   ```sh
   createdb lab3
   createuser -P lab3      # задайте пароль
   psql -d lab3 -c "GRANT ALL ON DATABASE lab3 TO lab3;"
   ```

2. Накатите схему:

   ```sh
   psql -U lab3 -d lab3 -f schema.sql
   ```

3. Скопируйте `config.properties.example` в `config.properties` и при необходимости поправьте значения:

   ```properties
   db.url=jdbc:postgresql://localhost:5432/lab3
   db.user=lab3
   db.password=lab3
   ```

Реальный `config.properties` в репозиторий не кладётся (он в `.gitignore`).

Любое значение можно перебить переменной окружения: `DB_URL`, `DB_USER`, `DB_PASSWORD` (приоритет у переменных) — удобно для CI и для быстрого переключения между несколькими БД.

## Сборка

```sh
mvn clean package
```

## Запуск

### Графический интерфейс (по умолчанию)

```sh
mvn javafx:run
```

Открывается **окно входа**. Можно либо ввести логин/пароль и нажать «Войти», либо нажать «Зарегистрироваться» (создаст пользователя и сразу выполнит вход). После успешного входа открывается главное окно master-detail.

### Консольный интерфейс

```sh
mvn javafx:run@cli
```

или через собранный jar:

```sh
java -jar target/lr3-reagents-1.0-SNAPSHOT.jar cli
```

Команда `help` внутри CLI выводит полный список команд.

## Пользователи и права

### Команды CLI

```
register     — зарегистрировать нового пользователя (логин + пароль)
login        — войти под существующим пользователем
logout       — выйти
whoami       — текущий пользователь (или «не авторизован»)
```

Команды **чтения** (`reag_list`, `batch_list`, `batch_show`, `move_list`, `stock_report`, `help`) доступны **всем** — это зафиксированный выбор. Команды **изменения** (`reag_add`, `batch_add`, `move_add`, `batch_update`, `batch_archive`, `save`) требуют входа.

### Правило владельца

При создании любого объекта (`Reagent`, `ReagentBatch`, `StockMove`) полю `ownerUsername` присваивается логин текущего пользователя.

Изменять, архивировать, удалять и регистрировать движения **можно только по своим объектам**. Попытка тронуть чужой объект:

- в CLI — `Ошибка: у вас нет прав на изменение этого объекта`;
- в UI — кнопки `Изменить/Архивировать/Удалить` для чужих объектов задизейблены; при обходе всё равно показывается Alert с этим же сообщением.

### Хранение паролей

Пароли хешируются SHA-256 (`MessageDigest.getInstance("SHA-256")`, UTF-8 байты). **Соль и многораундовые KDF (bcrypt/PBKDF2) сознательно не используются** — задача учебная, внешние библиотеки запрещены. Для реальной системы такой хеш недостаточен.

## Схема БД

`schema.sql` лежит в корне проекта. Кратко:

| Таблица | Колонки | Ключи |
| --- | --- | --- |
| `users` | `id`, `login` UNIQUE, `password_hash`, `created_at` | PK `id` |
| `reagents` | `id`, `name`, `formula?`, `cas?`, `hazard_class?`, `owner_username`, `created_at`, `updated_at` | PK `id`, FK `owner_username` → `users.login` |
| `reagent_batches` | `id`, `reagent_id`, `label`, `quantity_current`, `unit`, `location`, `expires_at?`, `status`, `owner_username`, `created_at`, `updated_at` | PK `id`, FK `reagent_id` → `reagents.id`, FK `owner_username` → `users.login` |
| `stock_moves` | `id`, `batch_id`, `type`, `quantity`, `unit`, `reason?`, `owner_username`, `moved_at`, `created_at` | PK `id`, FK `batch_id` → `reagent_batches.id`, FK `owner_username` → `users.login` |

- Все `id` — `BIGSERIAL`, генерация на стороне БД (программа получает значение через `RETURNING id`).
- Enum-поля `unit`, `status`, `type` хранятся как `TEXT` с `CHECK`-ограничением допустимых значений (PostgreSQL ENUM не используется — для студента это проще).
- Все временны́е метки — `TIMESTAMPTZ`; nullable только `expires_at`.
- Внешний ключ владельца — на `users.login` (вариант «owner = username»).

## Слой доступа к данным

Пакет `repository`:

- `Database` — загрузка `config.properties` (или env), `openConnection()`, `verifyConnection()`.
- `DatabaseException` — понятная ошибка работы с БД для пользователя.
- `JdbcSupport` — общие утилиты (коды SQLState, конвертация `Instant`↔`TIMESTAMPTZ`).
- `UserRepository`, `ReagentRepository`, `ReagentBatchRepository`, `StockMoveRepository` — по одному репозиторию на сущность (`insert`/`update`/`deleteById`/`findById`/`findAll` + специфичные запросы). Только `PreparedStatement` + `ResultSet` + `try-with-resources`. Маппинг `ResultSet` → объект вынесен в `fromRow(rs)`.

Ошибки SQL:

- нарушение уникальности логина (`SQLState 23505`) → `Ошибка: логин уже занят`;
- нарушение FK при удалении (`SQLState 23503`) → понятное сообщение «нельзя удалить … на него ссылаются …»;
- недоступность БД → `Ошибка: не удалось подключиться к базе данных. Проверьте настройки подключения.`

Stacktrace пользователю не показывается ни в CLI, ни в UI.

## Что стало с XML-слоем ЛР2

- `load` (восстановление коллекции из XML-снимка) из CLI и UI **убран**: источник истины теперь БД, синхронизация XML-снимка с БД на уровне студенческого кода будет хрупкой.
- `save` (экспорт текущего состояния памяти в XML, формат ЛР2) **остался**:
  - CLI: `save data.xml` (требуется вход);
  - UI: кнопка «Экспорт в XML...».
- Классы `FileStorage`, `LabData`, `FileLoadException`, `UserFileStorage` остались в коде как наследие ЛР2 / переходного этапа 5. В активном пути выполнения ЛР3 они не используются.

## Структура проекта

```
lr3/
├── pom.xml
├── README.md
├── schema.sql                       (НОВОЕ)
├── config.properties.example        (НОВОЕ)
├── docker-compose.yml               (НОВОЕ: PostgreSQL в одну команду)
├── .gitignore                       (расширен)
└── src/main/java/ru/javalaboratory1/lab/
    ├── Main.java                    (точка входа; подключение к БД + загрузка кеша)
    ├── domain/                      (Reagent/ReagentBatch/StockMove/enums + НОВОЕ: User)
    ├── validation/                  (валидаторы из ЛР1 + НОВОЕ: UserValidator)
    ├── service/
    │    ├── ReagentService          (кеш + синхронные апдейты через ReagentRepository)
    │    ├── ReagentBatchService     (кеш + синхронные апдейты через ReagentBatchRepository)
    │    ├── StockMoveService        (кеш + синхронные апдейты через StockMoveRepository)
    │    ├── LabService              (только экспорт в XML)
    │    ├── UserService             (НОВОЕ: register/login/logout, owner-checks)
    │    ├── UserStore               (НОВОЕ: интерфейс хранилища пользователей)
    │    └── PasswordHasher          (НОВОЕ: SHA-256)
    ├── repository/                  (НОВОЕ: JDBC-слой)
    │    ├── Database, DatabaseException, JdbcSupport
    │    ├── UserRepository          (implements UserStore)
    │    ├── ReagentRepository
    │    ├── ReagentBatchRepository
    │    └── StockMoveRepository
    ├── storage/                     (наследие ЛР2: XML save; UserFileStorage переходного этапа 5)
    ├── cli/                         (команды из ЛР2 + НОВОЕ: AuthCommands; гейтинг write-команд)
    └── ui/
        ├── MainApp                  (Master-Detail; колонка Owner; права на кнопки; экспорт)
        ├── LoginWindow              (НОВОЕ: модальное окно входа/регистрации)
        ├── ReagentDialog/BatchDialog/BatchEditDialog/MoveDialog (из ЛР2)
        └── UiAlerts
```

## Сценарии (мысленный прогон)

### Этап 5 (auth, файловый режим — проверено в commit beab633)

1. `register user1 / pass1` → создан, в `users.xml` хеш (не открытый пароль). ✅ smoke-tested.
2. Повторный `register user1` → `Ошибка: логин уже занят`. ✅.
3. `reag_add` без входа → `Ошибка: требуется вход (login)`. ✅ smoke-tested.
4. `login user1 / wrong` → `Ошибка: неверный логин или пароль`. ✅ smoke-tested.
5. `login user1 / pass1` → вход, `whoami` показывает `user1`. ✅ smoke-tested.
6. `reag_add` → у реактива `ownerUsername = user1`. ✅ smoke-tested.
7. user2: `batch_archive`/`batch_update` чужого batch user1 → `Ошибка: у вас нет прав на изменение этого объекта`. ✅ smoke-tested.
8. Перезапуск → user1/user2 не пропали (XML файл подхватился). ✅ smoke-tested.

### Этап 6 (PostgreSQL, JDBC)

9. `psql -f schema.sql`; `config.properties` с правильными настройками; запуск с настроенным окружением → подключение ОК, данные загрузились из БД (см. строку «Подключение к БД установлено. Загружено реактивов: …, партий: …, движений: …»). ✅ путь покрыт `Database.verifyConnection()` + `service.reload()`.
10. `reag_add` → INSERT с `RETURNING id`, объект в `reagents` и в памяти, id выдан БД. ✅ код покрыт `ReagentRepository.insert`.
11. Перезапуск → данные на месте (читаются из БД, не из файла). ✅ при старте `service.reload()` подтягивает всё из БД.
12. Запуск с неверным паролем БД / недоступным хостом → `Ошибка: не удалось подключиться к базе данных. Проверьте настройки подключения.`, программа не упала. ✅ smoke-tested.
13. `register` с занятым логином на уровне БД → `IllegalArgumentException("логин уже занят")`, понятное сообщение. ✅ покрыто веткой `JdbcSupport.isUniqueViolation` в `UserRepository.insert`.
14. Удаление реактива, на который ссылается batch → `Ошибка: нельзя удалить реактив #N: на него ссылаются партии. Удалите их сначала.` ✅ покрыто веткой `JdbcSupport.isForeignKeyViolation` в `ReagentRepository.deleteById`; в UI доступно по кнопке «Удалить».

### UI

15. Запуск UI → сначала окно входа (`LoginWindow`). ✅.
16. Неверный вход → Alert, главное окно не открылось. ✅ `e.consume()` оставляет диалог открытым.
17. Верный вход → главное окно master-detail; статус-метка показывает текущего пользователя. ✅.
18. Owner отображается и в master-row, и в detail; Edit/Archive/Delete активны только для своих объектов; для чужих — задизейблены, при принудительном вызове через код Alert «нет прав». ✅ `updateButtons` + явный `isOwner` check.
19. Добавить реактив через UI → после Refresh виден, owner = текущий. ✅.
20. Список не обновляется сам без Refresh; Refresh перечитывает БД. ✅ обновление только в `refresh()` (по кнопке/смене сущности/при старте).

## Известные упрощения

- **Хеширование паролей** — SHA-256 без соли/раундов. Учебное упрощение.
- **Транзакции** — каждая операция автокоммит-стейтментом. Например, движение по партии выполняется двумя запросами: `UPDATE reagent_batches` (через `applyMove`) + `INSERT INTO stock_moves`. Если второй упадёт, БД останется в промежуточном состоянии; для лабораторного объёма данных это приемлемо, в продакшене такие пары обернули бы в транзакцию.
- **Конфигурация JavaFX-плагина** — нет фикс-фрейма мощностей, запуск через `mvn javafx:run` подразумевает локально установленный JDK 17+.
- **`UserFileStorage` и `FileStorage.load`** остались в коде как наследие ЛР2 / переходного этапа 5, в активном пути выполнения ЛР3 не используются.
