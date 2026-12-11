package ru.university.jewelry.scheduler;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.service.OrderService;

// периодическая автоотмена неоплаченных заказов с возвратом изделий на склад
@Slf4j
@Component
@RequiredArgsConstructor
public class UnpaidOrderScheduler {

    private final OrderService orderService;

    @Value("${app.orders.unpaid-cancel-hours:24}")
    private int unpaidCancelHours;

    @Scheduled(initialDelayString = "${app.orders.unpaid-check-ms:3600000}",
            fixedDelayString = "${app.orders.unpaid-check-ms:3600000}")
    public void cancelExpiredUnpaidOrders() {
        int cancelled = orderService.autoCancelUnpaid(unpaidCancelHours);
        log.debug("Проверка неоплаченных заказов (старше {} ч.): отменено {}", unpaidCancelHours, cancelled);
    }
}
