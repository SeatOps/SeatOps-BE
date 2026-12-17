package deachanPJ.deachan.global.error;

/** INVALID_INPUT 응답의 details.errors[] 한 칸. 사용자가 보낸 값은 담지 않는다. */
public record InvalidField(String field, String reason) {
}
