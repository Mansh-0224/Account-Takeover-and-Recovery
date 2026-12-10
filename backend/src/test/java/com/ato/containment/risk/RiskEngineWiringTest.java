package com.ato.containment.risk;

import com.ato.containment.repository.SessionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class RiskEngineWiringTest {

    @Test
    void springUsesTheConfiguredConstructor() {
        new ApplicationContextRunner()
                .withBean(SessionRepository.class, () -> mock(SessionRepository.class))
                .withBean(BehavioralAnomalyModel.class, () -> mock(BehavioralAnomalyModel.class))
                .withBean(RiskEngine.class)
                .run(context -> assertThat(context).hasSingleBean(RiskEngine.class));
    }
}
