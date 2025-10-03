package com.ms.giftpoint.domain.point.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * 포인트 관련 예외
 * Problem Details (RFC 7807) 지원
 */
public class PointException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public PointException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public PointException(HttpStatus status, String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatusCode() {
        return status;
    }

    public String getTitle() {
        return "Point Service Error";
    }

    public String getDetail() {
        return getMessage();
    }

    public String getErrorCode() {
        return errorCode;
    }

    public ProblemDetail toProblemDetail() {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, getDetail());
        problemDetail.setTitle(getTitle());
        problemDetail.setProperty("errorCode", errorCode);
        return problemDetail;
    }

    // 정적 팩토리 메서드들
    public static PointException insufficientBalance(Long currentBalance, Long requestedAmount) {
        return new PointException(
            HttpStatus.BAD_REQUEST,
            "INSUFFICIENT_BALANCE",
            String.format("포인트 잔액이 부족합니다. 현재잔액=%d, 요청금액=%d", currentBalance, requestedAmount)
        );
    }

    public static PointException pointNotFound(Long pointNo) {
        return new PointException(
            HttpStatus.NOT_FOUND,
            "POINT_NOT_FOUND",
            String.format("존재하지 않는 포인트입니다: %d", pointNo)
        );
    }

    public static PointException memberNotFound(Long memberNumber) {
        return new PointException(
            HttpStatus.NOT_FOUND,
            "MEMBER_NOT_FOUND",
            String.format("존재하지 않는 회원입니다: %d", memberNumber)
        );
    }

    public static PointException pointAlreadyUsed(Long pointNo) {
        return new PointException(
            HttpStatus.BAD_REQUEST,
            "POINT_ALREADY_USED",
            String.format("이미 사용된 포인트는 취소할 수 없습니다: %d", pointNo)
        );
    }

    public static PointException invalidAmount(Long amount) {
        return new PointException(
            HttpStatus.BAD_REQUEST,
            "INVALID_AMOUNT",
            String.format("유효하지 않은 금액입니다: %d", amount)
        );
    }

    public static PointException noUsageHistory(String orderId) {
        return new PointException(
            HttpStatus.NOT_FOUND,
            "NO_USAGE_HISTORY",
            String.format("해당 주문의 사용 이력이 없습니다: %s", orderId)
        );
    }

    public static PointException exceedUsedAmount(Long usedAmount, Long cancelAmount) {
        return new PointException(
            HttpStatus.BAD_REQUEST,
            "EXCEED_USED_AMOUNT",
            String.format("취소 금액이 사용 금액을 초과합니다. 사용금액=%d, 취소요청=%d", usedAmount, cancelAmount)
        );
    }
}
