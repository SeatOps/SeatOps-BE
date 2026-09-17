package deachanPJ.deachan.domain.classroom.service;

import deachanPJ.deachan.domain.classroom.dto.request.LectureCreateRequest;
import deachanPJ.deachan.domain.classroom.dto.request.LectureUpdateRequest;
import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureDeleteResponse;
import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureDetailResponse;
import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureResponse;
import deachanPJ.deachan.domain.classroom.dto.response.lecture.LectureUpdateResponse;
import deachanPJ.deachan.domain.classroom.dto.response.seat.LectureWithSeatResponse;
import deachanPJ.deachan.domain.classroom.dto.response.seat.SeatStatusResponse;
import deachanPJ.deachan.domain.classroom.entity.*;
import deachanPJ.deachan.domain.classroom.repository.*;
import deachanPJ.deachan.domain.global.exception.ReservationTimeException;
import deachanPJ.deachan.domain.user.entity.UserEntity;
import deachanPJ.deachan.domain.user.entity.enums.UserRoleType;
import deachanPJ.deachan.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LectureService {

    private final LectureRepository lectureRepository;
    private final ClassroomRepository classroomRepository;
    private final InstructorRepository instructorRepository;
    private final SubjectRepository subjectRepository;
    private final UserRepository userRepository;
    private final ReservationRepository reservationRepository;
    private final SeatRepository seatRepository;
    private final BlockedSeatRepository blockedSeatRepository;

    // 예약 반 생성 (admin용)
    @Transactional
    public LectureResponse createLecture(String username, LectureCreateRequest request) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        log.info("[Lecture] 생성 시도 - Admin: {}, SubjectId: {}, ClassId: {}", username, request.subjectId(), request.classroomId());

        // 시간 유효성 검증 로직
        // 강의 운영 시간 확인 (종료 시간이 시작 시간보다 빠른지 체크)
        if (request.endTime().isBefore(request.startTime())) {
            // [로그] 시간 검증 실패
            log.warn("[Lecture] 생성 실패 (시간 오류) - 종료시간이 시작시간보다 빠름. Start: {}, End: {}", request.startTime(), request.endTime());
            throw new IllegalArgumentException("강의 종료 시간은 시작 시간보다 빠를 수 없습니다.");
        }

        // 예약 접수 시간 확인 (마감 시간이 시작 시간보다 빠른지 체크)
        if (request.reservationCloseAt().isBefore(request.reservationOpenAt())) {
            log.warn("[Lecture] 생성 실패 (시간 오류) - 예약마감이 예약시작보다 빠름.");
            throw new IllegalArgumentException("예약 마감 시간은 예약 시작 시간보다 빠를 수 없습니다.");
        }

        // 수업 시작 시간이 예약 시작 시간보다 빠른지 체크
        if (request.startTime().isBefore(request.reservationOpenAt())) {
            log.warn("[Lecture] 생성 실패 (시간 오류) - 수업시작이 예약시작보다 빠름.");
            throw new IllegalArgumentException("수업 시작 시간은 예약 시작 시간보다 늦어야 합니다.");
        }

        // 수업 시작 시간이 예약 마감 시간보다 빠른지 체크 (가장 중요)
        // 예약을 다 받고 나서 수업을 시작해야 하므로 필수적인 검증입니다.
        if (request.startTime().isBefore(request.reservationCloseAt())) {
            log.warn("[Lecture] 생성 실패 (시간 오류) - 수업시작이 예약마감보다 빠름.");
            throw new IllegalArgumentException("수업 시작 시간은 예약 마감 시간 이후여야 합니다.");
        }

        // 관련 엔티티 조회
        Classroom classroom = classroomRepository.findById(request.classroomId())
                .orElseThrow(() -> new IllegalArgumentException("강의실을 찾을 수 없습니다."));

        Instructor instructor = instructorRepository.findById(request.instructorId())
                .orElseThrow(() -> new IllegalArgumentException("강사를 찾을 수 없습니다."));

        Subject subject = subjectRepository.findById(request.subjectId())
                .orElseThrow(() -> new IllegalArgumentException("과목을 찾을 수 없습니다."));

        // 강의 생성
        Lecture lecture = Lecture.builder()
                .classroom(classroom)
                .instructor(instructor)
                .subject(subject)
                .startTime(request.startTime())
                .endTime(request.endTime())
                .reservationOpenAt(request.reservationOpenAt())
                .reservationCloseAt(request.reservationCloseAt())
                .build();

        Lecture savedLecture = lectureRepository.save(lecture);

        // 좌석 막기 로직 추가 (updateLecture 로직 활용)
        int blockedCount = 0;
        if (request.blockedSeatNumbers() != null && !request.blockedSeatNumbers().isEmpty()) {
            for (String seatNumber : request.blockedSeatNumbers()) {
                Seat seat = seatRepository.findByClassroomAndSeatNumber(classroom.getId(), seatNumber)
                        .orElseThrow(() -> {
                            log.error("[Lecture] 좌석 찾기 실패 - SeatNumber: {}", seatNumber);
                            return new IllegalArgumentException("존재하지 않는 좌석 번호입니다: " + seatNumber);
                        });

                BlockedSeat blockedSeat = new BlockedSeat(savedLecture, seat);
                blockedSeatRepository.save(blockedSeat);
                blockedCount++;
            }
        }

        log.info("[Lecture] 생성 완료 - ID: {}, BlockedSeats: {}", savedLecture.getId(), blockedCount);

        return LectureResponse.from(
                savedLecture,
                request.blockedSeatNumbers(),
                "성공적으로 예약 페이지를 생성하였습니다.");
    }

    // 예약 페이지 (자리 + 수강 정보) 통합 조회 (유저용)
    @Transactional(readOnly = true)
    public LectureWithSeatResponse getLectureDetailWithSeats(String username, Long lectureId) {

        // 1. 강의 정보 조회
        Lecture lecture = lectureRepository.findById(lectureId)
                .orElseThrow(() -> new IllegalArgumentException("해당 강의를 찾을 수 없습니다."));

        // 유저 조회 및 권한 확인 -> 관리자가 지난 강의 삭제를 위해 강의 조회 -> 수정하기 -> 다음 눌렀을 때 허용하기 위해
        UserEntity user = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        // [핵심] 관리자가 아닐 때만 시간 체크를 수행 (관리자는 프리패스)
        if (user.getRoleType() != UserRoleType.ADMIN) {
            LocalDateTime now = LocalDateTime.now();

            // 1. 오픈 전 차단
            if (now.isBefore(lecture.getReservationOpenAt())) {
                String openTime = lecture.getReservationOpenAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
                log.warn("[Lecture] 상세 진입 차단 (오픈 전) - ID: {}", lectureId);
                throw new ReservationTimeException("아직 예약 기간이 아닙니다. (" + openTime + " 오픈)", "NOT_OPEN_YET");
            }

            // 2. 마감 후 차단
            if (now.isAfter(lecture.getReservationCloseAt())) {
                log.warn("[Lecture] 상세 진입 차단 (마감됨) - ID: {}", lectureId);
                throw new ReservationTimeException("예약 기간이 마감되었습니다.", "CLOSED");
            }
        } else {
            // (선택 사항) 관리자가 들어왔음을 로그로 남김
            log.info("[Lecture] 관리자 프리패스 접속 - Admin: {}, ID: {}", username, lectureId);
        }

        // 2. 좌석 상태 계산 로직
        List<Seat> allSeats = seatRepository.findAllByClassroomId(lecture.getClassroom().getId());

        List<Reservation> reservations = reservationRepository.findAllByLecture(lecture);
        Set<Long> reservedSeatIds = reservations.stream().map(r -> r.getSeat().getId()).collect(Collectors.toSet());

        List<BlockedSeat> blockedSeats = blockedSeatRepository.findAllByLectureId(lectureId);
        Set<Long> blockedSeatIds = blockedSeats.stream().map(b -> b.getSeat().getId()).collect(Collectors.toSet());

        List<SeatStatusResponse> seatResponses = allSeats.stream()
                .map(seat -> {
                    String status = "AVAILABLE";
                    if (reservedSeatIds.contains(seat.getId())) status = "RESERVED";
                    else if (blockedSeatIds.contains(seat.getId())) status = "BLOCKED";

                    return SeatStatusResponse.from(seat, status);
                })
                .toList();

        // 3. DTO 생성 및 반환
        return LectureWithSeatResponse.of(lecture, seatResponses);
    }

    // 특정 예약 반 상세 조회 (관리자용)
    @Transactional
    public LectureDetailResponse getLectureForAdmin(String username, Long lectureId) {

        // 1. 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 2. 강의 조회
        Lecture lecture = lectureRepository.findById(lectureId)
                .orElseThrow(() -> new IllegalArgumentException("해당 강의를 찾을 수 없습니다."));

        // 3. 예약된 좌석 수 계산 (통계 정보도 같이 주면 좋습니다)
        long reservedCount = reservationRepository.countByLectureId(lecture.getId());

        // 막힌 좌석 수 조회
        long blockedCount = blockedSeatRepository.countByLectureId(lecture.getId());

        // 현재 로그인한 유저가 이 강의를 예약했는지 확인
        boolean isReserved = reservationRepository.existsByLectureIdAndUserUsername(lecture.getId(), username);

        log.info("[Lecture] 관리자 상세 조회 - Admin: {}, LectureID: {}, Reserved: {}", username, lectureId, reservedCount);

        // 4. DTO 변환 및 반환
        return LectureDetailResponse.from(lecture, "강의 상세 조회 성공", reservedCount, blockedCount, isReserved);
    }

    // (PC버전, 관리자) 등록된 예약 반 전체 조회
    @Transactional(readOnly = true)
    public Page<LectureDetailResponse> getAllLecturesForAdmin(String username, int page, int size) {
        // 관리자 권한 체크
        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        // 페이징 및 정렬 설정
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdDate").descending());

        // 전체 강의 조회 (findAll 사용으로 과거 내역 포함)
        Page<Lecture> lecturePage = lectureRepository.findAll(pageable);

        // 4. 강의가 하나도 없을 경우 예외 처리
        if (lecturePage.isEmpty()) {
            log.info("[Lecture] 관리자 전체 조회 - 결과 없음. Page: {}", page);
            throw new IllegalArgumentException("등록된 강의가 없습니다.");
        }

        // 5. DTO 변환 및 반환
        return lecturePage.map(lecture -> {
            long reservedCount = reservationRepository.countByLectureId(lecture.getId());

            // 막힌 좌석 수 조회
            long blockedCount = blockedSeatRepository.countByLectureId(lecture.getId());

            // 현재 로그인한 유저가 이 강의를 예약했는지 확인
            boolean isReserved = reservationRepository.existsByLectureIdAndUserUsername(lecture.getId(), username);

            return LectureDetailResponse.from(lecture, "전체 강의 페이징 조회 성공", reservedCount, blockedCount, isReserved);
        });
    }

    // 등록된 예약 반 전체 조회
    @Transactional(readOnly = true)
    public List<LectureDetailResponse> getAllLectures(String username) {

        // 최신순 조회 메서드 호출
        List<Lecture> lectures = lectureRepository.findAllByEndTimeAfterOrderByCreatedDateDesc(LocalDateTime.now());

        // 강의 존재 여부 확인
        if (lectures.isEmpty()) {
            log.info("[Lecture] 유저 전체 조회 - 예약 가능한 강의 없음. User: {}", username);
            throw new IllegalArgumentException("현재 등록된 강의가 없거나, 예약 가능한 강의가 없습니다.");
        }

        return lectures.stream()
                .map(lecture -> {
                    // 예약된 좌석 조회
                    long reservedCount = reservationRepository.countByLectureId(lecture.getId());

                    // 막힌 좌석 수 조회
                    long blockedCount = blockedSeatRepository.countByLectureId(lecture.getId());

                    // 현재 로그인한 유저가 이 강의를 예약했는지 확인
                    boolean isReserved = reservationRepository.existsByLectureIdAndUserUsername(lecture.getId(), username);

                    return LectureDetailResponse.from(
                            lecture,
                            "예약 등록 반 목록 조회 성공",
                            reservedCount,
                            blockedCount,
                            isReserved);
                })
                .toList();
    }

    // 예약 수정
    @Transactional
    public LectureUpdateResponse updateLecture(String username, Long lectureId, LectureUpdateRequest request) {
        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));
        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        log.info("[Lecture] 수정 시도 - Admin: {}, ID: {}", username, lectureId);

        // 수정 예약 체크
        Lecture lecture = lectureRepository.findById(lectureId)
                .orElseThrow(() -> new IllegalArgumentException("해당 강의를 찾을 수 없습니다."));

        // 종료된 강의는 수정이 안되게 막기
        if (lecture.getEndTime().isBefore(LocalDateTime.now())) {
            log.warn("[Lecture] 수정 실패 - 이미 종료된 강의입니다. ID: {}, EndTime: {}", lecture.getId(), lecture.getEndTime());
            throw new IllegalArgumentException("이미 종료된 강의는 수정할 수 없습니다.");
        }

        // 예약자 존재 확인, 있으면 에러 후 반환
        long reservationCount = reservationRepository.countByLectureId(lectureId);
        if (reservationCount > 0) {
            log.warn("[Lecture] 수정 실패 (예약자 존재) - ID: {}, Count: {}", lectureId, reservationCount);
            throw new IllegalStateException("예약자가 존재합니다. 삭제 후 다시 시도해주세요.");
        }

        // 수정할 강의실, 강사, 과목 체크
        Classroom classroom = classroomRepository.findById(request.classroomId())
                .orElseThrow(() -> new IllegalArgumentException("강의실을 찾을 수 없습니다."));

        Instructor instructor = instructorRepository.findById(request.instructorId())
                .orElseThrow(() -> new IllegalArgumentException("강사를 찾을 수 없습니다."));

        Subject subject = subjectRepository.findById(request.subjectId())
                .orElseThrow(() -> new IllegalArgumentException("과목을 찾을 수 없습니다."));

        lecture.update(
                classroom,
                instructor,
                subject,
                request.startTime(),
                request.endTime(),
                request.reservationOpenAt(),
                request.reservationCloseAt()
        );

        // 추가 - 막힌 좌석 정보 업데이트 (동기화 로직)
        // 기존에 이 강의에 설정된 막힌 좌석들을 모두 삭제합니다.
        blockedSeatRepository.deleteAllByLectureId(lectureId);

        int blockedCount = 0; // 로그용

        // 새로운 막힌 좌석 리스트가 있다면 하나씩 조회하여 저장합니다.
        if (request.blockedSeatNumbers() != null && !request.blockedSeatNumbers().isEmpty()) {
            for (String seatNumber : request.blockedSeatNumbers()) {
                // 해당 강의실 내에서 좌석 번호로 Seat 엔티티를 찾습니다.
                Seat seat = seatRepository.findByClassroomAndSeatNumber(classroom.getId(), seatNumber)
                        .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 좌석 번호입니다: " + seatNumber));

                // 새로운 BlockedSeat 객체 생성 및 저장
                BlockedSeat blockedSeat = new BlockedSeat(lecture, seat);
                blockedSeatRepository.save(blockedSeat);
                blockedCount++;
            }
        }

        log.info("[Lecture] 수정 완료 - ID: {}, NewBlockedCount: {}", lectureId, blockedCount);

        return LectureUpdateResponse.of(lecture.getId());
    }

    // 예약 반 삭제
    @Transactional
    public LectureDeleteResponse deleteLecture(String username, Long lectureId) {

        UserEntity admin = userRepository.findByUsernameAndIsLock(username, false)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없습니다."));

        if (admin.getRoleType() != UserRoleType.ADMIN) {
            throw new AccessDeniedException("관리자만 접근 가능한 페이지입니다.");
        }

        log.info("[Lecture] 삭제 시도 - Admin: {}, ID: {}", username, lectureId);

        // 강의 존재 확인
        Lecture lecture = lectureRepository.findById(lectureId)
                .orElseThrow(() -> new IllegalArgumentException("해당 강의를 찾을 수 없습니다."));

        // 강의 중 삭제 방지
        LocalDateTime now = LocalDateTime.now();
        // 현재 시간이 시작 시간보다 같거나 늦고(&&), 종료 시간보다 같거나 빠르면 -> '진행 중'으로 판단
        if (!now.isBefore(lecture.getStartTime()) && !now.isAfter(lecture.getEndTime())) {
            log.warn("[Lecture] 삭제 실패 (진행 중인 강의) - ID: {}, Start: {}, End: {}", lectureId, lecture.getStartTime(), lecture.getEndTime());
            throw new IllegalStateException("현재 진행 중인 강의는 삭제할 수 없습니다. 강의 종료 후에 삭제해 주세요.");
        }

        Long deletedId = lecture.getId();

        // 예약자 먼저 전부 삭제
        reservationRepository.deleteAllByLectureId(lectureId);

        // 막은 좌석도 삭제
        blockedSeatRepository.deleteAllByLectureId(lectureId);

        lectureRepository.delete(lecture);

        log.info("[Lecture] 삭제 완료 - ID: {}", deletedId);

        return LectureDeleteResponse.of(deletedId);
    }
}
