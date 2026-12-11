package ru.university.jewelry.controller;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import ru.university.jewelry.dto.LowStockEvent;
import ru.university.jewelry.dto.OrderCancelledEvent;
import ru.university.jewelry.dto.ReportComplitedEvent;
import ru.university.jewelry.util.SecurityUtils;

// SSE-лента уведомлений: готовность отчётов (report-ready), отмена заказов (order-cancelled),
// остаток ниже порога (low-stock)
@Slf4j
@RestController
@RequestMapping("/api/reports")
@Tag(name = "Отчёты")
public class ReportSseController {
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    @Operation(summary = "SSE-лента уведомлений (report-ready, order-cancelled, low-stock)")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        log.info("Пользователь {} подписался на SSE-ленту, подписчиков: {}", SecurityUtils.currentUsername(),
                emitters.size());

        emitter.onCompletion(() -> remove(emitter, "завершено"));
        emitter.onTimeout(() -> remove(emitter, "таймаут"));
        emitter.onError((e) -> remove(emitter, "ошибка соединения"));

        return emitter;
    }

    @EventListener
    public void onReportCompleted(ReportComplitedEvent event) {
        send("report-ready", event.reportId(), event);
    }

    // отправляем только после успешного коммита отмены (fallbackExecution - если транзакции нет)
    @TransactionalEventListener(fallbackExecution = true)
    public void onOrderCancelled(OrderCancelledEvent event) {
        log.info("Уведомление об отмене заказа id={} отправлено {} подписчикам", event.orderId(), emitters.size());
        send("order-cancelled", "order-" + event.orderId(), event);
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onLowStock(LowStockEvent event) {
        send("low-stock", "stock-" + event.jewelryId(), event);
    }

    private void send(String name, String id, Object data) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().id(id).name(name).data(data));
            } catch (Exception e) {
                remove(emitter, "не удалось отправить событие " + name);
            }
        }
    }

    private void remove(SseEmitter emitter, String reason) {
        if (emitters.remove(emitter)) {
            log.debug("SSE-подписчик отключён ({}), осталось: {}", reason, emitters.size());
        }
    }
}
