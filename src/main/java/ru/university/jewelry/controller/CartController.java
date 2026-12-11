package ru.university.jewelry.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;
import ru.university.jewelry.api.CartApi;
import ru.university.jewelry.dto.CartItemRequest;
import ru.university.jewelry.dto.CartQuantityRequest;
import ru.university.jewelry.dto.CartResponse;
import ru.university.jewelry.dto.CheckoutRequest;
import ru.university.jewelry.dto.OrderResponse;
import ru.university.jewelry.service.CartService;

@RestController
@RequiredArgsConstructor
public class CartController implements CartApi {

    private final CartService service;

    @Override
    @PreAuthorize("hasAuthority('CART:READ')")
    public CartResponse getMyCart() {
        return service.getMyCart();
    }

    @Override
    @PreAuthorize("hasAuthority('CART:WRITE')")
    public CartResponse addItem(CartItemRequest request) {
        return service.addItem(request);
    }

    @Override
    @PreAuthorize("hasAuthority('CART:WRITE')")
    public CartResponse updateQuantity(Long jewelryId, CartQuantityRequest request) {
        return service.updateQuantity(jewelryId, request.quantity());
    }

    @Override
    @PreAuthorize("hasAuthority('CART:WRITE')")
    public CartResponse removeItem(Long jewelryId) {
        return service.removeItem(jewelryId);
    }

    @Override
    @PreAuthorize("hasAuthority('CART:WRITE')")
    public ResponseEntity<Void> clear() {
        service.clear();
        return ResponseEntity.noContent().build();
    }

    @Override
    @PreAuthorize("hasAuthority('CART:WRITE') and hasAuthority('ORDER:WRITE')")
    public OrderResponse checkout(CheckoutRequest request) {
        return service.checkout(request);
    }

    @Override
    @PreAuthorize("hasAuthority('USER:READ')")
    public CartResponse getCartOfUser(Long userId) {
        return service.getCartOfUser(userId);
    }
}
