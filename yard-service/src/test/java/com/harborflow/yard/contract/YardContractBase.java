package com.harborflow.yard.contract;

import com.harborflow.yard.model.SlotStatus;
import com.harborflow.yard.model.YardSlot;
import com.harborflow.yard.repository.YardSlotRepository;
import io.restassured.module.mockmvc.RestAssuredMockMvc;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.context.WebApplicationContext;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.cloud.discovery.enabled=false",
        "spring.application.name=yard-service",
        "server.port=8083"
})
@TestPropertySource(locations = "classpath:application.properties")
public abstract class YardContractBase {

    @Autowired
    private WebApplicationContext context;

    @MockBean
    private YardSlotRepository yardSlotRepository;

    @BeforeEach
    void setupContractMocks() {
        RestAssuredMockMvc.webAppContextSetup(context);

        YardSlot slot = new YardSlot("CONTRACT-SLOT", "C");
        slot.setStatus(SlotStatus.OCCUPIED);
        slot.setContainerId("CONTRACT-123");

        when(yardSlotRepository.findFirstByStatus(SlotStatus.EMPTY))
                .thenReturn(Optional.of(slot));
        when(yardSlotRepository.save(any(YardSlot.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(yardSlotRepository.findById(2147483647L))
                .thenReturn(Optional.empty());
    }
}
