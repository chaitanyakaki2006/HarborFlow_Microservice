package com.harborflow.gate.controller;

import com.harborflow.gate.client.ContainerServiceClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GateControllerSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ContainerServiceClient containerServiceClient;

    @Test
    void entry_acceptsGateStaffRole() throws Exception {
        mockMvc.perform(post("/api/gate/entry")
                        .header("X-Auth-Role", "GATE_STAFF")
                        .param("vehicleNumber", "AP39TR1234")
                        .param("containerCode", "MSCU1234567"))
                .andExpect(status().isOk());
    }

    @Test
    void entry_rejectsNonGateStaffRole() throws Exception {
        mockMvc.perform(post("/api/gate/entry")
                        .header("X-Auth-Role", "USER")
                        .param("vehicleNumber", "AP39TR1234")
                        .param("containerCode", "MSCU1234567"))
                .andExpect(status().isForbidden());
    }

    @Test
    void entry_acceptsAdminRole() throws Exception {
        mockMvc.perform(post("/api/gate/entry")
                        .header("X-Auth-Role", "ADMIN")
                        .param("vehicleNumber", "AP39TR1234")
                        .param("containerCode", "MSCU1234567"))
                .andExpect(status().isOk());
    }

    @Test
    void entry_rejectsMissingRole() throws Exception {
        mockMvc.perform(post("/api/gate/entry")
                        .param("vehicleNumber", "AP39TR1234")
                        .param("containerCode", "MSCU1234567"))
                .andExpect(status().isForbidden());
    }
}
