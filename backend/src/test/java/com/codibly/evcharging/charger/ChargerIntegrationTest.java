package com.codibly.evcharging.charger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codibly.evcharging.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ChargerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldRunFlywayAndReturnFourSeededChargersOrderedByCode() throws Exception {
        mockMvc.perform(get("/api/chargers")
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].code").value("CHG-01"))
                .andExpect(jsonPath("$[0].powerKw").value(150))
                .andExpect(jsonPath("$[0].connectorType").value("CCS2"))
                .andExpect(jsonPath("$[1].code").value("CHG-02"))
                .andExpect(jsonPath("$[1].powerKw").value(50))
                .andExpect(jsonPath("$[2].code").value("CHG-03"))
                .andExpect(jsonPath("$[2].powerKw").value(22))
                .andExpect(jsonPath("$[2].connectorType").value("Type 2"))
                .andExpect(jsonPath("$[3].code").value("CHG-04"))
                .andExpect(jsonPath("$[3].powerKw").value(150))
                .andExpect(jsonPath("$[3].connectorType").value("CCS2"));
    }

    @Test
    void shouldRegisterPostgresGistExclusionConstraint() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_constraint WHERE conname = 'excl_active_charger_overlap'",
                Integer.class);

        assertThat(count).isEqualTo(1);
    }
}
