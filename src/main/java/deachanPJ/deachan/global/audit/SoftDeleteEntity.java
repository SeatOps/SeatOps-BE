package deachanPJ.deachan.global.audit;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

import java.time.LocalDateTime;

/** soft delete. 조회 조건(deletedAt IS NULL)은 쿼리에 직접 쓴다. */
@Getter
@MappedSuperclass
public abstract class SoftDeleteEntity extends BaseTimeEntity {

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    public void delete(LocalDateTime now) {
        this.deletedAt = now;
    }
}
