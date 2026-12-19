package deachanPJ.deachan.domain.reservation.infrastructure.persistence;

import deachanPJ.deachan.domain.reservation.domain.model.Reservation;
import deachanPJ.deachan.domain.reservation.domain.model.ReservationSeat;
import deachanPJ.deachan.domain.reservation.domain.model.ReservationSession;
import deachanPJ.deachan.domain.reservation.domain.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Optional;

/** v3 예약 테이블의 기존 복합 FK·유니크 제약을 그대로 사용한다. */
@Repository
@RequiredArgsConstructor
public class ReservationJdbcAdapter implements ReservationRepository {

    private final JdbcTemplate jdbc;

    @Override
    public Optional<ReservationSession> findSession(Long academyId, Long sessionId) {
        return jdbc.query("""
                SELECT id, academy_id, course_id, template_version_id, reservation_open_at, reservation_close_at
                FROM course_session WHERE academy_id = ? AND id = ?
                """, (rs, row) -> new ReservationSession(rs.getLong("id"), rs.getLong("academy_id"),
                rs.getLong("course_id"), rs.getLong("template_version_id"),
                rs.getTimestamp("reservation_open_at").toLocalDateTime(),
                rs.getTimestamp("reservation_close_at").toLocalDateTime()), academyId, sessionId)
                .stream().findFirst();
    }

    @Override
    public boolean isEnrolled(Long academyId, Long userId, Long courseId) {
        return exists("SELECT EXISTS(SELECT 1 FROM enrollment WHERE academy_id = ? AND user_id = ? AND course_id = ?)",
                academyId, userId, courseId);
    }

    @Override
    public Optional<ReservationSeat> findSeat(Long academyId, Long templateVersionId, Long seatId) {
        return jdbc.query("""
                SELECT id, seat_number FROM seat
                WHERE academy_id = ? AND version_id = ? AND id = ?
                """, (rs, row) -> new ReservationSeat(rs.getLong("id"), rs.getString("seat_number")),
                academyId, templateVersionId, seatId).stream().findFirst();
    }

    @Override
    public boolean isSeatOwnedByAcademy(Long academyId, Long seatId) {
        return exists("SELECT EXISTS(SELECT 1 FROM seat WHERE academy_id = ? AND id = ?)", academyId, seatId);
    }

    @Override
    public boolean isBlocked(Long academyId, Long sessionId, Long seatId) {
        return exists("SELECT EXISTS(SELECT 1 FROM blocked_seat WHERE academy_id = ? AND session_id = ? AND seat_id = ?)",
                academyId, sessionId, seatId);
    }

    @Override
    public boolean existsByUser(Long academyId, Long sessionId, Long userId) {
        return exists("SELECT EXISTS(SELECT 1 FROM reservation WHERE academy_id = ? AND session_id = ? AND user_id = ?)",
                academyId, sessionId, userId);
    }

    @Override
    public boolean existsBySeat(Long academyId, Long sessionId, Long seatId) {
        return exists("SELECT EXISTS(SELECT 1 FROM reservation WHERE academy_id = ? AND session_id = ? AND seat_id = ?)",
                academyId, sessionId, seatId);
    }

    @Override
    public Reservation save(Reservation reservation) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO reservation (academy_id, session_id, user_id, template_version_id, seat_id, reserved_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, reservation.academyId());
            statement.setLong(2, reservation.sessionId());
            statement.setLong(3, reservation.userId());
            statement.setLong(4, reservation.templateVersionId());
            statement.setLong(5, reservation.seatId());
            statement.setTimestamp(6, Timestamp.valueOf(reservation.reservedAt()));
            return statement;
        }, key);
        return new Reservation(key.getKey().longValue(), reservation.academyId(), reservation.sessionId(),
                reservation.userId(), reservation.templateVersionId(), reservation.seatId(),
                reservation.seatNumber(), reservation.reservedAt());
    }

    private boolean exists(String sql, Object... parameters) {
        return jdbc.queryForObject(sql, Integer.class, parameters) == 1;
    }
}
