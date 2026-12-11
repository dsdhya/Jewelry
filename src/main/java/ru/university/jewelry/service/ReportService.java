package ru.university.jewelry.service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.SalesReportDTO;
import ru.university.jewelry.model.MetalType;
import ru.university.jewelry.model.Order;
import ru.university.jewelry.model.OrderItem;
import ru.university.jewelry.model.OrderStatus;
import ru.university.jewelry.model.User;
import ru.university.jewelry.report.SalesExcelExporter;
import ru.university.jewelry.repository.OrderRepository;

@Slf4j
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ReportService {

    private static final List<OrderStatus> SOLD = List.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    // разделитель ";" - Excel с русской локалью сразу раскладывает CSV по колонкам
    private static final String SEP = ";";

    private final OrderRepository orderRepository;
    private final SalesExcelExporter excelExporter;

    // экспорт отчёта в Excel: сводка, диаграмма по металлам, тепловая карта категорий по месяцам, заказы
    public byte[] exportSalesXlsx(LocalDate from, LocalDate to) {
        return excelExporter.export(sales(from, to), soldOrders(from, to));
    }

    // в продажи попадают оплаченные, отправленные и доставленные заказы
    public SalesReportDTO sales(LocalDate from, LocalDate to) {
        List<Order> orders = soldOrders(from, to);

        BigDecimal revenue = orders.stream().map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal averageCheck = orders.isEmpty()
                ? BigDecimal.ZERO
                : revenue.divide(BigDecimal.valueOf(orders.size()), 2, RoundingMode.HALF_UP);

        Map<MetalType, BigDecimal> revenueByMetal = new EnumMap<>(MetalType.class);
        Map<MetalType, BigDecimal> weightByMetal = new EnumMap<>(MetalType.class);
        for (Order order : orders) {
            for (OrderItem item : order.getItems()) {
                BigDecimal quantity = BigDecimal.valueOf(item.getQuantity());
                MetalType metal = item.getJewelry().getMetal();
                revenueByMetal.merge(metal, item.getPriceAtPurchase().multiply(quantity), BigDecimal::add);
                weightByMetal.merge(metal, item.getJewelry().getWeightGrams().multiply(quantity), BigDecimal::add);
            }
        }
        log.info("Сформирован отчёт по продажам за период {} - {}: заказов {}, выручка {}",
                from, to, orders.size(), revenue);
        return new SalesReportDTO(from, to, orders.size(), revenue, averageCheck, revenueByMetal, weightByMetal);
    }

    // экспорт отчёта в CSV: сводка, выручка по металлам и список заказов
    public byte[] exportSalesCsv(LocalDate from, LocalDate to) {
        SalesReportDTO report = sales(from, to);
        List<Order> orders = soldOrders(from, to).stream()
                .sorted(Comparator.comparing(Order::getCreatedAt))
                .toList();

        StringBuilder csv = new StringBuilder();
        csv.append("Отчёт по продажам ювелирного магазина\n");
        csv.append("Период").append(SEP).append(from == null ? "с начала" : from)
                .append(SEP).append(to == null ? "по сегодня" : to).append('\n');
        csv.append('\n');
        csv.append("Показатель").append(SEP).append("Значение\n");
        csv.append("Количество заказов").append(SEP).append(report.ordersCount()).append('\n');
        csv.append("Выручка, руб.").append(SEP).append(money(report.revenue())).append('\n');
        csv.append("Средний чек, руб.").append(SEP).append(money(report.averageCheck())).append('\n');
        csv.append('\n');

        csv.append("Металл").append(SEP).append("Выручка, руб.").append(SEP).append("Продано, г\n");
        report.revenueByMetal().forEach((metal, revenue) -> csv.append(metal).append(SEP)
                .append(money(revenue)).append(SEP)
                .append(money(report.weightSoldByMetal().getOrDefault(metal, BigDecimal.ZERO))).append('\n'));
        csv.append('\n');

        csv.append("Номер заказа").append(SEP).append("Дата").append(SEP).append("Покупатель").append(SEP)
                .append("Статус").append(SEP).append("Позиций").append(SEP).append("Сумма, руб.\n");
        for (Order order : orders) {
            csv.append(order.getId()).append(SEP)
                    .append(order.getCreatedAt().format(DATE_TIME)).append(SEP)
                    .append(escape(buyerName(order.getUser()))).append(SEP)
                    .append(order.getStatus()).append(SEP)
                    .append(order.getItems().stream().mapToInt(OrderItem::getQuantity).sum()).append(SEP)
                    .append(money(order.getTotalAmount())).append('\n');
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        // BOM, чтобы Excel правильно открыл кириллицу в UTF-8
        out.writeBytes(new byte[] { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF });
        out.writeBytes(csv.toString().getBytes(StandardCharsets.UTF_8));
        log.info("Отчёт по продажам экспортирован в CSV: {} заказов, {} байт", orders.size(), out.size());
        return out.toByteArray();
    }

    private List<Order> soldOrders(LocalDate from, LocalDate to) {
        LocalDateTime start = from == null ? LocalDateTime.of(2000, 1, 1, 0, 0) : from.atStartOfDay();
        LocalDateTime end = to == null ? LocalDateTime.now() : to.atTime(LocalTime.MAX);
        return orderRepository.findByStatusInAndCreatedAtBetween(SOLD, start, end);
    }

    private String buyerName(User user) {
        return user.getFullName() != null ? user.getFullName() : user.getUsername();
    }

    private String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    // экранирование значения для CSV, если в нём есть разделитель или кавычки
    private String escape(String value) {
        if (value.contains(SEP) || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
