package ru.university.jewelry.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.CartItemRequest;
import ru.university.jewelry.dto.CartItemResponse;
import ru.university.jewelry.dto.CartResponse;
import ru.university.jewelry.dto.CheckoutRequest;
import ru.university.jewelry.dto.CreateOrderRequest;
import ru.university.jewelry.dto.OrderItemRequest;
import ru.university.jewelry.dto.OrderResponse;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.exception.NotFoundException;
import ru.university.jewelry.exception.UnauthorizedException;
import ru.university.jewelry.model.Cart;
import ru.university.jewelry.model.CartItem;
import ru.university.jewelry.model.Jewelry;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.model.User;
import ru.university.jewelry.repository.CartRepository;
import ru.university.jewelry.repository.UserRepository;

// корзина текущего пользователя (определяется по JWT): добавление, изменение количества,
// удаление позиций, очистка и оформление заказа из корзины
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final UserRepository userRepository;
    private final JewelryService jewelryService;
    private final OrderService orderService;

    @Transactional(readOnly = true)
    public CartResponse getMyCart() {
        User user = currentUser();
        return cartRepository.findByUserId(user.getId())
                .map(this::toResponse)
                .orElseGet(() -> emptyCart(user));
    }

    @Transactional(readOnly = true)
    public CartResponse getCartOfUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Пользователь с id=" + userId + " не найден"));
        return cartRepository.findByUserId(userId)
                .map(this::toResponse)
                .orElseGet(() -> emptyCart(user));
    }

    public CartResponse addItem(CartItemRequest request) {
        Cart cart = getOrCreateCart(currentUser());
        Jewelry jewelry = jewelryService.getEntity(request.jewelryId());
        if (jewelry.getStatus() == JewelryStatus.DISCONTINUED) {
            throw new BusinessException("Изделие «" + jewelry.getName() + "» снято с продажи");
        }
        CartItem item = findItem(cart, jewelry.getId());
        int newQuantity = (item == null ? 0 : item.getQuantity()) + request.quantity();
        checkStock(jewelry, newQuantity);

        if (item == null) {
            cart.getItems().add(CartItem.builder().cart(cart).jewelry(jewelry).quantity(newQuantity).build());
        } else {
            item.setQuantity(newQuantity);
        }
        touch(cart);
        log.info("Корзина {}: добавлено изделие id={} x{}, теперь в корзине {} шт. этого изделия",
                cart.getUser().getUsername(), jewelry.getId(), request.quantity(), newQuantity);
        return toResponse(cartRepository.save(cart));
    }

    public CartResponse updateQuantity(Long jewelryId, int quantity) {
        Cart cart = getOrCreateCart(currentUser());
        CartItem item = findItem(cart, jewelryId);
        if (item == null) {
            throw new NotFoundException("Изделия с id=" + jewelryId + " нет в корзине");
        }
        if (quantity == 0) {
            cart.getItems().remove(item);
            log.info("Корзина {}: изделие id={} удалено (количество 0)", cart.getUser().getUsername(), jewelryId);
        } else {
            checkStock(item.getJewelry(), quantity);
            item.setQuantity(quantity);
            log.info("Корзина {}: количество изделия id={} изменено на {}", cart.getUser().getUsername(),
                    jewelryId, quantity);
        }
        touch(cart);
        return toResponse(cartRepository.save(cart));
    }

    public CartResponse removeItem(Long jewelryId) {
        Cart cart = getOrCreateCart(currentUser());
        CartItem item = findItem(cart, jewelryId);
        if (item == null) {
            throw new NotFoundException("Изделия с id=" + jewelryId + " нет в корзине");
        }
        cart.getItems().remove(item);
        touch(cart);
        log.info("Корзина {}: изделие id={} удалено", cart.getUser().getUsername(), jewelryId);
        return toResponse(cartRepository.save(cart));
    }

    public void clear() {
        User user = currentUser();
        cartRepository.findByUserId(user.getId()).ifPresent(cart -> {
            int positions = cart.getItems().size();
            cart.getItems().clear();
            touch(cart);
            cartRepository.save(cart);
            log.info("Корзина {} очищена (было позиций: {})", user.getUsername(), positions);
        });
    }

    // оформление: создаём заказ из позиций корзины (OrderService проверит остатки и спишет склад),
    // после успешного создания заказа корзина очищается
    public OrderResponse checkout(CheckoutRequest request) {
        User user = currentUser();
        Cart cart = cartRepository.findByUserId(user.getId())
                .filter(c -> !c.getItems().isEmpty())
                .orElseThrow(() -> new BusinessException("Корзина пуста"));

        List<OrderItemRequest> items = cart.getItems().stream()
                .map(i -> new OrderItemRequest(i.getJewelry().getId(), i.getQuantity()))
                .toList();
        OrderResponse order = orderService.create(new CreateOrderRequest(user.getId(), items, request.deliveryAddress()));

        cart.getItems().clear();
        touch(cart);
        cartRepository.save(cart);
        log.info("Корзина {} оформлена в заказ id={} на сумму {}", user.getUsername(), order.id(), order.totalAmount());
        return order;
    }

    private User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth instanceof AnonymousAuthenticationToken) {
            throw new UnauthorizedException("Пользователь не аутентифицирован");
        }
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new NotFoundException("Пользователь " + auth.getName() + " не найден"));
    }

    private Cart getOrCreateCart(User user) {
        return cartRepository.findByUserId(user.getId()).orElseGet(() -> {
            log.info("Создана корзина для пользователя {}", user.getUsername());
            return cartRepository.save(Cart.builder().user(user).build());
        });
    }

    private CartItem findItem(Cart cart, Long jewelryId) {
        return cart.getItems().stream()
                .filter(i -> i.getJewelry().getId().equals(jewelryId))
                .findFirst()
                .orElse(null);
    }

    private void checkStock(Jewelry jewelry, int quantity) {
        if (quantity > jewelry.getStockQuantity()) {
            throw new BusinessException("Недостаточно на складе: «" + jewelry.getName() + "», доступно "
                    + jewelry.getStockQuantity() + " шт., запрошено " + quantity);
        }
    }

    private void touch(Cart cart) {
        cart.setUpdatedAt(LocalDateTime.now());
    }

    private CartResponse emptyCart(User user) {
        return new CartResponse(null, user.getId(), user.getUsername(), List.of(), 0, BigDecimal.ZERO, null);
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream().map(i -> {
            Jewelry j = i.getJewelry();
            boolean available = j.getStatus() != JewelryStatus.DISCONTINUED && i.getQuantity() <= j.getStockQuantity();
            return new CartItemResponse(j.getId(), j.getArticle(), j.getName(), j.getPrice(), i.getQuantity(),
                    j.getPrice().multiply(BigDecimal.valueOf(i.getQuantity())), j.getStockQuantity(), j.getStatus(),
                    available);
        }).toList();
        BigDecimal total = items.stream().map(CartItemResponse::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        int quantity = items.stream().mapToInt(CartItemResponse::quantity).sum();
        return new CartResponse(cart.getId(), cart.getUser().getId(), cart.getUser().getUsername(), items,
                quantity, total, cart.getUpdatedAt());
    }
}
