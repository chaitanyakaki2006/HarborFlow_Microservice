package com.harborflow.gate.service;

import com.harborflow.gate.client.ContainerServiceClient;
import com.harborflow.gate.model.GateEventType;
import com.harborflow.gate.model.GateLog;
import com.harborflow.gate.repository.GateLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GateServiceTest {

    @Mock
    private GateLogRepository gateLogRepository;

    @Mock
    private ContainerServiceClient containerServiceClient;

    @InjectMocks
    private GateService gateService;

    @Test
    void recordEntry_savesLogAndTriggersContainerCheckIn() {
        when(gateLogRepository.save(any(GateLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GateLog result = gateService.recordEntry("AP39TR1234", "MSCU1234567");

        assertThat(result.getEventType()).isEqualTo(GateEventType.ENTRY);
        assertThat(result.getVehicleNumber()).isEqualTo("AP39TR1234");
        assertThat(result.getContainerCode()).isEqualTo("MSCU1234567");
        verify(gateLogRepository).save(any(GateLog.class));
        verify(containerServiceClient).checkIn("MSCU1234567");
    }

    @Test
    void findById_whenMissingThrowsNotFound() {
        when(gateLogRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gateService.findById(99L))
                .isInstanceOf(jakarta.persistence.EntityNotFoundException.class)
                .hasMessageContaining("99");
    }
}
