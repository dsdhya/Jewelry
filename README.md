# Jewelry — интернет-магазин ювелирных изделий (REST API + Web UI)

Семестровый проект: серверное приложение на Java + Spring Boot с REST API (Swagger UI) и веб-интерфейсом ([index.html](src/main/resources/static/index.html)).

## Стек

- Java 17, Spring Boot 4.1, Maven
- Spring Web MVC, Spring Data JPA (Hibernate), Spring Security
- PostgreSQL (в тестах — H2 in-memory)
- JWT (jjwt) в HttpOnly-cookies
- Apache POI (`poi-ooxml` — экспорт отчётов в `.xlsx` с графиками и тепловой картой)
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
   Также поддерживаются `DB_HOST`, `DB_PORT`, `DB_NAME`, `LOW_STOCK_THRESHOLD` (по умолчанию `2`), `UNPAID_CANCEL_HOURS` (по умолчанию `24`).
3. Запустить:
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
4. Открыть:
   - Веб-интерфейс: http://localhost:8081/
   - Swagger UI: http://localhost:8081/swagger-ui/index.html

Таблицы создаются автоматически (`ddl-auto: update`), при первом запуске идемпотентно заполняются права, роли, пользователи и демо-каталог (`DataInitializer`).

### Пользователи

| Логин | Пароль | Роль |
|---|---|---|
| `admin` | `admin` | `ADMIN` |
| `manager` | `manager` | `MANAGER` |
| `user` | `user` | `USER` |

Новые покупатели могут зарегистрироваться самостоятельно через `POST /api/auth/register` (им автоматически назначается роль `USER`) или через кнопку «Регистрация» в веб-интерфейсе.
Вход в Swagger: `POST /api/auth/login` → `{"username":"admin","password":"admin"}`. Токены сохраняются в `HttpOnly`-cookies и дальше подставляются автоматически.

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
| `ORDER:MANAGE` (список всех заказов, смена статусов, чужие заказы) | | | ✓ | ✓ |
| `ORDER:DELETE` | | | ✓ | ✓ |
| `USER:READ` | | | ✓ | ✓ |
| `USER:WRITE`, `USER:DELETE` | | | | ✓ |
| `ROLE:READ/WRITE/DELETE` (роли и права) | | | | ✓ |
| `REPORT:READ` (отчёты, экспорт, аналитика) | | | ✓ | ✓ |
| `CART:READ`, `CART:WRITE` | ✓ | | ✓ | ✓ |

Без входа — `401 Unauthorized`, без нужного права — `403 Forbidden`.

## API

| Раздел | Эндпоинты |
|---|---|
| Аутентификация | `POST /api/auth/login`, `POST /api/auth/register`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `GET /api/auth/info` (включая `id`), `PUT /api/auth/change_password` |
| Изделия | `GET /api/jewelry` (фильтры `categoryId`, `metal`, `hallmark`, `size`, `minPrice`, `maxPrice`, `lowStock=true` + пагинация `page`/`pageSize`), `GET /api/jewelry/{id}`, `POST /api/jewelry`, `PUT /api/jewelry/{id}`, `DELETE /api/jewelry/{id}` (снятие с продажи), `POST /api/jewelry/{id}/photo`, `DELETE /api/jewelry/{id}/photo`, `POST /api/jewelry/import` (CSV) |
| Категории | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` на `/api/categories` |
| Заказы | `POST /api/orders`, `GET /api/orders` (пагинация + фильтры `status`, `userId`, `from`, `to`, только `ORDER:MANAGE`), `GET /api/orders/{id}`, `GET /api/users/{userId}/orders`, `PUT /api/orders/{id}` (адрес), `PUT /api/orders/{id}/status` (`ORDER:MANAGE`), `POST /api/orders/{id}/cancel`, `DELETE /api/orders/{id}` |
| Корзина | `GET /api/cart`, `POST /api/cart/items`, `PUT /api/cart/items/{jewelryId}`, `DELETE /api/cart/items/{jewelryId}`, `DELETE /api/cart`, `POST /api/cart/checkout`, `GET /api/users/{userId}/cart` |
| Пользователи | `POST /api/users`, `GET`, `GET /{id}`, `PUT /{id}` (контакты, блокировка, роли), `DELETE /{id}` |
| Роли | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` на `/api/roles` |
| Права | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` на `/api/permissions` |
| Аналитика | `GET /api/analytics/top-products`, `GET /api/analytics/abc` (ABC-анализ), `GET /api/analytics/stock-forecast?days=30` (прогноз остатков) |
| Отчёты | `GET /api/reports/sales` (JSON), `GET /api/reports/sales/export?format=xlsx\|csv` (Excel с графиком и тепловой картой или CSV), `GET /api/reports/stream` (SSE: `report-ready`, `order-cancelled`, `low-stock`) |

## Веб-интерфейс (`http://localhost:8081/`)

- Авторизация с автообновлением токена по `refresh_token`, регистрация покупателя, выход.
- Каталог с фильтрами (включая `Малый остаток`), пагинацией, добавлением/редактированием/снятием изделий (для `MANAGER`/`ADMIN`), загрузкой и удалением фото, импортом CSV.
- Серверная корзина (`/api/cart`) с проверкой доступности позиций и оформлением заказа.
- Заказы: покупатель видит и отменяет только свои заказы, менеджер/админ — все заказы с фильтрами по статусу/датам/покупателю и управлением статусами.
- Вкладка «Отчёты и аналитика» (`REPORT:READ`): сводка по продажам, скачивание Excel (`.xlsx`) и CSV, Топ изделий, ABC-анализ, прогноз исчерпания остатков и SSE-лента событий (`report-ready`, `order-cancelled`, `low-stock`).

## Корзина, отмена и автоотмена заказов

- **Корзина:** сущности `Cart` и `CartItem`, привязанные к текущему пользователю. Склад списывается при `POST /api/cart/checkout`, после чего корзина очищается.
- **Отмена заказа (`POST /api/orders/{id}/cancel`):** доступна в статусах `NEW`, `CONFIRMED`, `PAID`; возвращает позиции на склад, сохраняет `cancelReason`, `cancelledAt`, `cancelledBy`, для оплаченного заказа фиксирует `refundAmount` и публикует `OrderCancelledEvent` в SSE.
- **Изоляция покупателей:** без права `ORDER:MANAGE` покупатель не может смотреть общий список `/api/orders`, менять статусы или обращаться к чужим заказам (`403 Forbidden`).
- **Планировщик автоотмены (`UnpaidOrderScheduler`):** периодически отменяет неоплаченные заказы (`NEW`, `CONFIRMED`) старше `UNPAID_CANCEL_HOURS` часов с возвратом остатков на склад и записью `cancelledBy="system"`.

## Аналитика и экспорт отчётов

- **Excel (`.xlsx`):** `SalesExcelExporter` формирует книгу с 4 листами: `Сводка`, `По металлам` (столбчатая диаграмма), `Тепловая карта` (выручка по категориям и месяцам с условным форматированием) и `Заказы` (с автофильтром).
- **Топ изделий (`/api/analytics/top-products`):** рейтинг по выручке из оплаченных/отправленных/доставленных заказов.
- **ABC-анализ (`/api/analytics/abc`):** классификация изделий (`A` — первые 80% выручки, `B` — следующие 15%, `C` — оставшиеся 5% и без продаж).
- **Прогноз остатков (`/api/analytics/stock-forecast?days=30`):** расчёт средней скорости продаж в день и прогнозируемого числа дней/даты исчерпания запаса.

## Тесты

```powershell
.\mvnw.cmd test
```

Тесты используют H2 в памяти и не трогают PostgreSQL.

| Класс | Что проверяет |
|---|---|
| `JewelryServiceTest` | бизнес-логика каталога, загрузка и удаление фото, low-stock события (Mockito) |
| `JewelryControllerTest` | контроллер изделий (Mockito) |
| `JewelryControllerIntegrationTest` | HTTP-слой: маршруты, валидация, multipart (`@WebMvcTest`) |
| `JewelryFullIntegrationTest` | полный цикл каталога с БД и кэшем (`@SpringBootTest`) |
| `CrudIntegrationTest` | CRUD категорий, прав, ролей, пользователей, заказов; экспорт CSV/Excel; аналитика; `lowStock`; пагинация/изоляция заказов; автоотмена неоплаченных |
| `JewelryApplicationTests` | вход, саморегистрация, ротация и отзыв refresh-токена, фото (загрузка/удаление), ограничения по ролям, корзина, отмена заказа |
| `CustomValidatorsTest` | `@ValidHallmark` и `@ValidPhone` |

## Дамп базы PostgreSQL

Чтобы сохранить дамп после запуска и наполнения БД:
```powershell
New-Item -ItemType Directory -Force db
pg_dump -U postgres -d jewelry -f db/jewelry_dump.sql
```

Восстановление:
```powershell
psql -U postgres -c "CREATE DATABASE jewelry;"
psql -U postgres -d jewelry -f db/jewelry_dump.sql
```

## Структура

```
src/main/java/ru/university/jewelry
├── api            интерфейсы REST API с аннотациями Swagger
├── controller     реализация API, проверки прав, SSE
├── service        бизнес-логика (включая AnalyticsService, AuthService, CartService, OrderService)
├── repository     Spring Data JPA (+ spec — фильтры каталога и заказов)
├── model          JPA-сущности
├── dto            запросы, ответы и события
├── validation     кастомные аннотации валидации (@ValidHallmark, @ValidPhone)
├── exception      исключения и глобальный обработчик
├── aspect         сквозное логирование (AOP)
├── jwt, util      JWT, cookies, хэширование токенов
├── storage        сохранение и удаление фото
├── report         импорт CSV и экспорт Excel (.xlsx)
├── scheduler, subcriber  фоновая генерация отчётов и автоотмена неоплаченных заказов
└── config         безопасность, кэш, async, логирование, начальные данные
```
