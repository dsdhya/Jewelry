package ru.university.jewelry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import jakarta.servlet.http.Cookie;
import ru.university.jewelry.model.Token;
import ru.university.jewelry.model.TokenType;
import ru.university.jewelry.repository.TokenRepository;
import ru.university.jewelry.util.TokenHasher;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
        "app.storage.root-dir=${java.io.tmpdir}/jewelry-test-storage"
})
class JewelryApplicationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TokenRepository tokenRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void fullAuthPhotoAndCsvImportFlow() throws Exception {
        // 1. Login as admin
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isLogged").value(true))
                .andReturn();

        Cookie accessCookie = loginResult.getResponse().getCookie("access_token");
        Cookie refreshCookie = loginResult.getResponse().getCookie("refresh_token");

        // 2. Get /api/auth/info
        mockMvc.perform(get("/api/auth/info").cookie(accessCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"));

        // 3. Upload photo with PNG magic bytes, then replace & delete photo
        byte[] pngHeader = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00 };
        MockMultipartFile photoFile = new MockMultipartFile("file", "ring.png", "image/png", pngHeader);
        mockMvc.perform(multipart("/api/jewelry/1/photo").file(photoFile).cookie(accessCookie))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/jewelry/1").cookie(accessCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").isNotEmpty());
        mockMvc.perform(delete("/api/jewelry/1/photo").cookie(accessCookie))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/jewelry/1").cookie(accessCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoUrl").doesNotExist());

        // 4. Import CSV
        String csv = "article,name,category,metal,hallmark,weightGrams,price,stockQuantity\n"
                + "T-585-9991,Тест кольцо,Кольца,GOLD,585,2.50,19900,4\n";
        MockMultipartFile csvFile = new MockMultipartFile("file", "catalog.csv", "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/jewelry/import").file(csvFile).cookie(accessCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(1))
                .andExpect(jsonPath("$.failed").value(0));

        // 5. Refresh token: выдаётся новая пара, старый refresh отзывается (ротация)
        MvcResult refreshResult = mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isLogged").value(true))
                .andReturn();
        Cookie newRefreshCookie = refreshResult.getResponse().getCookie("refresh_token");

        // повторно использовать старый refresh нельзя
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isUnauthorized());

        // 6. Logout: отзывает актуальный refresh
        mockMvc.perform(post("/api/auth/logout").cookie(newRefreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isLogged").value(false));

        // после выхода refresh больше не работает
        mockMvc.perform(post("/api/auth/refresh").cookie(newRefreshCookie))
                .andExpect(status().isUnauthorized());
    }

    private Cookie loginAs(String username) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + username + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("access_token");
    }

    @Test
    void rolesRestrictAccess() throws Exception {
        // USER: только чтение каталога, без изменения, удаления, отчётов и управления пользователями
        Cookie user = loginAs("user");
        mockMvc.perform(get("/api/jewelry").cookie(user)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/jewelry/1").cookie(user)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reports/sales").cookie(user)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").cookie(user)).andExpect(status().isForbidden());

        // MANAGER: видит отчёты и пользователей, но не может удалять изделия и управлять ролями
        Cookie manager = loginAs("manager");
        mockMvc.perform(get("/api/reports/sales").cookie(manager)).andExpect(status().isOk());
        mockMvc.perform(get("/api/users").cookie(manager)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/jewelry/1").cookie(manager)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/roles").cookie(manager)).andExpect(status().isForbidden());

        // ADMIN: всё
        Cookie admin = loginAs("admin");
        mockMvc.perform(get("/api/roles").cookie(admin)).andExpect(status().isOk());
        mockMvc.perform(get("/api/permissions").cookie(admin)).andExpect(status().isOk());

        // без входа: 401
        mockMvc.perform(get("/api/jewelry")).andExpect(status().isUnauthorized());
    }

    @Test
    void cartFlow_AddUpdateRemoveCheckout() throws Exception {
        Cookie user = loginAs("user");

        mockMvc.perform(get("/api/cart").cookie(user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(0));

        // id=2 - «Кольцо с фианитами», 10 шт. на складе
        mockMvc.perform(post("/api/cart/items").cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jewelryId\":2,\"quantity\":1}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/cart/items").cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jewelryId\":2,\"quantity\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.totalAmount").value(7470.0));

        // больше, чем есть на складе
        mockMvc.perform(put("/api/cart/items/2").cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":50}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/cart/items/2").cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(2));

        mockMvc.perform(post("/api/cart/items").cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jewelryId\":4,\"quantity\":1}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/cart/items/4").cookie(user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));

        mockMvc.perform(post("/api/cart/checkout").cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryAddress\":\"Казань, ул. Кремлёвская, 18\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.items[0].quantity").value(2));

        // после оформления корзина пуста, повторно оформить нельзя
        mockMvc.perform(get("/api/cart").cookie(user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(0));
        mockMvc.perform(post("/api/cart/checkout").cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryAddress\":\"Казань\"}"))
                .andExpect(status().isBadRequest());
    }

    private long checkoutOne(Cookie cookie, long jewelryId) throws Exception {
        mockMvc.perform(post("/api/cart/items").cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jewelryId\":" + jewelryId + ",\"quantity\":1}"))
                .andExpect(status().isOk());
        String json = mockMvc.perform(post("/api/cart/checkout").cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deliveryAddress\":\"Казань\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(json.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));
    }

    private void setStatus(Cookie cookie, long orderId, String status) throws Exception {
        mockMvc.perform(put("/api/orders/{id}/status", orderId).cookie(cookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    private int stockOf(Cookie cookie, long jewelryId) throws Exception {
        String json = mockMvc.perform(get("/api/jewelry/{id}", jewelryId).cookie(cookie))
                .andReturn().getResponse().getContentAsString();
        return Integer.parseInt(json.replaceAll("^.*\"stockQuantity\":(\\d+).*$", "$1"));
    }

    @Test
    void orderCancellation_Full() throws Exception {
        Cookie user = loginAs("user");
        Cookie admin = loginAs("admin");
        // id=3 - «Серьги с сапфирами»
        int stockBefore = stockOf(admin, 3);

        // 1. покупатель отменяет свой новый заказ: товар возвращается, сохраняются причина и автор
        long first = checkoutOne(user, 3);
        mockMvc.perform(post("/api/orders/{id}/cancel", first).cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Передумал\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Передумал"))
                .andExpect(jsonPath("$.cancelledBy").value("user"))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty())
                .andExpect(jsonPath("$.refundAmount").doesNotExist());
        assertThat(stockOf(admin, 3)).isEqualTo(stockBefore);

        // повторная отмена и отмена без причины - 400
        mockMvc.perform(post("/api/orders/{id}/cancel", first).cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"ещё раз\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/orders/{id}/cancel", first).cookie(user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        // 2. отмена оплаченного заказа администратором: фиксируется сумма к возврату
        long paid = checkoutOne(user, 3);
        setStatus(admin, paid, "CONFIRMED");
        setStatus(admin, paid, "PAID");
        mockMvc.perform(post("/api/orders/{id}/cancel", paid).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Нет в наличии нужного размера\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBy").value("admin"))
                .andExpect(jsonPath("$.refundAmount").value(78500.0));
        assertThat(stockOf(admin, 3)).isEqualTo(stockBefore);

        // 3. чужой заказ обычный покупатель отменить не может
        long foreign = checkoutOne(user, 3);
        mockMvc.perform(post("/api/users").cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Другой Покупатель\",\"email\":\"other@example.com\"}"))
                .andExpect(status().isOk());
        Cookie other = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"other@example.com\",\"password\":\"user\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("access_token");
        mockMvc.perform(post("/api/orders/{id}/cancel", foreign).cookie(other)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"чужой\"}"))
                .andExpect(status().isForbidden());

        // 4. отправленный заказ отменить нельзя (только возврат после доставки)
        setStatus(admin, foreign, "CONFIRMED");
        setStatus(admin, foreign, "PAID");
        setStatus(admin, foreign, "SHIPPED");
        mockMvc.perform(post("/api/orders/{id}/cancel", foreign).cookie(admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"поздно\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginWithWrongPassword_ShouldReturn401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshTokenStoredOnlyAsHash() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"manager\",\"password\":\"manager\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String rawRefresh = loginResult.getResponse().getCookie("refresh_token").getValue();
        String rawAccess = loginResult.getResponse().getCookie("access_token").getValue();

        List<Token> tokens = tokenRepository.findAll();
        assertThat(tokens).isNotEmpty();
        assertThat(tokens).noneMatch(t -> t.getTokenHash().equals(rawRefresh) || t.getTokenHash().equals(rawAccess));
        assertThat(tokens).anyMatch(t -> t.getTokenHash().equals(TokenHasher.sha256(rawRefresh)));
        assertThat(tokens).allMatch(t -> t.getType() == TokenType.REFRESH);
    }

    @Test
    void selfRegistrationCreatesBuyerWithUserRole() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newbuyer\",\"password\":\"secret123\",\"fullName\":\"Новый Покупатель\",\"email\":\"newbuyer@example.com\",\"phone\":\"+79995554433\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("newbuyer"))
                .andExpect(jsonPath("$.roles[0]").value("USER"));

        // дубликат логина или email -> 400
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newbuyer\",\"password\":\"secret123\",\"fullName\":\"Дубль\",\"email\":\"othernew@example.com\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"otherbuyer\",\"password\":\"secret123\",\"fullName\":\"Дубль\",\"email\":\"newbuyer@example.com\"}"))
                .andExpect(status().isBadRequest());

        // вход под новым покупателем и проверка /api/auth/info (id + роль USER)
        Cookie buyerCookie = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newbuyer\",\"password\":\"secret123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie("access_token");

        mockMvc.perform(get("/api/auth/info").cookie(buyerCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("newbuyer"))
                .andExpect(jsonPath("$.role[0]").value("USER"));
    }
}
