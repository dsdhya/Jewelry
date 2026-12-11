package ru.university.jewelry.repository.spec;

import java.time.LocalDate;
import java.time.LocalTime;

import org.springframework.data.jpa.domain.Specification;

import ru.university.jewelry.model.Order;
import ru.university.jewelry.model.OrderStatus;

// фильтры списка заказов: статус, покупатель, период оформления (все необязательные)
public class OrderSpecifications {

    public static Specification<Order> withFilter(OrderStatus status, Long userId, LocalDate from, LocalDate to) {
        return Specification.allOf(
                (root, query, cb) -> status == null ? null : cb.equal(root.get("status"), status),
                (root, query, cb) -> userId == null ? null : cb.equal(root.get("user").get("id"), userId),
                (root, query, cb) -> from == null ? null
                        : cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay()),
                (root, query, cb) -> to == null ? null
                        : cb.lessThanOrEqualTo(root.get("createdAt"), to.atTime(LocalTime.MAX)));
    }
}
