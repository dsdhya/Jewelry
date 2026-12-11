package ru.university.jewelry.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.AbcItemDTO;
import ru.university.jewelry.dto.StockForecastDTO;
import ru.university.jewelry.dto.TopProductDTO;
import ru.university.jewelry.exception.BusinessException;
import ru.university.jewelry.model.Jewelry;
import ru.university.jewelry.model.JewelryStatus;
import ru.university.jewelry.model.Order;
import ru.university.jewelry.model.OrderItem;
import ru.university.jewelry.model.OrderStatus;
import ru.university.jewelry.repository.JewelryRepository;
import ru.university.jewelry.repository.OrderRepository;

// аналитика продаж: топ изделий, ABC-анализ, прогноз окончания остатков
@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AnalyticsService {

    // выручка считается по оплаченным заказам
    private static final List<OrderStatus> SOLD = List.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);
    // скорость расхода склада - по всем неотменённым заказам (склад списывается при оформлении)
    private static final List<OrderStatus> NOT_CANCELLED = List.of(OrderStatus.NEW, OrderStatus.CONFIRMED,
            OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final OrderRepository orderRepository;
    private final JewelryRepository jewelryRepository;

    @Value("${app.stock.low-threshold:2}")
    private int lowStockThreshold;

    public List<TopProductDTO> topProducts(LocalDate from, LocalDate to, int limit) {
        if (limit < 1 || limit > 100) {
            throw new BusinessException("limit должен быть от 1 до 100");
        }
        Map<Jewelry, int[]> quantity = new HashMap<>();
        Map<Jewelry, BigDecimal> revenue = new HashMap<>();
        for (Order order : orders(SOLD, from, to)) {
            for (OrderItem item : order.getItems()) {
                quantity.computeIfAbsent(item.getJewelry(), j -> new int[1])[0] += item.getQuantity();
                revenue.merge(item.getJewelry(), lineTotal(item), BigDecimal::add);
            }
        }
        List<TopProductDTO> result = revenue.entrySet().stream()
                .sorted(Map.Entry.<Jewelry, BigDecimal>comparingByValue().reversed())
                .limit(limit)
                .map(e -> new TopProductDTO(e.getKey().getId(), e.getKey().getArticle(), e.getKey().getName(),
                        e.getKey().getCategory().getName(), quantity.get(e.getKey())[0], e.getValue()))
                .toList();
        log.info("Топ изделий за {} - {}: {} позиций", from, to, result.size());
        return result;
    }

    // A - пока накопленная доля выручки до изделия < 80%, B - < 95%, иначе C.
    // изделия без продаж за период всегда попадают в C («зависший» товар, кандидат на уценку)
    public List<AbcItemDTO> abc(LocalDate from, LocalDate to) {
        Map<Jewelry, BigDecimal> revenue = new LinkedHashMap<>();
        jewelryRepository.findAll().stream()
                .filter(j -> j.getStatus() != JewelryStatus.DISCONTINUED)
                .forEach(j -> revenue.put(j, BigDecimal.ZERO));
        for (Order order : orders(SOLD, from, to)) {
            for (OrderItem item : order.getItems()) {
                revenue.merge(item.getJewelry(), lineTotal(item), BigDecimal::add);
            }
        }
        BigDecimal total = revenue.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        List<AbcItemDTO> result = new ArrayList<>();
        BigDecimal cumulative = BigDecimal.ZERO;
        for (Map.Entry<Jewelry, BigDecimal> e : revenue.entrySet().stream()
                .sorted(Map.Entry.<Jewelry, BigDecimal>comparingByValue().reversed()).toList()) {
            BigDecimal share = total.signum() == 0 ? BigDecimal.ZERO
                    : e.getValue().multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP);
            String abcClass;
            if (e.getValue().signum() == 0) {
                abcClass = "C";
            } else if (cumulative.compareTo(BigDecimal.valueOf(80)) < 0) {
                abcClass = "A";
            } else if (cumulative.compareTo(BigDecimal.valueOf(95)) < 0) {
                abcClass = "B";
            } else {
                abcClass = "C";
            }
            cumulative = cumulative.add(share);
            Jewelry j = e.getKey();
            result.add(new AbcItemDTO(j.getId(), j.getArticle(), j.getName(), e.getValue(), share,
                    cumulative.min(HUNDRED), abcClass));
        }
        log.info("ABC-анализ за {} - {}: {} изделий, выручка {}", from, to, result.size(), total);
        return result;
    }

    public List<StockForecastDTO> stockForecast(int days) {
        if (days < 1 || days > 365) {
            throw new BusinessException("days должен быть от 1 до 365");
        }
        LocalDate today = LocalDate.now();
        Map<Long, Integer> sold = new HashMap<>();
        for (Order order : orders(NOT_CANCELLED, today.minusDays(days - 1L), today)) {
            for (OrderItem item : order.getItems()) {
                sold.merge(item.getJewelry().getId(), item.getQuantity(), Integer::sum);
            }
        }
        List<StockForecastDTO> result = jewelryRepository.findAll().stream()
                .filter(j -> j.getStatus() != JewelryStatus.DISCONTINUED)
                .map(j -> {
                    int soldQty = sold.getOrDefault(j.getId(), 0);
                    BigDecimal avg = BigDecimal.valueOf(soldQty).divide(BigDecimal.valueOf(days), 3, RoundingMode.HALF_UP);
                    Integer daysLeft = null;
                    LocalDate date = null;
                    if (soldQty > 0) {
                        daysLeft = BigDecimal.valueOf(j.getStockQuantity())
                                .divide(avg, 0, RoundingMode.CEILING).intValue();
                        date = today.plusDays(daysLeft);
                    }
                    return new StockForecastDTO(j.getId(), j.getArticle(), j.getName(), j.getStockQuantity(), soldQty,
                            avg, daysLeft, date, j.getStockQuantity() <= lowStockThreshold);
                })
                .sorted(Comparator.comparing(StockForecastDTO::daysLeft, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        log.info("Прогноз остатков по продажам за {} дней: {} изделий", days, result.size());
        return result;
    }

    private List<Order> orders(List<OrderStatus> statuses, LocalDate from, LocalDate to) {
        LocalDateTime start = from == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : from.atStartOfDay();
        LocalDateTime end = to == null ? LocalDateTime.now() : to.atTime(LocalTime.MAX);
        return orderRepository.findByStatusInAndCreatedAtBetween(statuses, start, end);
    }

    private BigDecimal lineTotal(OrderItem item) {
        return item.getPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity()));
    }
}
