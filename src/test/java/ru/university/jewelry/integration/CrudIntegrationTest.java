package ru.university.jewelry.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import ru.university.jewelry.model.Category;
import ru.university.jewelry.model.Jewelry;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.model.MetalType;
import ru.university.jewelry.model.OrderStatus;
import ru.university.jewelry.repository.CategoryRepository;
import ru.university.jewelry.repository.JewelryRepository;
import ru.university.jewelry.repository.OrderRepository;
import ru.university.jewelry.service.OrderService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

// CRUD для категорий, прав, ролей, пользователей и заказов через реальный HTTP-слой и БД H2
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:crudtestdb;DB_CLOSE_DELAY=-1",
        "app.storage.root-dir=${java.io.tmpdir}/jewelry-crud-test-storage"
})
@ActiveProfiles("test")
@Transactional
@org.springframework.test.context.event.RecordApplicationEvents
class CrudIntegrationTest {

    private static final String[] ADMIN_AUTHORITIES = {
            "JEWELRY:READ", "JEWELRY:WRITE", "JEWELRY:DELETE",
            "CATEGORY:READ", "CATEGORY:WRITE", "CATEGORY:DELETE",
            "ORDER:READ", "ORDER:WRITE", "ORDER:DELETE", "ORDER:MANAGE",
            "USER:READ", "USER:WRITE", "USER:DELETE",
            "ROLE:READ", "ROLE:WRITE", "ROLE:DELETE",
            "REPORT:READ" };

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // все запросы теста выполняются от имени администратора со всеми правами
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .defaultRequest(get("/").with(user("admin").authorities(
                        java.util.Arrays.stream(ADMIN_AUTHORITIES).map(SimpleGrantedAuthority::new).toList())))
                .build();
    }

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private JewelryRepository jewelryRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderService orderService;

    private long idOf(String json) {
        return objectMapper.readTree(json).get("id").asLong();
    }

    @Test
    @DisplayName("Категории: создание -> чтение -> изменение -> удаление")
    void categoryCrud() throws Exception {
        String created = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Браслеты\",\"description\":\"Наручные украшения\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Браслеты"))
                .andReturn().getResponse().getContentAsString();
        long id = idOf(created);

        // дубликат названия
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Браслеты\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/categories/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Наручные украшения"));

        mockMvc.perform(put("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Браслеты и цепи\",\"description\":\"обновлено\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Браслеты и цепи"));

        mockMvc.perform(delete("/api/categories/{id}", id))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/categories/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Категорию с изделиями удалить нельзя")
    void categoryWithJewelry_CannotBeDeleted() throws Exception {
        Category category = categoryRepository.save(Category.builder().name("Кольца").build());
        jewelryRepository.save(sampleJewelry(category, "R-585-1001", 3));

        mockMvc.perform(delete("/api/categories/{id}", category.getId()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Права и роли: CRUD и защита от удаления используемых")
    void permissionAndRoleCrud() throws Exception {
        long permissionId = idOf(mockMvc.perform(post("/api/permissions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"Gift\",\"operation\":\"Read\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authority").value("GIFT:READ"))
                .andReturn().getResponse().getContentAsString());

        mockMvc.perform(put("/api/permissions/{id}", permissionId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permission\":\"gift\",\"operation\":\"write\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authority").value("GIFT:WRITE"));

        long roleId = idOf(mockMvc.perform(post("/api/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"florist\",\"permissionIds\":[" + permissionId + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("FLORIST"))
                .andExpect(jsonPath("$.permissions[0].authority").value("GIFT:WRITE"))
                .andReturn().getResponse().getContentAsString());

        // право назначено роли - удалить нельзя
        mockMvc.perform(delete("/api/permissions/{id}", permissionId))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/roles/{id}", roleId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"florist\",\"permissionIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions.length()").value(0));

        mockMvc.perform(get("/api/roles/{id}", roleId)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/roles/{id}", roleId)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/permissions/{id}", permissionId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/permissions/{id}", permissionId)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Пользователи и заказы: полный CRUD")
    void userAndOrderCrud() throws Exception {
        Category category = categoryRepository.save(Category.builder().name("Серьги").build());
        Jewelry jewelry = jewelryRepository.save(sampleJewelry(category, "E-585-2001", 5));

        long userId = idOf(mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Петров Иван\",\"email\":\"ivan@example.com\",\"phone\":\"+79991234567\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ivan@example.com"))
                .andReturn().getResponse().getContentAsString());

        mockMvc.perform(get("/api/users")).andExpect(status().isOk());

        mockMvc.perform(put("/api/users/{id}", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Петров Иван Иванович\",\"email\":\"ivan@example.com\",\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Петров Иван Иванович"))
                .andExpect(jsonPath("$.enabled").value(false));

        String orderJson = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId + ",\"deliveryAddress\":\"Казань\","
                                + "\"items\":[{\"jewelryId\":" + jewelry.getId() + ",\"quantity\":2}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andReturn().getResponse().getContentAsString();
        long orderId = idOf(orderJson);
        assertThat(jewelryRepository.findById(jewelry.getId()).orElseThrow().getStockQuantity()).isEqualTo(3);

        mockMvc.perform(get("/api/orders/{id}", orderId)).andExpect(status().isOk());
        JsonNode all = objectMapper.readTree(mockMvc.perform(get("/api/orders"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(all.get("totalElements").asInt()).isEqualTo(1);
        assertThat(all.get("content").size()).isEqualTo(1);

        mockMvc.perform(put("/api/orders/{id}", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryAddress\":\"Казань, ул. Баумана, 1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryAddress").value("Казань, ул. Баумана, 1"));

        // у пользователя есть заказ - удалить нельзя
        mockMvc.perform(delete("/api/users/{id}", userId)).andExpect(status().isBadRequest());

        // удаление нового заказа возвращает товар на склад
        mockMvc.perform(delete("/api/orders/{id}", orderId)).andExpect(status().isNoContent());
        assertThat(jewelryRepository.findById(jewelry.getId()).orElseThrow().getStockQuantity()).isEqualTo(5);

        mockMvc.perform(delete("/api/users/{id}", userId)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/users/{id}", userId)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Экспорт отчёта по продажам в CSV")
    void exportSalesCsv() throws Exception {
        Category category = categoryRepository.save(Category.builder().name("Подвески").build());
        Jewelry jewelry = jewelryRepository.save(sampleJewelry(category, "P-585-3001", 4));
        long userId = idOf(mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Сидорова Мария\",\"email\":\"maria@example.com\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long orderId = idOf(mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId + ",\"deliveryAddress\":\"Казань\","
                                + "\"items\":[{\"jewelryId\":" + jewelry.getId() + ",\"quantity\":1}]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        // в отчёт попадают только оплаченные заказы
        for (String s : new String[] { "CONFIRMED", "PAID" }) {
            mockMvc.perform(put("/api/orders/{id}/status", orderId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"" + s + "\"}"))
                    .andExpect(status().isOk());
        }

        var response = mockMvc.perform(get("/api/reports/sales/export").param("format", "csv"))
                .andExpect(status().isOk())
                .andReturn().getResponse();

        assertThat(response.getContentType()).startsWith("text/csv");
        assertThat(response.getHeader("Content-Disposition")).contains("attachment").contains(".csv");
        String csv = new String(response.getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csv).contains("Количество заказов;1")
                .contains("Выручка, руб.;10000,00")
                .contains("Сидорова Мария")
                .contains("GOLD;10000,00");

        // xlsx (формат по умолчанию): 4 листа, тепловая карта и заказ в списке
        var xlsx = mockMvc.perform(get("/api/reports/sales/export"))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        assertThat(xlsx.getHeader("Content-Disposition")).contains(".xlsx");
        try (var workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(
                new java.io.ByteArrayInputStream(xlsx.getContentAsByteArray()))) {
            assertThat(workbook.getNumberOfSheets()).isEqualTo(4);
            assertThat(workbook.getSheet("Сводка").getRow(4).getCell(1).getNumericCellValue()).isEqualTo(1.0);
            assertThat(workbook.getSheet("Тепловая карта").getRow(3).getCell(0).getStringCellValue())
                    .isEqualTo("Подвески");
            assertThat(workbook.getSheet("Тепловая карта").getSheetConditionalFormatting()
                    .getNumConditionalFormattings()).isEqualTo(1);
            assertThat(workbook.getSheet("По металлам").getDrawingPatriarch().getCharts()).hasSize(1);
            assertThat(workbook.getSheet("Заказы").getRow(1).getCell(2).getStringCellValue())
                    .isEqualTo("Сидорова Мария");
        }

        mockMvc.perform(get("/api/reports/sales/export").param("format", "pdf"))
                .andExpect(status().isBadRequest());
    }

    private long paidOrder(long userId, long jewelryId, int quantity) throws Exception {
        long orderId = idOf(mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId + ",\"deliveryAddress\":\"Казань\","
                                + "\"items\":[{\"jewelryId\":" + jewelryId + ",\"quantity\":" + quantity + "}]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        for (String s : new String[] { "CONFIRMED", "PAID" }) {
            mockMvc.perform(put("/api/orders/{id}/status", orderId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"" + s + "\"}"))
                    .andExpect(status().isOk());
        }
        return orderId;
    }

    @Test
    @DisplayName("Аналитика: топ изделий, ABC-анализ, прогноз остатков")
    void analytics() throws Exception {
        Category category = categoryRepository.save(Category.builder().name("Броши").build());
        Jewelry hit = jewelryRepository.save(sampleJewelry(category, "B-585-4001", 20));   // 10 000 за шт.
        Jewelry middle = jewelryRepository.save(sampleJewelry(category, "B-585-4002", 20));
        Jewelry stale = jewelryRepository.save(sampleJewelry(category, "B-585-4003", 20)); // без продаж
        long userId = idOf(mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Аналитик\",\"email\":\"an@example.com\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        paidOrder(userId, hit.getId(), 9);    // 90 000 - 90% выручки
        paidOrder(userId, middle.getId(), 1); // 10 000

        mockMvc.perform(get("/api/analytics/top-products").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].article").value("B-585-4001"))
                .andExpect(jsonPath("$[0].quantitySold").value(9))
                .andExpect(jsonPath("$[0].revenue").value(90000.0));

        JsonNode abc = objectMapper.readTree(mockMvc.perform(get("/api/analytics/abc"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        java.util.Map<String, String> classes = new java.util.HashMap<>();
        abc.forEach(n -> classes.put(n.get("article").asString(), n.get("abcClass").asString()));
        assertThat(classes).containsEntry("B-585-4001", "A")
                .containsEntry("B-585-4002", "B")
                .containsEntry("B-585-4003", "C");

        JsonNode forecast = objectMapper.readTree(mockMvc.perform(get("/api/analytics/stock-forecast").param("days", "30"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode first = forecast.get(0);
        // остаток 11 шт., продано 9 за 30 дней -> 0.3 в день -> хватит на 37 дней
        assertThat(first.get("article").asString()).isEqualTo("B-585-4001");
        assertThat(first.get("stockQuantity").asInt()).isEqualTo(11);
        assertThat(first.get("daysLeft").asInt()).isEqualTo(37);
        assertThat(forecast.findValues("article").stream().map(JsonNode::asString)).contains("B-585-4003");

        mockMvc.perform(get("/api/analytics/stock-forecast").param("days", "0"))
                .andExpect(status().isBadRequest());
    }

    @Autowired
    private org.springframework.test.context.event.ApplicationEvents events;

    @Test
    @DisplayName("Остаток ниже порога: фильтр lowStock=true и событие low-stock")
    void lowStockFilterAndEvent() throws Exception {
        Category category = categoryRepository.save(Category.builder().name("Колье").build());
        Jewelry few = jewelryRepository.save(sampleJewelry(category, "N-585-5001", 3));
        jewelryRepository.save(sampleJewelry(category, "N-585-5002", 10));
        long userId = idOf(mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Покупатель\",\"email\":\"low@example.com\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        mockMvc.perform(get("/api/jewelry").param("lowStock", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // заказ 2 из 3 -> остаток 1 (порог 2)
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId + ",\"deliveryAddress\":\"Казань\","
                                + "\"items\":[{\"jewelryId\":" + few.getId() + ",\"quantity\":2}]}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/jewelry").param("lowStock", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].article").value("N-585-5001"));

        assertThat(events.stream(ru.university.jewelry.dto.LowStockEvent.class))
                .anyMatch(e -> e.jewelryId().equals(few.getId()) && e.stockQuantity() == 1);
    }

    @Test
    @DisplayName("Заказы: пагинация, фильтрация и изоляция покупателя (ORDER:MANAGE)")
    void ordersPaginationFilterAndOwnerAccess() throws Exception {
        Category category = categoryRepository.save(Category.builder().name("Запонки").build());
        Jewelry jewelry = jewelryRepository.save(sampleJewelry(category, "Z-585-6001", 10));

        long buyer1Id = idOf(mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Покупатель 1\",\"email\":\"buyer1@example.com\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long buyer2Id = idOf(mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Покупатель 2\",\"email\":\"buyer2@example.com\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        long order1Id = idOf(mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + buyer1Id + ",\"deliveryAddress\":\"Казань, 1\","
                                + "\"items\":[{\"jewelryId\":" + jewelry.getId() + ",\"quantity\":1}]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long order2Id = paidOrder(buyer2Id, jewelry.getId(), 1);

        // фильтрация и пагинация для менеджера/админа
        mockMvc.perform(get("/api/orders")
                        .param("status", "NEW")
                        .param("userId", String.valueOf(buyer1Id))
                        .param("page", "0")
                        .param("pageSize", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(order1Id));

        var buyerAuth = user("buyer1@example.com").authorities(
                new SimpleGrantedAuthority("ORDER:READ"),
                new SimpleGrantedAuthority("ORDER:WRITE"));

        // покупатель не может смотреть общий список и менять статусы
        mockMvc.perform(get("/api/orders").with(buyerAuth)).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/orders/{id}/status", order1Id).with(buyerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isForbidden());

        // чужие заказы недоступны покупателю
        mockMvc.perform(get("/api/orders/{id}", order2Id).with(buyerAuth)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/{userId}/orders", buyer2Id).with(buyerAuth)).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/orders/{id}", order2Id).with(buyerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryAddress\":\"Чужой адрес\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/orders/{id}/cancel", order2Id).with(buyerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Попытка чужой отмены\"}"))
                .andExpect(status().isForbidden());

        // свой заказ покупатель может просмотреть и отменить
        mockMvc.perform(get("/api/orders/{id}", order1Id).with(buyerAuth)).andExpect(status().isOk());
        mockMvc.perform(get("/api/users/{userId}/orders", buyer1Id).with(buyerAuth)).andExpect(status().isOk());
        mockMvc.perform(post("/api/orders/{id}/cancel", order1Id).with(buyerAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Передумал\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("Автоотмена неоплаченных заказов: просроченные NEW отменяются, PAID и свежие остаются")
    void autoCancelUnpaidOrders() throws Exception {
        Category category = categoryRepository.save(Category.builder().name("Часы").build());
        Jewelry jewelry = jewelryRepository.save(sampleJewelry(category, "W-585-7001", 10));
        long userId = idOf(mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Ожидающий\",\"email\":\"wait@example.com\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        long expiredNewId = idOf(mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId + ",\"deliveryAddress\":\"Казань\","
                                + "\"items\":[{\"jewelryId\":" + jewelry.getId() + ",\"quantity\":2}]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long expiredPaidId = paidOrder(userId, jewelry.getId(), 3);
        long freshNewId = idOf(mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":" + userId + ",\"deliveryAddress\":\"Казань\","
                                + "\"items\":[{\"jewelryId\":" + jewelry.getId() + ",\"quantity\":1}]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        LocalDateTime thirtyHoursAgo = LocalDateTime.now().minusHours(30);
        var expiredNew = orderRepository.findById(expiredNewId).orElseThrow();
        expiredNew.setCreatedAt(thirtyHoursAgo);
        orderRepository.saveAndFlush(expiredNew);

        var expiredPaid = orderRepository.findById(expiredPaidId).orElseThrow();
        expiredPaid.setCreatedAt(thirtyHoursAgo);
        orderRepository.saveAndFlush(expiredPaid);

        // остаток до автоотмены: 10 - 2 - 3 - 1 = 4
        assertThat(jewelryRepository.findById(jewelry.getId()).orElseThrow().getStockQuantity()).isEqualTo(4);

        int cancelled = orderService.autoCancelUnpaid(24);
        assertThat(cancelled).isEqualTo(1);

        var reloadedExpiredNew = orderRepository.findById(expiredNewId).orElseThrow();
        assertThat(reloadedExpiredNew.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(reloadedExpiredNew.getCancelledBy()).isEqualTo("system");
        assertThat(orderRepository.findById(expiredPaidId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(orderRepository.findById(freshNewId).orElseThrow().getStatus()).isEqualTo(OrderStatus.NEW);

        // 2 шт. из просроченного NEW заказа вернулись на склад: 4 + 2 = 6
        assertThat(jewelryRepository.findById(jewelry.getId()).orElseThrow().getStockQuantity()).isEqualTo(6);
    }

    private Jewelry sampleJewelry(Category category, String article, int stock) {
        return Jewelry.builder()
                .article(article)
                .name("Тестовое изделие " + article)
                .category(category)
                .metal(MetalType.GOLD)
                .hallmark(585)
                .weightGrams(new BigDecimal("2.00"))
                .price(new BigDecimal("10000.00"))
                .stockQuantity(stock)
                .status(JewelryStatus.AVAILABLE)
                .build();
    }
}
