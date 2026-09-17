package deachanPJ.deachan.domain.classroom.service;

import deachanPJ.deachan.domain.classroom.dto.request.ClassroomRequest;
import deachanPJ.deachan.domain.classroom.dto.request.ClassroomUpdateRequest;
import deachanPJ.deachan.domain.classroom.dto.response.classroom.ClassroomDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.classroom.ClassroomResponse;
import deachanPJ.deachan.domain.classroom.entity.Classroom;
import deachanPJ.deachan.domain.classroom.entity.Seat;
import deachanPJ.deachan.domain.classroom.repository.ClassroomRepository;
import deachanPJ.deachan.domain.classroom.repository.LectureRepository;
import deachanPJ.deachan.domain.classroom.repository.ReservationRepository;
import deachanPJ.deachan.domain.classroom.repository.SeatRepository;
import deachanPJ.deachan.domain.user.entity.UserEntity;
import deachanPJ.deachan.domain.user.entity.enums.UserRoleType;
import deachanPJ.deachan.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClassroomService {

    private final ClassroomRepository classroomRepository;
    private final SeatRepository seatRepository;
    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final LectureRepository lectureRepository;

    // 강의실 번호 + 좌석 생성
    @Transactional
    public ClassroomResponse createClassroom(String username, ClassroomRequest request) {

        // 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 좌석 수 검증
        if (request.totalSeat() <= 0) {
            throw new IllegalArgumentException("좌석 수는 1개 이상이어야 합니다.");
        }


        // 강의실 이름 중복 체크
        if (classroomRepository.findByName(request.name()).isPresent()) {
            throw new IllegalArgumentException("이미 존재하는 강의실 이름입니다.");
        }

        // 강의실(Classroom) 저장
        Classroom classroom = new Classroom(request.name(), request.totalSeat());
        classroomRepository.save(classroom);

        // 입력받은 좌석 수만큼 Seat 자동 생성
        List<Seat> seats = new ArrayList<>();
        for (int i = 1; i <= request.totalSeat(); i++) {
            // 좌석 번호 패턴: "강의실명-번호" (예: 601호-1)
            String seatNum = request.name() + "-" + i;
            seats.add(new Seat(classroom, seatNum));
        }
        seatRepository.saveAll(seats); // 한 번에 저장 (성능 최적화)

        log.info("[Classroom] 생성 완료 - ID: {}, Name: {}, Seats: {}", classroom.getId(), classroom.getName(), seats.size());

        return ClassroomResponse.from(classroom, "강의실 및 좌석 생성이 완료되었습니다.");
    }

    // 강의실 목록 조회 (반 생성할 때 선택용)
    @Transactional(readOnly = true)
    public List<ClassroomResponse> getAllClassrooms() {
        return classroomRepository.findAll().stream()
                .map(c -> ClassroomResponse.from(c, "강의실 및 좌석 조회 완료"))
                .toList();
    }

    // 강의실 + 좌석 수정
    @Transactional
    public ClassroomResponse updateClassroom(String username, Long classroomId, ClassroomUpdateRequest request) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        Classroom classroom = classroomRepository.findById(classroomId)
                .orElseThrow(() -> new IllegalArgumentException("강의실을 찾을 수 없습니다."));

        // 해당 강의실의 '어떤 좌석이라도' 예약이 있는지 통합 체크
        // 좌석 리스트를 가져와서 하나라도 예약이 있으면 수정 불가
        boolean hasAnyReservation = seatRepository.findByClassroom(classroom).stream()
                .anyMatch(seat -> reservationRepository.existsBySeatId(seat.getId()));

        if (hasAnyReservation) {
            // [로그] 수정 실패 (예약 존재)
            log.warn("[Classroom] 수정 실패 (예약 존재) - ID: {}, Name: {}", classroomId, classroom.getName());
            throw new IllegalStateException("해당 강의에 예약이 존재하여 강의실 정보(이름/좌석수)를 수정할 수 없습니다.");
        }

        String oldName = classroom.getName();
        String newName = request.name();

        // 강의실 이름 변경 로직
        // 강의실 이름이 변경되는 경우에만 중복 체크 및 좌석 번호 일괄 변경
        if (!oldName.equals(newName)) {
            // 진짜로 이름을 바꿀 때만 DB에 해당 이름이 있는지 체크
            if (classroomRepository.findByName(newName).isPresent()) {
                throw new IllegalArgumentException("이미 존재하는 강의실 이름입니다.");
            }

            // 기존에 존재하는 모든 좌석의 이름 접두사를 새 강의실 이름으로 변경
            // 예: "601호-1" -> "502호-1"
            List<Seat> existingSeats = seatRepository.findByClassroom(classroom); // 강의실 객체로 모든 좌석 조회
            for (Seat seat : existingSeats) {
                String updatedSeatNum = seat.getSeatNumber().replace(oldName, newName);
                seat.updateSeatNumber(updatedSeatNum);
            }
        }

        // 좌석 수 변경 로직
        int currentSeatCount = classroom.getTotalSeat();
        int newSeatCount = request.totalSeat();

        if (newSeatCount > currentSeatCount) {
            // 증가,추가된 만큼 좌석 생성
            List<Seat> newSeats = new ArrayList<>();
            for (int i = currentSeatCount + 1; i <= newSeatCount; i++) {
                String seatNum = request.name() + "-" + i; // 바뀐 이름 기준
                newSeats.add(new Seat(classroom, seatNum));
            }
            seatRepository.saveAll(newSeats);
        } else if (newSeatCount < currentSeatCount) {
            // 1. 해당 강의실의 모든 좌석을 DB에서 직접 가져옵니다.
            List<Seat> allSeats = seatRepository.findByClassroom(classroom);

            // 2. 좌석 번호에서 숫자 부분만 추출하여 내림차순 정렬 (예: 140, 139, 138...)
            // 번호 형식이 "601호(확장)-140" 이든 "A-140" 이든 뒤의 숫자만 봅니다.
            allSeats.sort((s1, s2) -> {
                try {
                    int n1 = Integer.parseInt(s1.getSeatNumber().substring(s1.getSeatNumber().lastIndexOf("-") + 1));
                    int n2 = Integer.parseInt(s2.getSeatNumber().substring(s2.getSeatNumber().lastIndexOf("-") + 1));
                    return Integer.compare(n2, n1); // 내림차순 (큰 번호부터)
                } catch (Exception e) {
                    // 숫자 추출 실패 시 ID 기준으로라도 정렬 (안전 장치)
                    return Long.compare(s2.getId(), s1.getId());
                }
            });

            // 3. 줄여야 하는 개수만큼 앞에서부터(큰 번호부터) 삭제
            int deleteTargetCount = currentSeatCount - newSeatCount;
            for (int i = 0; i < deleteTargetCount; i++) {
                Seat seat = allSeats.get(i);

                if (reservationRepository.existsBySeatId(seat.getId())) {
                    throw new IllegalArgumentException(seat.getSeatNumber() + " 좌석에 예약이 존재하여 삭제할 수 없습니다. 먼저 예약을 취소해주세요.");
                }

                seatRepository.delete(seat);
            }
        }

        classroom.update(request.name(), newSeatCount);

        log.info("[Classroom] 수정 완료 - ID: {}, OldName: {}, NewName: {}, NewSeatCount: {}", classroomId, oldName, newName, newSeatCount);

        return ClassroomResponse.from(classroom, "강의실 및 좌석 수정이 완료되었습니다.");
    }

    // 강의실 + 좌석 삭제
    @Transactional
    public ClassroomDeleteResponse deleteClassroom(String username, Long classroomId) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 강의 존재 확인
        Classroom classroom = classroomRepository.findById(classroomId)
                .orElseThrow(() -> new IllegalArgumentException("강의실을 찾을 수 없습니다."));


        // 해당 강의실의 어떤 좌석이라도 예약이 하나라도 있는지 확인
        // 강의실에 속한 좌석 리스트를 가져와서 예약 테이블에 존재하는지 체크합니다.
        boolean hasReservation = seatRepository.findByClassroom(classroom).stream()
                .anyMatch(seat -> reservationRepository.existsBySeatId(seat.getId()));

        if (hasReservation) {
            log.warn("[Classroom] 삭제 실패 (예약 존재) - ID: {}, Name: {}", classroomId, classroom.getName());
            throw new IllegalStateException("해당 강의실의 좌석에 예약이 존재하여 삭제할 수 없습니다. 먼저 예약을 취소해주세요.");
        }

        // 배정된 강의(Lecture)가 있는지 확인
        if (lectureRepository.existsByClassroomId(classroomId)) {
            log.warn("[Classroom] 삭제 실패 (강의 배정됨) - ID: {}, Name: {}", classroomId, classroom.getName());
            throw new IllegalStateException("해당 강의실에 배정된 강의가 있어 삭제할 수 없습니다. 먼저 강의를 삭제해주세요.");
        }

        Long deletedId = classroom.getId();
        String deletedName = classroom.getName();

        // 연관된 좌석(Seat)을 먼저 삭제
        seatRepository.deleteByClassroomId(classroomId);

        // 강의실(Classroom) 삭제
        classroomRepository.delete(classroom);

        log.info("[Classroom] 삭제 완료 - ID: {}, Name: {}", deletedId, deletedName);

        return ClassroomDeleteResponse.of(deletedId);
    }
}
