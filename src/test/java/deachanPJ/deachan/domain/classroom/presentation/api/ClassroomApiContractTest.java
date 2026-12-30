package deachanPJ.deachan.domain.classroom.presentation.api;

import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomDetail;
import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomUseCase;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomCommand;
import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomResult;
import deachanPJ.deachan.domain.classroom.application.usecase.TemplateVersionUseCase;
import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.model.CellType;
import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.ClassroomSummary;
import deachanPJ.deachan.domain.classroom.domain.model.LayoutCell;
import deachanPJ.deachan.domain.classroom.domain.model.Seat;
import deachanPJ.deachan.domain.classroom.domain.model.SeatLayout;
import deachanPJ.deachan.domain.classroom.domain.model.SeatTemplate;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ClassroomController.class, TemplateVersionController.class})
class ClassroomApiContractTest extends WebMvcTestSupport {

    private static final String SEAT = "{\"row\":1,\"col\":1,\"type\":\"SEAT\",\"label\":\"1\"}";

    @MockitoBean
    ClassroomUseCase classroomUseCase;

    @MockitoBean
    TemplateVersionUseCase templateVersionUseCase;

    @Test
    @DisplayName("관리자가 강의실을 만들면 201과 결과 4개 필드를 받는다")
    void create_201() throws Exception {
        given(classroomUseCase.create(any())).willReturn(new CreateClassroomResult(2L, 5L, 1, 116));

        create(admin(), body("601호", 17, SEAT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.classroomId").value(2))
                .andExpect(jsonPath("$.templateId").value(5))
                .andExpect(jsonPath("$.versionNo").value(1))
                .andExpect(jsonPath("$.seatCount").value(116));
    }

    @Test
    @DisplayName("이름의 앞뒤 공백을 빼고, 생략한 span은 1로 넘긴다")
    void create_trimsNameAndDefaultsSpan() throws Exception {
        given(classroomUseCase.create(any())).willReturn(new CreateClassroomResult(2L, 5L, 1, 1));

        create(admin(), body("  601호  ", 17, SEAT)).andExpect(status().isCreated());

        verify(classroomUseCase).create(new CreateClassroomCommand(7L, "601호",
                new SeatLayout(17, 9, List.of(new LayoutCell(1, 1, CellType.SEAT, "1", 1, 1)))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidBodies")
    @DisplayName("형식이 틀리면 400 INVALID_INPUT이다")
    void create_400_format(String name, String body) throws Exception {
        create(admin(), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(classroomUseCase);
    }

    static Stream<Arguments> invalidBodies() {
        return Stream.of(
                arguments("공백 이름", body("   ", 17, SEAT)),
                arguments("전각 공백 이름", body("\u3000", 17, SEAT)),
                arguments("이름 51자", body("가".repeat(51), 17, SEAT)),
                arguments("31행", body("601호", 31, SEAT)),
                arguments("배치 없음", "{\"name\":\"601호\"}"),
                arguments("비어 있는 칸", body("601호", 17, "null")),
                arguments("행 없는 칸", body("601호", 17, "{\"col\":1,\"type\":\"AISLE\"}")),
                arguments("span 0", body("601호", 17, "{\"row\":1,\"col\":1,\"type\":\"TV\",\"rowSpan\":0}")),
                arguments("label 21자", body("601호", 17,
                        "{\"row\":1,\"col\":1,\"type\":\"SEAT\",\"label\":\"" + "1".repeat(21) + "\"}")),
                arguments("칸 901개", body("601호", 17, String.join(",", Collections.nCopies(901, SEAT)))));
    }

    private static Arguments arguments(String name, String body) {
        return Arguments.of(name, body);
    }

    @Test
    @DisplayName("목록에 없는 칸 유형이면 어느 항목이 틀렸는지 알려 준다")
    void create_400_unknownType() throws Exception {
        create(admin(), body("601호", 17, "{\"row\":1,\"col\":1,\"type\":\"DESK\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.details.errors[0].field").value("layout.cells.type"));
    }

    @Test
    @DisplayName("이름이 중복이면 409다")
    void create_409() throws Exception {
        given(classroomUseCase.create(any()))
                .willThrow(new ConflictException(ClassroomErrorCode.CLASSROOM_NAME_DUPLICATED));

        create(admin(), body("601호", 17, SEAT))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CLASSROOM_NAME_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("이미 있는 강의실 이름입니다"));
    }

    @Test
    @DisplayName("목록은 강의실마다 7개 필드를 준다")
    void list_200() throws Exception {
        given(classroomUseCase.findAll(7L)).willReturn(List.of(new ClassroomSummary(
                2L, "601호", 17, 9, 116, 3, LocalDateTime.of(2026, 12, 10, 9, 0, 0, 123_456_000))));

        read(admin(), "/api/classrooms")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classrooms[0].classroomId").value(2))
                .andExpect(jsonPath("$.classrooms[0].name").value("601호"))
                .andExpect(jsonPath("$.classrooms[0].rows").value(17))
                .andExpect(jsonPath("$.classrooms[0].cols").value(9))
                .andExpect(jsonPath("$.classrooms[0].seatCount").value(116))
                .andExpect(jsonPath("$.classrooms[0].versionNo").value(3))
                .andExpect(jsonPath("$.classrooms[0].updatedAt").value("2026-12-10T09:00:00"));
    }

    @Test
    @DisplayName("상세는 좌석에만 seatId를 붙이고, 없는 값과 span 1은 생략한다")
    void detail_200_omitsNullAndSpan1() throws Exception {
        given(classroomUseCase.get(7L, 2L)).willReturn(new ClassroomDetail(
                new Classroom(2L, 7L, "601호"),
                new SeatTemplate(5L, 7L, 2L, "601호", true, 7L, null), version()));

        read(admin(), "/api/classrooms/2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classroomId").value(2))
                .andExpect(jsonPath("$.name").value("601호"))
                .andExpect(jsonPath("$.templateId").value(5))
                .andExpect(jsonPath("$.versionNo").value(3))
                .andExpect(jsonPath("$.lockVersion").value(7))
                .andExpect(jsonPath("$.layout.rows").value(17))
                .andExpect(jsonPath("$.layout.cols").value(9))
                .andExpect(jsonPath("$.layout.cells[0].seatId").value(5001))
                .andExpect(jsonPath("$.layout.cells[0].rowSpan").doesNotExist())
                .andExpect(jsonPath("$.layout.cells[1].label").doesNotExist())
                .andExpect(jsonPath("$.layout.cells[1].seatId").doesNotExist())
                .andExpect(jsonPath("$.layout.cells[2].colSpan").value(3))
                .andExpect(jsonPath("$.layout.cells[3].seatId").value(5002));
    }

    @Test
    @DisplayName("없는 강의실이면 404다")
    void detail_404() throws Exception {
        given(classroomUseCase.get(7L, 99L))
                .willThrow(new NotFoundException(ClassroomErrorCode.CLASSROOM_NOT_FOUND));

        read(admin(), "/api/classrooms/99")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CLASSROOM_NOT_FOUND"));
    }

    @Test
    @DisplayName("배치는 학생도 볼 수 있고 브라우저가 하루 동안 캐시한다")
    void layout_200_cacheControl() throws Exception {
        given(templateVersionUseCase.getLayout(7L, 77L)).willReturn(version());

        read(tokens.student(72, 7), "/api/template-versions/77/layout")
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, max-age=86400"))
                .andExpect(jsonPath("$.templateVersionId").value(77))
                .andExpect(jsonPath("$.rows").value(17))
                .andExpect(jsonPath("$.cols").value(9))
                .andExpect(jsonPath("$.cells[0].seatId").value(5001))
                .andExpect(jsonPath("$.cells[3].seatId").value(5002));
    }

    @Test
    @DisplayName("학생은 생성, 목록, 상세를 부를 수 없다")
    void adminApis_403_forStudent() throws Exception {
        String student = tokens.student(72, 7);

        create(student, body("601호", 17, SEAT)).andExpect(status().isForbidden());
        read(student, "/api/classrooms").andExpect(status().isForbidden());
        read(student, "/api/classrooms/2").andExpect(status().isForbidden());

        verifyNoInteractions(classroomUseCase);
    }

    private static TemplateVersion version() {
        return new TemplateVersion(77L, 7L, 5L, 3, new SeatLayout(17, 9, List.of(
                new LayoutCell(1, 1, CellType.SEAT, "1", 1, 1),
                new LayoutCell(1, 5, CellType.AISLE, null, 1, 1),
                new LayoutCell(8, 3, CellType.TV, "TV", 1, 3),
                new LayoutCell(1, 2, CellType.SEAT, "2", 1, 1))),
                List.of(new Seat(5002L, "2", 1, 2), new Seat(5001L, "1", 1, 1)));
    }

    private String admin() {
        return tokens.academyAdmin(71, 7);
    }

    private static String body(String name, int rows, String cells) {
        return "{\"name\":\"%s\",\"layout\":{\"rows\":%d,\"cols\":9,\"cells\":[%s]}}".formatted(name, rows, cells);
    }

    private ResultActions create(String token, String body) throws Exception {
        return mockMvc.perform(post("/api/classrooms")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions read(String token, String url) throws Exception {
        return mockMvc.perform(get(url).header("Authorization", bearer(token)));
    }
}
