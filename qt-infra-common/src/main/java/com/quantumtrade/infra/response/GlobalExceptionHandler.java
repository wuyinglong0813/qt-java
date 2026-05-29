package com.quantumtrade.infra.response;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.quantumtrade.infra.compliance.ComplianceWordingValidator;
import com.quantumtrade.infra.errors.BizException;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.errors.ExternalException;
import com.quantumtrade.infra.errors.QuantumTradeException;
import com.quantumtrade.infra.errors.SysException;

/**
 * 全局异常处理器（适用于所有 spring-web Controller）。
 *
 * <p>规约：
 * <ul>
 *   <li>所有 QuantumTradeException 子类按 {@link ErrorCode#httpStatus()} 返回</li>
 *   <li>合规违规走 {@link ErrorCode#RISK_COMPLIANCE_WORDING}</li>
 *   <li>未识别异常一律按 {@link ErrorCode#SYS_INTERNAL_ERROR} 处理并打 ERROR 日志</li>
 *   <li>ERROR 日志强制带 traceId（MDC 自动注入）</li>
 * </ul>
 *
 * <p>注意：本类依赖 {@code spring-web}，按 optional 引入；上层 Web 服务需引入 {@code spring-boot-starter-web}
 * 才会生效。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> handleBiz(BizException ex) {
        log.warn("[biz] {}", ex.getMessage());
        return responseOf(ex);
    }

    @ExceptionHandler(SysException.class)
    public ResponseEntity<ApiResponse<Void>> handleSys(SysException ex) {
        log.error("[sys] {}", ex.getMessage(), ex);
        return responseOf(ex);
    }

    @ExceptionHandler(ExternalException.class)
    public ResponseEntity<ApiResponse<Void>> handleExternal(ExternalException ex) {
        log.error("[external provider={}] {}", ex.provider(), ex.getMessage(), ex);
        return responseOf(ex);
    }

    @ExceptionHandler(ComplianceWordingValidator.ComplianceViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleCompliance(
            ComplianceWordingValidator.ComplianceViolationException ex) {
        log.error("[compliance] hits={} suggestion={}", ex.hits(), ex.suggestion());
        ApiResponse<Void> body = ApiResponse.failure(
                ErrorCode.RISK_COMPLIANCE_WORDING,
                ErrorCode.RISK_COMPLIANCE_WORDING.defaultMessage() + "；命中：" + ex.hits());
        return ResponseEntity.status(ErrorCode.RISK_COMPLIANCE_WORDING.httpStatus()).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getAllErrors().stream()
                .findFirst()
                .map(e -> e.getDefaultMessage() == null ? "参数非法" : e.getDefaultMessage())
                .orElse("参数非法");
        log.warn("[validation] {}", detail);
        ApiResponse<Void> body = ApiResponse.failure(ErrorCode.SYS_PARAM_INVALID, detail);
        return ResponseEntity.status(ErrorCode.SYS_PARAM_INVALID.httpStatus()).body(body);
    }

    @ExceptionHandler(Throwable.class)
    public ResponseEntity<ApiResponse<Void>> handleUnknown(Throwable ex) {
        log.error("[unknown] 未识别异常", ex);
        ApiResponse<Void> body = ApiResponse.failure(ErrorCode.SYS_INTERNAL_ERROR);
        return ResponseEntity.status(ErrorCode.SYS_INTERNAL_ERROR.httpStatus()).body(body);
    }

    private ResponseEntity<ApiResponse<Void>> responseOf(QuantumTradeException ex) {
        ApiResponse<Void> body = ApiResponse.failure(ex.errorCode(), ex.getMessage());
        return ResponseEntity.status(ex.errorCode().httpStatus()).body(body);
    }
}
