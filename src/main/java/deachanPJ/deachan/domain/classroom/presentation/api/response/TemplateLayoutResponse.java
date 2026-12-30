package deachanPJ.deachan.domain.classroom.presentation.api.response;

import deachanPJ.deachan.domain.classroom.domain.model.TemplateVersion;

import java.util.List;

public record TemplateLayoutResponse(Long templateVersionId, int rows, int cols, List<LayoutCellResponse> cells) {

    public static TemplateLayoutResponse from(TemplateVersion version) {
        return new TemplateLayoutResponse(version.id(), version.layout().rows(), version.layout().cols(),
                LayoutCellResponse.listFrom(version));
    }
}
