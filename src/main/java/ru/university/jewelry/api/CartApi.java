package ru.university.jewelry.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import ru.university.jewelry.dto.CartItemRequest;
import ru.university.jewelry.dto.CartQuantityRequest;
import ru.university.jewelry.dto.CartResponse;
import ru.university.jewelry.dto.CheckoutRequest;
import ru.university.jewelry.dto.OrderResponse;

@RequestMapping("/api")
@Tag(name = "Корзина", description = "Корзина текущего пользователя (определяется по токену)")
public interface CartApi {

    @Operation(summary = "Моя корзина")
    @GetMapping("/cart")
    CartResponse getMyCart();

    @Operation(summary = "Добавить изделие в корзину (количество суммируется)")
    @PostMapping("/cart/items")
    CartResponse addItem(@RequestBody @Valid CartItemRequest request);

    @Operation(summary = "Изменить количество изделия в корзине (0 - удалить)")
    @PutMapping("/cart/items/{jewelryId}")
    CartResponse updateQuantity(@PathVariable Long jewelryId, @RequestBody @Valid CartQuantityRequest request);

    @Operation(summary = "Удалить изделие из корзины")
    @DeleteMapping("/cart/items/{jewelryId}")
    CartResponse removeItem(@PathVariable Long jewelryId);

    @Operation(summary = "Очистить корзину")
    @DeleteMapping("/cart")
    ResponseEntity<Void> clear();

    @Operation(summary = "Оформить заказ из корзины (корзина очищается)")
    @PostMapping("/cart/checkout")
    OrderResponse checkout(@RequestBody @Valid CheckoutRequest request);

    @Operation(summary = "Корзина пользователя по id (для менеджера/администратора)")
    @GetMapping("/users/{userId}/cart")
    CartResponse getCartOfUser(@PathVariable Long userId);
}
