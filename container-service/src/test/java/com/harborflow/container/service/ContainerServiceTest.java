package com.harborflow.container.service;

import com.harborflow.container.client.YardServiceClient;
import com.harborflow.container.dto.AllocateRequest;
import com.harborflow.container.dto.YardSlotResponse;
import com.harborflow.container.model.Container;
import com.harborflow.container.model.ContainerStatus;
import com.harborflow.container.repository.ContainerRepository;
import jakarta.persistence.EntityNotFoundException;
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
class ContainerServiceTest {

    @Mock
    private ContainerRepository containerRepository;

    @Mock
    private YardServiceClient yardServiceClient;

    @InjectMocks
    private ContainerService containerService;

    @Test
    void register_setsRegisteredStatus() {
        Container container = new Container();
        container.setContainerCode("MSCU1234567");
        container.setContainerType("40FT");
        container.setCarrierId(1L);

        when(containerRepository.save(any(Container.class))).thenAnswer(inv -> inv.getArgument(0));

        Container saved = containerService.register(container);

        assertThat(saved.getStatus()).isEqualTo(ContainerStatus.REGISTERED);
    }

    @Test
    void checkIn_updatesStatusAndStoresYardSlot() {
        Container container = new Container();
        container.setContainerCode("MSCU1234567");
        container.setContainerType("40FT");
        container.setCarrierId(1L);
        container.setStatus(ContainerStatus.REGISTERED);

        YardSlotResponse slot = new YardSlotResponse();
        slot.setSlotCode("BLOCK-A-01");
        slot.setStatus("OCCUPIED");

        when(containerRepository.findByContainerCode("MSCU1234567")).thenReturn(Optional.of(container));
        when(yardServiceClient.allocateSlot(any(AllocateRequest.class))).thenReturn(slot);
        when(containerRepository.save(any(Container.class))).thenAnswer(inv -> inv.getArgument(0));

        Container result = containerService.checkIn("MSCU1234567");

        assertThat(result.getStatus()).isEqualTo(ContainerStatus.IN_YARD);
        assertThat(result.getCurrentYardSlot()).isEqualTo("BLOCK-A-01");
        verify(yardServiceClient).allocateSlot(any(AllocateRequest.class));
    }

    @Test
    void checkIn_forUnknownContainer_throwsException() {
        when(containerRepository.findByContainerCode("UNKNOWN")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> containerService.checkIn("UNKNOWN"))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("Unknown container");
    }

    @Test
    void update_updatesContainerFields() {
        Container existing = new Container();
        existing.setContainerType("20FT");
        existing.setCarrierId(1L);

        Container updated = new Container();
        updated.setContainerType("40FT");
        updated.setCarrierId(2L);

        when(containerRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(containerRepository.save(existing)).thenReturn(existing);

        Container result = containerService.update(1L, updated);

        assertThat(result.getContainerType()).isEqualTo("40FT");
        assertThat(result.getCarrierId()).isEqualTo(2L);
    }

    @Test
    void delete_removesExistingContainer() {
        Container container = new Container();
        container.setContainerCode("MSCU1234567");
        when(containerRepository.findById(1L)).thenReturn(Optional.of(container));

        containerService.delete(1L);

        verify(containerRepository).delete(container);
    }
}
