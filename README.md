# Jewelry — интернет-магазин ювелирных изделий (REST API)

Семестровый проект: серверное приложение на Java + Spring Boot. Вся работа с приложением идёт через Swagger UI.

## Стек

- Java 17, Spring Boot 4.1, Maven
- Spring Web MVC, Spring Data JPA (Hibernate), Spring Security
- PostgreSQL (в тестах — H2 in-memory)
- JWT (jjwt) в HttpOnly-cookies
- Caffeine (кэш), springdoc-openapi (Swagger)
- JUnit 5, Mockito, MockMvc

## Запуск

1. Установить PostgreSQL и создать базу:
   ```sql
   CREATE DATABASE jewelry;
   ```
   Или поднять PostgreSQL в Docker: `docker compose up -d` (логин/пароль `postgres`/`postgres`, база `jewelry`).
2. Если логин или пароль PostgreSQL не `postgres`/`postgres`, задать переменные окружения:
   ```powershell
   $env:DB_USERNAME="postgres"; $env:DB_PASSWORD="ваш_пароль"
   ```
   Также поддерживаются `DB_HOST`, `DB_PORT`, `DB_NAME`.
3. Запустить:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
4. Открыть Swagger UI: http://localhost:8081/swagger-ui/index.html

Таблицы создаются автоматически (`ddl-auto: update`), при первом запуске заполняются права, роли, пользователи и демо-каталог.
Вместо этого можно восстановить готовую базу из дампа (см. ниже).

### Пользователи

| Логин | Пароль | Роль |
|---|---|---|
| `admin` | `admin` | `ADMIN` |
| `manager` | `manager` | `MANAGER` |
| `user` | `user` | `USER` |

Как войти в Swagger: `POST /api/auth/login` → `{"username":"admin","password":"admin"}`. Токены сохраняются в cookies браузера и дальше подставляются автоматически.

## Роли и права

Право имеет вид `РЕСУРС:ОПЕРАЦИЯ`. Каждый эндпоинт защищён `@PreAuthorize("hasAuthority('...')")`.

| Право | USER | MODERATOR | MANAGER | ADMIN |
|---|:-:|:-:|:-:|:-:|
| `JEWELRY:READ` | ✓ | ✓ | ✓ | ✓ |
| `JEWELRY:WRITE` | | ✓ | ✓ | ✓ |
| `JEWELRY:DELETE` | | | | ✓ |
| `CATEGORY:READ` | ✓ | ✓ | ✓ | ✓ |
| `CATEGORY:WRITE` | | ✓ | ✓ | ✓ |
| `CATEGORY:DELETE` | | | | ✓ |
| `ORDER:READ` | ✓ | ✓ | ✓ | ✓ |
| `ORDER:WRITE` | ✓ | | ✓ | ✓ |
| `ORDER:DELETE` | | | ✓ | ✓ |
| `USER:READ` | | | ✓ | ✓ |
| `USER:WRITE`, `USER:DELETE` | | | | ✓ |
| `ROLE:READ/WRITE/DELETE` (роли и права) | | | | ✓ |
| `REPORT:READ` | | | ✓ | ✓ |
| `CART:READ`, `CART:WRITE` | ✓ | | ✓ | ✓ |

Без входа — `401 Unauthorized`, без нужного права — `403 Forbidden`.

## API

| Раздел | Эндпоинты |
|---|---|
| Аутентификация | `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `GET /api/auth/info`, `PUT /api/auth/change_password` |
| Изделия | `GET /api/jewelry` (фильтры + пагинация), `GET /api/jewelry/{id}`, `POST /api/jewelry`, `PUT /api/jewelry/{id}`, `DELETE /api/jewelry/{id}` (снятие с продажи), `POST /api/jewelry/{id}/photo`, `POST /api/jewelry/import` (CSV) |
| Категории | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` на `/api/categories` |
| Заказы | `POST /api/orders`, `GET /api/orders`, `GET /api/orders/{id}`, `GET /api/users/{userId}/orders`, `PUT /api/orders/{id}` (адрес), `PUT /api/orders/{id}/status`, `POST /api/orders/{id}/cancel` (отмена), `DELETE /api/orders/{id}` |
| Корзина | `GET /api/cart`, `POST /api/cart/items`, `PUT /api/cart/items/{jewelryId}`, `DELETE /api/cart/items/{jewelryId}`, `DELETE /api/cart`, `POST /api/cart/checkout`, `GET /api/users/{userId}/cart` |
| Пользователи | `POST /api/users` (регистрация покупателя), `GET`, `GET /{id}`, `PUT /{id}` (контакты, блокировка, роли), `DELETE /{id}` |
| Роли | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` на `/api/roles` |
| Права | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` на `/api/permissions` |
| Отчёты | `GET /api/reports/sales` (JSON), `GET /api/reports/sales/export` (CSV-файл), `GET /api/reports/stream` (SSE: `report-ready`, `order-cancelled`) |

## Корзина

Сущности `Cart` (одна на пользователя) и `CartItem` (изделие + количество). Работает с корзиной текущего пользователя (по токену).

- корзина создаётся при первом добавлении; повторное добавление того же изделия суммирует количество;
- нельзя добавить больше, чем есть на складе, и снятое с продажи изделие;
- товар в корзине не резервируется: склад списывается при `POST /api/cart/checkout`, после чего корзина очищается;
- в ответе для каждой позиции есть флаг `available` (товар закончился или снят с продажи после добавления).

## Отмена заказа

`POST /api/orders/{id}/cancel` с телом `{"reason": "..."}`:

- доступна до отправки: `NEW`, `CONFIRMED`, `PAID`. После отправки — только возврат (`DELIVERED` → `RETURNED`);
- покупатель может отменить только свой заказ (иначе 403), менеджер и администратор (`ORDER:DELETE`) — любой;
- все позиции возвращаются на склад;
- в заказе сохраняются `cancelReason`, `cancelledAt`, `cancelledBy`;
- для оплаченного заказа фиксируется сумма к возврату `refundAmount`;
- повторная отмена — 400;
- после коммита в SSE-ленту `/api/reports/stream` уходит событие `order-cancelled`.

Смена статуса на `CANCELLED` через `PUT /api/orders/{id}/status` идёт по той же логике.

## Как выполнены требования

| Требование | Реализация |
|---|---|
| MVC (Controller / Service / Repository) | пакеты `api` + `controller`, `service`, `repository` |
| PostgreSQL | `application.yaml`, драйвер `org.postgresql`, `docker-compose.yml` |
| Stateless + JWT в HttpOnly-cookie | `SecurityConfig` (`STATELESS`), `CookieUtil` (`httpOnly(true)`), `JwtAuthFilter` |
| Access-токен не хранится на сервере | проверяется только по подписи и сроку (`JwtTokenProviderImpl.validateToken`) |
| Refresh хранится только как хэш | `Token.tokenHash` = SHA-256 (`TokenHasher`); при `refresh` старый токен отзывается (ротация), при `logout` — все токены пользователя |
| Экспорт отчётов | `GET /api/reports/sales/export` — CSV (сводка, выручка по металлам, список заказов), открывается в Excel |
| Логи | `LoggingAspect` (AOP): каждый вызов контроллера (INFO: пользователь, аргументы, результат, время) и сервиса (DEBUG), пароли и токены маскируются; бизнес-логи `@Slf4j` во всех сервисах; `GlobalExceptionHandler` (4xx — WARN, 5xx — ERROR); `RequestLoggingInterceptor` (HTTP-запросы); `LoginLogger`, `JwtAuthFilter`, `JwtAuthEntryPoint` (безопасность); файл `logs/jewelry.log` |
| Swagger | springdoc, `@Tag` / `@Operation` на всех эндпоинтах |
| CRUD на все сущности | изделия, категории, заказы, корзина, пользователи, роли, права |
| Кастомные исключения | `NotFoundException` (404), `BusinessException` (400), `InvalidFileException` (400), `UnauthorizedException` (401) + `GlobalExceptionHandler` |
| Кастомная валидация | `@ValidHallmark` — проба допустима для металла (серебро 585 → 400), `@ValidPhone` — телефон `+7XXXXXXXXXX` / `8XXXXXXXXXX` (пакет `validation`) |
| Уведомления | SSE-лента `GET /api/reports/stream`: событие `report-ready` (планировщик каждые 10 сек запускает фоновую генерацию отчёта, `@Async`) и `order-cancelled` (отмена заказа) |

Дополнительно: загрузка фото изделий с проверкой сигнатуры файла (JPEG/PNG), импорт каталога из CSV (каждая строка в своей транзакции), кэш каталога (Caffeine).

## Тесты

```powershell
.\mvnw.cmd test
```

Тесты используют H2 в памяти и не трогают PostgreSQL.

| Класс | Что проверяет |
|---|---|
| `JewelryServiceTest` | бизнес-логика каталога (Mockito) |
| `JewelryControllerTest` | контроллер изделий (Mockito) |
| `JewelryControllerIntegrationTest` | HTTP-слой: маршруты, валидация, multipart (`@WebMvcTest`) |
| `JewelryFullIntegrationTest` | полный цикл с БД и кэшем (`@SpringBootTest`) |
| `CrudIntegrationTest` | CRUD категорий, прав, ролей, пользователей, заказов и экспорт CSV |
| `JewelryApplicationTests` | вход, ротация и отзыв refresh-токена, хранение только хэша, ограничения по ролям, корзина, отмена заказа |
| `CustomValidatorsTest` | `@ValidHallmark` и `@ValidPhone` |

## Дамп базы

Файл `db/jewelry_dump.sql` — дамп PostgreSQL с готовыми данными.

Восстановление:
```powershell
psql -U postgres -c "CREATE DATABASE jewelry;"
psql -U postgres -d jewelry -f db/jewelry_dump.sql
```

## Структура

```
src/main/java/ru/university/jewelry
├── api            интерфейсы REST API с аннотациями Swagger
├── controller     реализация API, проверки прав
├── service        бизнес-логика
├── repository     Spring Data JPA (+ spec — фильтры каталога)
├── model          JPA-сущности
├── dto            запросы и ответы
├── validation     кастомные аннотации валидации
├── exception      исключения и глобальный обработчик
├── aspect         сквозное логирование (AOP)
├── jwt, util      JWT, cookies, хэширование токенов
├── storage        сохранение фото
├── report         импорт CSV
├── scheduler, subcriber  фоновая генерация отчётов
└── config         безопасность, кэш, async, логирование, начальные данные
```
