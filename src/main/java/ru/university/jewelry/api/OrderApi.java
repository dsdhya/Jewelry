package ru.university.jewelry.api;

import java.util.List;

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
import ru.university.jewelry.dto.CancelOrderRequest;
import ru.university.jewelry.dto.ChangeOrderStatusRequest;
import ru.university.jewelry.dto.CreateOrderRequest;
import ru.university.jewelry.dto.OrderResponse;
import ru.university.jewelry.dto.UpdateOrderRequest;

@RequestMapping("/api")
@Tag(name = "Заказы")
public interface OrderApi {

    @Operation(summary = "Оформить заказ (списывает остаток со склада)")
    @PostMapping("/orders")
    OrderResponse create(@RequestBody @Valid CreateOrderRequest request);

    @Operation(summary = "Все заказы (новые сверху)")
    @GetMapping("/orders")
    List<OrderResponse> getAll();

    @Operation(summary = "Заказ по id")
    @GetMapping("/orders/{id}")
    OrderResponse get(@PathVariable Long id);

    @Operation(summary = "История заказов покупателя")
    @GetMapping("/users/{userId}/orders")
    List<OrderResponse> getByUser(@PathVariable Long userId);

    @Operation(summary = "Изменить адрес доставки (только NEW / CONFIRMED)")
    @PutMapping("/orders/{id}")
    OrderResponse update(@PathVariable Long id, @RequestBody @Valid UpdateOrderRequest request);

    @Operation(summary = "Сменить статус заказа")
    @PutMapping("/orders/{id}/status")
    OrderResponse changeStatus(@PathVariable Long id, @RequestBody @Valid ChangeOrderStatusRequest request);

    @Operation(summary = "Отменить заказ",
            description = "Доступно до отправки (NEW, CONFIRMED, PAID). Товар возвращается на склад, "
                    + "сохраняются причина, время и автор отмены, для оплаченного заказа фиксируется "
                    + "сумма к возврату. Покупатель может отменить только свой заказ. Уведомление приходит "
                    + "в SSE-ленту /api/reports/stream (событие order-cancelled).")
    @PostMapping("/orders/{id}/cancel")
    OrderResponse cancel(@PathVariable Long id, @RequestBody @Valid CancelOrderRequest request);

    @Operation(summary = "Удалить заказ (только NEW / CANCELLED / RETURNED)")
    @DeleteMapping("/orders/{id}")
    ResponseEntity<Void> delete(@PathVariable Long id);
}
