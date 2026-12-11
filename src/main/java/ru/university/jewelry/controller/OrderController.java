package ru.university.jewelry.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.api.OrderApi;
import ru.university.jewelry.dto.CancelOrderRequest;
import ru.university.jewelry.dto.ChangeOrderStatusRequest;
import ru.university.jewelry.dto.CreateOrderRequest;
import ru.university.jewelry.dto.OrderResponse;
import ru.university.jewelry.dto.UpdateOrderRequest;
import ru.university.jewelry.model.OrderStatus;
import ru.university.jewelry.service.OrderService;

@RestController
@RequiredArgsConstructor
public class OrderController implements OrderApi {

    private final OrderService service;

    @Override
    @PreAuthorize("hasAuthority('ORDER:WRITE')")
    public OrderResponse create(CreateOrderRequest request) {
        return service.create(request);
    }

    @Override
    @PreAuthorize("hasAuthority('ORDER:MANAGE')")
    public Page<OrderResponse> getAll(OrderStatus status, Long userId, LocalDate from, LocalDate to, Pageable pageable) {
        return service.findAll(status, userId, from, to, pageable);
    }

    @Override
    @PreAuthorize("hasAuthority('ORDER:READ')")
    public OrderResponse get(Long id) {
        return service.findById(id);
    }

    @Override
    @PreAuthorize("hasAuthority('ORDER:READ')")
    public List<OrderResponse> getByUser(Long userId) {
        return service.findByUser(userId);
    }

    @Override
    @PreAuthorize("hasAuthority('ORDER:WRITE')")
    public OrderResponse update(Long id, UpdateOrderRequest request) {
        return service.update(id, request);
    }

    @Override
    @PreAuthorize("hasAuthority('ORDER:MANAGE')")
    public OrderResponse changeStatus(Long id, ChangeOrderStatusRequest request) {
        return service.changeStatus(id, request.status());
    }

    @Override
    @PreAuthorize("hasAuthority('ORDER:WRITE')")
    public OrderResponse cancel(Long id, CancelOrderRequest request) {
        return service.cancel(id, request.reason());
    }

    @Override
    @PreAuthorize("hasAuthority('ORDER:DELETE')")
    public ResponseEntity<Void> delete(Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
