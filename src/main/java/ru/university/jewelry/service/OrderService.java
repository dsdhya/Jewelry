package ru.university.jewelry.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.CreateOrderRequest;
import ru.university.jewelry.dto.OrderItemRequest;
import ru.university.jewelry.dto.OrderItemResponse;
import ru.university.jewelry.dto.OrderResponse;
import ru.university.jewelry.dto.UpdateOrderRequest;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.model.Jewelry;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.model.Order;
import ru.university.jewelry.model.OrderItem;
import ru.university.jewelry.model.OrderStatus;
import ru.university.jewelry.repository.OrderRepository;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class OrderService {

    // адрес доставки можно менять, пока заказ не оплачен
    private static final Set<OrderStatus> EDITABLE = Set.of(OrderStatus.NEW, OrderStatus.CONFIRMED);
    // удалять можно только неоплаченные и закрытые заказы
    private static final Set<OrderStatus> DELETABLE = Set.of(OrderStatus.NEW, OrderStatus.CANCELLED, OrderStatus.RETURNED);

    private final OrderRepository repository;
    private final UserService userService;
    private final JewelryService jewelryService;

    // оформление заказа: проверяем остатки, списываем склад, фиксируем цены
    public OrderResponse create(CreateOrderRequest request) {
        List<OrderItem> items = new ArrayList<>();
        for (OrderItemRequest itemRequest : request.items()) {
            Jewelry jewelry = jewelryService.getEntity(itemRequest.jewelryId());
            if (jewelry.getStatus() == JewelryStatus.DISCONTINUED) {
                throw new BusinessException("Изделие " + jewelry.getName() + " снято с продажи");
            }
            if (itemRequest.quantity() > jewelry.getStockQuantity()) {
                throw new BusinessException("Недостаточно на складе: " + jewelry.getName()
                        + ", осталось " + jewelry.getStockQuantity() + " шт.");
            }
            items.add(OrderItem.builder()
                    .jewelry(jewelry)
                    .quantity(itemRequest.quantity())
                    .priceAtPurchase(jewelry.getPrice())
                    .build());
        }
        // склад списываем только после проверки всех позиций
        items.forEach(i -> jewelryService.changeStock(i.getJewelry(), -i.getQuantity()));

        Order order = Order.builder()
                .user(userService.getEntity(request.userId()))
                .items(items)
                .totalAmount(total(items))
                .deliveryAddress(request.deliveryAddress())
                .status(OrderStatus.NEW)
                .createdAt(LocalDateTime.now())
                .build();
        Order saved = repository.save(order);
        log.info("Оформлен заказ id={} покупателем id={} на сумму {}", saved.getId(), request.userId(),
                saved.getTotalAmount());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findAll() {
        return repository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(Long id) {
        return toResponse(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findByUser(Long userId) {
        userService.getEntity(userId);
        return repository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toResponse).toList();
    }

    public OrderResponse update(Long id, UpdateOrderRequest request) {
        Order order = getEntity(id);
        if (!EDITABLE.contains(order.getStatus())) {
            throw new BusinessException("Адрес можно изменить только у заказа в статусе " + EDITABLE
                    + ", текущий статус " + order.getStatus());
        }
        order.setDeliveryAddress(request.deliveryAddress());
        log.info("У заказа id={} изменён адрес доставки", id);
        return toResponse(repository.save(order));
    }

    // правило: статусы меняются только по цепочке NEW -> CONFIRMED -> PAID -> SHIPPED -> DELIVERED
    public OrderResponse changeStatus(Long id, OrderStatus newStatus) {
        Order order = getEntity(id);
        OrderStatus current = order.getStatus();
        if (!current.canChangeTo(newStatus)) {
            log.warn("Недопустимая смена статуса заказа id={}: {} -> {}", id, current, newStatus);
            throw new BusinessException("Нельзя перевести заказ из " + current + " в " + newStatus
                    + ". Допустимо: " + current.nextAllowed());
        }
        // при отмене и возврате изделия возвращаются на склад
        if (newStatus == OrderStatus.CANCELLED || newStatus == OrderStatus.RETURNED) {
            order.getItems().forEach(i -> jewelryService.changeStock(i.getJewelry(), i.getQuantity()));
        }
        order.setStatus(newStatus);
        log.info("Статус заказа id={} изменён: {} -> {}", id, current, newStatus);
        return toResponse(repository.save(order));
    }

    public void delete(Long id) {
        Order order = getEntity(id);
        if (!DELETABLE.contains(order.getStatus())) {
            throw new BusinessException("Удалить можно только заказ в статусе " + DELETABLE
                    + ", текущий статус " + order.getStatus() + ". Сначала отмените заказ");
        }
        // у нового заказа товар ещё зарезервирован на складе - возвращаем его
        if (order.getStatus() == OrderStatus.NEW) {
            order.getItems().forEach(i -> jewelryService.changeStock(i.getJewelry(), i.getQuantity()));
        }
        repository.delete(order);
        log.info("Заказ id={} удалён", id);
    }

    private Order getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Заказ с id=" + id + " не найден"));
    }

    private BigDecimal total(List<OrderItem> items) {
        return items.stream()
                .map(i -> i.getPriceAtPurchase().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private OrderResponse toResponse(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getUser().getId(),
                order.getItems().stream()
                        .map(i -> new OrderItemResponse(
                                i.getJewelry().getId(),
                                i.getJewelry().getName(),
                                i.getQuantity(),
                                i.getPriceAtPurchase(),
                                i.getPriceAtPurchase().multiply(BigDecimal.valueOf(i.getQuantity()))))
                        .toList(),
                order.getTotalAmount(),
                order.getDeliveryAddress(),
                order.getStatus(),
                order.getCreatedAt());
    }
}
