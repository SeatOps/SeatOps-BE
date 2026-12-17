package deachanPJ.deachan.sample.classroom.infrastructure.event;

import deachanPJ.deachan.global.config.AsyncConfig;
import deachanPJ.deachan.sample.classroom.application.usecase.SampleClassroomCreatedEvent;
import org.slf4j.MDC;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** 커밋된 뒤 다른 스레드에서 돈다. 여기서는 테스트가 확인할 수 있게 받은 내용만 모아 둔다. */
@Component
public class SampleClassroomEventListener {

    public record Handled(Long classroomId, String thread, String traceId) {
    }

    private final List<Handled> handled = new CopyOnWriteArrayList<>();

    @Async(AsyncConfig.EVENT_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(SampleClassroomCreatedEvent event) {
        handled.add(new Handled(event.classroomId(), Thread.currentThread().getName(), MDC.get("traceId")));
    }

    public List<Handled> handled() {
        return handled;
    }
}
