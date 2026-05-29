package com.quantumtrade.infra.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.quantumtrade.infra.compliance.DisclaimerConstants;
import com.quantumtrade.infra.errors.ErrorCode;

class ApiResponseTest {

    @Test
    @DisplayName("success 默认带 disclaimer 与 traceId")
    void successDefaultDisclaimer() {
        ApiResponse<String> r = ApiResponse.success("hello");
        assertThat(r.getCode()).isEqualTo("SUCCESS");
        assertThat(r.getData()).isEqualTo("hello");
        assertThat(r.getDisclaimer()).isEqualTo(DisclaimerConstants.DEFAULT_DISCLAIMER);
        assertThat(r.getTraceId()).isNotBlank();
        assertThat(r.getServerTime()).isNotNull();
    }

    @Test
    @DisplayName("failure 携带具体错误码与默认 disclaimer")
    void failureWithErrorCode() {
        ApiResponse<Void> r = ApiResponse.failure(ErrorCode.RISK_BLACKLIST_HIT);
        assertThat(r.getCode()).isEqualTo("RISK_BLACKLIST_HIT");
        assertThat(r.getMessage()).isEqualTo("标的命中黑名单");
        assertThat(r.getDisclaimer()).isNotBlank();
    }

    @Test
    @DisplayName("disclaimer 为空时构造失败（红线）")
    void rejectBlankDisclaimer() {
        assertThatThrownBy(() -> ApiResponse.success("x", "  "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("disclaimer 必须非空");
    }

    @Test
    @DisplayName("PageResult page/size 校验")
    void pageResultValidate() {
        assertThatThrownBy(() -> PageResult.of(0, 0, 10, java.util.Collections.emptyList()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PageResult.of(0, 1, 0, java.util.Collections.emptyList()))
                .isInstanceOf(IllegalArgumentException.class);
        PageResult<String> p = PageResult.empty(1, 10);
        assertThat(p.getTotal()).isZero();
        assertThat(p.getItems()).isEmpty();
    }
}
