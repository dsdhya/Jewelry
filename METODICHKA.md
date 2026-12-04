# Методичка по новым функциям проекта `Jewelry-master`

## Команды и адреса

* Запуск сервера: `.\mvnw.cmd spring-boot:run`
* Запуск всех тестов: `.\mvnw.cmd test`
* Фронт: `http://localhost:8081/`
* Swagger UI: `http://localhost:8081/swagger-ui/index.html`

---

## 1. Авторизация, JWT и роли (RBAC)

**Зачем:** закрыть API от неавторизованных запросов (`401 Unauthorized`) и заложить модель ролей/прав доступа.

**Где реализовано:**
* `config/SecurityConfig.java` — stateless-сессии, `BCryptPasswordEncoder`, `JwtAuthFilter`. Открыты только `/api/auth/login`, `/api/auth/refresh`, Swagger, `/`, `/index.html`, `/jewelry-photos/**`, `/error` и `DispatcherType.ASYNC`.
* `config/DataInitializer.java` (`@Profile("!test")`) — при старте создаёт права, роли и тестовых пользователей.
* `controller/AuthenticationController.java` + `service/AuthService.java` — эндпоинты аутентификации.
* `jwt/` (`JwtTokenProviderImpl`, `JwtAuthFilter`, `JwtAuthEntryPoint`, `UserDetailsServiceImpl`) + `util/CookieUtil.java` — генерация и проверка JWT в `HttpOnly` cookies (`access_token` — 5 мин, `refresh_token` — 7 дней).
* `model/` (`User`, `Role`, `Permission`, `Token`, `TokenType`) — хранение ролей, прав и выданных токенов в БД (в `Token` колонка названа `token_value`, т.к. `value` — зарезервированное слово в H2).
* `exception/GlobalExceptionHandler.java` — перехват `AccessDeniedException` → `403 FORBIDDEN`.

**Учётные записи (создаются автоматически):**
| Логин | Пароль | Роль | Права |
|---|---|---|---|
| `admin` | `admin` | `ADMIN` | `JEWELRY:READ`, `JEWELRY:WRITE`, `JEWELRY:DELETE` |
| `manager` | `manager` | `MANAGER` | `JEWELRY:READ`, `JEWELRY:WRITE` |
| `user` | `user` | `USER` | `JEWELRY:READ` |

**Куда тыкать и что происходит:**
1. На сайте `http://localhost:8081/` в шапке нажать **«Войти»** (по умолчанию подставлено `admin`/`admin`), либо в Swagger вызвать `POST /api/auth/login` с `{"username":"admin","password":"admin"}` (поля cookies в Swagger оставлять пустыми).
2. Сервер проверяет пароль, записывает токены в таблицу `tokens` и кладёт их в `HttpOnly` cookies браузера.
3. `GET /api/auth/info` — возвращает логин, роли и права текущего пользователя.
4. `POST /api/auth/refresh` — обновляет `access_token` по `refresh_token` cookie.
5. `POST /api/auth/logout` — отзывает токены (`disabled = true`) и удаляет cookies.
6. `PUT /api/auth/change_password` — смена пароля (требует `JEWELRY:READ`).

---

## 2. Загрузка фото изделий (с проверкой magic bytes)

**Зачем:** прикреплять к изделиям только настоящие изображения (`.jpg` / `.png`), проверять формат по байтам и отображать их на фронте.

**Где реализовано:**
* `model/Jewelry.java` + `dto/JewelryResponse.java` — добавлено поле `photoUrl`.
* `storage/FileSignatureValidator.java` — проверяет первые байты файла (`FF D8 FF` для JPEG, `89 50 4E 47...` для PNG). Поддельный файл (например `.txt`, переименованный в `.jpg`) отклоняется с `400 Bad Request` (`InvalidFileException`).
* `storage/LocalFileStorageService.java` — сохраняет файл в `./storage/jewelry-photos/<uuid>.jpg|png`.
* `config/AppPropertiesConfig.java` — раздаёт загруженные файлы по URL `/jewelry-photos/**`.
* `api/JewelryApi.java` + `controller/JewelryController.java` + `service/JewelryService.java` — `POST /api/jewelry/{id}/photo` (`multipart/form-data`).

**Куда тыкать:**
* На сайте `http://localhost:8081/` на карточке изделия нажать **«📷 Фото»** и выбрать `.jpg`/`.png` — фото сохранится и сразу отобразится в карточке.
* В Swagger: `POST /api/jewelry/{id}/photo` → указать `id` и прикрепить файл → вернёт `/jewelry-photos/<uuid>.jpg`.

---

## 3. Импорт каталога из CSV

**Зачем:** массово загружать изделия из файла без отката всего файла при ошибке в одной строке.

**Где реализовано:**
* `report/JewelryImportService.java` — построчно читает CSV (8 колонок: `article,name,category,metal,hallmark,weightGrams,price,stockQuantity`), возвращает `CsvImportResult(totalRows, imported, failed, errors)`.
* `report/JewelryRowImporter.java` — метод `importRow(...)` с `@Transactional(propagation = Propagation.REQUIRES_NEW)`. Каждая строка сохраняется в отдельной транзакции: если одна строка упала (дубликат артикула, ошибка формата), остальные всё равно импортируются. Недостающие категории создаются автоматически.
* `api/JewelryApi.java` + `controller/JewelryController.java` — `POST /api/jewelry/import` (`multipart/form-data`).
* `catalog.csv` в корне проекта — готовый пример для проверки.

**Куда тыкать:**
* На сайте над каталогом выбрать `catalog.csv` → **«Загрузить CSV»** (либо в Swagger `POST /api/jewelry/import`). При повторной загрузке того же файла вернёт `failed: 3` (дубликат артикула).

---

## 4. Цветное логирование входов и HTTP-запросов

**Зачем:** видеть в консоли, кто, какой URL, каким методом вызывал и за сколько миллисекунд он выполнился.

**Где реализовано:**
* `config/LoginLogger.java` — слушает `AuthenticationSuccessEvent` → выводит **фиолетовым** `User [admin] logged successfully`.
* `config/RequestLoggingInterceptor.java` + `mapper/HttpMethodColors.java` + `model/ANSIColor.java` — перехватывает HTTP-запросы, выводит `requested URL` / `completed URL ... in X ms` (цвета: `GET` — синий, `POST` — зелёный, `PUT` — оранжевый, `DELETE` — красный).

**Где смотреть:** вкладка **Terminal** в VS Code, где запущен сервер.

---

## 5. Планировщик, асинхронные события и SSE

**Зачем:** выполнять тяжёлые фоновые задачи в отдельном пуле потоков и уведомлять клиента в реальном времени без перезагрузки страницы.

**Цепочка работы:**
1. `config/AsyncConfig.java` — включает `@EnableAsync`, `@EnableScheduling` и создаёт пул `taskExecutor` (`AsyncEvent- 1`, `AsyncEvent- 2`...).
2. `scheduler/ReportScheduler.java` — каждые 10 сек (`@Scheduled(fixedRate = 10000)`) в потоке `scheduling-1` публикует `ReportRequestedEvent`.
3. `subcriber/ReportEventSubscriber.java` — ловит событие через `@Async("taskExecutor") @EventListener`, имитирует генерацию 3 сек и публикует `ReportComplitedEvent`.
4. `controller/ReportSseController.java` — `GET /api/reports/stream` (`text/event-stream`), держит `SseEmitter` и отправляет клиентам событие `report-ready`.

**Куда тыкать / где смотреть:**
* В консоли каждые 10 сек сами идут логи `scheduling-1` → `AsyncEvent-1/2`.
* На сайте `http://localhost:8081/` на вкладке **«Отчёт»** (после входа) внизу в блоке **«Фоновые уведомления отчётов (SSE)»** каждые 10 сек появляются события `report-ready`.

---

## 6. Автотесты (3 уровня + сквозные)

**Зачем:** проверять бизнес-логику, HTTP-контракты, валидацию, реальную БД и работу кэша одной командой `.\mvnw.cmd test`.

| Файл | Кол-во | Что делает и как работает |
|---|---|---|
| `service/JewelryServiceTest.java` | 12 | Unit-тесты сервиса на Mockito (`@Mock`, `@InjectMocks`, `ArgumentCaptor`) без Spring и БД: поиск, создание, дубль артикула, проверка пробы, обновление, мягкое удаление (`DISCONTINUED`), загрузка фото. |
| `controller/JewelryControllerTest.java` | 8 | Unit-тесты контроллера на Mockito: делегирование в сервисы, `IOException → UncheckedIOException` при импорте CSV, `204 No Content` при удалении. |
| `integration/JewelryControllerIntegrationTest.java` | 8 | Web-слой (`@WebMvcTest` + `MockMvc` + `@MockitoBean` + `@WithMockUser`): маршруты, фильтры, пагинация, валидация `@Valid` (`400 Bad Request` без вызова сервиса), `multipart` фото и CSV. |
| `integration/JewelryFullIntegrationTest.java` | 2 | Полный контекст (`@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")` + `@Transactional`): полный CRUD с in-memory H2, `JewelrySpecifications`, `photoUrl`, мягкое удаление и проверка **кэша Caffeine** (`CacheManager`: запись при `GET` и сброс при `PUT`). |
| `JewelryApplicationTests.java` | 1 | Сквозной сценарий через `MockMvc`: `login` → `info` → загрузка PNG → импорт CSV → `refresh` → `logout`. |

---

## 7. Если что-то пошло не так

* **`401 Unauthorized` на сайте или в Swagger:** не выполнен вход или истёк 5-минутный `access_token` → войти заново (`admin`/`admin`).
* **Красные ошибки Lombok в VS Code (`cannot find symbol: builder()`):** кэш IDE (`Ctrl + Shift + P` → `Java: Clean Java Language Server Workspace` → `Restart and Delete`). На сборку через `mvnw.cmd` это не влияет.
* **`Column ... not found` при старте:** старая схема в `data/jewelry.mv.db` → остановить сервер, удалить `data/jewelry.mv.db`, запустить заново.
* **Ошибка `90020` при запуске:** уже запущен другой экземпляр сервера, который держит файл БД H2 → остановить старый процесс (`Ctrl + C`).
