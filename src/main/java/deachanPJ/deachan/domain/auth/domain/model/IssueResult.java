package deachanPJ.deachan.domain.auth.domain.model;

/** 발급 결과 */
public enum IssueResult {
    /** 새 번호 저장 */
    ISSUED,
    /** 재발송 간격(3분) 안의 요청 */
    TOO_SOON,
    /** 하루 횟수 초과 */
    DAILY_EXCEEDED
}
