package com.quantumtrade.dispatch.web;

import com.quantumtrade.dispatch.application.SignalConsumer;
import com.quantumtrade.dispatch.domain.DispatchRecord;
import com.quantumtrade.infra.response.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dispatch")
public class DispatchController {

    private final SignalConsumer consumer;

    public DispatchController(SignalConsumer consumer) { this.consumer = consumer; }

    @GetMapping("/history")
    public ApiResponse<List<DispatchRecord>> history() {
        return ApiResponse.success(consumer.recentHistory());
    }
}
