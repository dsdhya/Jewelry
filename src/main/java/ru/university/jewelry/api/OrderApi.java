package ru.university.jewelry.api;

import java.time.LocalDate;
import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import ru.university.jewelry.dto.CancelOrderRequest;
import ru.university.jewelry.dto.ChangeOrderStatusRequest;
import ru.university.jewelry.dto.CreateOrderRequest;
import ru.university.jewelry.dto.OrderResponse;
import ru.university.jewelry.dto.UpdateOrderRequest;
import ru.university.jewelry.model.OrderStatus;

@RequestMapping("/api")
@Tag(name = "Заказы")
public interface OrderApi {

    @Operation(summary = "Оформить заказ (списывает остаток со склада)")
    @PostMapping("/orders")
    OrderResponse create(@RequestBody @Valid CreateOrderRequest request);

    @Operation(summary = "Все заказы с фильтрами (статус, покупатель, период) и пагинацией (page, pageSize)")
    @GetMapping("/orders")
    Page<OrderResponse> getAll(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable);

    @Operation(summary = "Заказ по id (покупатель - только свой)")
    @GetMapping("/orders/{id}")
    OrderResponse get(@PathVariable Long id);

    @Operation(summary = "История заказов покупателя (покупатель - только свои)")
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
