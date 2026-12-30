package deachanPJ.deachan.domain.classroom.presentation.api.response;

import deachanPJ.deachan.domain.classroom.application.usecase.ClassroomDetail;
import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;

import java.util.List;

public record ClassroomDetailResponse(
        Long classroomId,
        String name,
        Long templateId,
        int versionNo,
        Long lockVersion,
        Layout layout
) {

    public static ClassroomDetailResponse from(ClassroomDetail detail) {
        TemplateVersion version = detail.version();
        return new ClassroomDetailResponse(
                detail.classroom().id(), detail.classroom().name(),
                detail.template().id(), version.versionNo(), detail.template().lockVersion(),
                new Layout(version.layout().rows(), version.layout().cols(), LayoutCellResponse.listFrom(version)));
    }

    public record Layout(int rows, int cols, List<LayoutCellResponse> cells) {
    }
}
